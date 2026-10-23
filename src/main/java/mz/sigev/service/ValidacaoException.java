package mz.sigev.service;

/**
 * Erro de regra de negocio ou de validacao (ex.: nome vazio, nome repetido).
 * A mensagem e escrita para o UTILIZADOR, por isso a janela pode mostra-la tal como esta.
 */
public class ValidacaoException extends RuntimeException {

    public ValidacaoException(String mensagem) {
        super(mensagem);
    }
}