package mz.sigev.service;

import mz.sigev.domain.Produto;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.VendaResumo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: nao precisa de PostgreSQL. Usa um relogio PARADO, por isso nao depende do dia em que corre. */
class DashboardServiceTest {

    /** 30 de Outubro de 2026, 12:15 em Maputo. */
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-10-30T10:15:00Z"), ZoneId.of("Africa/Maputo"));

    private Sessao sessao;
    private ProdutoRepositoryEmMemoria produtos;
    private ConsultaVendasRepositoryEmMemoria consultas;
    private DashboardService servico;

    @BeforeEach
    void preparar() {
        sessao = SessaoDeTeste.comAdmin();                       // administrador com id 1
        produtos = new ProdutoRepositoryEmMemoria();
        consultas = new ConsultaVendasRepositoryEmMemoria();
        servico = new DashboardService(consultas, produtos, sessao, RELOGIO);
    }

    private void produto(String codigo, int stock, int minimo, boolean activo) {
        Produto p = new Produto();
        p.setCodigo(codigo);
        p.setNome("Produto " + codigo);
        p.setPrecoVenda(new BigDecimal("10.00"));
        p.setQuantidadeStock(stock);
        p.setStockMinimo(minimo);
        p.setCategoriaId(1L);
        p.setActivo(activo);
        produtos.inserir(p);
    }

    private VendaResumo venda(long id, String numero, String vendedor, String cliente) {
        return new VendaResumo(id, numero, LocalDateTime.of(2026, 10, 30, 11, 0),
                new BigDecimal("105.00"), vendedor, cliente);
    }

    @Test
    void contaOsProdutosActivosEOsActivosComStockBaixo() {
        produto("A1", 50, 10, true);       // activo, com stock
        produto("B2", 3, 5, true);         // activo, stock baixo
        produto("C3", 5, 5, true);         // activo, no limite (5 <= 5): conta como baixo
        produto("D4", 0, 5, false);        // desactivado: nao conta em nenhuma das duas

        DashboardService.Indicadores indicadores = servico.carregar();

        assertEquals(3, indicadores.produtosActivos());
        assertEquals(2, indicadores.produtosComStockBaixo());
    }

    @Test
    void oPeriodoDeHojeVemDoRelogioEDaMeiaNoiteAMeiaNoite() {
        servico.carregar();

        assertEquals(LocalDateTime.of(2026, 10, 30, 0, 0), consultas.ultimoDesde);
        assertEquals(LocalDateTime.of(2026, 10, 31, 0, 0), consultas.ultimoAte);   // o dia SEGUINTE, excluido
    }

    @Test
    void oAdministradorVeAsVendasDeTodos() {
        DashboardService.Indicadores indicadores = servico.carregar();

        assertNull(consultas.utilizadorDoResumo);                // null = sem filtro
        assertNull(consultas.utilizadorDasRecentes);
        assertEquals(2, consultas.totalChamadas);                // as duas consultas foram feitas
        assertFalse(indicadores.apenasDoUtilizador());
    }

    @Test
    void umVendedorSoVeAsSuasVendas() {
        SessaoDeTeste.passarParaVendedor(sessao);                // "maria", com id 2

        DashboardService.Indicadores indicadores = servico.carregar();

        assertEquals(2L, consultas.utilizadorDoResumo);          // filtrado pelo id da sessao
        assertEquals(2L, consultas.utilizadorDasRecentes);
        assertTrue(indicadores.apenasDoUtilizador());
    }

    @Test
    void devolveOResumoEAsVendasRecentesQueARepositorioDeu() {
        List<VendaResumo> recentes = List.of(
                venda(2, "V000002", "Maria Vendedora", "Maria Santos"),
                venda(1, "V000001", "Maria Vendedora", null));
        consultas.resumo = new ResumoVendas(3, new BigDecimal("1006.00"));
        consultas.recentes = recentes;

        DashboardService.Indicadores indicadores = servico.carregar();

        assertEquals(3, indicadores.vendasHoje());
        assertEquals(new BigDecimal("1006.00"), indicadores.valorHoje());
        assertEquals(recentes, indicadores.vendasRecentes());
    }

    @Test
    void pedeAsDezVendasMaisRecentes() {
        servico.carregar();

        assertEquals(10, consultas.ultimoLimite);
    }

    @Test
    void semSessaoNaoHaDashboardENadaEConsultado() {
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class, () -> servico.carregar());

        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());
        assertEquals(0, consultas.totalChamadas);                // nem sequer se foi a base de dados
    }
}