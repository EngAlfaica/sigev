package mz.sigev.service;

import mz.sigev.domain.Utilizador;

import java.util.Optional;

/**
 * Guarda quem tem a sessao iniciada e responde a perguntas de permissao.
 * Os servicos recebem uma Sessao no construtor e chamam exigirAdmin() ou exigirAutenticado()
 * antes de fazerem operacoes protegidas: assim as permissoes sao verificadas na camada de servicos,
 * e nao apenas escondendo botoes na janela.
 */
public class Sessao {

    private static final String MSG_SEM_SESSAO = "Tem de iniciar sessao para continuar.";
    private static final String MSG_SO_ADMIN = "Esta operacao e reservada a administradores.";

    // volatile: as tarefas em segundo plano (SwingWorker) tambem podem consultar a sessao
    private volatile Utilizador utilizador;

    public void iniciar(Utilizador utilizador) {
        this.utilizador = utilizador;
    }

    public void terminar() {
        this.utilizador = null;
    }

    public boolean estaAutenticado() {
        return utilizador != null;
    }

    public Optional<Utilizador> getUtilizador() {
        return Optional.ofNullable(utilizador);
    }

    /** Devolve o utilizador com sessao iniciada, ou lanca AcessoNegadoException. */
    public Utilizador exigirAutenticado() {
        Utilizador actual = utilizador;
        if (actual == null) {
            throw new AcessoNegadoException(MSG_SEM_SESSAO);
        }
        return actual;
    }

    /** Devolve o utilizador se for administrador, ou lanca AcessoNegadoException. */
    public Utilizador exigirAdmin() {
        Utilizador actual = exigirAutenticado();
        if (!actual.isAdmin()) {
            throw new AcessoNegadoException(MSG_SO_ADMIN);
        }
        return actual;
    }
}