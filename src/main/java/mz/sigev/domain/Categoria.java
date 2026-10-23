package mz.sigev.domain;

/** Agrupa produtos (1 categoria -> N produtos). Nunca se apaga: desactiva-se. */
public class Categoria {

    private Long id;               // Long (e nao long) porque e null antes de gravar na base
    private String nome;
    private String descricao;      // opcional
    private boolean activo = true;

    public Categoria() { }

    public Categoria(String nome, String descricao) {
        this.nome = nome;
        this.descricao = descricao;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    /** Usado pelo JComboBox, que mostra o resultado de toString() de cada item. */
    @Override
    public String toString() {
        return nome;
    }
}