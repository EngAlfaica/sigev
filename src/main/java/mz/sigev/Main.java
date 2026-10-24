package mz.sigev;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.config.DatabaseConfig;
import mz.sigev.persistence.UtilizadorRepositoryJDBC;
import mz.sigev.presentation.Aplicacao;
import mz.sigev.repository.UtilizadorRepository;
import mz.sigev.security.BCryptPasswordHasher;
import mz.sigev.security.PasswordHasher;
import mz.sigev.service.AuthService;
import mz.sigev.service.Sessao;
import mz.sigev.service.UtilizadorService;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Ponto de entrada. Monta as pecas, uma dentro da outra, passando cada dependencia pelo construtor:
 * configuracao -> fabrica de ligacoes -> repositorio -> servicos -> aplicacao (janelas).
 */
public class Main {

    public static void main(String[] args) {
        try {
            DatabaseConfig config = DatabaseConfig.carregar();
            ConnectionFactory fabrica = new ConnectionFactory(config);

            // Repositorio: o tipo da variavel e a INTERFACE, so aqui se escolhe a implementacao JDBC
            UtilizadorRepository utilizadores = new UtilizadorRepositoryJDBC(fabrica);
            PasswordHasher hasher = new BCryptPasswordHasher();
            Sessao sessao = new Sessao();

            AuthService authService = new AuthService(utilizadores, hasher, sessao);
            UtilizadorService utilizadorService = new UtilizadorService(utilizadores, hasher, sessao);
            Aplicacao aplicacao = new Aplicacao(authService, utilizadorService);

            // Toda a criacao de componentes Swing acontece na Event Dispatch Thread
            SwingUtilities.invokeLater(() -> {
                usarAspectoDoSistema();
                aplicacao.arrancar();
            });
        } catch (IllegalStateException e) {
            // Falta o ficheiro de configuracao (ou o utilizador/palavra-passe da base de dados)
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, e.getMessage(),
                    "Erro de configuracao", JOptionPane.ERROR_MESSAGE));
        }
    }

    /** Usa o aspecto nativo do Windows em vez do aspecto Java por omissao. Se falhar, fica o por omissao. */
    private static void usarAspectoDoSistema() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // Sem problema: a aplicacao funciona com o aspecto por omissao
        }
    }
}