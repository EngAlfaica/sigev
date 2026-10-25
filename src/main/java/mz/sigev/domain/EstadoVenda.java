package mz.sigev.domain;

/** Estados de uma venda. Os nomes correspondem ao CHECK da coluna vendas.estado. */
public enum EstadoVenda {

    CONCLUIDA("Concluida"),
    ANULADA("Anulada");

    private final String descricao;

    EstadoVenda(String descricao) {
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