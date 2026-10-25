package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Cliente;
import mz.sigev.repository.ClienteRepository;
import mz.sigev.repository.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Implementacao JDBC (PostgreSQL) de ClienteRepository. */
public class ClienteRepositoryJDBC implements ClienteRepository {

    private static final String SELECT = "SELECT id, nome, telefone, email, activo FROM clientes";

    private final ConnectionFactory fabrica;

    public ClienteRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public Cliente inserir(Cliente cliente) {
        String sql = "INSERT INTO clientes (nome, telefone, email, activo) VALUES (?, ?, ?, ?) RETURNING id";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cliente.getNome());
            ps.setString(2, cliente.getTelefone());      // null grava NULL
            ps.setString(3, cliente.getEmail());
            ps.setBoolean(4, cliente.isActivo());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                cliente.setId(rs.getLong(1));
            }
            return cliente;
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao inserir cliente", e);
        }
    }

    @Override
    public void actualizar(Cliente cliente) {
        String sql = "UPDATE clientes SET nome = ?, telefone = ?, email = ?, activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, cliente.getNome());
            ps.setString(2, cliente.getTelefone());
            ps.setString(3, cliente.getEmail());
            ps.setBoolean(4, cliente.isActivo());
            ps.setLong(5, cliente.getId());
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Cliente nao encontrado (id " + cliente.getId() + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao actualizar cliente", e);
        }
    }

    @Override
    public Optional<Cliente> procurarPorId(long id) {
        return listar(SELECT + " WHERE id = ?", "Erro ao procurar cliente", id)
                .stream().findFirst();
    }

    @Override
    public List<Cliente> listarTodos() {
        return listar(SELECT + " ORDER BY LOWER(nome)", "Erro ao listar clientes");
    }

    @Override
    public List<Cliente> pesquisar(String texto) {
        String minusculas = "%" + texto.toLowerCase() + "%";
        String tal_e_qual = "%" + texto + "%";           // o telefone pesquisa-se sem mexer no texto
        return listar(SELECT + " WHERE LOWER(nome) LIKE ? OR telefone LIKE ? OR LOWER(email) LIKE ? "
                        + "ORDER BY LOWER(nome)",
                "Erro ao pesquisar clientes", minusculas, tal_e_qual, minusculas);
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        String sql = "UPDATE clientes SET activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Cliente nao encontrado (id " + id + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao alterar estado do cliente", e);
        }
    }

    // ---- metodos auxiliares ----

    private List<Cliente> listar(String sql, String mensagemErro, Object... parametros) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                ps.setObject(i + 1, parametros[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Cliente> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }

    private Cliente mapear(ResultSet rs) throws SQLException {
        Cliente c = new Cliente();
        c.setId(rs.getLong("id"));
        c.setNome(rs.getString("nome"));
        c.setTelefone(rs.getString("telefone"));         // NULL na base de dados passa a null em Java
        c.setEmail(rs.getString("email"));
        c.setActivo(rs.getBoolean("activo"));
        return c;
    }
}