package mz.sigev.domain;

import java.time.LocalDateTime;

/**
 * Um registo do historico de stock. A quantidade e SEMPRE positiva: o sentido do movimento
 * (subiu ou desceu) ve-se comparando stockAnterior com stockPosterior, ou pelo metodo variacao().
 */
public class MovimentoStock {

    private Long id;
    private Long produtoId;
    private TipoMovimento tipo;
    private int quantidade;
    private int stockAnterior;
    private int stockPosterior;
    private String motivo;              // opcional
    private Long vendaId;               // so nos movimentos de saida causados por uma venda
    private Long utilizadorId;
    private LocalDateTime dataMovimento;

    public MovimentoStock() { }

    /** Quanto o stock mudou: positivo se subiu, negativo se desceu. */
    public int variacao() {
        return stockPosterior - stockAnterior;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProdutoId() { return produtoId; }
    public void setProdutoId(Long produtoId) { this.produtoId = produtoId; }

    public TipoMovimento getTipo() { return tipo; }
    public void setTipo(TipoMovimento tipo) { this.tipo = tipo; }

    public int getQuantidade() { return quantidade; }
    public void setQuantidade(int quantidade) { this.quantidade = quantidade; }

    public int getStockAnterior() { return stockAnterior; }
    public void setStockAnterior(int stockAnterior) { this.stockAnterior = stockAnterior; }

    public int getStockPosterior() { return stockPosterior; }
    public void setStockPosterior(int stockPosterior) { this.stockPosterior = stockPosterior; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public Long getVendaId() { return vendaId; }
    public void setVendaId(Long vendaId) { this.vendaId = vendaId; }

    public Long getUtilizadorId() { return utilizadorId; }
    public void setUtilizadorId(Long utilizadorId) { this.utilizadorId = utilizadorId; }

    public LocalDateTime getDataMovimento() { return dataMovimento; }
    public void setDataMovimento(LocalDateTime dataMovimento) { this.dataMovimento = dataMovimento; }
}