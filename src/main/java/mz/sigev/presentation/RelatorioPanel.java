package mz.sigev.presentation;

import mz.sigev.domain.RelatorioVendas;
import mz.sigev.service.RelatorioService;
import mz.sigev.util.ExportadorCsv;
import mz.sigev.util.FormatoMoeda;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * Ecra do relatorio por datas: tres numeros em destaque (vendas, total, ticket medio) e a tabela dos
 * produtos mais vendidos do periodo. Pode exportar-se para CSV.
 * O administrador ve as vendas de todos; o vendedor so as suas (regra do RelatorioService).
 *
 * Esta classe so trata da interface. Toda a consulta e a gravacao do ficheiro correm fora da EDT,
 * atraves de Tarefa. Os campos so sao lidos e escritos na EDT.
 */
public class RelatorioPanel extends JPanel {

    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    private final RelatorioService servico;

    private final SeletorPeriodo seletor = new SeletorPeriodo(this::gerar);
    private final JButton btnExportar = new JButton("Exportar CSV");
    private final JLabel valorVendas = new JLabel("-");
    private final JLabel valorTotal = new JLabel("-");
    private final JLabel valorTicket = new JLabel("-");
    private final JLabel tituloTabela = new JLabel("Produtos mais vendidos");
    private final ProdutoVendidoTableModel modelo = new ProdutoVendidoTableModel();
    private final JTable tabela = new JTable(modelo);
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    private RelatorioVendas relatorioMostrado;      // o que se mostra: e o que se exporta
    private int numeroPedido;                       // identifica o pedido mais recente
    private int tarefasEmCurso;                     // para a barra de progresso

    public RelatorioPanel(RelatorioService servico) {
        super(new BorderLayout(0, 12));
        this.servico = servico;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        construirInterface();
        btnExportar.addActionListener(e -> exportar());
        btnExportar.setEnabled(false);
        gerar();
    }

    /** O painel de separadores chama isto ao mostrar este separador: os numeros ficam actuais. */
    public void recarregar() {
        gerar();
    }

    // ------------------------------------------------------------------

    private void construirInterface() {
        JPanel linhaPeriodo = new JPanel(new BorderLayout(8, 0));
        linhaPeriodo.add(seletor, BorderLayout.WEST);
        linhaPeriodo.add(btnExportar, BorderLayout.EAST);

        JPanel cartoes = new JPanel(new GridLayout(1, 3, 12, 0));
        cartoes.add(criarCartao("Vendas no periodo", valorVendas));
        cartoes.add(criarCartao("Total vendido", valorTotal));
        cartoes.add(criarCartao("Valor medio por venda", valorTicket));

        JPanel topo = new JPanel(new BorderLayout(0, 12));
        topo.add(linhaPeriodo, BorderLayout.NORTH);
        topo.add(cartoes, BorderLayout.CENTER);

        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_POSICAO).setPreferredWidth(40);
        tabela.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_CODIGO).setPreferredWidth(90);
        tabela.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_PRODUTO).setPreferredWidth(260);
        tabela.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_UNIDADES).setPreferredWidth(80);
        tabela.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_VALOR).setPreferredWidth(110);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                if (coluna == ProdutoVendidoTableModel.COL_POSICAO) {
                    setHorizontalAlignment(CENTER);
                } else if (coluna >= ProdutoVendidoTableModel.COL_UNIDADES) {
                    setHorizontalAlignment(RIGHT);
                } else {
                    setHorizontalAlignment(LEFT);
                }
                return c;
            }
        });

        tituloTabela.setFont(tituloTabela.getFont().deriveFont(Font.BOLD));
        JPanel centro = new JPanel(new BorderLayout(0, 6));
        centro.add(tituloTabela, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabela), BorderLayout.CENTER);

        barra.setIndeterminate(true);
        barra.setPreferredSize(new Dimension(140, 14));
        barra.setVisible(false);
        JPanel sul = new JPanel(new BorderLayout(8, 0));
        sul.add(mensagem, BorderLayout.CENTER);
        sul.add(barra, BorderLayout.EAST);

        add(topo, BorderLayout.NORTH);
        add(centro, BorderLayout.CENTER);
        add(sul, BorderLayout.SOUTH);
    }

    /** Um quadro com um titulo pequeno e um numero grande por baixo. */
    private static JPanel criarCartao(String titulo, JLabel valor) {
        JLabel etiqueta = new JLabel(titulo);
        etiqueta.setForeground(Color.GRAY);
        valor.setFont(valor.getFont().deriveFont(Font.BOLD, 22f));

        JPanel cartao = new JPanel(new BorderLayout(0, 4));
        cartao.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        cartao.add(etiqueta, BorderLayout.NORTH);
        cartao.add(valor, BorderLayout.CENTER);
        return cartao;
    }

    // ------------------------------------------------------------------
    // Gerar
    // ------------------------------------------------------------------

    private void gerar() {
        SeletorPeriodo.Periodo periodo = lerPeriodoOuMostrarErro();
        if (periodo == null) {
            return;
        }
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<RelatorioVendas>executar(
                () -> servico.gerar(periodo.desde(), periodo.ate()),                // EM SEGUNDO PLANO
                relatorio -> {                                                      // NA EDT
                    // Se entretanto se pediu outro periodo, esta resposta ja nao interessa
                    if (pedido == numeroPedido) {
                        aplicar(relatorio);
                    }
                },
                erro -> {
                    if (pedido == numeroPedido) {
                        mostrarErro(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    private SeletorPeriodo.Periodo lerPeriodoOuMostrarErro() {
        try {
            return seletor.ler();
        } catch (IllegalArgumentException e) {
            mostrarErro(e.getMessage());
            return null;
        }
    }

    private void aplicar(RelatorioVendas relatorio) {
        relatorioMostrado = relatorio;
        valorVendas.setText(String.valueOf(relatorio.quantidade()));
        valorTotal.setText(FormatoMoeda.formatar(relatorio.total()));
        valorTicket.setText(FormatoMoeda.formatar(relatorio.ticketMedio()));
        modelo.setProdutos(relatorio.maisVendidos());
        btnExportar.setEnabled(relatorio.quantidade() > 0);
        mensagem.setText(" ");

        String ambito = relatorio.apenasDoUtilizador() ? "   |   So as suas vendas" : "";
        tituloTabela.setText(relatorio.maisVendidos().isEmpty()
                ? "Sem vendas neste periodo." + ambito
                : "Produtos mais vendidos (ate " + RelatorioService.PRODUTOS_NO_RELATORIO
                        + ", por unidades)" + ambito);
    }

    // ------------------------------------------------------------------
    // Exportar
    // ------------------------------------------------------------------

    private void exportar() {
        RelatorioVendas relatorio = relatorioMostrado;
        if (relatorio == null || relatorio.quantidade() == 0) {
            return;
        }
        Path destino = DialogoExportacao.escolherDestino(this,
                "relatorio-vendas_" + relatorio.desde() + "_a_" + relatorio.ate() + ".csv");
        if (destino == null) {
            return;
        }

        iniciarTarefa();
        Tarefa.executarSemResultado(
                () -> {                                                             // EM SEGUNDO PLANO
                    try {
                        ExportadorCsv.exportarRelatorio(destino, relatorio);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                },
                () -> mostrarSucesso("Exportado para " + destino.getFileName() + "."),     // NA EDT
                erro -> mostrarErro("Nao foi possivel gravar o ficheiro: "
                        + DialogoExportacao.descreverFalha(erro)),
                this::terminarTarefa);
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    private void iniciarTarefa() {
        tarefasEmCurso++;
        barra.setVisible(true);
    }

    private void terminarTarefa() {
        tarefasEmCurso--;
        if (tarefasEmCurso == 0) {
            barra.setVisible(false);
        }
    }

    private void mostrarErro(String texto) {
        mensagem.setForeground(COR_ERRO);
        mensagem.setText(texto);
    }

    private void mostrarSucesso(String texto) {
        mensagem.setForeground(COR_SUCESSO);
        mensagem.setText(texto);
    }
}