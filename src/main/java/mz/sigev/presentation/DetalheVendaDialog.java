package mz.sigev.presentation;

import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
import mz.sigev.util.FormatoMoeda;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * O detalhe de uma venda do historico: o cabecalho (numero, data, vendedor, cliente, estado),
 * os itens vendidos e o total. So mostra dados: a venda ja vem carregada do RelatorioService.
 *
 * E um dialogo MODAL: enquanto esta aberto, o resto da janela nao responde. Fecha-se com o botao
 * Fechar ou com a tecla Esc.
 */
final class DetalheVendaDialog extends JDialog {

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Mostra o dialogo e so volta quando o utilizador o fechar.
     * @param resumo o cabecalho da lista (traz o nome do vendedor e do cliente)
     * @param venda  a venda completa, com os itens
     */
    static void mostrar(Component pai, VendaResumo resumo, Venda venda) {
        new DetalheVendaDialog(pai, resumo, venda).setVisible(true);
    }

    private DetalheVendaDialog(Component pai, VendaResumo resumo, Venda venda) {
        super(SwingUtilities.getWindowAncestor(pai), "Venda " + resumo.numeroVenda(),
                Dialog.ModalityType.APPLICATION_MODAL);

        // ---- Cabecalho ----
        JPanel cabecalho = new JPanel(new GridLayout(0, 2, 12, 4));
        acrescentarLinha(cabecalho, "Numero:", resumo.numeroVenda());
        acrescentarLinha(cabecalho, "Data:", resumo.dataVenda().format(DATA_HORA));
        acrescentarLinha(cabecalho, "Vendedor:", resumo.nomeVendedor());
        acrescentarLinha(cabecalho, "Cliente:", resumo.clienteParaMostrar());
        acrescentarLinha(cabecalho, "Estado:", venda.getEstado() == null ? "-" : venda.getEstado().name());

        // ---- Itens (reutiliza o modelo do carrinho: as colunas sao as mesmas) ----
        CarrinhoTableModel modelo = new CarrinhoTableModel();
        modelo.setItens(venda.getItens());
        JTable tabela = new JTable(modelo);
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(CarrinhoTableModel.COL_CODIGO).setPreferredWidth(80);
        tabela.getColumnModel().getColumn(CarrinhoTableModel.COL_PRODUTO).setPreferredWidth(220);
        tabela.getColumnModel().getColumn(CarrinhoTableModel.COL_PRECO).setPreferredWidth(100);
        tabela.getColumnModel().getColumn(CarrinhoTableModel.COL_QUANTIDADE).setPreferredWidth(50);
        tabela.getColumnModel().getColumn(CarrinhoTableModel.COL_SUBTOTAL).setPreferredWidth(110);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                setHorizontalAlignment(coluna >= CarrinhoTableModel.COL_PRECO ? RIGHT : LEFT);
                return c;
            }
        });

        // ---- Rodape: total e botao Fechar ----
        // O total GUARDADO na venda e a fonte da verdade; se faltar, soma-se os itens
        BigDecimal total = venda.getTotal() != null ? venda.getTotal() : venda.calcularTotal();
        JLabel etiquetaTotal = new JLabel("Total: " + FormatoMoeda.formatar(total), SwingConstants.RIGHT);
        etiquetaTotal.setFont(etiquetaTotal.getFont().deriveFont(Font.BOLD, 20f));

        JButton btnFechar = new JButton("Fechar");
        btnFechar.addActionListener(e -> dispose());

        JPanel rodape = new JPanel(new BorderLayout(12, 0));
        rodape.add(etiquetaTotal, BorderLayout.CENTER);
        rodape.add(btnFechar, BorderLayout.EAST);

        JPanel conteudo = new JPanel(new BorderLayout(0, 10));
        conteudo.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        conteudo.add(cabecalho, BorderLayout.NORTH);
        conteudo.add(new JScrollPane(tabela), BorderLayout.CENTER);
        conteudo.add(rodape, BorderLayout.SOUTH);
        setContentPane(conteudo);

        // Enter e Esc fecham o dialogo
        getRootPane().setDefaultButton(btnFechar);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        setMinimumSize(new Dimension(560, 380));
        setSize(680, 460);
        setLocationRelativeTo(pai);
    }

    /** Uma linha do cabecalho: o nome do campo a negrito e o valor ao lado. */
    private static void acrescentarLinha(JPanel painel, String nome, String valor) {
        JLabel etiqueta = new JLabel(nome);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD));
        painel.add(etiqueta);
        painel.add(new JLabel(valor));
    }
}