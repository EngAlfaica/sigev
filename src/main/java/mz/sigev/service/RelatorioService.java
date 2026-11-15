package mz.sigev.service;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;
import mz.sigev.repository.VendaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * Consultas de vendas por periodo: o historico e os relatorios. Depende de INTERFACES, nunca do JDBC.
 *
 * Permissoes: qualquer utilizador com sessao pode consultar, mas o administrador ve as vendas de todos
 * e um vendedor so ve as SUAS. Esta regra esta AQUI, e nao na janela.
 */
public class RelatorioService {

    /** Maximo de dias de um periodo (contando o primeiro e o ultimo). */
    private static final int MAX_DIAS = 366;

    private static final String MSG_VENDA_NAO_ENCONTRADA = "Venda nao encontrada.";
    private static final String MSG_LIMITE = "O limite tem de ser maior que zero.";

    /**
     * Um periodo de datas, de {@code de} a {@code ate}, AMBAS incluidas. A validacao esta no construtor:
     * um Periodo invalido nao chega a existir, por isso quem recebe um Periodo pode confiar nele.
     */
    public record Periodo(LocalDate de, LocalDate ate) {

        public Periodo {
            if (de == null || ate == null) {
                throw new ValidacaoException("Indique a data inicial e a data final.");
            }
            if (de.isAfter(ate)) {
                throw new ValidacaoException("A data inicial nao pode ser depois da data final.");
            }
            if (ChronoUnit.DAYS.between(de, ate) + 1 > MAX_DIAS) {
                throw new ValidacaoException("O periodo nao pode ter mais de " + MAX_DIAS + " dias.");
            }
        }

        /** O inicio do periodo: a meia-noite do primeiro dia (incluida). */
        public LocalDateTime desde() {
            return de.atStartOfDay();
        }

        /** O fim do periodo: a meia-noite do dia SEGUINTE ao ultimo (excluida). Assim o ultimo dia conta inteiro. */
        public LocalDateTime limiteSuperior() {
            return ate.plusDays(1).atStartOfDay();
        }
    }

    private final ConsultaVendasRepository consultas;
    private final VendaRepository vendas;
    private final Sessao sessao;

    public RelatorioService(ConsultaVendasRepository consultas, VendaRepository vendas, Sessao sessao) {
        this.consultas = consultas;
        this.vendas = vendas;
        this.sessao = sessao;
    }

    /** True se as vendas mostradas sao so as do utilizador com sessao (um vendedor): o ecra di-lo ao utilizador. */
    public boolean vendasSoDoUtilizador() {
        return !sessao.exigirAutenticado().isAdmin();
    }

    /** Quantas vendas houve no periodo e quanto somam. */
    public ResumoVendas resumir(Periodo periodo) {
        Long filtro = filtroUtilizador();
        return consultas.resumir(periodo.desde(), periodo.limiteSuperior(), filtro);
    }

    /** As vendas do periodo, da mais recente para a mais antiga. E o que o historico mostra. */
    public List<VendaResumo> listarVendas(Periodo periodo) {
        Long filtro = filtroUtilizador();
        return consultas.listarPorPeriodo(periodo.desde(), periodo.limiteSuperior(), filtro);
    }

    /** Os produtos mais vendidos no periodo, por unidades vendidas. */
    public List<ProdutoVendido> produtosMaisVendidos(Periodo periodo, int limite) {
        Long filtro = filtroUtilizador();                // a permissao verifica-se ANTES da validacao
        if (limite <= 0) {
            throw new ValidacaoException(MSG_LIMITE);
        }
        return consultas.produtosMaisVendidos(periodo.desde(), periodo.limiteSuperior(), filtro, limite);
    }

    /**
     * A venda completa, com os itens. Um vendedor so abre as suas: se tentar abrir a de outro, recebe
     * a MESMA mensagem de uma venda que nao existe, para nao se revelar que ela existe.
     */
    public Venda obterVenda(long vendaId) {
        Utilizador actor = sessao.exigirAutenticado();
        Venda venda = vendas.procurarPorId(vendaId)
                .orElseThrow(() -> new ValidacaoException(MSG_VENDA_NAO_ENCONTRADA));
        if (!actor.isAdmin() && !Objects.equals(venda.getUtilizadorId(), actor.getId())) {
            throw new ValidacaoException(MSG_VENDA_NAO_ENCONTRADA);
        }
        return venda;
    }

    /** null = as vendas de todos (administrador); o id do utilizador = so as dele (vendedor). */
    private Long filtroUtilizador() {
        Utilizador actor = sessao.exigirAutenticado();
        return actor.isAdmin() ? null : actor.getId();
    }
}