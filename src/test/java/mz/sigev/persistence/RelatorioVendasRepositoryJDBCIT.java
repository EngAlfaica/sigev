package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.domain.Cliente;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Produto;
import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;
import mz.sigev.repository.VendaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testa as consultas de HISTORICO (vendas de um periodo) e de RELATORIO (produtos mais vendidos)
 * contra a base de dados de teste. As vendas sao registadas pela transaccao verdadeira, e depois
 * fixa-se-lhes uma data, para os periodos serem previsiveis.
 */
class RelatorioVendasRepositoryJDBCIT {

    private static final LocalDateTime OUTUBRO = LocalDateTime.of(2026, 10, 1, 0, 0);
    private static final LocalDateTime NOVEMBRO = LocalDateTime.of(2026, 11, 1, 0, 0);
    private static final LocalDateTime DEZEMBRO = LocalDateTime.of(2026, 12, 1, 0, 0);

    private ConnectionFactory fabrica;
    private ConsultaVendasRepository consultas;
    private VendaRepository vendas;
    private Long agua;           // 35.00
    private Long arroz;          // 450.50
    private Long maria;          // "Maria Vendedora"
    private Long joao;           // "Joao Vendedor"
    private Long cliente;        // "Cliente Teste"

    @BeforeEach
    void preparar() throws SQLException {
        fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        consultas = new ConsultaVendasRepositoryJDBC(fabrica);
        vendas = new VendaRepositoryJDBC(fabrica);

        Long categoriaId = new CategoriaRepositoryJDBC(fabrica)
                .inserir(new Categoria("Geral", null)).getId();
        ProdutoRepositoryJDBC produtos = new ProdutoRepositoryJDBC(fabrica);
        agua = produtos.inserir(produto("BEB001", "Agua mineral", "35.00", categoriaId)).getId();
        arroz = produtos.inserir(produto("MER001", "Arroz 5kg", "450.50", categoriaId)).getId();

        maria = novoUtilizador("maria", "Maria Vendedora");
        joao = novoUtilizador("joao", "Joao Vendedor");
        cliente = new ClienteRepositoryJDBC(fabrica).inserir(new Cliente("Cliente Teste", null, null)).getId();
    }

    // ---------------- apoio ----------------

    private Produto produto(String codigo, String nome, String preco, Long categoriaId) {
        Produto p = new Produto();
        p.setCodigo(codigo);
        p.setNome(nome);
        p.setPrecoVenda(new BigDecimal(preco));
        p.setQuantidadeStock(100);               // chega para todas as vendas dos testes
        p.setStockMinimo(2);
        p.setCategoriaId(categoriaId);
        return p;
    }

    private Long novoUtilizador(String login, String nomeCompleto) {
        Utilizador u = new Utilizador();
        u.setNomeUtilizador(login);
        u.setNomeCompleto(nomeCompleto);
        u.setPalavraPasseHash("hash-de-teste");
        u.setPerfil(Perfil.VENDEDOR);
        return new UtilizadorRepositoryJDBC(fabrica).inserir(u).getId();
    }

    /** Regista uma venda REAL com as quantidades indicadas (0 = o produto nao entra na venda). */
    private Venda vender(Long utilizadorId, Long clienteId, int quantidadeAgua, int quantidadeArroz) {
        Venda v = new Venda();
        v.setUtilizadorId(utilizadorId);
        v.setClienteId(clienteId);
        if (quantidadeAgua > 0) {
            v.adicionarItem(agua, "BEB001", "Agua mineral", new BigDecimal("35.00"), quantidadeAgua);
        }
        if (quantidadeArroz > 0) {
            v.adicionarItem(arroz, "MER001", "Arroz 5kg", new BigDecimal("450.50"), quantidadeArroz);
        }
        return vendas.registar(v);
    }

    /** O instante de uma venda vem da base de dados (agora): para testar periodos, fixa-se-lhe uma data. */
    private void definirData(Venda venda, String dataHora) throws SQLException {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE vendas SET data_venda = ? WHERE id = ?")) {
            ps.setTimestamp(1, Timestamp.valueOf(dataHora));          // formato "2026-10-01 23:59:59"
            ps.setLong(2, venda.getId());
            ps.executeUpdate();
        }
    }

    /** Ainda nao ha ecra para anular vendas: para testar o filtro, anula-se directamente na base de dados. */
    private void anular(Venda venda) throws SQLException {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE vendas SET estado = 'ANULADA' WHERE id = ?")) {
            ps.setLong(1, venda.getId());
            ps.executeUpdate();
        }
    }

    // ---------------- listarPorPeriodo (historico) ----------------

    @Test
    void listarPorPeriodoDevolveAsVendasDoPeriodoDaMaisRecenteComOsNomes() throws SQLException {
        Venda antiga = vender(maria, cliente, 1, 0);
        Venda recente = vender(joao, null, 1, 0);
        Venda foraDoPeriodo = vender(maria, null, 1, 0);
        definirData(antiga, "2026-10-05 10:00:00");
        definirData(recente, "2026-10-20 15:30:00");
        definirData(foraDoPeriodo, "2026-09-30 23:00:00");

        List<VendaResumo> lista = consultas.listarPorPeriodo(OUTUBRO, NOVEMBRO, null);

        assertEquals(2, lista.size());                                       // a de Setembro nao entra
        assertEquals(recente.getNumeroVenda(), lista.get(0).numeroVenda());  // a mais recente primeiro
        assertEquals("Joao Vendedor", lista.get(0).nomeVendedor());
        assertEquals("Cliente ocasional", lista.get(0).clienteParaMostrar());
        assertEquals(antiga.getNumeroVenda(), lista.get(1).numeroVenda());
        assertEquals("Maria Vendedora", lista.get(1).nomeVendedor());
        assertEquals("Cliente Teste", lista.get(1).nomeCliente());
        assertEquals(0, new BigDecimal("35.00").compareTo(lista.get(1).total()));
    }

    @Test
    void listarPorPeriodoIncluiOInicioEExcluiOFim() throws SQLException {
        Venda noInicio = vender(maria, null, 1, 0);
        Venda noFim = vender(maria, null, 1, 0);
        definirData(noInicio, "2026-10-01 00:00:00");            // a meia-noite exacta do inicio de Outubro
        definirData(noFim, "2026-11-01 00:00:00");               // a meia-noite exacta do fim (e inicio de Novembro)

        List<VendaResumo> outubro = consultas.listarPorPeriodo(OUTUBRO, NOVEMBRO, null);
        List<VendaResumo> novembro = consultas.listarPorPeriodo(NOVEMBRO, DEZEMBRO, null);

        assertEquals(1, outubro.size());                         // so a do inicio: o fim e excluido
        assertEquals(noInicio.getNumeroVenda(), outubro.get(0).numeroVenda());
        assertEquals(1, novembro.size());                        // a da meia-noite pertence a Novembro, e so a Novembro
        assertEquals(noFim.getNumeroVenda(), novembro.get(0).numeroVenda());
    }

    @Test
    void listarPorPeriodoComUtilizadorSoTrazAsVendasDele() throws SQLException {
        Venda m1 = vender(maria, null, 1, 0);
        Venda m2 = vender(maria, null, 1, 0);
        Venda j1 = vender(joao, null, 1, 0);
        definirData(m1, "2026-10-05 10:00:00");
        definirData(m2, "2026-10-06 10:00:00");
        definirData(j1, "2026-10-07 10:00:00");

        List<VendaResumo> daMaria = consultas.listarPorPeriodo(OUTUBRO, NOVEMBRO, maria);
        List<VendaResumo> doJoao = consultas.listarPorPeriodo(OUTUBRO, NOVEMBRO, joao);

        assertEquals(2, daMaria.size());
        daMaria.forEach(v -> assertEquals("Maria Vendedora", v.nomeVendedor()));
        assertEquals(1, doJoao.size());
        assertEquals("Joao Vendedor", doJoao.get(0).nomeVendedor());
    }

    @Test
    void listarPorPeriodoIgnoraAsVendasAnuladas() throws SQLException {
        Venda concluida = vender(maria, null, 1, 0);
        Venda anulada = vender(maria, null, 1, 0);
        definirData(concluida, "2026-10-05 10:00:00");
        definirData(anulada, "2026-10-06 10:00:00");
        anular(anulada);

        List<VendaResumo> lista = consultas.listarPorPeriodo(OUTUBRO, NOVEMBRO, null);

        assertEquals(1, lista.size());
        assertEquals(concluida.getNumeroVenda(), lista.get(0).numeroVenda());
    }

    @Test
    void listarPorPeriodoSemVendasDevolveUmaListaVazia() {
        List<VendaResumo> lista = consultas.listarPorPeriodo(OUTUBRO, NOVEMBRO, null);

        assertTrue(lista.isEmpty());                             // vazia, e nunca null
    }

    // ---------------- produtosMaisVendidos (relatorio) ----------------

    @Test
    void produtosMaisVendidosSomaAsUnidadesEOValorDeCadaProdutoEOrdenaPorUnidades() throws SQLException {
        Venda v1 = vender(maria, null, 2, 0);                    // agua x2
        Venda v2 = vender(maria, null, 3, 1);                    // agua x3 + arroz x1
        definirData(v1, "2026-10-05 10:00:00");
        definirData(v2, "2026-10-06 10:00:00");

        List<ProdutoVendido> lista = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, 10);

        assertEquals(2, lista.size());
        // A agua vendeu 5 unidades (2 + 3), somadas das duas vendas
        assertEquals("BEB001", lista.get(0).codigo());
        assertEquals("Agua mineral", lista.get(0).nome());
        assertEquals(5L, lista.get(0).quantidade());
        assertEquals(0, new BigDecimal("175.00").compareTo(lista.get(0).valor()));      // 5 x 35.00
        // O arroz rendeu MAIS dinheiro (450.50 contra 175.00), mas vendeu menos unidades: fica em segundo
        assertEquals("MER001", lista.get(1).codigo());
        assertEquals(1L, lista.get(1).quantidade());
        assertEquals(0, new BigDecimal("450.50").compareTo(lista.get(1).valor()));
    }

    @Test
    void produtosMaisVendidosRespeitaOLimite() throws SQLException {
        Venda v = vender(maria, null, 3, 1);
        definirData(v, "2026-10-05 10:00:00");

        List<ProdutoVendido> lista = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, 1);

        assertEquals(1, lista.size());
        assertEquals("BEB001", lista.get(0).codigo());           // so o primeiro da ordenacao
    }

    @Test
    void produtosMaisVendidosIgnoraAsVendasAnuladasEAsDeOutrosPeriodos() throws SQLException {
        Venda anulada = vender(maria, null, 2, 0);
        Venda valida = vender(maria, null, 1, 0);
        Venda deSetembro = vender(maria, null, 4, 0);
        definirData(anulada, "2026-10-05 10:00:00");
        definirData(valida, "2026-10-06 10:00:00");
        definirData(deSetembro, "2026-09-01 10:00:00");
        anular(anulada);

        List<ProdutoVendido> lista = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, 10);

        assertEquals(1, lista.size());
        assertEquals(1L, lista.get(0).quantidade());             // so a venda valida de Outubro: 1, e nao 1 + 2 + 4
    }

    @Test
    void produtosMaisVendidosComUtilizadorSoContaAsVendasDele() throws SQLException {
        Venda daMaria = vender(maria, null, 2, 0);               // agua x2
        Venda doJoao = vender(joao, null, 3, 1);                 // agua x3 + arroz x1
        definirData(daMaria, "2026-10-05 10:00:00");
        definirData(doJoao, "2026-10-06 10:00:00");

        List<ProdutoVendido> soMaria = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, maria, 10);
        List<ProdutoVendido> soJoao = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, joao, 10);
        List<ProdutoVendido> todos = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, 10);

        // O filtro corre ANTES de agrupar: a agua da Maria nao se mistura com a do Joao
        assertEquals(1, soMaria.size());
        assertEquals(2L, soMaria.get(0).quantidade());
        assertEquals(2, soJoao.size());
        assertEquals(3L, soJoao.get(0).quantidade());
        assertEquals(1L, soJoao.get(1).quantidade());
        assertEquals(5L, todos.get(0).quantidade());             // sem filtro: 2 + 3
    }

    @Test
    void produtosComAMesmaQuantidadeDesempatamPeloValor() throws SQLException {
        Venda v = vender(maria, null, 1, 1);                     // 1 agua (35.00) e 1 arroz (450.50): empate em unidades
        definirData(v, "2026-10-05 10:00:00");

        List<ProdutoVendido> lista = consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, 10);

        assertEquals(2, lista.size());
        assertEquals("MER001", lista.get(0).codigo());           // o que rendeu mais dinheiro vem primeiro
        assertEquals("BEB001", lista.get(1).codigo());
    }

    @Test
    void produtosMaisVendidosComLimiteZeroOuNegativoLancaIllegalArgument() {
        assertThrows(IllegalArgumentException.class,
                () -> consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, 0));
        assertThrows(IllegalArgumentException.class,
                () -> consultas.produtosMaisVendidos(OUTUBRO, NOVEMBRO, null, -3));
    }
}