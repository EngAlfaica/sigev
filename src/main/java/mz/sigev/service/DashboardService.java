package mz.sigev.service;

import mz.sigev.domain.Produto;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;
import mz.sigev.repository.ProdutoRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Os numeros do dashboard. Depende de INTERFACES, nunca do JDBC, e de um Clock (o relogio), que se
 * passa de fora: assim os testes usam um relogio parado, e nao dependem do dia em que correm.
 *
 * Permissoes: qualquer utilizador com sessao ve o dashboard, mas as VENDAS contam de forma diferente.
 * O administrador ve as vendas de todos; um vendedor so ve as suas. Esta regra esta AQUI, e nao na janela.
 */
public class DashboardService {

    /** Quantas vendas recentes mostrar. */
    private static final int VENDAS_RECENTES = 10;

    /**
     * O que o dashboard mostra.
     * @param apenasDoUtilizador true se as vendas sao so as do utilizador com sessao (um vendedor)
     */
    public record Indicadores(long produtosActivos, long produtosComStockBaixo,
                              long vendasHoje, BigDecimal valorHoje,
                              List<VendaResumo> vendasRecentes, boolean apenasDoUtilizador) { }

    private final ConsultaVendasRepository consultas;
    private final ProdutoRepository produtos;
    private final Sessao sessao;
    private final Clock relogio;

    public DashboardService(ConsultaVendasRepository consultas, ProdutoRepository produtos,
                            Sessao sessao, Clock relogio) {
        this.consultas = consultas;
        this.produtos = produtos;
        this.sessao = sessao;
        this.relogio = relogio;
    }

    /** Calcula os indicadores de hoje. Qualquer utilizador com sessao. */
    public Indicadores carregar() {
        Utilizador actor = sessao.exigirAutenticado();
        // null = as vendas de todos (administrador); o id = so as do proprio (vendedor)
        Long filtroUtilizador = actor.isAdmin() ? null : actor.getId();

        // "Hoje" e o periodo [00:00 de hoje, 00:00 de amanha): semiaberto, para nenhuma venda contar em dois dias
        LocalDate hoje = LocalDate.now(relogio);
        LocalDateTime desde = hoje.atStartOfDay();
        LocalDateTime ate = hoje.plusDays(1).atStartOfDay();

        // Uma so consulta aos produtos serve para as duas contagens
        List<Produto> todos = produtos.listarTodos();
        long activos = todos.stream().filter(Produto::isActivo).count();
        long comStockBaixo = todos.stream().filter(p -> p.isActivo() && p.isStockBaixo()).count();

        ResumoVendas resumo = consultas.resumir(desde, ate, filtroUtilizador);
        List<VendaResumo> recentes = consultas.listarRecentes(VENDAS_RECENTES, filtroUtilizador);

        return new Indicadores(activos, comStockBaixo, resumo.quantidade(), resumo.total(),
                recentes, filtroUtilizador != null);
    }
}