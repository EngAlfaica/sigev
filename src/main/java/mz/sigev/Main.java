package mz.sigev;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.config.DatabaseConfig;
import mz.sigev.persistence.DatabaseHealthCheck;
import mz.sigev.presentation.ConnectionTestFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        // Toda a criacao de componentes Swing acontece na Event Dispatch Thread
        SwingUtilities.invokeLater(() -> {
            try {
                DatabaseConfig config = DatabaseConfig.carregar();
                ConnectionFactory fabrica = new ConnectionFactory(config);
                DatabaseHealthCheck healthCheck = new DatabaseHealthCheck(fabrica);

                new ConnectionTestFrame(healthCheck, config.getUrl()).setVisible(true);
            } catch (IllegalStateException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(),
                        "Erro de configuracao", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}