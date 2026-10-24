package mz.sigev.service;

import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.Produto;
import mz.sigev.domain.TipoMovimento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Teste UNITARIO: nao precisa de PostgreSQL, usa repositorios em memoria. */
class StockServiceTest {

    private static final int STOCK_INICIAL = 10;

    private Sessao sessao;
    private ProdutoRepositoryEmMemoria produtos;
    private MovimentoStockRepositoryEmMemoria movimentos;
    private StockService servico;
    private Long produtoId;

    @BeforeEach
    void preparar() {
        sessao = SessaoDeTeste.comAdmin();                       // administrador com id 1
        produtos = new ProdutoRepositoryEmMemoria();
        movimentos = new MovimentoStockRepositoryEmMemoria(produtos);
        servico = new StockService(movimentos, produtos, sessao);
        produtoId = produtos.inserir(novoProduto("A1", true)).getId();
    }

    private Produto novoProduto(String codigo, boolean activo) {
        Produto p = new Produto();
        p.setCodigo(codigo);
        p.setNome("Produto " + codigo);
        p.setPrecoVenda(new BigDecimal("35.00"));
        p.setQuantidadeStock(STOCK_INICIAL);
        p.setStockMinimo(2);
        p.setCategoriaId(1L);
        p.setActivo(activo);
        return p;
    }

    // ---------------- entradas ----------------

    @Test
    void entradaRegistaMovimentoComOUtilizadorDaSessao() {
        MovimentoStock m = servico.registarEntrada(produtoId, 5, "  Compra ao fornecedor  ");

        assertEquals(TipoMovimento.ENTRADA, m.getTipo());
        assertEquals(5, m.getQuantidade());
        assertEquals(10, m.getStockAnterior());
        assertEquals(15, m.getStockPosterior());
        assertEquals("Compra ao fornecedor", m.getMotivo());     // sem espacos nas pontas
        assertEquals(1L, m.getUtilizadorId());                   // o admin da sessao, nao um parametro
    }

    @Test
    void entradaSemMotivoGuardaNull() {
        assertNull(servico.registarEntrada(produtoId, 1, null).getMotivo());
        assertNull(servico.registarEntrada(produtoId, 1, "   ").getMotivo());
    }

    @Test
    void entradaRejeitaQuantidadeZeroNegativaOuExcessiva() {
        ValidacaoException zero = assertThrows(ValidacaoException.class,
                () -> servico.registarEntrada(produtoId, 0, null));
        assertEquals("A quantidade da entrada tem de ser maior que zero.", zero.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.registarEntrada(produtoId, -3, null));

        ValidacaoException alta = assertThrows(ValidacaoException.class,
                () -> servico.registarEntrada(produtoId, 1_000_001, null));
        assertEquals("A quantidade nao pode ser superior a 1000000.", alta.getMessage());

        assertEquals(0, movimentos.totalMovimentos());           // nada foi gravado
    }

    @Test
    void entradaRejeitaMotivoComMaisDe200Caracteres() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.registarEntrada(produtoId, 1, "x".repeat(201)));
        assertEquals("O motivo nao pode ter mais de 200 caracteres.", erro.getMessage());

        assertEquals(0, movimentos.totalMovimentos());
    }

    @Test
    void entradaRejeitaProdutoInexistenteOuDesactivado() {
        ValidacaoException inexistente = assertThrows(ValidacaoException.class,
                () -> servico.registarEntrada(999L, 1, null));
        assertEquals("Produto nao encontrado.", inexistente.getMessage());

        Long desactivado = produtos.inserir(novoProduto("B2", false)).getId();
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.registarEntrada(desactivado, 1, null));
        assertEquals("Nao se pode alterar o stock de um produto desactivado.", erro.getMessage());

        assertEquals(0, movimentos.totalMovimentos());
    }

    // ---------------- ajustes ----------------

    @Test
    void ajusteFixaAQuantidadeContada() {
        MovimentoStock m = servico.registarAjuste(produtoId, 4, "Contagem de inventario");

        assertEquals(TipoMovimento.AJUSTE, m.getTipo());
        assertEquals(6, m.getQuantidade());                      // quantidade sempre positiva
        assertEquals(10, m.getStockAnterior());
        assertEquals(4, m.getStockPosterior());
        assertEquals(-6, m.variacao());                          // o sentido ve-se na variacao
        assertEquals("Contagem de inventario", m.getMotivo());
        assertEquals(1L, m.getUtilizadorId());
    }

    @Test
    void ajusteExigeMotivo() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.registarAjuste(produtoId, 4, null));
        assertEquals("O motivo do ajuste e obrigatorio: fica registado no historico.", erro.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.registarAjuste(produtoId, 4, "   "));
        assertEquals(0, movimentos.totalMovimentos());
    }

    @Test
    void ajusteRejeitaQuantidadeNegativaOuExcessiva() {
        ValidacaoException negativa = assertThrows(ValidacaoException.class,
                () -> servico.registarAjuste(produtoId, -1, "Contagem"));
        assertEquals("A quantidade contada nao pode ser negativa.", negativa.getMessage());

        assertThrows(ValidacaoException.class,
                () -> servico.registarAjuste(produtoId, 1_000_001, "Contagem"));

        assertEquals(0, movimentos.totalMovimentos());
    }

    @Test
    void ajustePermiteContarZero() {
        MovimentoStock m = servico.registarAjuste(produtoId, 0, "Produto esgotado");

        assertEquals(0, m.getStockPosterior());
    }

    @Test
    void ajusteParaOMesmoValorERecusadoESemGravarNada() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.registarAjuste(produtoId, STOCK_INICIAL, "Igual"));
        assertEquals("O stock ja e igual a essa quantidade: nada a ajustar.", erro.getMessage());

        assertEquals(0, movimentos.totalMovimentos());
    }

    // ---------------- sequencia e historico ----------------

    @Test
    void osMovimentosEncadeiamOStockAnteriorComOPosterior() {
        MovimentoStock primeiro = servico.registarEntrada(produtoId, 5, null);          // 10 -> 15
        MovimentoStock segundo = servico.registarAjuste(produtoId, 20, "Contagem");     // 15 -> 20
        MovimentoStock terceiro = servico.registarEntrada(produtoId, 1, null);          // 20 -> 21

        assertEquals(primeiro.getStockPosterior(), segundo.getStockAnterior());
        assertEquals(segundo.getStockPosterior(), terceiro.getStockAnterior());
        assertEquals(21, terceiro.getStockPosterior());
    }

    @Test
    void historicoVemDoMaisRecenteParaOMaisAntigo() {
        servico.registarEntrada(produtoId, 1, "primeira");
        servico.registarEntrada(produtoId, 2, "segunda");

        List<MovimentoStock> historico = servico.listarHistorico(produtoId);

        assertEquals(2, historico.size());
        assertEquals("segunda", historico.get(0).getMotivo());
        assertEquals("primeira", historico.get(1).getMotivo());

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.listarHistorico(999L));
        assertEquals("Produto nao encontrado.", erro.getMessage());
    }

    // ---------------- permissoes ----------------

    @Test
    void vendedorNaoPodeAlterarOStockNemVerOHistorico() {
        servico.registarEntrada(produtoId, 1, "feita pelo admin");
        SessaoDeTeste.passarParaVendedor(sessao);

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.registarEntrada(produtoId, 5, null));
        assertEquals("Esta operacao e reservada a administradores.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.registarAjuste(produtoId, 4, "Contagem"));
        assertThrows(AcessoNegadoException.class, () -> servico.listarHistorico(produtoId));

        assertEquals(1, movimentos.totalMovimentos());           // so o do admin: o vendedor nao gravou nada
    }

    @Test
    void vendedorComDadosInvalidosRecebeAcessoNegadoEmVezDeErroDeValidacao() {
        SessaoDeTeste.passarParaVendedor(sessao);

        // Quantidade invalida e motivo em falta: mas a permissao e verificada PRIMEIRO
        assertThrows(AcessoNegadoException.class, () -> servico.registarEntrada(produtoId, -5, null));
        assertThrows(AcessoNegadoException.class, () -> servico.registarAjuste(produtoId, -5, null));
    }

    @Test
    void semSessaoNenhumaOperacaoDeStockEPermitida() {
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.registarEntrada(produtoId, 5, null));
        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.registarAjuste(produtoId, 4, "Contagem"));
        assertThrows(AcessoNegadoException.class, () -> servico.listarHistorico(produtoId));

        assertEquals(0, movimentos.totalMovimentos());
    }
}