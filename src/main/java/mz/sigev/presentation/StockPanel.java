package mz.sigev.presentation;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;

import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.Produto;
import mz.sigev.domain.Utilizador;
import mz.sigev.service.ProdutoService;
import mz.sigev.service.StockService;
import mz.sigev.service.UtilizadorService;

/**
 * Gestao do stock (so para administradores): a esquerda escolhe-se o produto, a direita ve-se o
 * historico dos seus movimentos e registam-se entradas e ajustes.
 *
 * Esta classe so trata da interface. As REGRAS (so administradores, motivo obrigatorio no ajuste,
 * limites, produto activo) estao no StockService; a TRANSACCAO (stock + movimento, com a linha
 * bloqueada) esta no repositorio. Todo o acesso aos servicos corre fora da EDT, atraves de Tarefa.
 *
 * Todos os campos desta classe sao lidos e escritos APENAS na EDT.
 */
public class StockPanel extends JPanel {

    private static final int ATRASO_PESQUISA_MS = 300;
    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    private final StockService stockServico;
    private final ProdutoService produtoServico;
    private final UtilizadorService utilizadorServico;

    // Produtos (esquerda)
    private final ProdutoTableModel modeloProdutos = new ProdutoTableModel();
    private final JTable tabelaProdutos = new JTable(modeloProdutos);
    private final JTextField campoPesquisa = new JTextField(18);

    // Historico (direita)
    private final MovimentoStockTableModel modeloHistorico = new MovimentoStockTableModel();
    private final JTable tabelaHistorico = new JTable(modeloHistorico);
    private final JLabel tituloHistorico = new JLabel(" ");
    private final JButton btnEntrada = new JButton("Registar entrada...");
    private final JButton btnAjuste = new JButton("Ajustar stock...");

    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    /** Espera 300 ms depois da ultima tecla antes de pesquisar (uma so consulta por pausa). */
    private final Timer temporizadorPesquisa = new Timer(ATRASO_PESQUISA_MS, e -> carregarProdutos());

    private Long produtoSeleccionadoId;      // null = nenhum produto escolhido
    private boolean aActualizarSeleccao;     // true quando e o CODIGO (e nao o utilizador) a mexer na seleccao
    private boolean operacaoEmCurso;         // true enquanto se regista um movimento
    private int numeroPedidoProdutos;        // identifica a pesquisa de produtos mais recente
    private int numeroPedidoHistorico;       // identifica a consulta do historico mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public StockPanel(StockService stockServico, ProdutoService produtoServico,
                      UtilizadorService utilizadorServico) {
        super(new BorderLayout(0, 8));
        this.stockServico = stockServico;
        this.produtoServico = produtoServico;
        this.utilizadorServico = utilizadorServico;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        temporizadorPesquisa.setRepeats(false);
        construirInterface();
        ligarEventos();
        actualizarTitulo();
        actualizarBotoes();
        recarregar();
    }

    /** O painel de separadores chama isto ao mostrar este separador: stock e nomes ficam actuais. */
    public void recarregar() {
        carregarUtilizadores();
        carregarProdutos();
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface() {
        // ---- Esquerda: produtos (so codigo, nome, stock e minimo) ----
        tabelaProdutos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaProdutos.getTableHeader().setReorderingAllowed(false);
        tabelaProdutos.setFillsViewportHeight(true);
        tabelaProdutos.setRowHeight(24);
        esconderColunasQueOStockNaoUsa();
        TableColumnModel colunas = tabelaProdutos.getColumnModel();    // agora so ha 4: codigo, nome, stock, minimo
        colunas.getColumn(0).setPreferredWidth(80);
        colunas.getColumn(1).setPreferredWidth(170);
        colunas.getColumn(2).setPreferredWidth(60);
        colunas.getColumn(3).setPreferredWidth(60);
        tabelaProdutos.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                // O indice recebido e o da VISTA; como ha colunas escondidas, converte-se para o do MODELO
                int colunaDoModelo = t.convertColumnIndexToModel(coluna);
                setHorizontalAlignment(colunaDoModelo == ProdutoTableModel.COL_STOCK
                        || colunaDoModelo == ProdutoTableModel.COL_MINIMO ? RIGHT : LEFT);
                if (!seleccionada) {
                    Produto p = modeloProdutos.getProduto(linha);
                    Color cor = t.getForeground();
                    if (!p.isActivo()) {
                        cor = Color.GRAY;                                        // desactivado: cinzento
                    } else if (colunaDoModelo == ProdutoTableModel.COL_STOCK && p.isStockBaixo()) {
                        cor = COR_ERRO;                                          // stock baixo: vermelho
                    }
                    c.setForeground(cor);
                }
                return c;
            }
        });

        JPanel pesquisa = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pesquisa.add(new JLabel("Pesquisar:"));
        pesquisa.add(campoPesquisa);

        JPanel esquerda = new JPanel(new BorderLayout(0, 8));
        esquerda.setBorder(BorderFactory.createTitledBorder("Produtos"));
        esquerda.add(pesquisa, BorderLayout.NORTH);
        esquerda.add(new JScrollPane(tabelaProdutos), BorderLayout.CENTER);

        // ---- Direita: botoes e historico ----
        tabelaHistorico.getTableHeader().setReorderingAllowed(false);
        tabelaHistorico.setFillsViewportHeight(true);
        tabelaHistorico.setRowHeight(24);
        tabelaHistorico.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_DATA).setPreferredWidth(120);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_TIPO).setPreferredWidth(70);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_VARIACAO).setPreferredWidth(65);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_ANTES).setPreferredWidth(55);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_DEPOIS).setPreferredWidth(55);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_MOTIVO).setPreferredWidth(170);
        tabelaHistorico.getColumnModel().getColumn(MovimentoStockTableModel.COL_UTILIZADOR).setPreferredWidth(110);
        tabelaHistorico.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                boolean numerica = coluna >= MovimentoStockTableModel.COL_VARIACAO
                        && coluna <= MovimentoStockTableModel.COL_DEPOIS;
                setHorizontalAlignment(numerica ? RIGHT : LEFT);
                if (!seleccionada) {
                    Color cor = t.getForeground();
                    if (coluna == MovimentoStockTableModel.COL_VARIACAO) {
                        // Verde quando o stock subiu, vermelho quando desceu
                        cor = modeloHistorico.getMovimento(linha).variacao() > 0 ? COR_SUCESSO : COR_ERRO;
                    }
                    c.setForeground(cor);
                }
                return c;
            }
        });

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botoes.add(btnEntrada);
        botoes.add(btnAjuste);

        JPanel topo = new JPanel(new BorderLayout(8, 0));
        topo.add(tituloHistorico, BorderLayout.CENTER);
        topo.add(botoes, BorderLayout.EAST);

        JPanel direita = new JPanel(new BorderLayout(0, 8));
        direita.setBorder(BorderFactory.createTitledBorder("Historico de movimentos"));
        direita.add(topo, BorderLayout.NORTH);
        direita.add(new JScrollPane(tabelaHistorico), BorderLayout.CENTER);

        JSplitPane divisao = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, esquerda, direita);
        divisao.setResizeWeight(0.35);
        divisao.setContinuousLayout(true);

        barra.setIndeterminate(true);
        barra.setPreferredSize(new Dimension(140, 14));
        barra.setVisible(false);
        JPanel sul = new JPanel(new BorderLayout(8, 0));
        sul.add(mensagem, BorderLayout.CENTER);
        sul.add(barra, BorderLayout.EAST);

        add(divisao, BorderLayout.CENTER);
        add(sul, BorderLayout.SOUTH);
    }

    /** O ProdutoTableModel tem 7 colunas: aqui interessam 4. Esconde-se as outras na VISTA (o modelo continua a te-las). */
    private void esconderColunasQueOStockNaoUsa() {
        TableColumnModel colunas = tabelaProdutos.getColumnModel();
        int[] aEsconder = {ProdutoTableModel.COL_ESTADO, ProdutoTableModel.COL_PRECO,
                           ProdutoTableModel.COL_CATEGORIA};
        for (int colunaDoModelo : aEsconder) {
            colunas.removeColumn(colunas.getColumn(tabelaProdutos.convertColumnIndexToView(colunaDoModelo)));
        }
    }

    // ------------------------------------------------------------------
    // Eventos
    // ------------------------------------------------------------------

    private void ligarEventos() {
        // DocumentListener: pesquisa enquanto se escreve (com um pequeno atraso)
        campoPesquisa.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                temporizadorPesquisa.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                temporizadorPesquisa.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                temporizadorPesquisa.restart();
            }
        });

        // ListSelectionListener: ao escolher um produto, mostra-se o historico dele
        tabelaProdutos.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !aActualizarSeleccao) {
                aoSeleccionarProduto();
            }
        });

        btnEntrada.addActionListener(e -> registarEntrada());
        btnAjuste.addActionListener(e -> ajustarStock());
    }

    private void aoSeleccionarProduto() {
        Produto produto = produtoSeleccionado();
        produtoSeleccionadoId = produto == null ? null : produto.getId();
        mensagem.setText(" ");
        actualizarTitulo();
        actualizarBotoes();
        carregarHistorico();
    }

    // ------------------------------------------------------------------
    // Accoes
    // ------------------------------------------------------------------

    /** Pede a quantidade num dialogo modal e regista a entrada. */
    private void registarEntrada() {
        Produto produto = produtoSeleccionado();
        if (operacaoEmCurso || produto == null) {
            return;
        }
        Optional<MovimentoStockDialog.Pedido> pedido =
                MovimentoStockDialog.pedir(this, MovimentoStockDialog.Tipo.ENTRADA, produto);
        if (pedido.isEmpty()) {
            return;                                      // cancelou
        }
        long produtoId = produto.getId();
        String nome = produto.getNome();
        int quantidade = pedido.get().quantidade();
        String motivo = pedido.get().motivo();

        iniciarOperacao();
        Tarefa.<MovimentoStock>executar(
                () -> stockServico.registarEntrada(produtoId, quantidade, motivo),    // EM SEGUNDO PLANO
                movimento -> {                                                        // NA EDT
                    mostrarSucesso("Entrada registada: " + nome + " passou de "
                            + movimento.getStockAnterior() + " para " + movimento.getStockPosterior() + ".");
                    recarregarDepoisDeUmMovimento();
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Pede a quantidade contada num dialogo modal e regista o ajuste. */
    private void ajustarStock() {
        Produto produto = produtoSeleccionado();
        if (operacaoEmCurso || produto == null) {
            return;
        }
        Optional<MovimentoStockDialog.Pedido> pedido =
                MovimentoStockDialog.pedir(this, MovimentoStockDialog.Tipo.AJUSTE, produto);
        if (pedido.isEmpty()) {
            return;                                      // cancelou
        }
        long produtoId = produto.getId();
        String nome = produto.getNome();
        int quantidadeContada = pedido.get().quantidade();
        String motivo = pedido.get().motivo();

        iniciarOperacao();
        Tarefa.<MovimentoStock>executar(
                () -> stockServico.registarAjuste(produtoId, quantidadeContada, motivo),   // EM SEGUNDO PLANO
                movimento -> {                                                             // NA EDT
                    mostrarSucesso("Ajuste registado: " + nome + " passou de "
                            + movimento.getStockAnterior() + " para " + movimento.getStockPosterior() + ".");
                    recarregarDepoisDeUmMovimento();
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** O stock do produto mudou: a tabela e o historico mostram os valores novos. */
    private void recarregarDepoisDeUmMovimento() {
        carregarProdutos();
        carregarHistorico();
    }

    // ------------------------------------------------------------------
    // Carregar dados
    // ------------------------------------------------------------------

    /** Procura os produtos pelo texto escrito e volta a seleccionar o que estava escolhido (se ainda aparecer). */
    private void carregarProdutos() {
        String texto = campoPesquisa.getText();
        int pedido = ++numeroPedidoProdutos;

        iniciarTarefa();
        Tarefa.<List<Produto>>executar(
                () -> produtoServico.pesquisar(texto),         // EM SEGUNDO PLANO
                lista -> {                                     // NA EDT
                    // Se entretanto se fez uma pesquisa mais recente, esta resposta ja nao interessa
                    if (pedido == numeroPedidoProdutos) {
                        aplicarProdutos(lista);
                    }
                },
                erro -> {
                    if (pedido == numeroPedidoProdutos) {
                        mostrarErro(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    // Metodos auxiliares para actualizar a interface depois de carregar produtos e historico
    private void aplicarProdutos(List<Produto> lista) {
        seleccaoSilenciosa(() -> {
            modeloProdutos.setDados(lista, Map.of());      // os nomes das categorias nao se mostram aqui
            int linha = produtoSeleccionadoId == null ? -1 : modeloProdutos.indiceDe(produtoSeleccionadoId);
            if (linha >= 0) {
                tabelaProdutos.setRowSelectionInterval(linha, linha);
            }
        });
        // O produto escolhido saiu da lista (por exemplo, por causa da pesquisa): o historico deixa de ter produto
        if (produtoSeleccionadoId != null && modeloProdutos.indiceDe(produtoSeleccionadoId) < 0) {
            produtoSeleccionadoId = null;
            carregarHistorico();
        }
        actualizarTitulo();
        actualizarBotoes();
    }

    /** Vai buscar o historico do produto escolhido. Sem produto, a tabela fica vazia. */
    private void carregarHistorico() {
        Long produtoId = produtoSeleccionadoId;
        int pedido = ++numeroPedidoHistorico;
        if (produtoId == null) {
            modeloHistorico.setMovimentos(List.of());
            return;
        }

        iniciarTarefa();
        Tarefa.<List<MovimentoStock>>executar(
                () -> stockServico.listarHistorico(produtoId),    // EM SEGUNDO PLANO
                lista -> {                                        // NA EDT
                    if (pedido == numeroPedidoHistorico) {
                        modeloHistorico.setMovimentos(lista);
                    }
                },
                erro -> {
                    if (pedido == numeroPedidoHistorico) {
                        mostrarErro(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    /** O historico so guarda o id de quem fez o movimento: vai-se buscar o mapa id -> nome. */
    private void carregarUtilizadores() {
        iniciarTarefa();
        Tarefa.<Map<Long, String>>executar(
                () -> utilizadorServico.listar().stream()                       // EM SEGUNDO PLANO
                        .collect(Collectors.toMap(Utilizador::getId, Utilizador::getNomeCompleto)),
                nomes -> modeloHistorico.setNomesUtilizadores(nomes),           // NA EDT
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarTarefa);
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    private Produto produtoSeleccionado() {
        int linha = tabelaProdutos.getSelectedRow();
        return linha < 0 ? null : modeloProdutos.getProduto(linha);
    }

    private void actualizarTitulo() {
        Produto produto = produtoSeleccionado();
        tituloHistorico.setText(produto == null
                ? "Seleccione um produto para ver o historico."
                : produto.getNome() + "  (stock: " + produto.getQuantidadeStock() + ")");
    }

    /** Muda a seleccao da tabela sem disparar o ListSelectionListener. */
    private void seleccaoSilenciosa(Runnable accao) {
        aActualizarSeleccao = true;
        try {
            accao.run();
        } finally {
            aActualizarSeleccao = false;
        }
    }

    private void actualizarBotoes() {
        Produto produto = produtoSeleccionado();
        // Um produto desactivado nao recebe movimentos (o servico recusa): nem se oferece o botao
        boolean podeMexer = !operacaoEmCurso && produto != null && produto.isActivo();
        btnEntrada.setEnabled(podeMexer);
        btnAjuste.setEnabled(podeMexer);
    }

    private void iniciarOperacao() {
        operacaoEmCurso = true;
        mensagem.setText(" ");
        iniciarTarefa();
        actualizarBotoes();
    }

    private void terminarOperacao() {
        operacaoEmCurso = false;
        terminarTarefa();
        actualizarBotoes();
    }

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