package mz.sigev.persistence;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.config.DatabaseConfig;

/** Apoio aos testes de integracao: liga a sigev_test e limpa as tabelas. */
final class BaseDadosTeste {

    // Tempos limite mais largos (30 s): em Windows, abrir uma ligacao nova pode ser lento
    private static final String URL_TESTE =
            "jdbc:postgresql://localhost:5432/sigev_test?connectTimeout=30&loginTimeout=30";

    private BaseDadosTeste() { }

    static ConnectionFactory fabrica() {
        return new ConnectionFactory(DatabaseConfig.carregar().comUrl(URL_TESTE));
    }

    /** Apaga TODOS os dados da base de teste. O URL esta fixo: nunca toca na sigev_db. */
    static void limpar(ConnectionFactory fabrica) throws SQLException {
        try (Connection con = fabrica.getConnection();
             Statement st = con.createStatement()) {
            st.execute("TRUNCATE itens_venda, movimentos_stock, vendas, produtos, "
                     + "categorias, clientes, utilizadores RESTART IDENTITY CASCADE");
        }
    }
}