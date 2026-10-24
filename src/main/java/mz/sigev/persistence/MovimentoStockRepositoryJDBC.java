package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.TipoMovimento;
import mz.sigev.repository.MovimentoStockRepository;
import mz.sigev.repository.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

/** Implementacao JDBC (PostgreSQL) de MovimentoStockRepository, com transaccoes. */
public class MovimentoStockRepositoryJDBC implements MovimentoStockRepository {

    /** Le o stock E bloqueia a linha do produto ate ao fim da transaccao. */
    private static final String SQL_BLOQUEAR =
            "SELECT quantidade_stock FROM produtos WHERE id = ? FOR UPDATE";

    private static final String SQL_ACTUALIZAR_STOCK =
            "UPDATE produtos SET quantidade_stock = ? WHERE id = ?";

    private static final String SQL_INSERIR_MOVIMENTO =
            "INSERT INTO movimentos_stock "
          + "(produto_id, tipo, quantidade, stock_anterior, stock_posterior, motivo, venda_id, utilizador_id) "
          + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id, data_movimento";

    private static final String SQL_LISTAR =
            "SELECT id, produto_id, tipo, quantidade, stock_anterior, stock_posterior, "
          + "motivo, venda_id, utilizador_id, data_movimento FROM movimentos_stock "
          + "WHERE produto_id = ? ORDER BY data_movimento DESC, id DESC";

    private final ConnectionFactory fabrica;

    public MovimentoStockRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public MovimentoStock registarEntrada(long produtoId, int quantidade, String motivo, long utilizadorId) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade de uma entrada tem de ser maior que zero.");
        }
        return registar(produtoId, TipoMovimento.ENTRADA, anterior -> {
                    long soma = (long) anterior + quantidade;   // long: evita o overflow antes de o detectar
                    if (soma > Integer.MAX_VALUE) {
                        throw new RepositoryException("O stock resultante excede o maximo permitido.");
                    }
                    return (int) soma;
                }, motivo, utilizadorId, "Erro ao registar a entrada de stock")
                .orElseThrow();   // uma entrada com quantidade > 0 nunca deixa o stock igual
    }

    @Override
    public Optional<MovimentoStock> registarAjuste(long produtoId, int novaQuantidade,
                                                   String motivo, long utilizadorId) {
        if (novaQuantidade < 0) {
            throw new IllegalArgumentException("O stock nao pode ser negativo.");
        }
        return registar(produtoId, TipoMovimento.AJUSTE, anterior -> novaQuantidade,
                motivo, utilizadorId, "Erro ao registar o ajuste de stock");
    }

    @Override
    public List<MovimentoStock> listarPorProduto(long produtoId) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
            ps.setLong(1, produtoId);
            try (ResultSet rs = ps.executeQuery()) {
                List<MovimentoStock> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao listar os movimentos de stock", e);
        }
    }

    // ------------------------------------------------------------------
    // A TRANSACCAO
    // ------------------------------------------------------------------

    /**
     * Executa uma alteracao de stock numa unica transaccao:
     *   1. bloquear a linha do produto e ler o stock actual;
     *   2. calcular o stock novo;
     *   3. actualizar o stock;
     *   4. gravar o movimento;
     *   5. commit.
     * Se qualquer passo falhar, rollback: a base de dados fica exactamente como estava.
     *
     * @param novoStock recebe o stock actual (lido SOB BLOQUEIO) e devolve o stock novo
     * @return o movimento gravado, ou vazio se o stock novo for igual ao actual
     */
    private Optional<MovimentoStock> registar(long produtoId, TipoMovimento tipo, IntUnaryOperator novoStock,
                                              String motivo, long utilizadorId, String mensagemErro) {
        try (Connection con = fabrica.getConnection()) {
            con.setAutoCommit(false);                    // a partir daqui, nada e gravado ate ao commit
            try {
                int anterior = bloquearEObterStock(con, produtoId);
                int posterior = novoStock.applyAsInt(anterior);

                if (posterior == anterior) {
                    con.rollback();                      // nada a gravar: liberta o bloqueio
                    return Optional.empty();
                }

                actualizarStock(con, produtoId, posterior);
                MovimentoStock movimento =
                        inserirMovimento(con, produtoId, tipo, anterior, posterior, motivo, utilizadorId);

                con.commit();                            // grava o stock E o movimento, de uma vez
                return Optional.of(movimento);
            } catch (SQLException e) {
                reverter(con);
                throw TradutorErros.traduzir(mensagemErro, e);
            } catch (RuntimeException e) {
                reverter(con);
                throw e;
            }
        } catch (SQLException e) {
            // Falha ao abrir ou fechar a ligacao
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }

    private int bloquearEObterStock(Connection con, long produtoId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_BLOQUEAR)) {
            ps.setLong(1, produtoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new RepositoryException("Produto nao encontrado (id " + produtoId + ").");
                }
                return rs.getInt(1);
            }
        }
    }

    private void actualizarStock(Connection con, long produtoId, int novoStock) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_ACTUALIZAR_STOCK)) {
            ps.setInt(1, novoStock);
            ps.setLong(2, produtoId);
            ps.executeUpdate();
        }
    }

    private MovimentoStock inserirMovimento(Connection con, long produtoId, TipoMovimento tipo,
                                            int anterior, int posterior, String motivo,
                                            long utilizadorId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_MOVIMENTO)) {
            ps.setLong(1, produtoId);
            ps.setString(2, tipo.name());
            ps.setInt(3, Math.abs(posterior - anterior));    // a quantidade e sempre positiva
            ps.setInt(4, anterior);
            ps.setInt(5, posterior);
            ps.setString(6, motivo);
            ps.setNull(7, Types.BIGINT);                     // venda_id: so as vendas o preenchem
            ps.setLong(8, utilizadorId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                MovimentoStock m = new MovimentoStock();
                m.setId(rs.getLong("id"));
                m.setDataMovimento(rs.getTimestamp("data_movimento").toLocalDateTime());
                m.setProdutoId(produtoId);
                m.setTipo(tipo);
                m.setQuantidade(Math.abs(posterior - anterior));
                m.setStockAnterior(anterior);
                m.setStockPosterior(posterior);
                m.setMotivo(motivo);
                m.setUtilizadorId(utilizadorId);
                return m;
            }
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

    private MovimentoStock mapear(ResultSet rs) throws SQLException {
        MovimentoStock m = new MovimentoStock();
        m.setId(rs.getLong("id"));
        m.setProdutoId(rs.getLong("produto_id"));
        m.setTipo(TipoMovimento.valueOf(rs.getString("tipo")));
        m.setQuantidade(rs.getInt("quantidade"));
        m.setStockAnterior(rs.getInt("stock_anterior"));
        m.setStockPosterior(rs.getInt("stock_posterior"));
        m.setMotivo(rs.getString("motivo"));
        long vendaId = rs.getLong("venda_id");
        m.setVendaId(rs.wasNull() ? null : vendaId);         // wasNull: o ultimo campo lido era NULL?
        m.setUtilizadorId(rs.getLong("utilizador_id"));
        m.setDataMovimento(rs.getTimestamp("data_movimento").toLocalDateTime());
        return m;
    }
}