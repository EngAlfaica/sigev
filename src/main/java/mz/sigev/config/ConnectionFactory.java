package mz.sigev.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Cria ligacoes JDBC. Os repositorios receberao esta fabrica no construtor. */
public class ConnectionFactory {

    private final DatabaseConfig config;

    public ConnectionFactory(DatabaseConfig config) {
        this.config = config;
    }

    /** Devolve uma NOVA ligacao. Quem a pedir e responsavel por a fechar (try-with-resources). */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(config.getUrl(), config.getUser(), config.getPassword());
    }
}