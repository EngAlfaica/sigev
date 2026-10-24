package mz.sigev.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.repository.RepositoryException;
import mz.sigev.repository.UtilizadorRepository;

/** Implementacao JDBC (PostgreSQL) de UtilizadorRepository. */
public class UtilizadorRepositoryJDBC implements UtilizadorRepository {

    private static final String SELECT =
            "SELECT id, nome_utilizador, nome_completo, palavra_passe_hash, perfil, activo "
          + "FROM utilizadores";

    private final ConnectionFactory fabrica;

    public UtilizadorRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public Utilizador inserir(Utilizador u) {
        String sql = "INSERT INTO utilizadores "
                   + "(nome_utilizador, nome_completo, palavra_passe_hash, perfil, activo) "
                   + "VALUES (?, ?, ?, ?, ?) RETURNING id";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getNomeUtilizador());
            ps.setString(2, u.getNomeCompleto());
            ps.setString(3, u.getPalavraPasseHash());
            ps.setString(4, u.getPerfil().name());     // "ADMIN" ou "VENDEDOR"
            ps.setBoolean(5, u.isActivo());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                u.setId(rs.getLong(1));
            }
            return u;
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao inserir utilizador", e);
        }
    }

    @Override
    public void actualizar(Utilizador u) {
        // Repara: nome_utilizador e palavra_passe_hash NAO estao neste UPDATE (ver contrato).
        String sql = "UPDATE utilizadores SET nome_completo = ?, perfil = ?, activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getNomeCompleto());
            ps.setString(2, u.getPerfil().name());
            ps.setBoolean(3, u.isActivo());
            ps.setLong(4, u.getId());
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Utilizador nao encontrado (id " + u.getId() + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao actualizar utilizador", e);
        }
    }

    @Override
    public void alterarPalavraPasse(long id, String novoHash) {
        String sql = "UPDATE utilizadores SET palavra_passe_hash = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, novoHash);
            ps.setLong(2, id);
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Utilizador nao encontrado (id " + id + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao alterar a palavra-passe", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorId(long id) {
        return listar(SELECT + " WHERE id = ?", "Erro ao procurar utilizador", id)
                .stream().findFirst();
    }

    @Override
    public Optional<Utilizador> procurarPorNomeUtilizador(String nomeUtilizador) {
        return listar(SELECT + " WHERE nome_utilizador = ?", "Erro ao procurar utilizador", nomeUtilizador)
                .stream().findFirst();
    }

    @Override
    public List<Utilizador> listarTodos() {
        return listar(SELECT + " ORDER BY nome_completo", "Erro ao listar utilizadores");
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        String sql = "UPDATE utilizadores SET activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Utilizador nao encontrado (id " + id + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao alterar estado do utilizador", e);
        }
    }

    @Override
    public long contar() {
        return contarLinhas("SELECT COUNT(*) FROM utilizadores",
                "Erro ao contar utilizadores");
    }

    @Override
    public long contarAdministradoresActivos() {
        return contarLinhas("SELECT COUNT(*) FROM utilizadores WHERE perfil = 'ADMIN' AND activo = TRUE",
                "Erro ao contar administradores");
    }

    // ---- metodos auxiliares ----

    private List<Utilizador> listar(String sql, String mensagemErro, Object... parametros) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                ps.setObject(i + 1, parametros[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Utilizador> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }

    private long contarLinhas(String sql, String mensagemErro) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        } catch (SQLException e) {
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }

    private Utilizador mapear(ResultSet rs) throws SQLException {
        Utilizador u = new Utilizador();
        u.setId(rs.getLong("id"));
        u.setNomeUtilizador(rs.getString("nome_utilizador"));
        u.setNomeCompleto(rs.getString("nome_completo"));
        u.setPalavraPasseHash(rs.getString("palavra_passe_hash"));
        u.setPerfil(Perfil.valueOf(rs.getString("perfil")));   // "ADMIN" -> Perfil.ADMIN
        u.setActivo(rs.getBoolean("activo"));
        return u;
    }
}