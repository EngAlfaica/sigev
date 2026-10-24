package mz.sigev.domain;

/** Perfis de acesso do sistema. Os nomes correspondem ao CHECK da coluna utilizadores.perfil. */
public enum Perfil {

    ADMIN("Administrador"),
    VENDEDOR("Vendedor");

    private final String descricao;

    Perfil(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /** Usado pelo JComboBox: mostra "Administrador" e nao "ADMIN". */
    @Override
    public String toString() {
        return descricao;
    }
}