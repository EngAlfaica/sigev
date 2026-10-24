package mz.sigev.domain;

/** Utilizador do sistema. Guarda o HASH da palavra-passe, nunca a palavra-passe. */
public class Utilizador {

    private Long id;
    private String nomeUtilizador;     // identificador de login, unico
    private String nomeCompleto;
    private String palavraPasseHash;
    private Perfil perfil;
    private boolean activo = true;

    public Utilizador() { }

    public boolean isAdmin() {
        return perfil == Perfil.ADMIN;
    }

    /**
     * Copia para mostrar na janela ou guardar na sessao: tem tudo menos o hash.
     * O hash so serve para verificar o login e nao deve andar pela memoria da aplicacao.
     */
    public Utilizador copiaSemHash() {
        Utilizador copia = new Utilizador();
        copia.setId(id);
        copia.setNomeUtilizador(nomeUtilizador);
        copia.setNomeCompleto(nomeCompleto);
        copia.setPerfil(perfil);
        copia.setActivo(activo);
        return copia;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNomeUtilizador() { return nomeUtilizador; }
    public void setNomeUtilizador(String nomeUtilizador) { this.nomeUtilizador = nomeUtilizador; }

    public String getNomeCompleto() { return nomeCompleto; }
    public void setNomeCompleto(String nomeCompleto) { this.nomeCompleto = nomeCompleto; }

    public String getPalavraPasseHash() { return palavraPasseHash; }
    public void setPalavraPasseHash(String palavraPasseHash) { this.palavraPasseHash = palavraPasseHash; }

    public Perfil getPerfil() { return perfil; }
    public void setPerfil(Perfil perfil) { this.perfil = perfil; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    /** Nao inclui o hash: assim nunca vai parar a um log ou a uma mensagem de erro por engano. */
    @Override
    public String toString() {
        return nomeUtilizador;
    }
}