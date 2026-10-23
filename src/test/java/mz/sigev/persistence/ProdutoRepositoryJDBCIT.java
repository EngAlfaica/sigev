package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.domain.Produto;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.ProdutoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProdutoRepositoryJDBCIT {

    private ProdutoRepository repo;
    private Long categoriaId;

    @BeforeEach
    void preparar() throws SQLException {
        ConnectionFactory fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        CategoriaRepository categorias = new CategoriaRepositoryJDBC(fabrica);
        repo = new ProdutoRepositoryJDBC(fabrica);
        // Todo produto precisa de uma categoria (chave estrangeira)
        categoriaId = categorias.inserir(new Categoria("Bebidas", null)).getId();
    }

    /** Fabrica um produto valido para os testes. */
    private Produto novoProduto(String codigo, String nome, int stock, int minimo) {
        Produto p = new Produto();
        p.setCodigo(codigo);
        p.setNome(nome);
        p.setPrecoVenda(new BigDecimal("35.00"));
        p.setQuantidadeStock(stock);
        p.setStockMinimo(minimo);
        p.setCategoriaId(categoriaId);
        return p;
    }

    @Test
    void inserirEProcurarPorCodigoPreservaOsDados() {
        Produto gravado = repo.inserir(novoProduto("BEB001", "Agua mineral", 100, 20));

        assertNotNull(gravado.getId());
        Produto lido = repo.procurarPorCodigo("BEB001").orElseThrow();
        assertEquals("Agua mineral", lido.getNome());
        assertEquals(0, new BigDecimal("35.00").compareTo(lido.getPrecoVenda()));
        assertEquals(100, lido.getQuantidadeStock());
    }

    @Test
    void codigoDuplicadoLancaDuplicadoException() {
        repo.inserir(novoProduto("BEB001", "Agua", 10, 2));

        assertThrows(DuplicadoException.class,
                () -> repo.inserir(novoProduto("BEB001", "Outra agua", 5, 1)));
    }

    @Test
    void listarStockBaixoDevolveSoOsProdutosAbaixoDoMinimo() {
        repo.inserir(novoProduto("A1", "Produto com stock", 50, 10));
        repo.inserir(novoProduto("B2", "Produto em falta", 3, 5));

        List<Produto> baixos = repo.listarStockBaixo();

        assertEquals(1, baixos.size());
        assertEquals("B2", baixos.get(0).getCodigo());
        assertTrue(baixos.get(0).isStockBaixo());
    }

    @Test
    void actualizarNaoAlteraAQuantidadeEmStock() {
        Produto p = repo.inserir(novoProduto("C3", "Nome antigo", 10, 2));

        p.setNome("Nome novo");
        p.setQuantidadeStock(999);          // tentativa de mexer no stock por esta via
        repo.actualizar(p);

        Produto lido = repo.procurarPorId(p.getId()).orElseThrow();
        assertEquals("Nome novo", lido.getNome());
        assertEquals(10, lido.getQuantidadeStock());   // continua 10
    }

    @Test
    void pesquisarEncontraPorCodigoOuPorNome() {
        repo.inserir(novoProduto("BEB001", "Agua mineral", 10, 2));
        repo.inserir(novoProduto("MER001", "Arroz", 10, 2));

        assertEquals(1, repo.pesquisar("agua").size());
        assertEquals(1, repo.pesquisar("mer0").size());
    }

    @Test
    void alterarEstadoDesactivaOProduto() {
        Produto p = repo.inserir(novoProduto("D4", "Sabonete", 10, 2));

        repo.alterarEstado(p.getId(), false);

        assertFalse(repo.procurarPorId(p.getId()).orElseThrow().isActivo());
    }
}