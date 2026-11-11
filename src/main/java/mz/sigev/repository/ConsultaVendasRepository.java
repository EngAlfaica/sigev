package mz.sigev.repository;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.VendaResumo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Contrato das CONSULTAS sobre vendas (dashboard, historico, relatorios): so le, nunca grava.
 * Gravar uma venda e outra responsabilidade, do VendaRepository (a transaccao).
 * Todas as consultas ignoram as vendas anuladas: so contam as CONCLUIDAS.
 * Todos os periodos sao semiabertos: {@code desde} conta, {@code ate} ja nao.
 */
public interface ConsultaVendasRepository {

    /**
     * Quantas vendas ha no periodo {@code [desde, ate)} e quanto somam.
     *
     * @param utilizadorId so as vendas feitas por este utilizador; {@code null} para as de todos
     * @return o total tem sempre 2 casas decimais (0.00 se nao houver vendas)
     */
    ResumoVendas resumir(LocalDateTime desde, LocalDateTime ate, Long utilizadorId);

    /**
     * As vendas mais recentes, da mais recente para a mais antiga, com o nome do vendedor e do cliente.
     *
     * @param limite        quantas devolver (maior que zero)
     * @param utilizadorId  so as vendas feitas por este utilizador; {@code null} para as de todos
     * @throws IllegalArgumentException se o limite nao for maior que zero
     */
    List<VendaResumo> listarRecentes(int limite, Long utilizadorId);

    /**
     * Todas as vendas do periodo {@code [desde, ate)}, da mais recente para a mais antiga,
     * com o nome do vendedor e do cliente. E o que o historico mostra.
     *
     * @param utilizadorId so as vendas feitas por este utilizador; {@code null} para as de todos
     */
    List<VendaResumo> listarPorPeriodo(LocalDateTime desde, LocalDateTime ate, Long utilizadorId);

    /**
     * Os produtos mais vendidos no periodo {@code [desde, ate)}: para cada um, as unidades vendidas e o
     * dinheiro que rendeu. Ordenados por unidades (do maior para o menor); a igualdade desempata-se
     * pelo valor e depois pelo nome.
     *
     * @param limite       quantos produtos devolver (maior que zero)
     * @param utilizadorId so as vendas feitas por este utilizador; {@code null} para as de todos
     * @throws IllegalArgumentException se o limite nao for maior que zero
     */
    List<ProdutoVendido> produtosMaisVendidos(LocalDateTime desde, LocalDateTime ate,
                                              Long utilizadorId, int limite);
}