package mz.sigev.presentation;

import mz.sigev.domain.Utilizador;
import mz.sigev.service.AuthService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.concurrent.ExecutionException;

/** Ecra de inicio de sessao. A verificacao da palavra-passe corre fora da Event Dispatch Thread. */
public class LoginFrame extends JFrame {

    private final AuthService authService;
    private final Navegacao navegacao;

    private final JTextField campoUtilizador = new JTextField(20);
    private final JPasswordField campoPalavraPasse = new JPasswordField(20);
    private final JButton btnEntrar = new JButton("Entrar");
    private final JProgressBar barra = new JProgressBar();
    private final JLabel mensagem = new JLabel(" ", SwingConstants.CENTER);

    public LoginFrame(AuthService authService, Navegacao navegacao) {
        super("SIGEV - Iniciar sessao");
        this.authService = authService;
        this.navegacao = navegacao;

        construirInterface();

        btnEntrar.addActionListener(e -> iniciarSessao());   // ActionListener do botao
        getRootPane().setDefaultButton(btnEntrar);           // a tecla Enter carrega em "Entrar"

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(null);
    }

    private void construirInterface() {
        JLabel titulo = new JLabel("SIGEV", SwingConstants.CENTER);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 28f));
        JLabel subtitulo = new JLabel("Sistema Integrado de Gestao de Vendas", SwingConstants.CENTER);

        JPanel cabecalho = new JPanel(new GridLayout(2, 1));
        cabecalho.add(titulo);
        cabecalho.add(subtitulo);

        // Formulario: GridBagLayout alinha as etiquetas e os campos em colunas
        JPanel formulario = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0;
        c.gridy = 0;
        formulario.add(new JLabel("Utilizador:"), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        formulario.add(campoUtilizador, c);

        c.gridx = 0;
        c.gridy = 1;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0;
        formulario.add(new JLabel("Palavra-passe:"), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        formulario.add(campoPalavraPasse, c);

        mensagem.setForeground(new Color(180, 30, 30));      // vermelho escuro para erros
        barra.setIndeterminate(true);
        barra.setVisible(false);

        JPanel rodape = new JPanel(new GridLayout(3, 1, 0, 6));
        rodape.add(mensagem);
        rodape.add(barra);
        rodape.add(btnEntrar);

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        raiz.add(cabecalho, BorderLayout.NORTH);
        raiz.add(formulario, BorderLayout.CENTER);
        raiz.add(rodape, BorderLayout.SOUTH);
        setContentPane(raiz);
    }

    private void iniciarSessao() {
        // 1) Estamos na EDT: ler os campos e preparar a interface
        String nomeUtilizador = campoUtilizador.getText();
        String palavraPasse = new String(campoPalavraPasse.getPassword());   // JPasswordField devolve char[]
        mostrarErro(" ");
        definirOcupado(true);

        // 2) O trabalho demorado (base de dados + bcrypt) corre noutra thread
        new SwingWorker<Utilizador, Void>() {
            @Override
            protected Utilizador doInBackground() {
                return authService.iniciarSessao(nomeUtilizador, palavraPasse);   // NAO mexer em componentes Swing aqui
            }

            @Override
            protected void done() {                  // volta a correr na EDT
                try {
                    Utilizador utilizador = get();
                    campoPalavraPasse.setText("");
                    navegacao.mostrarDashboard(utilizador);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarErro("Operacao interrompida.");
                } catch (ExecutionException e) {
                    mostrarErro(MensagensErro.paraUtilizador(e.getCause()));
                    campoPalavraPasse.setText("");
                    campoPalavraPasse.requestFocusInWindow();
                } finally {
                    definirOcupado(false);
                }
            }
        }.execute();
    }

    /** Desactiva os campos e o botao enquanto a tarefa corre, para nao se carregar duas vezes. */
    private void definirOcupado(boolean ocupado) {
        campoUtilizador.setEnabled(!ocupado);
        campoPalavraPasse.setEnabled(!ocupado);
        btnEntrar.setEnabled(!ocupado);
        barra.setVisible(ocupado);
    }

    /** O HTML faz o texto quebrar linha em vez de alargar a janela. So se usa com texto nosso, nunca digitado pelo utilizador. */
    private void mostrarErro(String texto) {
        mensagem.setText("<html><body style='width:260px; text-align:center'>" + texto + "</body></html>");
    }
}