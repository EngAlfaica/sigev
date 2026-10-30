package mz.sigev.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Uma venda numa LISTA (dashboard, historico): o cabecalho, sem os itens, e ja com os nomes do vendedor
 * e do cliente. E um objecto de LEITURA, feito para mostrar; nao e a entidade Venda (que e o carrinho e
 * a venda gravada, com itens).
 */
public record VendaResumo(long id, String numeroVenda, LocalDateTime dataVenda, BigDecimal total,
                          String nomeVendedor, String nomeCliente) {

    /** O nome do cliente, ou "Cliente ocasional" quando a venda nao tem cliente (nomeCliente e null). */
    public String clienteParaMostrar() {
        return nomeCliente == null ? "Cliente ocasional" : nomeCliente;
    }
}