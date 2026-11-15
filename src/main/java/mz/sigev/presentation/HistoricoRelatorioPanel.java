package mz.sigev.presentation;

import mz.sigev.domain.RelatorioVendas;
import mz.sigev.domain.Venda;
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
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Ecra unico de historico de vendas e relatorio por datas: escolhe-se o periodo e o ecra mostra os
 * numeros do periodo, a lista das vendas e os produtos mais vendidos. Pode exportar-se cada parte para CSV.
 * Com duplo clique numa venda (ou com o botao "Ver detalhes da venda") abre-se o detalhe, com os itens.
 * O administrador ve as vendas de todos; o vendedor so as suas (regra do RelatorioService).
 *
 * A pesquisa corre num SwingWorker proprio (Carregamento), em duas etapas: 1) o resumo e os mais
 * vendidos, 2) a lista de vendas. A barra mostra a etapa e o botao Cancelar interrompe a pesquisa.
 *
 * Os resultados so aparecem quando as DUAS etapas terminam: se a pesquisa for cancelada ou falhar,
 * o ecra continua a mostrar a pesquisa anterior, completa e coerente.
 *
 * Todos os campos so sao lidos e escritos na EDT (o worker so devolve dados e nao toca na janela).
 */
public class HistoricoRelatorioPanel extends JPanel {

    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);
    private static final Color COR_NEUTRA = new Color(90, 90, 90);

    private final RelatorioService servico;

    // Periodo, detalhe e exportacoes
    private final SeletorPeriodo seletor = new SeletorPeriodo(this::pesquisar);
    private final JButton btnDetalhes = new JButton("Ver detalhes da venda");
    private final JButton btnExportarVendas = new JButton("Exportar vendas (CSV)");
    private final JButton btnExportarRelatorio = new JButton("Exportar relatorio (CSV)");

    // Numeros em destaque
    private final JLabel valorVendas = new JLabel("-");
    private final JLabel valorTotal = new JLabel("-");
    private final JLabel valorTicket = new JLabel("-");

    // Vendas (esquerda) e produtos mais vendidos (direita)
    private final VendaResumoTableModel modeloVendas = new VendaResumoTableModel();
    private final JTable tabelaVendas = new JTable(modeloVendas);
    private final JLabel tituloVendas = new JLabel("Vendas do periodo");
    private final ProdutoVendidoTableModel modeloProdutos = new ProdutoVendidoTableModel();
    private final JTable tabelaProdutos = new JTable(modeloProdutos);
    private final JLabel tituloProdutos = new JLabel("Produtos mais vendidos");

    // Estado da pesquisa
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();
    private final JButton btnCancelar = new JButton("Cancelar");

    // O que esta no ecra: so muda quando uma pesquisa termina POR INTEIRO
    private RelatorioVendas relatorioMostrado;
    private List<VendaResumo> vendasMostradas = List.of();
    private SeletorPeriodo.Periodo periodoMostrado;

    private Carregamento carregamentoActual;     // a pesquisa mais recente
    private int numeroPedido;                    // identifica a pesquisa mais recente
    private boolean exportando;                  // true enquanto um CSV esta a ser gravado
    private boolean aCarregarDetalhe;            // true enquanto o detalhe de uma venda e carregado

    /** O resultado de uma pesquisa completa. */
    private record Resultado(RelatorioVendas relatorio, List<VendaResumo> vendas) { }

    /** Um aviso de progresso do worker para a barra. */
    private record Progresso(int percentagem, String texto) { }

    /** Grava um ficheiro (pode lancar IOException). */
    private interface Gravacao {
        void executar() throws IOException;
    }

    public HistoricoRelatorioPanel(RelatorioService servico) {
        super(new BorderLayout(0, 10));
        this.servico = servico;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        construirInterface();
        ligarEventos();
        btnCancelar.setEnabled(false);
        actualizarBotoesExportar();
        actualizarBotaoDetalhes();
        pesquisar();
    }

    /** O painel de separadores chama isto ao mostrar este separador: os numeros ficam actuais. */
    public void recarregar() {
        if (pesquisaEmCurso()) {
            return;                              // ja ha uma pesquisa a correr: nao a interromper
        }
        pesquisar();
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface() {
        // ---- Topo: periodo e os tres numeros ----
        JPanel cartoes = new JPanel(new GridLayout(1, 3, 12, 0));
        cartoes.add(criarCartao("Vendas no periodo", valorVendas));
        cartoes.add(criarCartao("Total vendido", valorTotal));
        cartoes.add(criarCartao("Valor medio por venda", valorTicket));

        JPanel topo = new JPanel(new BorderLayout(0, 10));
        topo.add(seletor, BorderLayout.NORTH);
        topo.add(cartoes, BorderLayout.CENTER);

        // ---- Esquerda: vendas ----
        configurarTabela(tabelaVendas);
        tabelaVendas.setToolTipText("Duplo clique para ver os itens da venda");
        tabelaVendas.getColumnModel().getColumn(VendaResumoTableModel.COL_NUMERO).setPreferredWidth(90);
        tabelaVendas.getColumnModel().getColumn(VendaResumoTableModel.COL_DATA).setPreferredWidth(120);
        tabelaVendas.getColumnModel().getColumn(VendaResumoTableModel.COL_VENDEDOR).setPreferredWidth(110);
        tabelaVendas.getColumnModel().getColumn(VendaResumoTableModel.COL_CLIENTE).setPreferredWidth(140);
        tabelaVendas.getColumnModel().getColumn(VendaResumoTableModel.COL_TOTAL).setPreferredWidth(100);
        tabelaVendas.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                setHorizontalAlignment(coluna == VendaResumoTableModel.COL_TOTAL ? RIGHT : LEFT);
                return c;
            }
        });

        tituloVendas.setFont(tituloVendas.getFont().deriveFont(Font.BOLD));
        JPanel esquerda = new JPanel(new BorderLayout(0, 6));
        esquerda.add(tituloVendas, BorderLayout.NORTH);
        esquerda.add(new JScrollPane(tabelaVendas), BorderLayout.CENTER);

        // ---- Direita: produtos mais vendidos ----
        configurarTabela(tabelaProdutos);
        tabelaProdutos.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_POSICAO).setPreferredWidth(30);
        tabelaProdutos.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_CODIGO).setPreferredWidth(70);
        tabelaProdutos.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_PRODUTO).setPreferredWidth(160);
        tabelaProdutos.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_UNIDADES).setPreferredWidth(70);
        tabelaProdutos.getColumnModel().getColumn(ProdutoVendidoTableModel.COL_VALOR).setPreferredWidth(100);
        tabelaProdutos.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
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

        tituloProdutos.setFont(tituloProdutos.getFont().deriveFont(Font.BOLD));
        JPanel direita = new JPanel(new BorderLayout(0, 6));
        direita.add(tituloProdutos, BorderLayout.NORTH);
        direita.add(new JScrollPane(tabelaProdutos), BorderLayout.CENTER);

        // ---- Juntar: JSplitPane com uma divisoria que se arrasta ----
        JSplitPane divisao = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, esquerda, direita);
        divisao.setResizeWeight(0.6);
        divisao.setContinuousLayout(true);

        // ---- Fundo: detalhe, exportacoes, barra de progresso, Cancelar e mensagem ----
        barra.setStringPainted(true);
        barra.setPreferredSize(new Dimension(240, 20));
        barra.setVisible(false);

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        botoes.add(btnDetalhes);
        botoes.add(btnExportarVendas);
        botoes.add(btnExportarRelatorio);

        JPanel progresso = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        progresso.add(barra);
        progresso.add(btnCancelar);

        JPanel linhaBotoes = new JPanel(new BorderLayout(8, 0));
        linhaBotoes.add(botoes, BorderLayout.WEST);
        linhaBotoes.add(progresso, BorderLayout.EAST);

        JPanel sul = new JPanel(new BorderLayout(0, 6));
        sul.add(linhaBotoes, BorderLayout.NORTH);
        sul.add(mensagem, BorderLayout.CENTER);

        add(topo, BorderLayout.NORTH);
        add(divisao, BorderLayout.CENTER);
        add(sul, BorderLayout.SOUTH);
    }

    private void ligarEventos() {
        btnDetalhes.addActionListener(e -> abrirDetalhe());
        btnExportarVendas.addActionListener(e -> exportarVendas());
        btnExportarRelatorio.addActionListener(e -> exportarRelatorio());
        btnCancelar.addActionListener(e -> cancelar());

        // ListSelectionListener: o botao de detalhe so se activa quando ha uma venda seleccionada
        tabelaVendas.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarBotaoDetalhes();
            }
        });

        // MouseListener: duplo clique numa venda abre o detalhe
        tabelaVendas.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    abrirDetalhe();
                }
            }
        });
    }

    private static void configurarTabela(JTable tabela) {
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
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
    // Pesquisar (SwingWorker com progresso e cancelamento)
    // ------------------------------------------------------------------

    /**
     * O trabalho em segundo plano. Corre as duas consultas por etapas, avisa a barra entre elas e
     * verifica o cancelamento antes de cada etapa. Devolve os dados: quem os mostra e o done(), na EDT.
     */
    private final class Carregamento extends SwingWorker<Resultado, Progresso> {

        private final int pedido;
        private final SeletorPeriodo.Periodo periodo;

        Carregamento(int pedido, SeletorPeriodo.Periodo periodo) {
            this.pedido = pedido;
            this.periodo = periodo;
        }

        @Override
        protected Resultado doInBackground() {
            // EM SEGUNDO PLANO: nao pode mexer em componentes Swing
            RelatorioVendas relatorio = servico.gerar(periodo.desde(), periodo.ate());     // etapa 1
            if (isCancelled()) {
                return null;
            }
            publish(new Progresso(50, "A listar as vendas (2 de 2)..."));
            List<VendaResumo> vendas = servico.historico(periodo.desde(), periodo.ate());  // etapa 2
            return new Resultado(relatorio, vendas);
        }

        @Override
        protected void process(List<Progresso> avisos) {                                     // NA EDT
            if (pedido != numeroPedido || isCancelled()) {
                return;
            }
            Progresso ultimo = avisos.get(avisos.size() - 1);
            barra.setIndeterminate(false);
            barra.setValue(ultimo.percentagem());
            barra.setString(ultimo.texto());
        }

        @Override
        protected void done() {                                                              // NA EDT
            if (pedido != numeroPedido) {
                return;          // ja ha uma pesquisa mais recente: e ela que trata da interface
            }
            terminarPesquisa();
            if (isCancelled()) {
                mostrarNeutro("Pesquisa cancelada. O ecra continua com os dados da pesquisa anterior.");
                return;
            }
            try {
                aplicar(get(), periodo);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                mostrarErro(MensagensErro.paraUtilizador(e.getCause()));
            }
        }
    }

    private void pesquisar() {
        SeletorPeriodo.Periodo periodo = lerPeriodoOuMostrarErro();
        if (periodo == null) {
            return;
        }
        if (carregamentoActual != null) {
            carregamentoActual.cancel(true);     // se ainda corre, deixa de interessar
        }
        int pedido = ++numeroPedido;
        carregamentoActual = new Carregamento(pedido, periodo);
        comecarPesquisa();
        carregamentoActual.execute();
    }

    private void cancelar() {
        if (pesquisaEmCurso()) {
            carregamentoActual.cancel(true);     // o done() mostra a mensagem e esconde a barra
        }
    }

    private boolean pesquisaEmCurso() {
        return carregamentoActual != null && !carregamentoActual.isDone();
    }

    private SeletorPeriodo.Periodo lerPeriodoOuMostrarErro() {
        try {
            return seletor.ler();
        } catch (IllegalArgumentException e) {
            mostrarErro(e.getMessage());
            return null;
        }
    }

    private void comecarPesquisa() {
        mensagem.setText(" ");
        barra.setIndeterminate(true);            // ate a 1.a etapa acabar nao se sabe quanto falta
        barra.setString("A calcular o resumo (1 de 2)...");
        barra.setVisible(true);
        btnCancelar.setEnabled(true);
    }

    private void terminarPesquisa() {
        barra.setVisible(false);
        btnCancelar.setEnabled(false);
    }

    /** Mostra o resultado de uma pesquisa completa. So se chama quando as duas etapas terminaram. */
    private void aplicar(Resultado resultado, SeletorPeriodo.Periodo periodo) {
        RelatorioVendas relatorio = resultado.relatorio();
        List<VendaResumo> vendas = resultado.vendas();

        relatorioMostrado = relatorio;
        vendasMostradas = vendas;
        periodoMostrado = periodo;

        valorVendas.setText(String.valueOf(relatorio.quantidade()));
        valorTotal.setText(FormatoMoeda.formatar(relatorio.total()));
        valorTicket.setText(FormatoMoeda.formatar(relatorio.ticketMedio()));

        modeloVendas.setVendas(vendas);
        modeloProdutos.setProdutos(relatorio.maisVendidos());

        String ambito = relatorio.apenasDoUtilizador() ? "   |   So as suas vendas" : "";
        tituloVendas.setText((vendas.isEmpty()
                ? "Sem vendas neste periodo"
                : "Vendas do periodo (" + vendas.size() + ")") + ambito);
        tituloProdutos.setText(relatorio.maisVendidos().isEmpty()
                ? "Sem produtos vendidos neste periodo"
                : "Produtos mais vendidos (ate " + RelatorioService.PRODUTOS_NO_RELATORIO + ", por unidades)");

        mensagem.setText(" ");
        actualizarBotoesExportar();
        actualizarBotaoDetalhes();
    }

    // ------------------------------------------------------------------
    // Detalhe de uma venda
    // ------------------------------------------------------------------

    /** Carrega a venda seleccionada (com os itens) fora da EDT e abre o dialogo de detalhe. */
    private void abrirDetalhe() {
        int linha = tabelaVendas.getSelectedRow();
        if (aCarregarDetalhe || linha < 0) {
            return;
        }
        VendaResumo resumo = modeloVendas.getVenda(linha);

        aCarregarDetalhe = true;
        actualizarBotaoDetalhes();
        mostrarNeutro("A carregar a venda " + resumo.numeroVenda() + "...");

        Tarefa.<Venda>executar(
                () -> servico.obterVenda(resumo.id()),                              // EM SEGUNDO PLANO
                venda -> {                                                          // NA EDT
                    mensagem.setText(" ");
                    DetalheVendaDialog.mostrar(this, resumo, venda);                // modal: so volta ao fechar
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                () -> {
                    aCarregarDetalhe = false;
                    actualizarBotaoDetalhes();
                });
    }

    private void actualizarBotaoDetalhes() {
        btnDetalhes.setEnabled(!aCarregarDetalhe && tabelaVendas.getSelectedRow() >= 0);
    }

    // ------------------------------------------------------------------
    // Exportar
    // ------------------------------------------------------------------

    private void exportarVendas() {
        if (exportando || vendasMostradas.isEmpty() || periodoMostrado == null) {
            return;
        }
        Path destino = DialogoExportacao.escolherDestino(this,
                "historico-vendas_" + periodoMostrado.desde() + "_a_" + periodoMostrado.ate() + ".csv");
        if (destino == null) {
            return;
        }
        List<VendaResumo> dados = vendasMostradas;
        gravar(() -> ExportadorCsv.exportarHistorico(destino, dados), destino);
    }

    private void exportarRelatorio() {
        RelatorioVendas relatorio = relatorioMostrado;
        if (exportando || relatorio == null || relatorio.quantidade() == 0) {
            return;
        }
        Path destino = DialogoExportacao.escolherDestino(this,
                "relatorio-vendas_" + relatorio.desde() + "_a_" + relatorio.ate() + ".csv");
        if (destino == null) {
            return;
        }
        gravar(() -> ExportadorCsv.exportarRelatorio(destino, relatorio), destino);
    }

    /** Grava o ficheiro fora da EDT. Enquanto grava, os botoes de exportar ficam desactivados. */
    private void gravar(Gravacao gravacao, Path destino) {
        exportando = true;
        actualizarBotoesExportar();
        mostrarNeutro("A gravar " + destino.getFileName() + "...");

        Tarefa.executarSemResultado(
                () -> {                                                             // EM SEGUNDO PLANO
                    try {
                        gravacao.executar();
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                },
                () -> mostrarSucesso("Exportado para " + destino.getFileName() + "."),     // NA EDT
                erro -> mostrarErro("Nao foi possivel gravar o ficheiro: "
                        + DialogoExportacao.descreverFalha(erro)),
                () -> {
                    exportando = false;
                    actualizarBotoesExportar();
                });
    }

    private void actualizarBotoesExportar() {
        btnExportarVendas.setEnabled(!exportando && !vendasMostradas.isEmpty());
        btnExportarRelatorio.setEnabled(!exportando && relatorioMostrado != null
                && relatorioMostrado.quantidade() > 0);
    }

    // ------------------------------------------------------------------
    // Mensagens
    // ------------------------------------------------------------------

    private void mostrarErro(String texto) {
        mensagem.setForeground(COR_ERRO);
        mensagem.setText(texto);
    }

    private void mostrarSucesso(String texto) {
        mensagem.setForeground(COR_SUCESSO);
        mensagem.setText(texto);
    }

    private void mostrarNeutro(String texto) {
        mensagem.setForeground(COR_NEUTRA);
        mensagem.setText(texto);
    }
}