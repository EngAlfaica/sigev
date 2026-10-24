package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Produto;
import mz.sigev.domain.TipoMovimento;
import mz.sigev.domain.Utilizador;
import mz.sigev.repository.MovimentoStockRepository;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.RepositoryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovimentoStockRepositoryJDBCIT {

    private static final int STOCK_INICIAL = 10;

    private MovimentoStockRepository movimentos;
    private ProdutoRepository produtos;
    private Long produtoId;
    private Long utilizadorId;

    @BeforeEach
    void preparar() throws SQLException {
        ConnectionFactory fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        movimentos = new MovimentoStockRepositoryJDBC(fabrica);
        produtos = new ProdutoRepositoryJDBC(fabrica);

        // Um movimento precisa de um produto (com categoria) e de um utilizador que o regista
        Long categoriaId = new CategoriaRepositoryJDBC(fabrica)
                .inserir(new Categoria("Bebidas", null)).getId();

        Produto p = new Produto();
        p.setCodigo("BEB001");
        p.setNome("Agua mineral");
        p.setPrecoVenda(new BigDecimal("35.00"));
        p.setQuantidadeStock(STOCK_INICIAL);
        p.setStockMinimo(2);
        p.setCategoriaId(categoriaId);
        produtoId = produtos.inserir(p).getId();

        Utilizador u = new Utilizador();
        u.setNomeUtilizador("tester");
        u.setNomeCompleto("Utilizador de Teste");
        u.setPalavraPasseHash("hash-de-teste");
        u.setPerfil(Perfil.ADMIN);
        utilizadorId = new UtilizadorRepositoryJDBC(fabrica).inserir(u).getId();
    }

    private int stockActual() {
        return produtos.procurarPorId(produtoId).orElseThrow().getQuantidadeStock();
    }

    @Test
    void entradaAumentaOStockERegistaOMovimento() {
        MovimentoStock m = movimentos.registarEntrada(produtoId, 5, "Compra ao fornecedor", utilizadorId);

        assertEquals(15, stockActual());
        assertNotNull(m.getId());
        assertNotNull(m.getDataMovimento());
        assertEquals(TipoMovimento.ENTRADA, m.getTipo());
        assertEquals(5, m.getQuantidade());
        assertEquals(10, m.getStockAnterior());
        assertEquals(15, m.getStockPosterior());
        assertEquals(5, m.variacao());

        // O movimento guardado na base de dados e igual ao devolvido
        List<MovimentoStock> historico = movimentos.listarPorProduto(produtoId);
        assertEquals(1, historico.size());
        MovimentoStock lido = historico.get(0);
        assertEquals("Compra ao fornecedor", lido.getMotivo());
        assertEquals(utilizadorId, lido.getUtilizadorId());
        assertNull(lido.getVendaId());                       // uma entrada nao vem de uma venda
    }

    @Test
    void ajusteParaMenosRegistaADiferencaEmValorAbsoluto() {
        Optional<MovimentoStock> resultado = movimentos.registarAjuste(produtoId, 4, "Contagem", utilizadorId);

        assertEquals(4, stockActual());
        MovimentoStock m = resultado.orElseThrow();
        assertEquals(TipoMovimento.AJUSTE, m.getTipo());
        assertEquals(6, m.getQuantidade());                  // quantidade sempre positiva...
        assertEquals(10, m.getStockAnterior());
        assertEquals(4, m.getStockPosterior());
        assertEquals(-6, m.variacao());                      // ...o sentido ve-se na variacao
    }

    @Test
    void ajusteParaZeroEPermitido() {
        movimentos.registarAjuste(produtoId, 0, "Produto esgotado", utilizadorId).orElseThrow();

        assertEquals(0, stockActual());
    }

    @Test
    void ajusteParaOMesmoValorNaoGravaNada() {
        Optional<MovimentoStock> resultado = movimentos.registarAjuste(produtoId, STOCK_INICIAL, "Igual", utilizadorId);

        assertTrue(resultado.isEmpty());
        assertEquals(STOCK_INICIAL, stockActual());
        assertTrue(movimentos.listarPorProduto(produtoId).isEmpty());
    }

    @Test
    void produtoInexistenteLancaRepositoryException() {
        assertThrows(RepositoryException.class,
                () -> movimentos.registarEntrada(999_999L, 1, "x", utilizadorId));
        assertThrows(RepositoryException.class,
                () -> movimentos.registarAjuste(999_999L, 1, "x", utilizadorId));
    }

    /**
     * O teste do ROLLBACK. O stock e actualizado ANTES de gravar o movimento. Aqui o movimento
     * falha (o utilizador nao existe: chave estrangeira invalida). Se a transaccao funcionar,
     * a actualizacao do stock que ja tinha sido feita e desfeita.
     */
    @Test
    void falhaAoGravarOMovimentoDesfazAActualizacaoDoStock() {
        assertThrows(RepositoryException.class,
                () -> movimentos.registarEntrada(produtoId, 5, "Vai falhar", 999_999L));

        assertEquals(STOCK_INICIAL, stockActual());          // o stock voltou ao que era
        assertTrue(movimentos.listarPorProduto(produtoId).isEmpty());
    }

    @Test
    void historicoVemDoMaisRecenteParaOMaisAntigo() {
        movimentos.registarEntrada(produtoId, 1, "primeira", utilizadorId);
        movimentos.registarEntrada(produtoId, 2, "segunda", utilizadorId);
        movimentos.registarEntrada(produtoId, 3, "terceira", utilizadorId);

        List<MovimentoStock> historico = movimentos.listarPorProduto(produtoId);

        assertEquals(3, historico.size());
        assertEquals("terceira", historico.get(0).getMotivo());
        assertEquals("primeira", historico.get(2).getMotivo());
        assertEquals(16, stockActual());
    }

    /**
     * Varias threads a registar entradas ao mesmo tempo no mesmo produto. Se o bloqueio da linha
     * nao funcionasse, duas leriam o mesmo stock e uma das somas perdia-se.
     * E um teste de sanidade: mostra que o resultado e correcto, nao prova a ausencia de falhas.
     */
    @Test
    void entradasEmParaleloNaoPerdemQuantidades() throws Exception {
        int threads = 4;
        int entradasPorThread = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch partida = new CountDownLatch(1);      // todas as threads arrancam ao mesmo tempo

        List<Future<?>> tarefas = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            tarefas.add(pool.submit(() -> {
                partida.await();
                for (int i = 0; i < entradasPorThread; i++) {
                    movimentos.registarEntrada(produtoId, 1, "em paralelo", utilizadorId);
                }
                return null;
            }));
        }
        partida.countDown();
        for (Future<?> tarefa : tarefas) {
            tarefa.get(120, TimeUnit.SECONDS);               // se alguma lancou excepcao, aparece aqui
        }
        pool.shutdown();

        int total = threads * entradasPorThread;
        assertEquals(STOCK_INICIAL + total, stockActual());

        List<MovimentoStock> historico = movimentos.listarPorProduto(produtoId);
        assertEquals(total, historico.size());
        // Cada movimento viu um stock anterior DIFERENTE: as operacoes foram serializadas
        assertEquals(total, historico.stream().map(MovimentoStock::getStockAnterior).distinct().count());
    }
}