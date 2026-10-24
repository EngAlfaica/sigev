package mz.sigev.service;

import mz.sigev.domain.Categoria;
import mz.sigev.domain.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: nao precisa de PostgreSQL, usa repositorios em memoria. */
class ProdutoServiceTest {

    private CategoriaRepositoryEmMemoria categorias;
    private Sessao sessao;
    private ProdutoService servico;
    private Long categoriaId;

    @BeforeEach
    void preparar() {
        categorias = new CategoriaRepositoryEmMemoria();
        sessao = SessaoDeTeste.comAdmin();
        servico = new ProdutoService(new ProdutoRepositoryEmMemoria(), categorias, sessao);
        // Todo produto precisa de uma categoria activa
        categoriaId = categorias.inserir(new Categoria("Bebidas", null)).getId();
    }

    /** Cria um produto valido, para os testes que nao se interessam pelos detalhes. */
    private Produto criarValido(String codigo) {
        return servico.criar(codigo, "Agua mineral", null, new BigDecimal("35.00"), 10, 2, categoriaId);
    }

    // ---------------- criar ----------------

    @Test
    void criarGuardaProdutoValidoENormalizaOsDados() {
        Produto p = servico.criar("  beb001 ", "  Agua mineral ", "   ",
                new BigDecimal("35"), 100, 20, categoriaId);

        assertNotNull(p.getId());
        assertEquals("BEB001", p.getCodigo());                       // maiusculas, sem espacos
        assertEquals("Agua mineral", p.getNome());                   // sem espacos nas pontas
        assertNull(p.getDescricao());                                // em branco passa a null
        assertEquals(new BigDecimal("35.00"), p.getPrecoVenda());    // 2 casas decimais
        assertEquals(100, p.getQuantidadeStock());
        assertTrue(p.isActivo());
    }

    @Test
    void criarRejeitaCodigoVazioOuNulo() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("", "Agua", null, new BigDecimal("10"), 1, 0, categoriaId));
        assertEquals("O codigo do produto e obrigatorio.", erro.getMessage());

        assertThrows(ValidacaoException.class,
                () -> servico.criar(null, "Agua", null, new BigDecimal("10"), 1, 0, categoriaId));
    }

    @Test
    void criarRejeitaNomeVazio() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "   ", null, new BigDecimal("10"), 1, 0, categoriaId));
        assertEquals("O nome do produto e obrigatorio.", erro.getMessage());
    }

    @Test
    void criarRejeitaPrecoNuloZeroOuNegativo() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, BigDecimal.ZERO, 1, 0, categoriaId));
        assertEquals("O preco de venda tem de ser maior que zero.", erro.getMessage());

        assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, new BigDecimal("-5"), 1, 0, categoriaId));
        assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, null, 1, 0, categoriaId));
    }

    @Test
    void criarRejeitaPrecoComMaisDeDuasCasasMasAceitaZerosNoFim() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, new BigDecimal("10.005"), 1, 0, categoriaId));
        assertEquals("O preco de venda nao pode ter mais de 2 casas decimais.", erro.getMessage());

        // 10.500 vale 10.50: nao ha perda de informacao, por isso e aceite
        Produto p = servico.criar("A2", "Agua", null, new BigDecimal("10.500"), 1, 0, categoriaId);
        assertEquals(new BigDecimal("10.50"), p.getPrecoVenda());
    }

    @Test
    void criarRejeitaStockInicialOuMinimoNegativos() {
        ValidacaoException erroStock = assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, new BigDecimal("10"), -1, 0, categoriaId));
        assertEquals("A quantidade em stock nao pode ser negativa.", erroStock.getMessage());

        ValidacaoException erroMinimo = assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, new BigDecimal("10"), 1, -1, categoriaId));
        assertEquals("O stock minimo nao pode ser negativo.", erroMinimo.getMessage());
    }

    @Test
    void criarRejeitaCodigoRepetidoIgnorandoMaiusculas() {
        criarValido("BEB001");

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> criarValido("beb001"));
        assertEquals("Ja existe um produto com esse codigo.", erro.getMessage());
    }

    @Test
    void criarRejeitaCategoriaInexistente() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("A1", "Agua", null, new BigDecimal("10"), 1, 0, 999));
        assertEquals("A categoria seleccionada nao existe.", erro.getMessage());
    }

    @Test
    void criarRejeitaCategoriaDesactivada() {
        categorias.alterarEstado(categoriaId, false);

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> criarValido("A1"));
        assertEquals("A categoria seleccionada esta desactivada.", erro.getMessage());
    }

    // ---------------- actualizar ----------------

    @Test
    void actualizarAlteraOsDados() {
        Produto p = criarValido("A1");

        servico.actualizar(p.getId(), "A2", "Novo nome", "Descricao nova",
                new BigDecimal("50"), 5, categoriaId);

        Produto lido = servico.listar().get(0);
        assertEquals("A2", lido.getCodigo());
        assertEquals("Novo nome", lido.getNome());
        assertEquals("Descricao nova", lido.getDescricao());
        assertEquals(new BigDecimal("50.00"), lido.getPrecoVenda());
        assertEquals(5, lido.getStockMinimo());
    }

    @Test
    void actualizarPermiteManterOMesmoCodigo() {
        Produto p = criarValido("A1");

        // So muda o nome (e a capitalizacao do codigo): nao pode ser tratado como duplicado
        servico.actualizar(p.getId(), "a1", "Outro nome", null,
                new BigDecimal("35.00"), 2, categoriaId);

        assertEquals("Outro nome", servico.listar().get(0).getNome());
    }

    @Test
    void actualizarRejeitaCodigoDeOutroProduto() {
        criarValido("A1");
        Produto b = criarValido("B2");

        assertThrows(ValidacaoException.class,
                () -> servico.actualizar(b.getId(), "a1", "Agua", null,
                        new BigDecimal("35.00"), 2, categoriaId));
    }

    @Test
    void actualizarPermiteManterCategoriaDesactivada() {
        Produto p = criarValido("A1");
        categorias.alterarEstado(categoriaId, false);

        // O produto nao mudou de categoria: pode continuar a ser editado
        servico.actualizar(p.getId(), "A1", "Nome corrigido", null,
                new BigDecimal("35.00"), 2, categoriaId);

        assertEquals("Nome corrigido", servico.listar().get(0).getNome());
    }

    @Test
    void actualizarRejeitaMudarParaCategoriaDesactivada() {
        Produto p = criarValido("A1");
        Long higiene = categorias.inserir(new Categoria("Higiene", null)).getId();
        categorias.alterarEstado(higiene, false);

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.actualizar(p.getId(), "A1", "Agua", null,
                        new BigDecimal("35.00"), 2, higiene));
        assertEquals("A categoria seleccionada esta desactivada.", erro.getMessage());
    }

    @Test
    void actualizarNaoAlteraOStock() {
        Produto p = servico.criar("A1", "Agua", null, new BigDecimal("35.00"), 10, 2, categoriaId);

        // O metodo actualizar nao tem parametro de stock: so os movimentos o alteram
        servico.actualizar(p.getId(), "A1", "Novo nome", null,
                new BigDecimal("40.00"), 3, categoriaId);

        assertEquals(10, servico.listar().get(0).getQuantidadeStock());
    }

    // ---------------- estado e consultas ----------------

    @Test
    void desactivarEActivarAlteramOEstado() {
        Produto p = criarValido("A1");

        servico.desactivar(p.getId());
        assertFalse(servico.listar().get(0).isActivo());

        servico.activar(p.getId());
        assertTrue(servico.listar().get(0).isActivo());
    }

    @Test
    void pesquisarEncontraPorCodigoOuPorNome() {
        servico.criar("A1", "Agua mineral", null, new BigDecimal("35.00"), 10, 2, categoriaId);
        servico.criar("B2", "Arroz", null, new BigDecimal("450.00"), 10, 2, categoriaId);

        assertEquals(1, servico.pesquisar("agua").size());   // por nome
        assertEquals(1, servico.pesquisar("b2").size());     // por codigo
        assertEquals(2, servico.pesquisar("").size());       // sem texto: todos
    }

    @Test
    void listarStockBaixoDevolveSoOsActivosAbaixoDoMinimo() {
        servico.criar("A1", "Com stock", null, new BigDecimal("10"), 50, 10, categoriaId);
        Produto emFalta = servico.criar("B2", "Em falta", null, new BigDecimal("10"), 3, 5, categoriaId);

        List<Produto> baixos = servico.listarStockBaixo();
        assertEquals(1, baixos.size());
        assertEquals("B2", baixos.get(0).getCodigo());

        // Um produto desactivado deixa de aparecer na lista de reposicao
        servico.desactivar(emFalta.getId());
        assertTrue(servico.listarStockBaixo().isEmpty());
    }

    // ---------------- permissoes ----------------

    @Test
    void vendedorPodeConsultarMasNaoAlterarProdutos() {
        Produto p = criarValido("A1");
        SessaoDeTeste.passarParaVendedor(sessao);

        // Consultar e permitido
        assertEquals(1, servico.listar().size());
        assertEquals(1, servico.pesquisar("agua").size());
        assertEquals(1, servico.listarPorCategoria(categoriaId).size());
        assertTrue(servico.listarStockBaixo().isEmpty());

        // Alterar nao e
        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> criarValido("B2"));
        assertEquals("Esta operacao e reservada a administradores.", erro.getMessage());
        assertThrows(AcessoNegadoException.class,
                () -> servico.actualizar(p.getId(), "A1", "Outro nome", null,
                        new BigDecimal("1.00"), 0, categoriaId));
        assertThrows(AcessoNegadoException.class, () -> servico.desactivar(p.getId()));
        assertThrows(AcessoNegadoException.class, () -> servico.activar(p.getId()));

        // E nada foi alterado
        assertEquals(1, servico.listar().size());
        Produto lido = servico.listar().get(0);
        assertEquals("Agua mineral", lido.getNome());
        assertEquals(new BigDecimal("35.00"), lido.getPrecoVenda());
        assertTrue(lido.isActivo());
    }

    @Test
    void semSessaoNenhumaOperacaoDeProdutoEPermitida() {
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.listar());
        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());

        assertThrows(AcessoNegadoException.class, () -> servico.pesquisar("x"));
        assertThrows(AcessoNegadoException.class, () -> servico.listarPorCategoria(categoriaId));
        assertThrows(AcessoNegadoException.class, () -> servico.listarStockBaixo());
        assertThrows(AcessoNegadoException.class, () -> criarValido("A1"));
    }
}