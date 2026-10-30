package mz.sigev.repository;

import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.VendaResumo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Contrato das CONSULTAS sobre vendas (dashboard, historico, relatorios): so le, nunca grava.
 * Gravar uma venda e outra responsabilidade, do VendaRepository (a transaccao).
 * Todas as consultas ignoram as vendas anuladas: so contam as CONCLUIDAS.
 */
public interface ConsultaVendasRepository {

    /**
     * Quantas vendas ha no periodo {@code [desde, ate)} e quanto somam.
     * O periodo e semiaberto: {@code desde} conta, {@code ate} ja nao.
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
}