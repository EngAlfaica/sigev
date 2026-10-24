package mz.sigev.repository;

import mz.sigev.domain.MovimentoStock;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistencia dos movimentos de stock.
 *
 * Cada operacao de registo e ATOMICA: actualizar o stock do produto e gravar o movimento
 * acontecem na mesma transaccao. Ou acontecem as duas coisas, ou nenhuma.
 * O stock e lido sob bloqueio da linha do produto, por isso dois registos em simultaneo
 * nunca se atropelam. A quantidade usada e a que esta na base de dados no momento do bloqueio,
 * e nao a que a janela mostrou antes.
 */
public interface MovimentoStockRepository {

    /**
     * Soma {@code quantidade} (maior que zero) ao stock do produto.
     * @throws RepositoryException se o produto nao existir, o utilizador nao existir,
     *                             ou o stock resultante exceder o maximo
     */
    MovimentoStock registarEntrada(long produtoId, int quantidade, String motivo, long utilizadorId);

    /**
     * Fixa o stock do produto em {@code novaQuantidade} (zero ou mais), por exemplo depois de uma contagem.
     * @return o movimento gravado, ou vazio se o stock ja era essa quantidade (nada a registar)
     * @throws RepositoryException se o produto ou o utilizador nao existirem
     */
    Optional<MovimentoStock> registarAjuste(long produtoId, int novaQuantidade, String motivo, long utilizadorId);

    /** Historico de um produto, do movimento mais recente para o mais antigo. */
    List<MovimentoStock> listarPorProduto(long produtoId);
}