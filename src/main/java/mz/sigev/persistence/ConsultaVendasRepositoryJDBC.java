package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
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

    /** O SUM e o COUNT sao calculados pela base de dados: nao se traz cada venda para a memoria. */
    private static final String SQL_RESUMO =
            "SELECT COUNT(*), COALESCE(SUM(total), 0) FROM vendas "
          + "WHERE estado = 'CONCLUIDA' AND data_venda >= ? AND data_venda < ?";

    private static final String FILTRO_UTILIZADOR_NO_RESUMO = " AND utilizador_id = ?";

    /** JOIN com o utilizador (sempre existe) e LEFT JOIN com o cliente (a venda pode ser a um cliente ocasional). */
    private static final String SQL_RECENTES =
            "SELECT v.id, v.numero_venda, v.data_venda, v.total, "
          + "u.nome_completo AS vendedor, c.nome AS cliente "
          + "FROM vendas v "
          + "JOIN utilizadores u ON u.id = v.utilizador_id "
          + "LEFT JOIN clientes c ON c.id = v.cliente_id "
          + "WHERE v.estado = 'CONCLUIDA'";

    private static final String FILTRO_UTILIZADOR_NAS_RECENTES = " AND v.utilizador_id = ?";

    /** O id desempata vendas feitas no mesmo instante: a gravada depois vem primeiro. */
    private static final String ORDEM_E_LIMITE = " ORDER BY v.data_venda DESC, v.id DESC LIMIT ?";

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
        if (limite <= 0) {
            throw new IllegalArgumentException("O limite tem de ser maior que zero.");
        }
        String sql = SQL_RECENTES
                + (utilizadorId == null ? "" : FILTRO_UTILIZADOR_NAS_RECENTES)
                + ORDEM_E_LIMITE;
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int indice = 1;
            if (utilizadorId != null) {
                ps.setLong(indice++, utilizadorId);
            }
            ps.setInt(indice, limite);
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
            throw TradutorErros.traduzir("Erro ao listar as vendas recentes", e);
        }
    }
}