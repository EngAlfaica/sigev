package mz.sigev.repository;

import mz.sigev.domain.Venda;

import java.util.Optional;

/**
 * Contrato de persistencia das vendas.
 * Nao existe eliminar: uma venda concluida nunca se apaga fisicamente.
 */
public interface VendaRepository {

    /**
     * Regista a venda numa UNICA transaccao: verifica os produtos (com a linha bloqueada),
     * grava a venda e os itens, desconta o stock e grava os movimentos de saida.
     * Ou fica tudo gravado, ou nao fica nada.
     *
     * A venda recebida e preenchida com o id, o numero, a data, o total e o estado CONCLUIDA,
     * mas SO depois de a transaccao terminar com sucesso.
     *
     * @throws VendaRecusadaException    se um produto estiver indisponivel, com o preco alterado
     *                                   ou sem stock suficiente
     * @throws RepositoryException       se houver uma falha tecnica (a transaccao e desfeita)
     * @throws IllegalArgumentException  se a venda nao tiver itens ou utilizador
     */
    Venda registar(Venda venda);

    /** Devolve a venda com os seus itens, ou vazio se nao existir. */
    Optional<Venda> procurarPorId(long id);
}