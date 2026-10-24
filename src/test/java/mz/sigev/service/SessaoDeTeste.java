package mz.sigev.service;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;

/** Apoio aos testes: cria sessoes e utilizadores prontos a usar. */
final class SessaoDeTeste {

    private SessaoDeTeste() { }

    static Utilizador utilizador(long id, String nome, Perfil perfil) {
        Utilizador u = new Utilizador();
        u.setId(id);
        u.setNomeUtilizador(nome);
        u.setNomeCompleto("Nome de " + nome);
        u.setPerfil(perfil);
        return u;
    }

    /** Sessao ja iniciada por um administrador. */
    static Sessao comAdmin() {
        Sessao sessao = new Sessao();
        sessao.iniciar(utilizador(1L, "admin", Perfil.ADMIN));
        return sessao;
    }

    /** Muda a sessao para um vendedor (para testar o que um vendedor NAO pode fazer). */
    static void passarParaVendedor(Sessao sessao) {
        sessao.iniciar(utilizador(2L, "maria", Perfil.VENDEDOR));
    }
}