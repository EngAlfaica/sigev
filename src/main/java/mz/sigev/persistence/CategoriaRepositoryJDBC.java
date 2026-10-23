package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementacao JDBC (PostgreSQL) de CategoriaRepository. */
public class CategoriaRepositoryJDBC implements CategoriaRepository {

    private static final String SELECT = "SELECT id, nome, descricao, activo FROM categorias";

    private final ConnectionFactory fabrica;

    public CategoriaRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public Categoria inserir(Categoria categoria) {
        String sql = "INSERT INTO categorias (nome, descricao, activo) VALUES (?, ?, ?) RETURNING id";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, categoria.getNome());
            ps.setString(2, categoria.getDescricao());
            ps.setBoolean(3, categoria.isActivo());
            try (ResultSet rs = ps.executeQuery()) {     // RETURNING devolve o id gerado
                rs.next();
                categoria.setId(rs.getLong(1));
            }
            return categoria;
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao inserir categoria", e);
        }
    }

    @Override
    public void actualizar(Categoria categoria) {
        String sql = "UPDATE categorias SET nome = ?, descricao = ?, activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, categoria.getNome());
            ps.setString(2, categoria.getDescricao());
            ps.setBoolean(3, categoria.isActivo());
            ps.setLong(4, categoria.getId());
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Categoria nao encontrada (id " + categoria.getId() + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao actualizar categoria", e);
        }
    }

    @Override
    public Optional<Categoria> procurarPorId(long id) {
        return listar(SELECT + " WHERE id = ?", "Erro ao procurar categoria", id)
                .stream().findFirst();
    }

    @Override
    public Optional<Categoria> procurarPorNome(String nome) {
        return listar(SELECT + " WHERE LOWER(nome) = LOWER(?)", "Erro ao procurar categoria", nome)
                .stream().findFirst();
    }

    @Override
    public List<Categoria> listarTodas() {
        return listar(SELECT + " ORDER BY nome", "Erro ao listar categorias");
    }

    @Override
    public List<Categoria> pesquisarPorNome(String texto) {
        return listar(SELECT + " WHERE LOWER(nome) LIKE ? ORDER BY nome",
                "Erro ao pesquisar categorias", "%" + texto.toLowerCase() + "%");
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        String sql = "UPDATE categorias SET activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Categoria nao encontrada (id " + id + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao alterar estado da categoria", e);
        }
    }

    // ---- metodos auxiliares (evitam repetir o mesmo codigo em cada consulta) ----

    /** Executa um SELECT parametrizado e converte cada linha numa Categoria. */
    private List<Categoria> listar(String sql, String mensagemErro, Object... parametros) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                ps.setObject(i + 1, parametros[i]);      // os ? sao preenchidos aqui, nunca por concatenacao
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Categoria> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }

    /** Converte a linha actual do ResultSet num objecto do dominio. */
    private Categoria mapear(ResultSet rs) throws SQLException {
        Categoria c = new Categoria();
        c.setId(rs.getLong("id"));
        c.setNome(rs.getString("nome"));
        c.setDescricao(rs.getString("descricao"));
        c.setActivo(rs.getBoolean("activo"));
        return c;
    }
}