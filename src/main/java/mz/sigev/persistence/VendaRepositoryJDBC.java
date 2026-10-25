package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.EstadoVenda;
import mz.sigev.domain.ItemVenda;
import mz.sigev.domain.Venda;
import mz.sigev.repository.VendaRecusadaException;
import mz.sigev.repository.VendaRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Implementacao JDBC (PostgreSQL) de VendaRepository, com uma transaccao que envolve varias tabelas. */
public class VendaRepositoryJDBC implements VendaRepository {

    /** Le o produto E bloqueia a linha ate ao fim da transaccao. */
    private static final String SQL_BLOQUEAR_PRODUTO =
            "SELECT nome, preco_venda, quantidade_stock, activo FROM produtos WHERE id = ? FOR UPDATE";

    private static final String SQL_INSERIR_VENDA =
            "INSERT INTO vendas (total, estado, cliente_id, utilizador_id) VALUES (?, ?, ?, ?) "
          + "RETURNING id, numero_venda, data_venda";

    private static final String SQL_INSERIR_ITEM =
            "INSERT INTO itens_venda (venda_id, produto_id, quantidade, preco_unitario, subtotal) "
          + "VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_ACTUALIZAR_STOCK =
            "UPDATE produtos SET quantidade_stock = ? WHERE id = ?";

    private static final String SQL_INSERIR_MOVIMENTO =
            "INSERT INTO movimentos_stock "
          + "(produto_id, tipo, quantidade, stock_anterior, stock_posterior, motivo, venda_id, utilizador_id) "
          + "VALUES (?, 'SAIDA', ?, ?, ?, ?, ?, ?)";

    private static final String SQL_VENDA =
            "SELECT id, numero_venda, data_venda, total, estado, cliente_id, utilizador_id "
          + "FROM vendas WHERE id = ?";

    private static final String SQL_ITENS =
            "SELECT i.id, i.produto_id, p.codigo, p.nome, i.quantidade, i.preco_unitario "
          + "FROM itens_venda i JOIN produtos p ON p.id = i.produto_id "
          + "WHERE i.venda_id = ? ORDER BY i.id";

    /** O que a base de dados atribui ao cabecalho da venda. So se passa para o objecto Venda depois do commit. */
    private record Cabecalho(long id, String numeroVenda, LocalDateTime dataVenda) { }

    private final ConnectionFactory fabrica;

    public VendaRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public Venda registar(Venda venda) {
        List<ItemVenda> itens = new ArrayList<>(venda.getItens());
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Uma venda precisa de pelo menos um item.");
        }
        if (venda.getUtilizadorId() == null) {
            throw new IllegalArgumentException("A venda precisa do utilizador que a regista.");
        }

        // BLOQUEAR SEMPRE PELA MESMA ORDEM (produto com o id mais baixo primeiro).
        // Duas vendas com os mesmos produtos em ordem diferente nunca ficam a esperar uma pela outra (deadlock).
        itens.sort(Comparator.comparing(ItemVenda::getProdutoId));
        BigDecimal total = venda.calcularTotal();

        try (Connection con = fabrica.getConnection()) {
            con.setAutoCommit(false);                    // a partir daqui, nada e gravado ate ao commit
            try {
                // 1) Verificar TODOS os produtos, com a linha bloqueada, ANTES de gravar o que quer que seja
                int[] stockAnterior = new int[itens.size()];
                for (int i = 0; i < itens.size(); i++) {
                    stockAnterior[i] = verificarEBloquear(con, itens.get(i));
                }

                // 2) Gravar a venda e, para cada item: a linha, o desconto do stock e o movimento de saida
                Cabecalho cabecalho = inserirVenda(con, venda, total);
                for (int i = 0; i < itens.size(); i++) {
                    ItemVenda item = itens.get(i);
                    int posterior = stockAnterior[i] - item.getQuantidade();
                    inserirItem(con, cabecalho.id(), item);
                    actualizarStock(con, item.getProdutoId(), posterior);
                    inserirMovimentoSaida(con, cabecalho, venda.getUtilizadorId(), item, stockAnterior[i], posterior);
                }

                con.commit();                            // grava TUDO, de uma vez

                // 3) So agora, que ja nao ha volta atras, e que o objecto Venda e actualizado
                venda.setId(cabecalho.id());
                venda.setNumeroVenda(cabecalho.numeroVenda());
                venda.setDataVenda(cabecalho.dataVenda());
                venda.setTotal(total);
                venda.setEstado(EstadoVenda.CONCLUIDA);
                return venda;
            } catch (SQLException e) {
                reverter(con);
                throw TradutorErros.traduzir("Erro ao registar a venda", e);
            } catch (RuntimeException e) {
                reverter(con);                           // inclui a VendaRecusadaException
                throw e;
            }
        } catch (SQLException e) {
            // Falha ao abrir ou fechar a ligacao
            throw TradutorErros.traduzir("Erro ao registar a venda", e);
        }
    }

    @Override
    public Optional<Venda> procurarPorId(long id) {
        try (Connection con = fabrica.getConnection()) {
            Venda venda;
            try (PreparedStatement ps = con.prepareStatement(SQL_VENDA)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    venda = mapearVenda(rs);
                }
            }
            try (PreparedStatement ps = con.prepareStatement(SQL_ITENS)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        venda.carregarItem(mapearItem(rs));
                    }
                }
            }
            return Optional.of(venda);
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao procurar a venda", e);
        }
    }

    // ------------------------------------------------------------------
    // Passos da transaccao
    // ------------------------------------------------------------------

    /**
     * Bloqueia a linha do produto e verifica as regras COM O VALOR QUE ESTA NA BASE DE DADOS agora.
     * Devolve o stock actual (para calcular o stock posterior e registar o movimento).
     */
    private int verificarEBloquear(Connection con, ItemVenda item) throws SQLException {
        long produtoId = item.getProdutoId();
        try (PreparedStatement ps = con.prepareStatement(SQL_BLOQUEAR_PRODUTO)) {
            ps.setLong(1, produtoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw VendaRecusadaException.produtoIndisponivel(produtoId, null);
                }
                String nome = rs.getString("nome");
                BigDecimal preco = rs.getBigDecimal("preco_venda");
                int stock = rs.getInt("quantidade_stock");
                boolean activo = rs.getBoolean("activo");

                if (!activo) {
                    throw VendaRecusadaException.produtoIndisponivel(produtoId, nome);
                }
                // O cliente viu um preco no ecra: a venda so avanca se for o preco que existe agora
                if (preco.compareTo(item.getPrecoUnitario()) != 0) {
                    throw VendaRecusadaException.precoAlterado(produtoId, nome, preco);
                }
                if (stock < item.getQuantidade()) {
                    throw VendaRecusadaException.stockInsuficiente(produtoId, nome, stock, item.getQuantidade());
                }
                return stock;
            }
        }
    }

    private Cabecalho inserirVenda(Connection con, Venda venda, BigDecimal total) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_VENDA)) {
            ps.setBigDecimal(1, total);
            ps.setString(2, EstadoVenda.CONCLUIDA.name());
            if (venda.getClienteId() == null) {
                ps.setNull(3, Types.BIGINT);             // cliente ocasional
            } else {
                ps.setLong(3, venda.getClienteId());
            }
            ps.setLong(4, venda.getUtilizadorId());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Cabecalho(rs.getLong("id"), rs.getString("numero_venda"),
                        rs.getTimestamp("data_venda").toLocalDateTime());
            }
        }
    }

    private void inserirItem(Connection con, long vendaId, ItemVenda item) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_ITEM)) {
            ps.setLong(1, vendaId);
            ps.setLong(2, item.getProdutoId());
            ps.setInt(3, item.getQuantidade());
            ps.setBigDecimal(4, item.getPrecoUnitario());    // o preco HISTORICO fica guardado aqui
            ps.setBigDecimal(5, item.getSubtotal());
            ps.executeUpdate();
        }
    }

    private void actualizarStock(Connection con, long produtoId, int novoStock) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_ACTUALIZAR_STOCK)) {
            ps.setInt(1, novoStock);
            ps.setLong(2, produtoId);
            ps.executeUpdate();
        }
    }

    private void inserirMovimentoSaida(Connection con, Cabecalho cabecalho, long utilizadorId,
                                       ItemVenda item, int anterior, int posterior) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_MOVIMENTO)) {
            ps.setLong(1, item.getProdutoId());
            ps.setInt(2, item.getQuantidade());              // a quantidade e sempre positiva
            ps.setInt(3, anterior);
            ps.setInt(4, posterior);
            ps.setString(5, "Venda " + cabecalho.numeroVenda());
            ps.setLong(6, cabecalho.id());
            ps.setLong(7, utilizadorId);
            ps.executeUpdate();
        }
    }

    /** Desfaz a transaccao. Se ate o rollback falhar, fechar a ligacao fa-lo na mesma (o PostgreSQL descarta o que nao teve commit). */
    private void reverter(Connection con) {
        try {
            con.rollback();
        } catch (SQLException ignorado) {
            // Nada a fazer: a ligacao vai ser fechada pelo try-with-resources
        }
    }

    // ------------------------------------------------------------------
    // Leitura
    // ------------------------------------------------------------------

    private Venda mapearVenda(ResultSet rs) throws SQLException {
        Venda v = new Venda();
        v.setId(rs.getLong("id"));
        v.setNumeroVenda(rs.getString("numero_venda"));
        v.setDataVenda(rs.getTimestamp("data_venda").toLocalDateTime());
        v.setTotal(rs.getBigDecimal("total"));
        v.setEstado(EstadoVenda.valueOf(rs.getString("estado")));
        long clienteId = rs.getLong("cliente_id");
        v.setClienteId(rs.wasNull() ? null : clienteId);     // wasNull: o ultimo campo lido era NULL?
        v.setUtilizadorId(rs.getLong("utilizador_id"));
        return v;
    }

    private ItemVenda mapearItem(ResultSet rs) throws SQLException {
        ItemVenda item = new ItemVenda();
        item.setId(rs.getLong("id"));
        item.setProdutoId(rs.getLong("produto_id"));
        item.setProdutoCodigo(rs.getString("codigo"));
        item.setProdutoNome(rs.getString("nome"));
        item.setQuantidade(rs.getInt("quantidade"));
        item.setPrecoUnitario(rs.getBigDecimal("preco_unitario"));
        return item;
    }
}