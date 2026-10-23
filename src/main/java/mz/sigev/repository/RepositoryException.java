package mz.sigev.repository;

/** Erro generico de persistencia. Guarda sempre a causa original, sem a esconder. */
public class RepositoryException extends RuntimeException {

    public RepositoryException(String mensagem) {
        super(mensagem);
    }

    public RepositoryException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}