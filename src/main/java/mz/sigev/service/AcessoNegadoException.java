package mz.sigev.service;

/**
 * O utilizador atual nao tem permissao para a operacao (ou nao iniciou sessao).
 * A mensagem e escrita para o UTILIZADOR e pode ser mostrada tal como esta.
 */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}