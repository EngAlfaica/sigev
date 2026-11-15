package mz.sigev.service;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.RelatorioVendas;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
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

/**
 * Testa o RelatorioService SEM base de dados: usa repositorios falsos que devolvem o que o teste manda
 * e guardam os argumentos com que foram chamados. Assim verifica-se o que e do servico: a conversao
 * das datas, o filtro por utilizador, o calculo do valor medio, as permissoes e as validacoes.
 */
class RelatorioServiceTest {

    private static final LocalDate PRIMEIRO = LocalDate.of(2026, 11, 1);
    private static final LocalDate CATORZE = LocalDate.of(2026, 11, 14);

    private ConsultaVendasRepositoryEmMemoria consultas;
    private VendaRepositoryEmMemoria vendas;
    private Sessao sessao;
    private RelatorioService servico;

    @BeforeEach
    void preparar() {
        consultas = new ConsultaVendasRepositoryEmMemoria();
        vendas = new VendaRepositoryEmMemoria();
        sessao = SessaoDeTeste.comAdmin();                  // administrador com id 1
        servico = new RelatorioService(consultas, vendas, sessao);
    }

    /** Grava na memoria uma venda de um item feita pelo utilizador indicado. */
    private Venda vendaDoUtilizador(long utilizadorId) {
        Venda venda = new Venda();
        venda.setUtilizadorId(utilizadorId);
        venda.adicionarItem(10L, "P001", "Fogao", new BigDecimal("1500.00"), 1);
        return vendas.registar(venda);
    }

    // ------------------------------------------------------------------
    // historico
    // ------------------------------------------------------------------

    @Test
    void historicoConverteDatasInclusivasEmPeriodoSemiaberto() {
        servico.historico(PRIMEIRO, CATORZE);

        // O dia 14 conta INTEIRO: o periodo acaba a meia-noite do dia 15
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), consultas.ultimoDesde);
        assertEquals(LocalDateTime.of(2026, 11, 15, 0, 0), consultas.ultimoAte);
    }

    @Test
    void historicoDoAdministradorPedeAsVendasDeTodos() {
        servico.historico(PRIMEIRO, CATORZE);

        assertNull(consultas.utilizadorDasVendasDoPeriodo);         // null = sem filtro
    }

    @Test
    void historicoDoVendedorPedeSoAsSuasVendas() {
        SessaoDeTeste.passarParaVendedor(sessao);                   // maria, id 2

        servico.historico(PRIMEIRO, CATORZE);

        assertEquals(2L, consultas.utilizadorDasVendasDoPeriodo);
    }

    @Test
    void historicoDevolveAsVendasDoRepositorio() {
        VendaResumo venda = new VendaResumo(1, "V000001", LocalDateTime.of(2026, 11, 3, 10, 0),
                new BigDecimal("1500.00"), "Ana", null);
        consultas.vendasDoPeriodo = List.of(venda);

        assertEquals(List.of(venda), servico.historico(PRIMEIRO, CATORZE));
    }

    @Test
    void historicoRecusaDataInicialDepoisDaFinal() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.historico(CATORZE, PRIMEIRO));

        assertEquals("A data inicial nao pode ser depois da data final.", erro.getMessage());
        assertEquals(0, consultas.totalChamadas);                   // nem chegou a consultar
    }

    @Test
    void historicoRecusaDatasEmFalta() {
        assertThrows(ValidacaoException.class, () -> servico.historico(null, CATORZE));
        assertThrows(ValidacaoException.class, () -> servico.historico(PRIMEIRO, null));
        assertEquals(0, consultas.totalChamadas);
    }

    @Test
    void historicoExigeSessaoIniciada() {
        RelatorioService semSessao = new RelatorioService(consultas, vendas, new Sessao());

        assertThrows(AcessoNegadoException.class, () -> semSessao.historico(PRIMEIRO, CATORZE));
        assertEquals(0, consultas.totalChamadas);
    }

    // ------------------------------------------------------------------
    // gerar (relatorio)
    // ------------------------------------------------------------------

    @Test
    void gerarMontaORelatorioComOValorMedioPorVenda() {
        ProdutoVendido fogao = new ProdutoVendido(1, "P001", "Fogao", 3, new BigDecimal("4500.00"));
        consultas.resumo = new ResumoVendas(3, new BigDecimal("4500.00"));
        consultas.maisVendidos = List.of(fogao);

        RelatorioVendas relatorio = servico.gerar(PRIMEIRO, CATORZE);

        assertEquals(PRIMEIRO, relatorio.desde());
        assertEquals(CATORZE, relatorio.ate());
        assertEquals(3, relatorio.quantidade());
        assertEquals(new BigDecimal("4500.00"), relatorio.total());
        assertEquals(new BigDecimal("1500.00"), relatorio.ticketMedio());
        assertEquals(List.of(fogao), relatorio.maisVendidos());
        assertFalse(relatorio.apenasDoUtilizador());
    }

    @Test
    void gerarArredondaOValorMedioParaDuasCasas() {
        consultas.resumo = new ResumoVendas(3, new BigDecimal("100.00"));

        assertEquals(new BigDecimal("33.33"), servico.gerar(PRIMEIRO, CATORZE).ticketMedio());
    }

    @Test
    void gerarSemVendasDaValorMedioZero() {
        // O resumo por omissao do repositorio falso e 0 vendas, 0.00
        RelatorioVendas relatorio = servico.gerar(PRIMEIRO, CATORZE);

        assertEquals(0, relatorio.quantidade());
        assertEquals(new BigDecimal("0.00"), relatorio.ticketMedio());      // sem dividir por zero
        assertTrue(relatorio.maisVendidos().isEmpty());
    }

    @Test
    void gerarPedeOsMaisVendidosComOLimiteDoServico() {
        servico.gerar(PRIMEIRO, CATORZE);

        assertEquals(RelatorioService.PRODUTOS_NO_RELATORIO, consultas.limiteDosMaisVendidos);
        assertEquals(LocalDateTime.of(2026, 11, 15, 0, 0), consultas.ultimoAte);
    }

    @Test
    void gerarDoAdministradorNaoFiltraPorUtilizador() {
        servico.gerar(PRIMEIRO, CATORZE);

        assertNull(consultas.utilizadorDoResumo);
        assertNull(consultas.utilizadorDosMaisVendidos);
    }

    @Test
    void gerarDoVendedorFiltraPeloSeuIdESinalizaIsso() {
        SessaoDeTeste.passarParaVendedor(sessao);                   // maria, id 2

        RelatorioVendas relatorio = servico.gerar(PRIMEIRO, CATORZE);

        assertEquals(2L, consultas.utilizadorDoResumo);
        assertEquals(2L, consultas.utilizadorDosMaisVendidos);
        assertTrue(relatorio.apenasDoUtilizador());
    }

    @Test
    void gerarRecusaPeriodoInvalido() {
        assertThrows(ValidacaoException.class, () -> servico.gerar(CATORZE, PRIMEIRO));
        assertThrows(ValidacaoException.class, () -> servico.gerar(null, null));
        assertEquals(0, consultas.totalChamadas);
    }

    @Test
    void gerarExigeSessaoIniciada() {
        RelatorioService semSessao = new RelatorioService(consultas, vendas, new Sessao());

        assertThrows(AcessoNegadoException.class, () -> semSessao.gerar(PRIMEIRO, CATORZE));
        assertEquals(0, consultas.totalChamadas);
    }

    // ------------------------------------------------------------------
    // veApenasAsSuas
    // ------------------------------------------------------------------

    @Test
    void veApenasAsSuasSoParaOVendedor() {
        assertFalse(servico.veApenasAsSuas());                      // administrador
        SessaoDeTeste.passarParaVendedor(sessao);
        assertTrue(servico.veApenasAsSuas());                       // vendedor
    }

    // ------------------------------------------------------------------
    // obterVenda (detalhe)
    // ------------------------------------------------------------------

    @Test
    void obterVendaDevolveAVendaDoProprioVendedor() {
        SessaoDeTeste.passarParaVendedor(sessao);                   // maria, id 2
        Venda minha = vendaDoUtilizador(2L);

        Venda obtida = servico.obterVenda(minha.getId());

        assertEquals(minha.getId(), obtida.getId());
        assertEquals(1, obtida.getItens().size());
    }

    @Test
    void obterVendaPermiteAoAdministradorAbrirQualquerVenda() {
        Venda deOutro = vendaDoUtilizador(2L);                      // feita pela maria; a sessao e do admin

        assertEquals(deOutro.getId(), servico.obterVenda(deOutro.getId()).getId());
    }

    @Test
    void obterVendaNegaAoVendedorAVendaDeOutro() {
        Venda doAdmin = vendaDoUtilizador(1L);
        SessaoDeTeste.passarParaVendedor(sessao);                   // maria, id 2

        assertThrows(AcessoNegadoException.class, () -> servico.obterVenda(doAdmin.getId()));
    }

    @Test
    void obterVendaInexistenteDaMensagemClara() {
        ValidacaoException erro = assertThrows(ValidacaoException.class, () -> servico.obterVenda(999L));

        assertEquals("A venda ja nao existe.", erro.getMessage());
    }

    @Test
    void obterVendaExigeSessaoIniciada() {
        Venda venda = vendaDoUtilizador(1L);
        RelatorioService semSessao = new RelatorioService(consultas, vendas, new Sessao());

        assertThrows(AcessoNegadoException.class, () -> semSessao.obterVenda(venda.getId()));
    }
}