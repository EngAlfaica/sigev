package mz.sigev.domain;

import java.math.BigDecimal;

/**
 * Quantas vendas houve num periodo e quanto somam. Um record: um objecto de dados, sem comportamento,
 * com os campos fixos e o equals/hashCode/toString gerados pelo Java.
 */
public record ResumoVendas(long quantidade, BigDecimal total) { }