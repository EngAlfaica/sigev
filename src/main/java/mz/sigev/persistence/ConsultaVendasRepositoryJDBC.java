package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;

import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Implementacao JDBC (PostgreSQL) de ConsultaVendasRepository. So faz SELECT. */
public class ConsultaVendasRepositoryJDBC implements ConsultaVendasRepository {

    // ---- resumo: o SUM e o COUNT sao calculados pela base de dados ----

    private static final String SQL_RESUMO =
            "SELECT COUNT(*), COALESCE(SUM(total), 0) FROM vendas "
          + "WHERE estado = 'CONCLUIDA' AND data_venda >= ? AND data_venda < ?";
    private static final String FILTRO_UTILIZADOR_NO_RESUMO = " AND utilizador_id = ?";

    // ---- lista de vendas: JOIN com o utilizador (sempre existe) e LEFT JOIN com o cliente (pode nao haver) ----

    private static final String SQL_VENDAS =
            "SELECT v.id, v.numero_venda, v.data_venda, v.total, "
          + "u.nome_completo AS vendedor, c.nome AS cliente "
          + "FROM vendas v "
          + "JOIN utilizadores u ON u.id = v.utilizador_id "
          + "LEFT JOIN clientes c ON c.id = v.cliente_id "
          + "WHERE v.estado = 'CONCLUIDA'";
    private static final String FILTRO_PERIODO_NAS_VENDAS = " AND v.data_venda >= ? AND v.data_venda < ?";
    private static final String FILTRO_UTILIZADOR_NAS_VENDAS = " AND v.utilizador_id = ?";
    /** O id desempata vendas feitas no mesmo instante: a gravada depois vem primeiro. */
    private static final String ORDEM_VENDAS = " ORDER BY v.data_venda DESC, v.id DESC";
    private static final String LIMITE = " LIMIT ?";

    // ---- mais vendidos: GROUP BY junta as linhas do mesmo produto, e SUM soma-as ----

    private static final String SQL_MAIS_VENDIDOS =
            "SELECT p.id, p.codigo, p.nome, "
          + "SUM(i.quantidade) AS total_unidades, SUM(i.subtotal) AS valor_total "
          + "FROM itens_venda i "
          + "JOIN vendas v ON v.id = i.venda_id "
          + "JOIN produtos p ON p.id = i.produto_id "
          + "WHERE v.estado = 'CONCLUIDA' AND v.data_venda >= ? AND v.data_venda < ?";
    private static final String GRUPO_E_ORDEM_MAIS_VENDIDOS =
            " GROUP BY p.id, p.codigo, p.nome "
          + "ORDER BY total_unidades DESC, valor_total DESC, p.nome";

    private final ConnectionFactory fabrica;

    public ConsultaVendasRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public ResumoVendas resumir(LocalDateTime desde, LocalDateTime ate, Long utilizadorId) {
        // As partes do SQL que se juntam sao constantes nossas; os VALORES vao sempre por parametro (?)
        String sql = SQL_RESUMO + (utilizadorId == null ? "" : FILTRO_UTILIZADOR_NO_RESUMO);
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, desde);
            ps.setObject(2, ate);
            if (utilizadorId != null) {
                ps.setLong(3, utilizadorId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();                                   // um COUNT devolve sempre exactamente uma linha
                // Sem vendas, o COALESCE devolve 0 (sem casas decimais): normaliza-se para 0.00
                return new ResumoVendas(rs.getLong(1), rs.getBigDecimal(2).setScale(2, RoundingMode.HALF_UP));
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao resumir as vendas", e);
        }
    }

    @Override
    public List<VendaResumo> listarRecentes(int limite, Long utilizadorId) {
        validarLimite(limite);
        String sql = SQL_VENDAS
                + (utilizadorId == null ? "" : FILTRO_UTILIZADOR_NAS_VENDAS)
                + ORDEM_VENDAS + LIMITE;

        List<Object> parametros = new ArrayList<>();
        if (utilizadorId != null) {
            parametros.add(utilizadorId);
        }
        parametros.add(limite);
        return consultarVendas(sql, "Erro ao listar as vendas recentes", parametros);
    }

    @Override
    public List<VendaResumo> listarPorPeriodo(LocalDateTime desde, LocalDateTime ate, Long utilizadorId) {
        String sql = SQL_VENDAS + FILTRO_PERIODO_NAS_VENDAS
                + (utilizadorId == null ? "" : FILTRO_UTILIZADOR_NAS_VENDAS)
                + ORDEM_VENDAS;

        List<Object> parametros = new ArrayList<>();
        parametros.add(desde);
        parametros.add(ate);
        if (utilizadorId != null) {
            parametros.add(utilizadorId);
        }
        return consultarVendas(sql, "Erro ao listar as vendas do periodo", parametros);
    }

    @Override
    public List<ProdutoVendido> produtosMaisVendidos(LocalDateTime desde, LocalDateTime ate,
                                                     Long utilizadorId, int limite) {
        validarLimite(limite);
        // O filtro do utilizador vai ANTES do GROUP BY: filtra as linhas, e so depois se agrupa
        String sql = SQL_MAIS_VENDIDOS
                + (utilizadorId == null ? "" : FILTRO_UTILIZADOR_NAS_VENDAS)
                + GRUPO_E_ORDEM_MAIS_VENDIDOS + LIMITE;

        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int indice = 1;
            ps.setObject(indice++, desde);
            ps.setObject(indice++, ate);
            if (utilizadorId != null) {
                ps.setLong(indice++, utilizadorId);
            }
            ps.setInt(indice, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<ProdutoVendido> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new ProdutoVendido(
                            rs.getLong("id"),
                            rs.getString("codigo"),
                            rs.getString("nome"),
                            rs.getLong("total_unidades"),
                            rs.getBigDecimal("valor_total")));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao calcular os produtos mais vendidos", e);
        }
    }

    // ---- metodos auxiliares ----

    private static void validarLimite(int limite) {
        if (limite <= 0) {
            throw new IllegalArgumentException("O limite tem de ser maior que zero.");
        }
    }

    /** Executa uma consulta que devolve vendas (cabecalho + nomes) e converte cada linha num VendaResumo. */
    private List<VendaResumo> consultarVendas(String sql, String mensagemErro, List<Object> parametros) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < parametros.size(); i++) {
                ps.setObject(i + 1, parametros.get(i));      // os ? sao preenchidos aqui, nunca por concatenacao
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<VendaResumo> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new VendaResumo(
                            rs.getLong("id"),
                            rs.getString("numero_venda"),
                            rs.getTimestamp("data_venda").toLocalDateTime(),
                            rs.getBigDecimal("total"),
                            rs.getString("vendedor"),
                            rs.getString("cliente")));       // null quando a venda nao tem cliente
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }
}