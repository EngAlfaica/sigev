package mz.sigev.persistence;

import java.sql.SQLException;

import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.RepositoryException;

/** Converte SQLException (JDBC) em excepcoes da camada de repositorio. */
final class TradutorErros {

    /** Codigo SQLState do PostgreSQL para violacao de UNIQUE. */
    private static final String VIOLACAO_UNICIDADE = "23505";

    private TradutorErros() { }

    static RepositoryException traduzir(String mensagem, SQLException e) {
        if (VIOLACAO_UNICIDADE.equals(e.getSQLState())) {
            return new DuplicadoException(mensagem + ": valor duplicado.", e);
        }
        return new RepositoryException(mensagem, e);
    }
}