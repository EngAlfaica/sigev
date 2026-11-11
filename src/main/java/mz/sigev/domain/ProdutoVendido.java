package mz.sigev.domain;

import java.math.BigDecimal;

/**
 * Um produto no relatorio de "mais vendidos": quanto se vendeu dele num periodo, e quanto rendeu.
 * Objecto de LEITURA (um record): so serve para mostrar, nao e a entidade Produto.
 */
public record ProdutoVendido(long produtoId, String codigo, String nome, long quantidade, BigDecimal valor) { }