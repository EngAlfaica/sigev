package mz.sigev.presentation;

import mz.sigev.domain.Produto;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Dialogo MODAL para registar uma entrada ou um ajuste de stock.
 * So RECOLHE dados e valida o FORMATO (e um numero inteiro?). Nao conhece servicos nem a base de dados:
 * devolve um Pedido, e quem o chamou (o StockPanel) e que o executa. As regras (motivo obrigatorio no
 * ajuste, limites, produto activo...) estao no StockService.
 */
class MovimentoStockDialog extends JDialog {

    enum Tipo { ENTRADA, AJUSTE }

    /** O que o utilizador preencheu. O motivo vai tal como foi escrito: o servico limpa-o e valida-o. */
    record Pedido(int quantidade, String motivo) { }

    /** Numero inteiro sem sinal, ate 9 digitos (cabe sempre num int). */
    private static final Pattern INTEIRO = Pattern.compile("\\d{1,9}");

    private final JTextField campoQuantidade = new JTextField(12);
    private final JTextField campoMotivo = new JTextField(26);
    private final JLabel erro = new JLabel(" ");
    private Pedido resultado;                    // fica null se o utilizador cancelar

    private MovimentoStockDialog(Window dono, Tipo tipo, Produto produto) {
        super(dono, tipo == Tipo.ENTRADA ? "Registar entrada" : "Ajustar stock",
                Dialog.ModalityType.APPLICATION_MODAL);
        boolean entrada = tipo == Tipo.ENTRADA;

        JLabel nome = new JLabel(produto.getNome());
        nome.setFont(nome.getFont().deriveFont(Font.BOLD, 15f));
        JLabel stock = new JLabel("Stock apresentado: " + produto.getQuantidadeStock());
        stock.setForeground(Color.GRAY);

        JPanel cabecalho = new JPanel(new GridLayout(2, 1, 0, 2));
        cabecalho.add(nome);
        cabecalho.add(stock);

        JPanel formulario = new JPanel(new GridBagLayout());
        adicionarLinha(formulario, 0, entrada ? "Quantidade a acrescentar:" : "Quantidade contada:", campoQuantidade);
        adicionarLinha(formulario, 1, entrada ? "Motivo (opcional):" : "Motivo (obrigatorio):", campoMotivo);
        if (!entrada) {
            campoQuantidade.setText(String.valueOf(produto.getQuantidadeStock()));   // parte do valor actual
            campoQuantidade.selectAll();
        }

        erro.setForeground(new Color(180, 30, 30));

        JButton btnOk = new JButton("OK");
        JButton btnCancelar = new JButton("Cancelar");
        btnOk.addActionListener(e -> aceitar());
        btnCancelar.addActionListener(e -> dispose());
        JPanel botoes = new JPanel(new GridLayout(1, 2, 8, 0));
        botoes.add(btnOk);
        botoes.add(btnCancelar);

        JPanel sul = new JPanel(new BorderLayout(0, 8));
        sul.add(erro, BorderLayout.NORTH);
        sul.add(botoes, BorderLayout.CENTER);

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        raiz.add(cabecalho, BorderLayout.NORTH);
        raiz.add(formulario, BorderLayout.CENTER);
        raiz.add(sul, BorderLayout.SOUTH);
        setContentPane(raiz);

        getRootPane().setDefaultButton(btnOk);                       // Enter = OK
        // Esc = Cancelar: um "key binding" que vale em qualquer parte da janela do dialogo
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        setResizable(false);
        pack();
    }

    /**
     * Abre o dialogo e ESPERA que o utilizador o feche (e isso que "modal" quer dizer: o setVisible(true)
     * so volta quando o dialogo fecha, e a janela por baixo nao responde entretanto).
     * @return o que foi preenchido, ou vazio se o utilizador cancelou
     */
    static Optional<Pedido> pedir(Component pai, Tipo tipo, Produto produto) {
        Window dono = SwingUtilities.getWindowAncestor(pai);
        MovimentoStockDialog dialogo = new MovimentoStockDialog(dono, tipo, produto);
        dialogo.setLocationRelativeTo(dono);
        dialogo.setVisible(true);
        return Optional.ofNullable(dialogo.resultado);
    }

    private void aceitar() {
        String texto = campoQuantidade.getText().trim();
        if (!INTEIRO.matcher(texto).matches()) {
            erro.setText("A quantidade tem de ser um numero inteiro (0 ou mais).");
            campoQuantidade.requestFocusInWindow();
            return;
        }
        resultado = new Pedido(Integer.parseInt(texto), campoMotivo.getText());
        dispose();
    }

    private void adicionarLinha(JPanel formulario, int linha, String etiqueta, Component campo) {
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
}