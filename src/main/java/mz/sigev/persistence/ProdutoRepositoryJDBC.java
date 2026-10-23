package mz.sigev.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Produto;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.RepositoryException;

/** Implementacao JDBC (PostgreSQL) de ProdutoRepository. */
public class ProdutoRepositoryJDBC implements ProdutoRepository {

    private static final String SELECT =
            "SELECT id, codigo, nome, descricao, preco_venda, quantidade_stock, "
          + "stock_minimo, categoria_id, activo FROM produtos";

    private final ConnectionFactory fabrica;

    public ProdutoRepositoryJDBC(ConnectionFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public Produto inserir(Produto p) {
        String sql = "INSERT INTO produtos (codigo, nome, descricao, preco_venda, "
                   + "quantidade_stock, stock_minimo, categoria_id, activo) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getCodigo());
            ps.setString(2, p.getNome());
            ps.setString(3, p.getDescricao());
            ps.setBigDecimal(4, p.getPrecoVenda());
            ps.setInt(5, p.getQuantidadeStock());
            ps.setInt(6, p.getStockMinimo());
            ps.setLong(7, p.getCategoriaId());
            ps.setBoolean(8, p.isActivo());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                p.setId(rs.getLong(1));
            }
            return p;
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao inserir produto", e);
        }
    }

    @Override
    public void actualizar(Produto p) {
        // Repara: quantidade_stock NAO esta neste UPDATE (ver contrato na interface).
        String sql = "UPDATE produtos SET codigo = ?, nome = ?, descricao = ?, preco_venda = ?, "
                   + "stock_minimo = ?, categoria_id = ?, activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getCodigo());
            ps.setString(2, p.getNome());
            ps.setString(3, p.getDescricao());
            ps.setBigDecimal(4, p.getPrecoVenda());
            ps.setInt(5, p.getStockMinimo());
            ps.setLong(6, p.getCategoriaId());
            ps.setBoolean(7, p.isActivo());
            ps.setLong(8, p.getId());
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Produto nao encontrado (id " + p.getId() + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao actualizar produto", e);
        }
    }

    @Override
    public Optional<Produto> procurarPorId(long id) {
        return listar(SELECT + " WHERE id = ?", "Erro ao procurar produto", id)
                .stream().findFirst();
    }

    @Override
    public Optional<Produto> procurarPorCodigo(String codigo) {
        return listar(SELECT + " WHERE codigo = ?", "Erro ao procurar produto", codigo)
                .stream().findFirst();
    }

    @Override
    public List<Produto> listarTodos() {
        return listar(SELECT + " ORDER BY nome", "Erro ao listar produtos");
    }

    @Override
    public List<Produto> pesquisar(String texto) {
        String padrao = "%" + texto.toLowerCase() + "%";
        return listar(SELECT + " WHERE LOWER(codigo) LIKE ? OR LOWER(nome) LIKE ? ORDER BY nome",
                "Erro ao pesquisar produtos", padrao, padrao);
    }

    @Override
    public List<Produto> listarPorCategoria(long categoriaId) {
        return listar(SELECT + " WHERE categoria_id = ? ORDER BY nome",
                "Erro ao listar produtos da categoria", categoriaId);
    }

    @Override
    public List<Produto> listarStockBaixo() {
        return listar(SELECT + " WHERE activo = TRUE AND quantidade_stock <= stock_minimo ORDER BY nome",
                "Erro ao listar produtos com stock baixo");
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        String sql = "UPDATE produtos SET activo = ? WHERE id = ?";
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setLong(2, id);
            if (ps.executeUpdate() == 0) {
                throw new RepositoryException("Produto nao encontrado (id " + id + ").");
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir("Erro ao alterar estado do produto", e);
        }
    }

    // ---- metodos auxiliares ----

    private List<Produto> listar(String sql, String mensagemErro, Object... parametros) {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                ps.setObject(i + 1, parametros[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Produto> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw TradutorErros.traduzir(mensagemErro, e);
        }
    }

    private Produto mapear(ResultSet rs) throws SQLException {
        Produto p = new Produto();
        p.setId(rs.getLong("id"));
        p.setCodigo(rs.getString("codigo"));
        p.setNome(rs.getString("nome"));
        p.setDescricao(rs.getString("descricao"));
        p.setPrecoVenda(rs.getBigDecimal("preco_venda"));
        p.setQuantidadeStock(rs.getInt("quantidade_stock"));
        p.setStockMinimo(rs.getInt("stock_minimo"));
        p.setCategoriaId(rs.getLong("categoria_id"));
        p.setActivo(rs.getBoolean("activo"));
        return p;
    }
}