package mz.sigev.persistence;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import mz.sigev.config.ConnectionFactory;

/** Verifica se a ligacao funciona e se o esquema foi criado. */
public class DatabaseHealthCheck {

    private final ConnectionFactory connectionFactory;

    public DatabaseHealthCheck(ConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    /** Devolve um texto com o resultado. Lanca SQLException se a ligacao falhar. */
    public String verificar() throws SQLException {
        String sqlVersao = "SELECT version()";
        String sqlTabelas = "SELECT COUNT(*) FROM information_schema.tables "
                          + "WHERE table_schema = 'public' AND table_type = 'BASE TABLE'";

        try (Connection con = connectionFactory.getConnection();
             Statement st = con.createStatement()) {

            String versao;
            int tabelas;

            try (ResultSet rs = st.executeQuery(sqlVersao)) {
                rs.next();
                versao = rs.getString(1);
            }
            try (ResultSet rs = st.executeQuery(sqlTabelas)) {
                rs.next();
                tabelas = rs.getInt(1);
            }

            String estado = (tabelas >= 7)
                    ? "Esquema OK (7 tabelas esperadas)."
                    : "ATENCAO: faltam tabelas. Execute database/schema.sql.";

            return "Ligacao estabelecida com sucesso!\n\n"
                 + "Servidor: " + versao + "\n"
                 + "Tabelas encontradas: " + tabelas + "\n"
                 + estado;
        }
    }
}