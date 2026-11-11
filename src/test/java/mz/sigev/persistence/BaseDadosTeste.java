package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Apoio aos testes de integracao: liga a sigev_test e limpa as tabelas. */
final class BaseDadosTeste {

    // sslmode=disable: a base de dados e local, nao precisa de encriptacao, e assim o driver nao
    //   negoceia SSL (que e o passo que costumava dar timeout nesta maquina).
    // connectTimeout e loginTimeout: tempos limite mais largos (30 s), porque em Windows abrir uma
    //   ligacao nova pode ser lento.
    private static final String URL_TESTE =
            "jdbc:postgresql://localhost:5432/sigev_test?sslmode=disable&connectTimeout=30&loginTimeout=30";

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