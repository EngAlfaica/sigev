package mz.sigev.presentation;

import mz.sigev.domain.Categoria;
import mz.sigev.domain.Produto;
import mz.sigev.service.CategoriaService;
import mz.sigev.service.ProdutoService;
import mz.sigev.util.FormatoMoeda;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gestao de produtos: tabela com pesquisa e filtros, e formulario para criar, editar e (des)activar.
 * Esta classe so trata da interface: converte o texto escrito em numeros e mostra resultados e erros.
 * As REGRAS (preco maior que zero, codigo unico, categoria activa, permissoes) estao no ProdutoService.
 * Todo o acesso aos servicos corre fora da EDT, atraves de Tarefa.
 *
 * Todos os campos desta classe sao lidos e escritos APENAS na EDT.
 */
public class ProdutoPanel extends JPanel {

    private static final int ATRASO_PESQUISA_MS = 300;
    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    /** Numero inteiro sem sinal, ate 9 digitos (cabe sempre num int). */
    private static final Pattern INTEIRO = Pattern.compile("\\d{1,9}");

    /** Opcao "sem filtro" do filtro de categorias: tem id null. */
    private static final Categoria TODAS = new Categoria("Todas as categorias", null);

    /** Resultado de uma consulta: os produtos ja filtrados e todas as categorias. */
    private record Dados(List<Produto> produtos, List<Categoria> categorias) { }

    private final ProdutoService servico;
    private final CategoriaService categoriaServico;
    private final boolean podeAlterar;       // reforco visual: a protecao a serio esta no servico

    private final ProdutoTableModel modelo = new ProdutoTableModel();
    private final JTable tabela = new JTable(modelo);

    // Pesquisa e filtros
    private final JTextField campoPesquisa = new JTextField(16);
    private final JComboBox<Categoria> filtroCategoria = new JComboBox<>();
    private final JCheckBox chkStockBaixo = new JCheckBox("So stock baixo");

    // Formulario
    private final JTextField campoCodigo = new JTextField(20);
    private final JTextField campoNome = new JTextField(20);
    private final JTextField campoDescricao = new JTextField(20);
    private final JComboBox<Categoria> comboCategoria = new JComboBox<>();
    private final JTextField campoPreco = new JTextField(20);
    private final JLabel etiquetaStock = new JLabel("Stock inicial:");
    private final JTextField campoStock = new JTextField(20);
    private final JTextField campoMinimo = new JTextField(20);
    private final JLabel notaStock = new JLabel("O stock so muda por movimentos (vendas, entradas).");

    private final JButton btnNovo = new JButton("Novo");
    private final JButton btnGuardar = new JButton("Guardar");
    private final JButton btnEstado = new JButton("Desactivar");
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    /** Espera 300 ms depois da ultima tecla antes de pesquisar (uma so consulta por pausa). */
    private final Timer temporizadorPesquisa = new Timer(ATRASO_PESQUISA_MS, e -> carregar(null));

    private Long idEmEdicao;                 // null = a criar um produto novo
    private boolean activoEmEdicao = true;
    private Long seleccaoPendente;           // id a seleccionar quando a proxima lista chegar
    private List<Categoria> ultimasCategorias = List.of();
    private boolean aActualizarSeleccao;     // true quando e o CODIGO (e nao o utilizador) a mexer na seleccao
    private boolean aActualizarCombos;       // true quando e o CODIGO a reconstruir os combos
    private boolean operacaoEmCurso;         // true enquanto se guarda ou se muda o estado
    private int numeroPedido;                // identifica a consulta mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public ProdutoPanel(ProdutoService servico, CategoriaService categoriaServico, boolean podeAlterar) {
        super(new BorderLayout(0, 8));
        this.servico = servico;
        this.categoriaServico = categoriaServico;
        this.podeAlterar = podeAlterar;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        temporizadorPesquisa.setRepeats(false);
        construirInterface();
        ligarEventos();
        campoStock.setText("0");
        campoMinimo.setText("0");
        actualizarCampoStock();
        actualizarBotoes();
        carregar(null);
    }

    /** O painel de separadores chama isto ao mostrar este separador: assim as categorias estao sempre actuais. */
    public void recarregar() {
        carregar(null);
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface() {
        // Norte: pesquisa e filtros
        filtroCategoria.addItem(TODAS);
        JPanel norte = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        norte.add(new JLabel("Pesquisar:"));
        norte.add(campoPesquisa);
        norte.add(new JLabel("Categoria:"));
        norte.add(filtroCategoria);
        norte.add(chkStockBaixo);

        // Centro: tabela
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_CODIGO).setPreferredWidth(80);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_NOME).setPreferredWidth(190);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_CATEGORIA).setPreferredWidth(120);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_PRECO).setPreferredWidth(110);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_STOCK).setPreferredWidth(60);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_MINIMO).setPreferredWidth(60);
        tabela.getColumnModel().getColumn(ProdutoTableModel.COL_ESTADO).setPreferredWidth(90);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                // Numeros alinhados a direita, texto a esquerda
                boolean numerica = coluna >= ProdutoTableModel.COL_PRECO && coluna <= ProdutoTableModel.COL_MINIMO;
                setHorizontalAlignment(numerica ? RIGHT : LEFT);
                if (!seleccionada) {
                    Produto p = modelo.getProduto(linha);
                    Color cor = t.getForeground();
                    if (!p.isActivo()) {
                        cor = Color.GRAY;                                   // desactivado: cinzento
                    } else if (coluna == ProdutoTableModel.COL_STOCK && p.isStockBaixo()) {
                        cor = COR_ERRO;                                     // stock baixo: vermelho
                    }
                    c.setForeground(cor);
                }
                return c;
            }
        });

        // Este: formulario
        JPanel formulario = new JPanel(new GridBagLayout());
        formulario.setBorder(BorderFactory.createTitledBorder("Detalhes"));
        adicionarLinha(formulario, 0, new JLabel("Codigo:"), campoCodigo);
        adicionarLinha(formulario, 1, new JLabel("Nome:"), campoNome);
        adicionarLinha(formulario, 2, new JLabel("Descricao:"), campoDescricao);
        adicionarLinha(formulario, 3, new JLabel("Categoria:"), comboCategoria);
        adicionarLinha(formulario, 4, new JLabel("Preco (MT):"), campoPreco);
        adicionarLinha(formulario, 5, etiquetaStock, campoStock);
        adicionarLinha(formulario, 6, new JLabel("Stock minimo:"), campoMinimo);

        notaStock.setForeground(Color.GRAY);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 7;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 4, 4, 4);
        formulario.add(notaStock, c);

        JPanel botoes = new JPanel(new GridLayout(1, 3, 6, 0));
        botoes.add(btnNovo);
        botoes.add(btnGuardar);
        botoes.add(btnEstado);
        c.gridy = 8;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(12, 4, 4, 4);
        formulario.add(botoes, c);

        if (!podeAlterar) {
            campoCodigo.setEditable(false);
            campoNome.setEditable(false);
            campoDescricao.setEditable(false);
            comboCategoria.setEnabled(false);
            campoPreco.setEditable(false);
            campoMinimo.setEditable(false);
            botoes.setVisible(false);
            c.gridy = 9;
            formulario.add(new JLabel("So os administradores podem alterar produtos."), c);
        }

        JPanel este = new JPanel(new BorderLayout());
        este.add(formulario, BorderLayout.NORTH);    // o formulario fica no topo, sem esticar

        // Sul: mensagem e barra de progresso
        barra.setIndeterminate(true);
        barra.setPreferredSize(new Dimension(140, 14));
        barra.setVisible(false);
        JPanel sul = new JPanel(new BorderLayout(8, 0));
        sul.add(mensagem, BorderLayout.CENTER);
        sul.add(barra, BorderLayout.EAST);

        add(norte, BorderLayout.NORTH);
        add(new JScrollPane(tabela), BorderLayout.CENTER);
        add(este, BorderLayout.EAST);
        add(sul, BorderLayout.SOUTH);
    }

    private void adicionarLinha(JPanel formulario, int linha, Component etiqueta, Component campo) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = linha;

        c.gridx = 0;
        formulario.add(etiqueta, c);

        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        formulario.add(campo, c);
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

        // ActionListener dos filtros: o filtro de categoria e a caixa "So stock baixo"
        filtroCategoria.addActionListener(e -> {
            if (!aActualizarCombos) {
                carregar(null);
            }
        });
        chkStockBaixo.addActionListener(e -> carregar(null));

        // ListSelectionListener: o formulario segue a linha seleccionada
        tabela.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !aActualizarSeleccao) {
                aoSeleccionarLinha();
            }
        });

        // ActionListener: botoes, e a tecla Enter dentro dos campos de texto
        btnNovo.addActionListener(e -> novo());
        btnGuardar.addActionListener(e -> guardar());
        btnEstado.addActionListener(e -> alterarEstado());
        campoCodigo.addActionListener(e -> guardar());
        campoNome.addActionListener(e -> guardar());
        campoDescricao.addActionListener(e -> guardar());
        campoPreco.addActionListener(e -> guardar());
        campoStock.addActionListener(e -> guardar());
        campoMinimo.addActionListener(e -> guardar());
    }

    private void aoSeleccionarLinha() {
        int linha = tabela.getSelectedRow();
        if (linha < 0) {
            return;
        }
        preencherFormulario(modelo.getProduto(linha));
        mensagem.setText(" ");
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Accoes
    // ------------------------------------------------------------------

    /** Prepara o formulario para criar um produto novo. */
    private void novo() {
        if (!podeAlterar || operacaoEmCurso) {
            return;
        }
        idEmEdicao = null;
        activoEmEdicao = true;
        campoCodigo.setText("");
        campoNome.setText("");
        campoDescricao.setText("");
        campoPreco.setText("");
        campoStock.setText("0");
        campoMinimo.setText("0");
        reconstruirComboFormulario(null);            // so categorias activas, nenhuma escolhida
        seleccaoSilenciosa(tabela::clearSelection);
        actualizarCampoStock();
        mensagem.setText(" ");
        actualizarBotoes();
        campoCodigo.requestFocusInWindow();
    }

    /**
     * Cria (se nao ha produto em edicao) ou actualiza.
     * Aqui so se verifica o FORMATO do que foi escrito (e um numero?). Se o valor e aceitavel
     * (maior que zero, duas casas decimais, categoria activa...) e o servico quem decide.
     */
    private void guardar() {
        if (!podeAlterar || operacaoEmCurso) {
            return;
        }

        Optional<BigDecimal> preco = FormatoMoeda.interpretar(campoPreco.getText());
        if (preco.isEmpty()) {
            mostrarErro("Preco invalido. Use numeros, por exemplo 35,50.");
            campoPreco.requestFocusInWindow();
            return;
        }
        Integer minimo = lerInteiro(campoMinimo.getText());
        if (minimo == null) {
            mostrarErro("O stock minimo tem de ser um numero inteiro (0 ou mais), por exemplo 5.");
            campoMinimo.requestFocusInWindow();
            return;
        }
        Categoria categoria = (Categoria) comboCategoria.getSelectedItem();
        if (categoria == null) {
            mostrarErro("Seleccione uma categoria.");
            comboCategoria.requestFocusInWindow();
            return;
        }

        Long id = idEmEdicao;
        int stockInicial = 0;
        if (id == null) {                            // so um produto novo tem stock inicial
            Integer lido = lerInteiro(campoStock.getText());
            if (lido == null) {
                mostrarErro("O stock inicial tem de ser um numero inteiro (0 ou mais), por exemplo 10.");
                campoStock.requestFocusInWindow();
                return;
            }
            stockInicial = lido;
        }

        // Copiar tudo para variaveis locais ANTES de arrancar a thread:
        // o trabalho em segundo plano nunca le componentes da janela
        String codigo = campoCodigo.getText();
        String nome = campoNome.getText();
        String descricao = campoDescricao.getText();
        BigDecimal valorPreco = preco.get();
        int valorMinimo = minimo;
        int stock = stockInicial;
        long categoriaId = categoria.getId();

        iniciarOperacao();
        Tarefa.<Long>executar(
                () -> {                              // EM SEGUNDO PLANO: nao tocar em componentes
                    if (id == null) {
                        return servico.criar(codigo, nome, descricao, valorPreco,
                                stock, valorMinimo, categoriaId).getId();
                    }
                    servico.actualizar(id, codigo, nome, descricao, valorPreco, valorMinimo, categoriaId);
                    return id;
                },
                idGuardado -> {                      // NA EDT
                    if (id == null) {
                        activoEmEdicao = true;
                    }
                    idEmEdicao = idGuardado;
                    mostrarSucesso(id == null ? "Produto criado." : "Produto actualizado.");
                    carregar(idGuardado);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Desactiva o produto em edicao, ou volta a activa-lo. */
    private void alterarEstado() {
        if (!podeAlterar || operacaoEmCurso || idEmEdicao == null) {
            return;
        }
        long id = idEmEdicao;
        boolean desactivar = activoEmEdicao;

        iniciarOperacao();
        Tarefa.executarSemResultado(
                () -> {                              // EM SEGUNDO PLANO
                    if (desactivar) {
                        servico.desactivar(id);
                    } else {
                        servico.activar(id);
                    }
                },
                () -> {                              // NA EDT
                    activoEmEdicao = !desactivar;
                    mostrarSucesso(desactivar ? "Produto desactivado." : "Produto activado.");
                    carregar(id);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /**
     * Vai buscar os produtos (filtrados) e as categorias, e mostra-os.
     * @param idParaSeleccionar produto a seleccionar quando a lista chegar (ou null)
     */
    private void carregar(Long idParaSeleccionar) {
        if (idParaSeleccionar != null) {
            seleccaoPendente = idParaSeleccionar;
        }
        // Ler os filtros AQUI, na EDT, antes de arrancar a thread
        String texto = campoPesquisa.getText();
        Categoria filtro = (Categoria) filtroCategoria.getSelectedItem();
        Long idFiltro = filtro == null ? null : filtro.getId();
        boolean soStockBaixo = chkStockBaixo.isSelected();
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<Dados>executar(
                () -> new Dados(                     // EM SEGUNDO PLANO
                        filtrar(servico.pesquisar(texto), idFiltro, soStockBaixo),
                        categoriaServico.listar()),
                dados -> {                           // NA EDT
                    // Se entretanto se fez uma consulta mais recente, esta resposta ja nao interessa
                    if (pedido == numeroPedido) {
                        aplicarDados(dados);
                    }
                },
                erro -> {
                    if (pedido == numeroPedido) {
                        mostrarErro(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    /** Aplica os filtros de categoria e de stock baixo. Funcao pura: nao mexe em nada da janela. */
    private static List<Produto> filtrar(List<Produto> produtos, Long idCategoria, boolean soStockBaixo) {
        return produtos.stream()
                .filter(p -> idCategoria == null || idCategoria.equals(p.getCategoriaId()))
                .filter(p -> !soStockBaixo || (p.isActivo() && p.isStockBaixo()))
                .toList();
    }

    private void aplicarDados(Dados dados) {
        ultimasCategorias = dados.categorias();
        Map<Long, String> nomes = new HashMap<>();
        for (Categoria c : dados.categorias()) {
            nomes.put(c.getId(), c.getNome());
        }

        aActualizarCombos = true;
        try {
            reconstruirFiltro();
            reconstruirComboFormulario(idSeleccionado(comboCategoria));
        } finally {
            aActualizarCombos = false;
        }

        seleccaoSilenciosa(() -> {
            modelo.setDados(dados.produtos(), nomes);

            // Volta a destacar o produto em edicao (ou o que acabou de ser guardado)
            Long alvo = seleccaoPendente != null ? seleccaoPendente : idEmEdicao;
            int linha = alvo == null ? -1 : modelo.indiceDe(alvo);
            if (linha >= 0) {
                tabela.setRowSelectionInterval(linha, linha);
                tabela.scrollRectToVisible(tabela.getCellRect(linha, 0, true));
                if (seleccaoPendente != null) {
                    preencherFormulario(modelo.getProduto(linha));   // mostra os dados ja normalizados
                }
            }
        });
        seleccaoPendente = null;
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    private void preencherFormulario(Produto p) {
        idEmEdicao = p.getId();
        activoEmEdicao = p.isActivo();
        campoCodigo.setText(p.getCodigo());
        campoNome.setText(p.getNome());
        campoDescricao.setText(p.getDescricao() == null ? "" : p.getDescricao());
        campoPreco.setText(FormatoMoeda.paraEdicao(p.getPrecoVenda()));
        campoStock.setText(String.valueOf(p.getQuantidadeStock()));
        campoMinimo.setText(String.valueOf(p.getStockMinimo()));
        reconstruirComboFormulario(p.getCategoriaId());
        actualizarCampoStock();
    }

    /** O filtro lista todas as categorias (tambem as desactivadas) e conserva a escolha actual. */
    private void reconstruirFiltro() {
        Categoria escolhida = (Categoria) filtroCategoria.getSelectedItem();
        Long idEscolhido = escolhida == null ? null : escolhida.getId();

        DefaultComboBoxModel<Categoria> novo = new DefaultComboBoxModel<>();
        novo.addElement(TODAS);
        Categoria aSeleccionar = TODAS;
        for (Categoria c : ultimasCategorias) {
            novo.addElement(c);
            if (c.getId().equals(idEscolhido)) {
                aSeleccionar = c;
            }
        }
        filtroCategoria.setModel(novo);
        novo.setSelectedItem(aSeleccionar);
    }

    /**
     * O combo do formulario mostra as categorias ACTIVAS, mais a que ja estava escolhida
     * (um produto cuja categoria foi desactivada continua a mostra-la, em vez de parecer sem categoria).
     * @param idASeleccionar categoria a deixar seleccionada (ou null para nenhuma)
     */
    private void reconstruirComboFormulario(Long idASeleccionar) {
        DefaultComboBoxModel<Categoria> novo = new DefaultComboBoxModel<>();
        Categoria escolhida = null;
        for (Categoria c : ultimasCategorias) {
            boolean eAEscolhida = c.getId().equals(idASeleccionar);
            if (c.isActivo() || eAEscolhida) {
                novo.addElement(c);
                if (eAEscolhida) {
                    escolhida = c;
                }
            }
        }
        comboCategoria.setModel(novo);
        novo.setSelectedItem(escolhida);             // null deixa o combo sem nenhuma escolha
    }

    private static Long idSeleccionado(JComboBox<Categoria> combo) {
        Categoria c = (Categoria) combo.getSelectedItem();
        return c == null ? null : c.getId();
    }

    /** Stock inicial (editavel) num produto novo; stock actual (so de leitura) num produto existente. */
    private void actualizarCampoStock() {
        boolean produtoNovo = idEmEdicao == null;
        etiquetaStock.setText(produtoNovo ? "Stock inicial:" : "Stock actual:");
        campoStock.setEditable(podeAlterar && produtoNovo);
        notaStock.setVisible(!produtoNovo);
    }

    /** Muda a seleccao da tabela sem disparar o ListSelectionListener (que apagaria o que o utilizador escreveu). */
    private void seleccaoSilenciosa(Runnable accao) {
        aActualizarSeleccao = true;
        try {
            accao.run();
        } finally {
            aActualizarSeleccao = false;
        }
    }

    private void actualizarBotoes() {
        boolean livre = podeAlterar && !operacaoEmCurso;
        btnNovo.setEnabled(livre);
        btnGuardar.setEnabled(livre);
        btnEstado.setEnabled(livre && idEmEdicao != null);
        btnEstado.setText(idEmEdicao == null || activoEmEdicao ? "Desactivar" : "Activar");
    }

    /** Devolve o numero inteiro escrito, ou null se o texto nao for um inteiro valido. */
    private static Integer lerInteiro(String texto) {
        String limpo = texto == null ? "" : texto.trim();
        return INTEIRO.matcher(limpo).matches() ? Integer.valueOf(limpo) : null;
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