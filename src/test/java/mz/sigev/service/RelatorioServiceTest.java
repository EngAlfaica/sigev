package mz.sigev.service;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
import mz.sigev.service.RelatorioService.Periodo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: nao precisa de PostgreSQL, usa repositorios em memoria. */
class RelatorioServiceTest {

    private static final LocalDate PRIMEIRO = LocalDate.of(2026, 10, 1);
    private static final LocalDate ULTIMO = LocalDate.of(2026, 10, 31);

    private Sessao sessao;
    private ConsultaVendasRepositoryEmMemoria consultas;
    private VendaRepositoryEmMemoria vendas;
    private RelatorioService servico;
    private Periodo periodo;

    @BeforeEach
    void preparar() {
        sessao = SessaoDeTeste.comAdmin();                       // administrador com id 1
        consultas = new ConsultaVendasRepositoryEmMemoria();
        vendas = new VendaRepositoryEmMemoria();
        servico = new RelatorioService(consultas, vendas, sessao);
        periodo = new Periodo(PRIMEIRO, ULTIMO);
    }

    /** Regista uma venda no repositorio falso, feita pelo utilizador indicado. */
    private Venda registarVenda(long utilizadorId) {
        Venda v = new Venda();
        v.setUtilizadorId(utilizadorId);
        v.adicionarItem(1L, "BEB001", "Agua mineral", new BigDecimal("35.00"), 2);
        return vendas.registar(v);
    }

    // ---------------- o periodo ----------------

    @Test
    void oPeriodoConverteAsDatasNumIntervaloSemiaberto() {
        assertEquals(LocalDateTime.of(2026, 10, 1, 0, 0), periodo.desde());
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), periodo.limiteSuperior());   // o dia SEGUINTE ao ultimo
    }

    @Test
    void umSoDiaEUmPeriodoValido() {
        Periodo umDia = new Periodo(PRIMEIRO, PRIMEIRO);

        assertEquals(LocalDateTime.of(2026, 10, 1, 0, 0), umDia.desde());
        assertEquals(LocalDateTime.of(2026, 10, 2, 0, 0), umDia.limiteSuperior());
    }

    @Test
    void oPeriodoRejeitaDatasEmFalta() {
        ValidacaoException erro = assertThrows(ValidacaoException.class, () -> new Periodo(null, ULTIMO));
        assertEquals("Indique a data inicial e a data final.", erro.getMessage());

        assertThrows(ValidacaoException.class, () -> new Periodo(PRIMEIRO, null));
        assertThrows(ValidacaoException.class, () -> new Periodo(null, null));
    }

    @Test
    void oPeriodoRejeitaDataInicialDepoisDaFinal() {
        ValidacaoException erro = assertThrows(ValidacaoException.class, () -> new Periodo(ULTIMO, PRIMEIRO));

        assertEquals("A data inicial nao pode ser depois da data final.", erro.getMessage());
    }

    @Test
    void oPeriodoAceitaUmAnoERejeitaMais() {
        // De 1 de Janeiro de 2026 a 1 de Janeiro de 2027 sao 366 dias contados: o limite
        assertEquals(LocalDate.of(2027, 1, 1),
                new Periodo(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)).ate());

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> new Periodo(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 2)));   // 367 dias
        assertEquals("O periodo nao pode ter mais de 366 dias.", erro.getMessage());
    }

    // ---------------- quem ve o que ----------------

    @Test
    void oAdministradorVeAsVendasDeTodos() {
        servico.resumir(periodo);
        servico.listarVendas(periodo);
        servico.produtosMaisVendidos(periodo, 10);

        assertNull(consultas.utilizadorDoResumo);                // null = sem filtro
        assertNull(consultas.utilizadorDasVendasDoPeriodo);
        assertNull(consultas.utilizadorDosMaisVendidos);
        assertEquals(3, consultas.totalChamadas);
        assertFalse(servico.vendasSoDoUtilizador());
    }

    @Test
    void umVendedorSoVeAsSuasVendas() {
        SessaoDeTeste.passarParaVendedor(sessao);                // "maria", com id 2

        servico.resumir(periodo);
        servico.listarVendas(periodo);
        servico.produtosMaisVendidos(periodo, 10);

        assertEquals(2L, consultas.utilizadorDoResumo);          // filtrado pelo id da sessao
        assertEquals(2L, consultas.utilizadorDasVendasDoPeriodo);
        assertEquals(2L, consultas.utilizadorDosMaisVendidos);
        assertTrue(servico.vendasSoDoUtilizador());
    }

    // ---------------- o que se pede ao repositorio ----------------

    @Test
    void asConsultasUsamOPeriodoPedido() {
        LocalDateTime inicio = LocalDateTime.of(2026, 10, 1, 0, 0);
        LocalDateTime fim = LocalDateTime.of(2026, 11, 1, 0, 0);

        servico.resumir(periodo);
        assertEquals(inicio, consultas.ultimoDesde);
        assertEquals(fim, consultas.ultimoAte);

        consultas.ultimoDesde = null;
        consultas.ultimoAte = null;
        servico.listarVendas(periodo);
        assertEquals(inicio, consultas.ultimoDesde);
        assertEquals(fim, consultas.ultimoAte);

        consultas.ultimoDesde = null;
        consultas.ultimoAte = null;
        servico.produtosMaisVendidos(periodo, 10);
        assertEquals(inicio, consultas.ultimoDesde);
        assertEquals(fim, consultas.ultimoAte);
    }

    @Test
    void devolveOQueORepositorioDeu() {
        List<VendaResumo> lista = List.of(new VendaResumo(1, "V000001",
                LocalDateTime.of(2026, 10, 5, 10, 0), new BigDecimal("105.00"), "Maria", null));
        List<ProdutoVendido> maisVendidos = List.of(
                new ProdutoVendido(1, "BEB001", "Agua mineral", 5, new BigDecimal("175.00")));
        consultas.resumo = new ResumoVendas(3, new BigDecimal("1006.00"));
        consultas.vendasDoPeriodo = lista;
        consultas.maisVendidos = maisVendidos;

        assertEquals(consultas.resumo, servico.resumir(periodo));
        assertEquals(lista, servico.listarVendas(periodo));
        assertEquals(maisVendidos, servico.produtosMaisVendidos(periodo, 5));
        assertEquals(5, consultas.limiteDosMaisVendidos);        // o limite pedido chegou ao repositorio
    }

    @Test
    void osMaisVendidosRejeitamLimiteZeroOuNegativo() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.produtosMaisVendidos(periodo, 0));
        assertEquals("O limite tem de ser maior que zero.", erro.getMessage());
        assertThrows(ValidacaoException.class, () -> servico.produtosMaisVendidos(periodo, -3));

        assertEquals(0, consultas.totalChamadas);                // nem sequer se foi a base de dados
    }

    // ---------------- o detalhe de uma venda ----------------

    @Test
    void obterVendaDevolveAVendaComOsItens() {
        Venda registada = registarVenda(2L);                     // feita pela vendedora, vista pelo administrador

        Venda obtida = servico.obterVenda(registada.getId());

        assertEquals(registada.getId(), obtida.getId());
        assertEquals(1, obtida.getItens().size());
    }

    @Test
    void obterVendaInexistenteDaMensagemDeNaoEncontrada() {
        ValidacaoException erro = assertThrows(ValidacaoException.class, () -> servico.obterVenda(999L));

        assertEquals("Venda nao encontrada.", erro.getMessage());
    }

    @Test
    void umVendedorNaoAbreAsVendasDeOutros() {
        Venda doAdmin = registarVenda(1L);                       // feita pelo administrador
        Venda daMaria = registarVenda(2L);                       // feita pela propria vendedora
        SessaoDeTeste.passarParaVendedor(sessao);                // "maria", com id 2

        // A venda de outro: a MESMA mensagem de uma venda que nao existe
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.obterVenda(doAdmin.getId()));
        assertEquals("Venda nao encontrada.", erro.getMessage());

        // A dela, abre
        assertEquals(daMaria.getId(), servico.obterVenda(daMaria.getId()).getId());
    }

    // ---------------- sessao ----------------

    @Test
    void semSessaoNenhumaConsultaEPermitida() {
        Venda venda = registarVenda(1L);
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.resumir(periodo));
        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.listarVendas(periodo));
        assertThrows(AcessoNegadoException.class, () -> servico.produtosMaisVendidos(periodo, 10));
        assertThrows(AcessoNegadoException.class, () -> servico.obterVenda(venda.getId()));
        assertThrows(AcessoNegadoException.class, () -> servico.vendasSoDoUtilizador());

        assertEquals(0, consultas.totalChamadas);
    }
}