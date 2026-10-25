package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.domain.EstadoVenda;
import mz.sigev.domain.ItemVenda;
import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Produto;
import mz.sigev.domain.TipoMovimento;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.Venda;
import mz.sigev.repository.MovimentoStockRepository;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.RepositoryException;
import mz.sigev.repository.VendaRecusadaException;
import mz.sigev.repository.VendaRecusadaException.Motivo;
import mz.sigev.repository.VendaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VendaRepositoryJDBCIT {

    private ConnectionFactory fabrica;
    private VendaRepository vendas;
    private ProdutoRepository produtos;
    private MovimentoStockRepository movimentos;
    private Long agua;            // 10 em stock, a 35.00
    private Long arroz;           // 10 em stock, a 450.50
    private Long utilizadorId;

    @BeforeEach
    void preparar() throws SQLException {
        fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        vendas = new VendaRepositoryJDBC(fabrica);
        produtos = new ProdutoRepositoryJDBC(fabrica);
        movimentos = new MovimentoStockRepositoryJDBC(fabrica);

        Long categoriaId = new CategoriaRepositoryJDBC(fabrica)
                .inserir(new Categoria("Geral", null)).getId();
        agua = produtos.inserir(produto("BEB001", "Agua mineral", "35.00", categoriaId)).getId();
        arroz = produtos.inserir(produto("MER001", "Arroz 5kg", "450.50", categoriaId)).getId();

        Utilizador u = new Utilizador();
        u.setNomeUtilizador("vendedor");
        u.setNomeCompleto("Vendedor de Teste");
        u.setPalavraPasseHash("hash-de-teste");
        u.setPerfil(Perfil.VENDEDOR);
        utilizadorId = new UtilizadorRepositoryJDBC(fabrica).inserir(u).getId();
    }

    // ---------------- apoio ----------------

    private Produto produto(String codigo, String nome, String preco, Long categoriaId) {
        Produto p = new Produto();
        p.setCodigo(codigo);
        p.setNome(nome);
        p.setPrecoVenda(new BigDecimal(preco));
        p.setQuantidadeStock(10);
        p.setStockMinimo(2);
        p.setCategoriaId(categoriaId);
        return p;
    }

    /** Um carrinho vazio, ja com o utilizador que vai registar a venda. */
    private Venda carrinho() {
        Venda v = new Venda();
        v.setUtilizadorId(utilizadorId);
        return v;
    }

    private void adicionarAgua(Venda v, int quantidade) {
        v.adicionarItem(agua, "BEB001", "Agua mineral", new BigDecimal("35.00"), quantidade);
    }

    private void adicionarArroz(Venda v, int quantidade) {
        v.adicionarItem(arroz, "MER001", "Arroz 5kg", new BigDecimal("450.50"), quantidade);
    }

    private ItemVenda itemSolto(Long produtoId, int quantidade) {
        ItemVenda item = new ItemVenda();
        item.setProdutoId(produtoId);
        item.setQuantidade(quantidade);
        item.setPrecoUnitario(new BigDecimal("35.00"));
        return item;
    }

    private int stock(Long produtoId) {
        return produtos.procurarPorId(produtoId).orElseThrow().getQuantidadeStock();
    }

    /** Conta as linhas de uma tabela. O nome vem sempre de constantes dos testes, nunca de dados externos. */
    private long contar(String tabela) throws SQLException {
        try (Connection con = fabrica.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tabela)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private void assertNadaGravado() throws SQLException {
        assertEquals(0, contar("vendas"));
        assertEquals(0, contar("itens_venda"));
        assertEquals(0, contar("movimentos_stock"));
    }

    // ---------------- o caminho feliz ----------------

    @Test
    void registarGravaVendaItensStockEMovimentosNumaTransaccao() throws SQLException {
        Venda v = carrinho();
        adicionarAgua(v, 3);        // 105.00
        adicionarArroz(v, 2);       // 901.00

        vendas.registar(v);

        // O objecto foi preenchido
        assertNotNull(v.getId());
        assertTrue(v.getNumeroVenda().startsWith("V"));
        assertNotNull(v.getDataVenda());
        assertEquals(EstadoVenda.CONCLUIDA, v.getEstado());
        assertEquals(new BigDecimal("1006.00"), v.getTotal());

        // A venda lida da base de dados e igual
        Venda lida = vendas.procurarPorId(v.getId()).orElseThrow();
        assertEquals(v.getNumeroVenda(), lida.getNumeroVenda());
        assertEquals(EstadoVenda.CONCLUIDA, lida.getEstado());
        assertEquals(0, new BigDecimal("1006.00").compareTo(lida.getTotal()));
        assertEquals(utilizadorId, lida.getUtilizadorId());
        assertNull(lida.getClienteId());                     // venda a cliente ocasional
        assertEquals(2, lida.getItens().size());

        ItemVenda primeiro = lida.getItens().get(0);         // gravado primeiro: o produto com o id mais baixo
        assertEquals("BEB001", primeiro.getProdutoCodigo());
        assertEquals(3, primeiro.getQuantidade());
        assertEquals(0, new BigDecimal("35.00").compareTo(primeiro.getPrecoUnitario()));
        assertEquals(0, new BigDecimal("105.00").compareTo(primeiro.getSubtotal()));

        // O stock desceu
        assertEquals(7, stock(agua));
        assertEquals(8, stock(arroz));

        // Cada produto tem o seu movimento de SAIDA, ligado a esta venda
        MovimentoStock saida = movimentos.listarPorProduto(agua).get(0);
        assertEquals(TipoMovimento.SAIDA, saida.getTipo());
        assertEquals(3, saida.getQuantidade());
        assertEquals(10, saida.getStockAnterior());
        assertEquals(7, saida.getStockPosterior());
        assertEquals(v.getId(), saida.getVendaId());
        assertEquals(utilizadorId, saida.getUtilizadorId());
        assertEquals("Venda " + v.getNumeroVenda(), saida.getMotivo());

        assertEquals(1, contar("vendas"));
        assertEquals(2, contar("itens_venda"));
        assertEquals(2, contar("movimentos_stock"));
    }

    // ---------------- recusas por regra: nada fica gravado ----------------

    @Test
    void stockInsuficienteRecusaAVendaInteiraENadaFicaGravado() throws SQLException {
        Venda v = carrinho();
        adicionarAgua(v, 3);        // este chegaria...
        adicionarArroz(v, 11);      // ...mas so ha 10 de arroz

        VendaRecusadaException erro = assertThrows(VendaRecusadaException.class, () -> vendas.registar(v));

        assertEquals(Motivo.STOCK_INSUFICIENTE, erro.getMotivo());
        assertEquals(arroz.longValue(), erro.getProdutoId());
        assertEquals("Arroz 5kg", erro.getNomeProduto());
        assertEquals(10, erro.getStockDisponivel());
        assertEquals(11, erro.getQuantidadePedida());

        assertNull(v.getId());                               // o objecto nao foi dado como registado
        assertEquals(10, stock(agua));                       // nem a agua foi descontada
        assertEquals(10, stock(arroz));
        assertNadaGravado();
    }

    @Test
    void produtoDesactivadoERecusado() throws SQLException {
        produtos.alterarEstado(arroz, false);
        Venda v = carrinho();
        adicionarArroz(v, 1);

        VendaRecusadaException erro = assertThrows(VendaRecusadaException.class, () -> vendas.registar(v));

        assertEquals(Motivo.PRODUTO_INDISPONIVEL, erro.getMotivo());
        assertEquals("Arroz 5kg", erro.getNomeProduto());
        assertNadaGravado();
    }

    @Test
    void produtoInexistenteERecusado() throws SQLException {
        Venda v = carrinho();
        v.adicionarItem(999_999L, "X", "Inexistente", new BigDecimal("10.00"), 1);

        VendaRecusadaException erro = assertThrows(VendaRecusadaException.class, () -> vendas.registar(v));

        assertEquals(Motivo.PRODUTO_INDISPONIVEL, erro.getMotivo());
        assertNull(erro.getNomeProduto());
        assertNadaGravado();
    }

    @Test
    void precoAlteradoDepoisDeIrParaOCarrinhoERecusado() throws SQLException {
        Venda v = carrinho();
        adicionarAgua(v, 2);        // o carrinho tem a agua a 35.00

        Produto p = produtos.procurarPorId(agua).orElseThrow();
        p.setPrecoVenda(new BigDecimal("40.00"));            // um administrador muda o preco entretanto
        produtos.actualizar(p);

        VendaRecusadaException erro = assertThrows(VendaRecusadaException.class, () -> vendas.registar(v));

        assertEquals(Motivo.PRECO_ALTERADO, erro.getMotivo());
        assertEquals(0, new BigDecimal("40.00").compareTo(erro.getPrecoActual()));
        assertEquals(10, stock(agua));
        assertNadaGravado();
    }

    // ---------------- falhas tecnicas: ROLLBACK ----------------

    /**
     * O teste do ROLLBACK a serio. Forca uma falha A MEIO da transaccao, depois de ja se ter gravado
     * a venda, o primeiro item, o desconto do stock e o movimento: dois itens do MESMO produto violam o
     * UNIQUE (venda_id, produto_id) ao gravar o segundo. O Venda impede isto no carrinho, por isso o teste
     * contorna-o com uma subclasse. Se a transaccao funcionar, TUDO o que ja tinha sido gravado e desfeito.
     */
    @Test
    void falhaAMeioDaTransaccaoDesfazTudoOQueJaTinhaSidoGravado() throws SQLException {
        ItemVenda a = itemSolto(agua, 3);
        ItemVenda b = itemSolto(agua, 3);
        Venda v = new Venda() {
            @Override
            public List<ItemVenda> getItens() {
                return List.of(a, b);
            }
        };
        v.setUtilizadorId(utilizadorId);

        RepositoryException erro = assertThrows(RepositoryException.class, () -> vendas.registar(v));

        assertFalse(erro instanceof VendaRecusadaException);  // foi uma falha da base de dados, nao uma regra
        assertNull(v.getId());
        assertEquals(10, stock(agua));                        // o desconto do primeiro item foi desfeito
        assertNadaGravado();                                  // a venda, o item e o movimento tambem
    }

    @Test
    void clienteInexistenteFalhaENadaFicaGravado() throws SQLException {
        Venda v = carrinho();
        adicionarAgua(v, 2);
        v.setClienteId(999_999L);                            // viola a chave estrangeira

        assertThrows(RepositoryException.class, () -> vendas.registar(v));

        assertEquals(10, stock(agua));
        assertNadaGravado();
    }

    @Test
    void vendaSemItensOuSemUtilizadorELancaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> vendas.registar(carrinho()));

        Venda semUtilizador = new Venda();
        semUtilizador.adicionarItem(agua, "BEB001", "Agua mineral", new BigDecimal("35.00"), 1);
        assertThrows(IllegalArgumentException.class, () -> vendas.registar(semUtilizador));
    }

    // ---------------- historico ----------------

    @Test
    void oPrecoDeUmaVendaAntigaNaoMudaQuandoOProdutoMudaDePreco() throws SQLException {
        Venda v = carrinho();
        adicionarAgua(v, 2);
        vendas.registar(v);

        Produto p = produtos.procurarPorId(agua).orElseThrow();
        p.setPrecoVenda(new BigDecimal("50.00"));
        p.setNome("Agua premium");
        produtos.actualizar(p);

        Venda lida = vendas.procurarPorId(v.getId()).orElseThrow();
        ItemVenda item = lida.getItens().get(0);
        assertEquals(0, new BigDecimal("35.00").compareTo(item.getPrecoUnitario()));   // o preco HISTORICO
        assertEquals(0, new BigDecimal("70.00").compareTo(lida.getTotal()));
        // O NOME vem do produto actual (JOIN): so o preco e historico. Limitacao conhecida.
        assertEquals("Agua premium", item.getProdutoNome());
    }

    @Test
    void procurarVendaInexistenteDevolveVazio() {
        Optional<Venda> resultado = vendas.procurarPorId(999_999L);

        assertTrue(resultado.isEmpty());
    }

    // ---------------- concorrencia ----------------

    /**
     * Quatro vendas ao mesmo tempo, cada uma de 3 aguas, havendo 10 em stock. So tres podem passar
     * (9 unidades); a quarta tem de ser recusada. Se a verificacao nao fosse feita sob bloqueio,
     * duas vendas liam o mesmo stock e vendiam-se mais unidades do que as que existiam.
     */
    @Test
    void vendasEmParaleloNuncaVendemMaisDoQueExiste() throws Exception {
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch partida = new CountDownLatch(1);      // todas as threads arrancam ao mesmo tempo

        List<Future<Boolean>> resultados = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            resultados.add(pool.submit(() -> {
                Venda v = carrinho();
                adicionarAgua(v, 3);
                partida.await();
                try {
                    vendas.registar(v);
                    return true;
                } catch (VendaRecusadaException e) {
                    assertEquals(Motivo.STOCK_INSUFICIENTE, e.getMotivo());
                    return false;
                }
            }));
        }
        partida.countDown();

        int concluidas = 0;
        for (Future<Boolean> resultado : resultados) {
            if (resultado.get(180, TimeUnit.SECONDS)) {      // uma excepcao dentro da thread aparece aqui
                concluidas++;
            }
        }
        pool.shutdown();

        assertEquals(3, concluidas);
        assertEquals(1, stock(agua));                        // 10 - 3 x 3
        assertEquals(3, contar("vendas"));
        assertEquals(3, contar("movimentos_stock"));
    }

    /**
     * Duas threads vendem os mesmos dois produtos, uma na ordem agua->arroz e outra arroz->agua.
     * Sem a ordenacao dos bloqueios por id ficavam a esperar uma pela outra (deadlock), e o
     * PostgreSQL abortava uma das vendas com um erro. E um teste de sanidade: nao prova a ausencia
     * de deadlocks, mas falharia com bastante probabilidade se a ordenacao nao existisse.
     */
    @Test
    void vendasComOsMesmosProdutosEmOrdemOpostaNaoFicamEmDeadlock() throws Exception {
        int vendasPorThread = 3;
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch partida = new CountDownLatch(1);

        Future<Boolean> aguaPrimeiro = pool.submit(() -> {
            partida.await();
            for (int i = 0; i < vendasPorThread; i++) {
                Venda v = carrinho();
                adicionarAgua(v, 1);
                adicionarArroz(v, 1);
                vendas.registar(v);
            }
            return true;
        });
        Future<Boolean> arrozPrimeiro = pool.submit(() -> {
            partida.await();
            for (int i = 0; i < vendasPorThread; i++) {
                Venda v = carrinho();
                adicionarArroz(v, 1);
                adicionarAgua(v, 1);
                vendas.registar(v);
            }
            return true;
        });
        partida.countDown();

        assertTrue(aguaPrimeiro.get(180, TimeUnit.SECONDS));
        assertTrue(arrozPrimeiro.get(180, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(10 - 2 * vendasPorThread, stock(agua));
        assertEquals(10 - 2 * vendasPorThread, stock(arroz));
        assertEquals(2 * vendasPorThread, contar("vendas"));
    }
}