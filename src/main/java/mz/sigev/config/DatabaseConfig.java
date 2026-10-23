package mz.sigev.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Le a configuracao da base de dados.
 * Ordem de prioridade: variaveis de ambiente > ficheiro local > valor por omissao.
 * Assim a palavra-passe nunca fica escrita no codigo-fonte.
 */
public final class DatabaseConfig {

    private static final String FICHEIRO_LOCAL = "configuracao/application.properties";
    private static final String URL_POR_OMISSAO = "jdbc:postgresql://localhost:5432/sigev_db";

    private final String url;
    private final String user;
    private final String password;

    private DatabaseConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Carrega a configuracao. Lanca IllegalStateException se faltar utilizador ou palavra-passe. */
    public static DatabaseConfig carregar() {
        Properties props = new Properties();
        Path ficheiro = Path.of(FICHEIRO_LOCAL);

        if (Files.exists(ficheiro)) {
            try (InputStream in = Files.newInputStream(ficheiro)) {
                props.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Nao foi possivel ler o ficheiro " + FICHEIRO_LOCAL, e);
            }
        }

        String url = valor("SIGEV_DB_URL", props, "db.url", URL_POR_OMISSAO);
        String user = valor("SIGEV_DB_USER", props, "db.user", null);
        String password = valor("SIGEV_DB_PASSWORD", props, "db.password", null);

        if (user == null || password == null) {
            throw new IllegalStateException(
                "Configuracao da base de dados em falta.\n"
                + "Crie o ficheiro " + FICHEIRO_LOCAL + " (copie o .example)\n"
                + "ou defina as variaveis SIGEV_DB_USER e SIGEV_DB_PASSWORD.");
        }
        return new DatabaseConfig(url, user, password);
    }

    /** Devolve uma copia desta configuracao com outro URL (usado nos testes). */
    public DatabaseConfig comUrl(String novoUrl) {
        return new DatabaseConfig(novoUrl, user, password);
    }

    private static String valor(String variavelAmbiente, Properties props, String chave, String omissao) {
        String v = System.getenv(variavelAmbiente);
        if (v != null && !v.isBlank()) {
            return v.trim();
        }
        v = props.getProperty(chave);
        if (v != null && !v.isBlank()) {
            return v.trim();
        }
        return omissao;
    }

    public String getUrl() { return url; }
    public String getUser() { return user; }
    public String getPassword() { return password; }
}