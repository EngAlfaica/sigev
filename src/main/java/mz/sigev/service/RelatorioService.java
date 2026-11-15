package mz.sigev.service;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.RelatorioVendas;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;
import mz.sigev.repository.VendaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Historico de vendas, detalhe de uma venda e relatorio por datas. Depende de INTERFACES, nunca do JDBC.
 *
 * Permissoes (as mesmas do dashboard): qualquer utilizador com sessao pode consultar, mas o
 * administrador ve as vendas de todos e um vendedor so ve as suas. A regra esta AQUI, nao na janela.
 *
 * Os periodos chegam como datas INCLUSIVAS (do dia 1 ao dia 14 conta o dia 14 inteiro). Aqui
 * convertem-se para o periodo semiaberto [desde 00:00, ate+1 dia 00:00) que o repositorio usa.
 */
public class RelatorioService {

    /** Quantos produtos aparecem no relatorio de mais vendidos. */
    public static final int PRODUTOS_NO_RELATORIO = 10;

    private final ConsultaVendasRepository consultas;
    private final VendaRepository vendas;
    private final Sessao sessao;

    public RelatorioService(ConsultaVendasRepository consultas, VendaRepository vendas, Sessao sessao) {
        this.consultas = consultas;
        this.vendas = vendas;
        this.sessao = sessao;
    }

    /** Todas as vendas do periodo (datas inclusivas), da mais recente para a mais antiga. */
    public List<VendaResumo> historico(LocalDate desde, LocalDate ate) {
        Utilizador actor = sessao.exigirAutenticado();
        validarPeriodo(desde, ate);
        return consultas.listarPorPeriodo(inicioDoPeriodo(desde), fimDoPeriodo(ate), filtroDe(actor));
    }

    /** O relatorio do periodo (datas inclusivas). */
    public RelatorioVendas gerar(LocalDate desde, LocalDate ate) {
        Utilizador actor = sessao.exigirAutenticado();
        validarPeriodo(desde, ate);
        Long filtro = filtroDe(actor);
        LocalDateTime inicio = inicioDoPeriodo(desde);
        LocalDateTime fim = fimDoPeriodo(ate);

        ResumoVendas resumo = consultas.resumir(inicio, fim, filtro);
        List<ProdutoVendido> maisVendidos =
                consultas.produtosMaisVendidos(inicio, fim, filtro, PRODUTOS_NO_RELATORIO);

        return new RelatorioVendas(desde, ate, resumo.quantidade(), resumo.total(),
                ticketMedio(resumo), maisVendidos, filtro != null);
    }

    /**
     * Uma venda com os seus itens (o detalhe do historico).
     * O administrador abre qualquer venda; um vendedor so abre as que ele proprio fez.
     *
     * @throws ValidacaoException      se a venda nao existir
     * @throws AcessoNegadoException   se um vendedor tentar abrir a venda de outro
     */
    public Venda obterVenda(long vendaId) {
        Utilizador actor = sessao.exigirAutenticado();
        Venda venda = vendas.procurarPorId(vendaId)
                .orElseThrow(() -> new ValidacaoException("A venda ja nao existe."));
        if (!actor.isAdmin() && !Objects.equals(actor.getId(), venda.getUtilizadorId())) {
            throw new AcessoNegadoException("So pode consultar as suas proprias vendas.");
        }
        return venda;
    }

    /** true se o utilizador com sessao so ve as suas vendas (um vendedor). */
    public boolean veApenasAsSuas() {
        return !sessao.exigirAutenticado().isAdmin();
    }

    // ------------------------------------------------------------------

    private static void validarPeriodo(LocalDate desde, LocalDate ate) {
        if (desde == null || ate == null) {
            throw new ValidacaoException("Indique a data inicial e a data final.");
        }
        if (desde.isAfter(ate)) {
            throw new ValidacaoException("A data inicial nao pode ser depois da data final.");
        }
    }

    private static LocalDateTime inicioDoPeriodo(LocalDate desde) {
        return desde.atStartOfDay();
    }

    /** O ultimo dia conta inteiro: o periodo acaba a meia-noite do dia SEGUINTE (semiaberto). */
    private static LocalDateTime fimDoPeriodo(LocalDate ate) {
        return ate.plusDays(1).atStartOfDay();
    }

    /** null = as vendas de todos (administrador); o id = so as do proprio (vendedor). */
    private static Long filtroDe(Utilizador actor) {
        return actor.isAdmin() ? null : actor.getId();
    }

    private static BigDecimal ticketMedio(ResumoVendas resumo) {
        if (resumo.quantidade() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return resumo.total().divide(BigDecimal.valueOf(resumo.quantidade()), 2, RoundingMode.HALF_UP);
    }
}