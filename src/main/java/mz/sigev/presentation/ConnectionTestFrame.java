package mz.sigev.presentation;

import mz.sigev.persistence.DatabaseHealthCheck;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.util.concurrent.ExecutionException;

/** Janela inicial: testa a ligacao a base de dados sem bloquear a interface. */
public class ConnectionTestFrame extends JFrame {

    private final DatabaseHealthCheck healthCheck;
    private final String url;

    private final JButton btnTestar = new JButton("Testar ligacao");
    private final JProgressBar barra = new JProgressBar();
    private final JTextArea areaResultado = new JTextArea(10, 45);

    public ConnectionTestFrame(DatabaseHealthCheck healthCheck, String url) {
        super("SIGEV - Teste de ligacao a base de dados");
        this.healthCheck = healthCheck;
        this.url = url;

        construirInterface();
        btnTestar.addActionListener(e -> testarLigacao());   // ActionListener do botao

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        pack();
        setLocationRelativeTo(null);
    }

    private void construirInterface() {
        JPanel raiz = new JPanel(new BorderLayout(8, 8));
        raiz.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel norte = new JPanel(new BorderLayout(8, 8));
        norte.add(new JLabel("URL: " + url), BorderLayout.CENTER);
        norte.add(btnTestar, BorderLayout.EAST);

        barra.setIndeterminate(true);
        barra.setVisible(false);

        areaResultado.setEditable(false);
        areaResultado.setLineWrap(true);
        areaResultado.setWrapStyleWord(true);

        raiz.add(norte, BorderLayout.NORTH);
        raiz.add(new JScrollPane(areaResultado), BorderLayout.CENTER);
        raiz.add(barra, BorderLayout.SOUTH);
        setContentPane(raiz);
    }

    private void testarLigacao() {
        // 1) Estamos na EDT: preparar a interface
        btnTestar.setEnabled(false);
        barra.setVisible(true);
        areaResultado.setText("A ligar a base de dados...");

        // 2) O trabalho demorado corre noutra thread
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return healthCheck.verificar();   // NAO mexer em componentes Swing aqui
            }

            @Override
            protected void done() {               // volta a correr na EDT
                try {
                    areaResultado.setText(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    areaResultado.setText("Operacao interrompida.");
                } catch (ExecutionException e) {
                    areaResultado.setText("Falha na ligacao:\n" + e.getCause().getMessage());
                } finally {
                    barra.setVisible(false);
                    btnTestar.setEnabled(true);
                }
            }
        }.execute();
    }
}