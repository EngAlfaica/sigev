package mz.sigev.presentation;

import mz.sigev.service.UtilizadorService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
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

/**
 * Configuracao inicial: so aparece numa instalacao nova (base de dados sem utilizadores).
 * Quem instala escolhe as credenciais do primeiro administrador: nada fica escrito no codigo
 * nem no repositorio.
 */
public class ConfiguracaoInicialFrame extends JFrame {

    private final UtilizadorService utilizadorService;
    private final Navegacao navegacao;

    private final JTextField campoUtilizador = new JTextField(20);
    private final JTextField campoNomeCompleto = new JTextField(20);
    private final JPasswordField campoPalavraPasse = new JPasswordField(20);
    private final JPasswordField campoConfirmacao = new JPasswordField(20);
    private final JButton btnCriar = new JButton("Criar administrador");
    private final JProgressBar barra = new JProgressBar();
    private final JLabel mensagem = new JLabel(" ", SwingConstants.CENTER);

    public ConfiguracaoInicialFrame(UtilizadorService utilizadorService, Navegacao navegacao) {
        super("SIGEV - Configuracao inicial");
        this.utilizadorService = utilizadorService;
        this.navegacao = navegacao;

        construirInterface();

        btnCriar.addActionListener(e -> criarAdministrador());
        getRootPane().setDefaultButton(btnCriar);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(null);
    }

    private void construirInterface() {
        JLabel titulo = new JLabel("Configuracao inicial", SwingConstants.CENTER);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 22f));
        JLabel explicacao = new JLabel(
                "<html><body style='width:320px; text-align:center'>"
              + "Este sistema ainda nao tem utilizadores. Crie o primeiro administrador."
              + "</body></html>", SwingConstants.CENTER);

        JPanel cabecalho = new JPanel(new GridLayout(2, 1, 0, 6));
        cabecalho.add(titulo);
        cabecalho.add(explicacao);

        JPanel formulario = new JPanel(new GridBagLayout());
        adicionarLinha(formulario, 0, "Utilizador:", campoUtilizador);
        adicionarLinha(formulario, 1, "Nome completo:", campoNomeCompleto);
        adicionarLinha(formulario, 2, "Palavra-passe:", campoPalavraPasse);
        adicionarLinha(formulario, 3, "Confirmar:", campoConfirmacao);

        // Texto de ajuda: apenas informa. Quem aplica as regras e o UtilizadorService.
        JLabel ajuda = new JLabel(
                "<html><body style='width:320px; color:gray'>"
              + "Utilizador: 3 a 50 caracteres, minusculas sem acentos, numeros, ponto, hifen ou sublinhado. "
              + "Palavra-passe: pelo menos 8 caracteres, com uma letra e um numero."
              + "</body></html>");

        JPanel centro = new JPanel(new BorderLayout(0, 8));
        centro.add(formulario, BorderLayout.CENTER);
        centro.add(ajuda, BorderLayout.SOUTH);

        mensagem.setForeground(new Color(180, 30, 30));
        barra.setIndeterminate(true);
        barra.setVisible(false);

        JPanel rodape = new JPanel(new GridLayout(3, 1, 0, 6));
        rodape.add(mensagem);
        rodape.add(barra);
        rodape.add(btnCriar);

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        raiz.add(cabecalho, BorderLayout.NORTH);
        raiz.add(centro, BorderLayout.CENTER);
        raiz.add(rodape, BorderLayout.SOUTH);
        setContentPane(raiz);
    }

    /** Acrescenta uma linha "etiqueta + campo" ao formulario. */
    private void adicionarLinha(JPanel formulario, int linha, String etiqueta, java.awt.Component campo) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = linha;

        c.gridx = 0;
        formulario.add(new JLabel(etiqueta), c);

        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        formulario.add(campo, c);
    }

    private void criarAdministrador() {
        String nomeUtilizador = campoUtilizador.getText();
        String nomeCompleto = campoNomeCompleto.getText();
        String palavraPasse = new String(campoPalavraPasse.getPassword());
        String confirmacao = new String(campoConfirmacao.getPassword());

        // Verificacao simples de formulario (nao e regra de negocio): as duas palavras-passe tem de coincidir
        if (!palavraPasse.equals(confirmacao)) {
            mostrarErro("As palavras-passe nao coincidem.");
            campoConfirmacao.setText("");
            campoConfirmacao.requestFocusInWindow();
            return;
        }

        mostrarErro(" ");
        definirOcupado(true);

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                utilizadorService.criarPrimeiroAdministrador(nomeUtilizador, nomeCompleto, palavraPasse);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();                           // se doInBackground lancou excepcao, e aqui que ela aparece
                    JOptionPane.showMessageDialog(ConfiguracaoInicialFrame.this,
                            "Administrador criado com sucesso.\nInicie sessao com as credenciais que definiu.",
                            "Configuracao concluida", JOptionPane.INFORMATION_MESSAGE);
                    navegacao.mostrarLogin();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarErro("Operacao interrompida.");
                } catch (ExecutionException e) {
                    mostrarErro(MensagensErro.paraUtilizador(e.getCause()));
                } finally {
                    definirOcupado(false);
                }
            }
        }.execute();
    }

    private void definirOcupado(boolean ocupado) {
        campoUtilizador.setEnabled(!ocupado);
        campoNomeCompleto.setEnabled(!ocupado);
        campoPalavraPasse.setEnabled(!ocupado);
        campoConfirmacao.setEnabled(!ocupado);
        btnCriar.setEnabled(!ocupado);
        barra.setVisible(ocupado);
    }

    private void mostrarErro(String texto) {
        mensagem.setText("<html><body style='width:320px; text-align:center'>" + texto + "</body></html>");
    }
}