package mz.sigev.repository;

import java.math.BigDecimal;

/**
 * A venda foi RECUSADA por uma regra, verificada dentro da transaccao (com os produtos bloqueados):
 * produto indisponivel, preco alterado ou stock insuficiente. Nao e um erro tecnico.
 * Guarda os dados necessarios para o servico escrever uma mensagem clara ao utilizador.
 * Quando isto acontece, a transaccao e desfeita e NADA fica gravado.
 */
public class VendaRecusadaException extends RepositoryException {

    public enum Motivo { PRODUTO_INDISPONIVEL, PRECO_ALTERADO, STOCK_INSUFICIENTE }

    private final Motivo motivo;
    private final long produtoId;
    private final String nomeProduto;          // null se o produto nao existir
    private final int stockDisponivel;         // so tem significado em STOCK_INSUFICIENTE
    private final int quantidadePedida;        // so tem significado em STOCK_INSUFICIENTE
    private final BigDecimal precoActual;      // so tem significado em PRECO_ALTERADO

    private VendaRecusadaException(String mensagem, Motivo motivo, long produtoId, String nomeProduto,
                                   int stockDisponivel, int quantidadePedida, BigDecimal precoActual) {
        super(mensagem);
        this.motivo = motivo;
        this.produtoId = produtoId;
        this.nomeProduto = nomeProduto;
        this.stockDisponivel = stockDisponivel;
        this.quantidadePedida = quantidadePedida;
        this.precoActual = precoActual;
    }

    public static VendaRecusadaException produtoIndisponivel(long produtoId, String nomeProduto) {
        return new VendaRecusadaException(
                "Produto indisponivel para venda (id " + produtoId + ").",
                Motivo.PRODUTO_INDISPONIVEL, produtoId, nomeProduto, 0, 0, null);
    }

    public static VendaRecusadaException precoAlterado(long produtoId, String nomeProduto, BigDecimal precoActual) {
        return new VendaRecusadaException(
                "O preco do produto " + produtoId + " mudou para " + precoActual + ".",
                Motivo.PRECO_ALTERADO, produtoId, nomeProduto, 0, 0, precoActual);
    }

    public static VendaRecusadaException stockInsuficiente(long produtoId, String nomeProduto,
                                                           int disponivel, int pedida) {
        return new VendaRecusadaException(
                "Stock insuficiente do produto " + produtoId + ": disponivel " + disponivel + ", pedido " + pedida + ".",
                Motivo.STOCK_INSUFICIENTE, produtoId, nomeProduto, disponivel, pedida, null);
    }

    public Motivo getMotivo() { return motivo; }
    public long getProdutoId() { return produtoId; }
    public String getNomeProduto() { return nomeProduto; }
    public int getStockDisponivel() { return stockDisponivel; }
    public int getQuantidadePedida() { return quantidadePedida; }
    public BigDecimal getPrecoActual() { return precoActual; }
}