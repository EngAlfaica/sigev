package mz.sigev.domain;

import java.math.BigDecimal;

public class Produto {

    private Long id;
    private String codigo;
    private String nome;
    private String descricao;          // opcional
    private BigDecimal precoVenda;     // BigDecimal: nunca double para dinheiro
    private int quantidadeStock;
    private int stockMinimo;
    private Long categoriaId;
    private boolean activo = true;

    public Produto() { }

    /** Regra do dominio: stock baixo quando a quantidade chega ao minimo ou fica abaixo dele. */
    public boolean isStockBaixo() {
        return quantidadeStock <= stockMinimo;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public BigDecimal getPrecoVenda() { return precoVenda; }
    public void setPrecoVenda(BigDecimal precoVenda) { this.precoVenda = precoVenda; }

    public int getQuantidadeStock() { return quantidadeStock; }
    public void setQuantidadeStock(int quantidadeStock) { this.quantidadeStock = quantidadeStock; }

    public int getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(int stockMinimo) { this.stockMinimo = stockMinimo; }

    public Long getCategoriaId() { return categoriaId; }
    public void setCategoriaId(Long categoriaId) { this.categoriaId = categoriaId; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}