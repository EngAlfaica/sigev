package mz.sigev.repository;

/** Violacao de unicidade (ex.: codigo de produto ou nome de categoria ja existente). */
public class DuplicadoException extends RepositoryException {

    public DuplicadoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}