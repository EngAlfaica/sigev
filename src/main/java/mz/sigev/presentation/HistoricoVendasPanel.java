package mz.sigev.presentation;

import mz.sigev.domain.VendaResumo;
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
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

/**
 * Ecra do historico de vendas: escolhe-se o periodo e a tabela mostra as vendas desse periodo.
 * O administrador ve as vendas de todos; o vendedor so as suas (regra do RelatorioService).
 * Pode exportar-se o que esta na tabela para CSV.
 *
 * Esta classe so trata da interface. Toda a consulta e a gravacao do ficheiro correm fora da EDT,
 * atraves de Tarefa. Os campos so sao lidos e escritos na EDT.
 */
public class HistoricoVendasPanel extends JPanel {

    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    private final RelatorioService servico;

    private final SeletorPeriodo seletor = new SeletorPeriodo(this::pesquisar);
    private final JButton btnExportar = new JButton("Exportar CSV");
    private final VendaResumoTableModel modelo = new VendaResumoTableModel();
    private final JTable tabela = new JTable(modelo);
    private final JLabel resumo = new JLabel(" ");
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    private List<VendaResumo> vendasMostradas = List.of();      // o que a tabela mostra: e o que se exporta
    private SeletorPeriodo.Periodo periodoMostrado;
    private int numeroPedido;                                   // identifica a pesquisa mais recente
    private int tarefasEmCurso;                                 // para a barra de progresso

    public HistoricoVendasPanel(RelatorioService servico) {
        super(new BorderLayout(0, 8));
        this.servico = servico;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        construirInterface();
        btnExportar.addActionListener(e -> exportar());
        btnExportar.setEnabled(false);
        pesquisar();
    }

    /** O painel de separadores chama isto ao mostrar este separador: as vendas novas aparecem. */
    public void recarregar() {
        pesquisar();
    }

    // ------------------------------------------------------------------
 
    private void construirInterface() {
        JPanel topo = new JPanel(new BorderLayout(8, 0));
        topo.add(seletor, BorderLayout.WEST);
        topo.add(btnExportar, BorderLayout.EAST);

        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_NUMERO).setPreferredWidth(110);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_DATA).setPreferredWidth(130);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_VENDEDOR).setPreferredWidth(150);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_CLIENTE).setPreferredWidth(200);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_TOTAL).setPreferredWidth(110);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                setHorizontalAlignment(coluna == VendaResumoTableModel.COL_TOTAL ? RIGHT : LEFT);
                return c;
            }
        });

        resumo.setFont(resumo.getFont().deriveFont(Font.BOLD));

        barra.setIndeterminate(true);
        barra.setPreferredSize(new Dimension(140, 14));
        barra.setVisible(false);
        JPanel linhaMensagem = new JPanel(new BorderLayout(8, 0));
        linhaMensagem.add(mensagem, BorderLayout.CENTER);
        linhaMensagem.add(barra, BorderLayout.EAST);

        JPanel sul = new JPanel(new BorderLayout(0, 4));
        sul.add(resumo, BorderLayout.NORTH);
        sul.add(linhaMensagem, BorderLayout.SOUTH);

        add(topo, BorderLayout.NORTH);
        add(new JScrollPane(tabela), BorderLayout.CENTER);
        add(sul, BorderLayout.SOUTH);
    }

    // ------------------------------------------------------------------
    // Pesquisar
    // ------------------------------------------------------------------

    private void pesquisar() {
        SeletorPeriodo.Periodo periodo = lerPeriodoOuMostrarErro();
        if (periodo == null) {
            return;
        }
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<List<VendaResumo>>executar(
                () -> servico.historico(periodo.desde(), periodo.ate()),            // EM SEGUNDO PLANO
                lista -> {                                                          // NA EDT
                    // Se entretanto se fez uma pesquisa mais recente, esta resposta ja nao interessa
                    if (pedido == numeroPedido) {
                        aplicar(lista, periodo);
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

    private void aplicar(List<VendaResumo> vendas, SeletorPeriodo.Periodo periodo) {
        vendasMostradas = vendas;
        periodoMostrado = periodo;
        modelo.setVendas(vendas);
        btnExportar.setEnabled(!vendas.isEmpty());
        mensagem.setText(" ");

        if (vendas.isEmpty()) {
            resumo.setText("Sem vendas neste periodo.");
            return;
        }
        BigDecimal soma = vendas.stream().map(VendaResumo::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        String ambito = servico.veApenasAsSuas() ? "   |   So as suas vendas" : "";
        resumo.setText(vendas.size() + (vendas.size() == 1 ? " venda" : " vendas")
                + "   |   Total: " + FormatoMoeda.formatar(soma) + ambito);
    }

    // ------------------------------------------------------------------
    // Exportar
    // ------------------------------------------------------------------

    private void exportar() {
        if (vendasMostradas.isEmpty() || periodoMostrado == null) {
            return;
        }
        Path destino = DialogoExportacao.escolherDestino(this,
                "historico-vendas_" + periodoMostrado.desde() + "_a_" + periodoMostrado.ate() + ".csv");
        if (destino == null) {
            return;
        }
        List<VendaResumo> dados = vendasMostradas;      // o que esta na tabela agora

        iniciarTarefa();
        Tarefa.executarSemResultado(
                () -> {                                                             // EM SEGUNDO PLANO
                    try {
                        ExportadorCsv.exportarHistorico(destino, dados);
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