package mz.sigev.domain;

/** Tipos de movimento de stock. Os nomes correspondem ao CHECK da coluna movimentos_stock.tipo. */
public enum TipoMovimento {

    ENTRADA("Entrada"),
    SAIDA("Saida"),
    AJUSTE("Ajuste");

    private final String descricao;

    TipoMovimento(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    @Override
    public String toString() {
        return descricao;
    }
}