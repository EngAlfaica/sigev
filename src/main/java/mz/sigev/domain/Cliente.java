package mz.sigev.domain;

/** Cliente de uma venda. Nunca se apaga: desactiva-se. A venda a um cliente ocasional nao precisa de cliente. */
public class Cliente {

    private Long id;
    private String nome;
    private String telefone;       // opcional
    private String email;          // opcional
    private boolean activo = true;

    public Cliente() { }

    public Cliente(String nome, String telefone, String email) {
        this.nome = nome;
        this.telefone = telefone;
        this.email = email;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    /** Usado pelo JComboBox, que mostra o resultado de toString() de cada item. */
    @Override
    public String toString() {
        return nome;
    }
}