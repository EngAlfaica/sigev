package mz.sigev.domain;

import java.math.BigDecimal;

/**
 * Uma linha da venda: quanto de um produto, e a que preco.
 * O preco unitario fica GUARDADO na linha: se o preco do produto mudar depois,
 * as vendas antigas mantem o preco que foi realmente praticado.
 */
public class ItemVenda {

    private Long id;
    private Long produtoId;
    private String produtoCodigo;      // so para mostrar (comprovativo): nao e guardado em itens_venda
    private String produtoNome;        // idem
    private int quantidade;
    private BigDecimal precoUnitario;

    public ItemVenda() { }

    /** Preco unitario x quantidade. O preco tem 2 casas decimais, por isso o resultado tambem. */
    public BigDecimal getSubtotal() {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProdutoId() { return produtoId; }
    public void setProdutoId(Long produtoId) { this.produtoId = produtoId; }

    public String getProdutoCodigo() { return produtoCodigo; }
    public void setProdutoCodigo(String produtoCodigo) { this.produtoCodigo = produtoCodigo; }

    public String getProdutoNome() { return produtoNome; }
    public void setProdutoNome(String produtoNome) { this.produtoNome = produtoNome; }

    public int getQuantidade() { return quantidade; }
    public void setQuantidade(int quantidade) { this.quantidade = quantidade; }

    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(BigDecimal precoUnitario) { this.precoUnitario = precoUnitario; }
}