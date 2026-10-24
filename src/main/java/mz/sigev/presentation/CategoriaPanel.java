package mz.sigev.presentation;

import mz.sigev.domain.Categoria;
import mz.sigev.service.CategoriaService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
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
import java.util.List;

/**
 * Gestao de categorias: tabela com pesquisa, e formulario para criar, editar e (des)activar.
 * Esta classe so trata da interface. As regras (nome obrigatorio, nome repetido, permissoes)
 * estao no CategoriaService. Todo o acesso ao servico corre fora da EDT, atraves de Tarefa.
 *
 * Todos os campos desta classe sao lidos e escritos APENAS na EDT.
 */
public class CategoriaPanel extends JPanel {

    private static final int ATRASO_PESQUISA_MS = 300;
    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    private final CategoriaService servico;
    private final boolean podeAlterar;       // reforco visual: a protecao a serio esta no servico

    private final CategoriaTableModel modelo = new CategoriaTableModel();
    private final JTable tabela = new JTable(modelo);
    private final JTextField campoPesquisa = new JTextField(24);
    private final JTextField campoNome = new JTextField(22);
    private final JTextField campoDescricao = new JTextField(22);
    private final JButton btnNovo = new JButton("Novo");
    private final JButton btnGuardar = new JButton("Guardar");
    private final JButton btnEstado = new JButton("Desactivar");
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    /** Espera 300 ms depois da ultima tecla antes de pesquisar (uma so consulta por pausa). */
    private final Timer temporizadorPesquisa = new Timer(ATRASO_PESQUISA_MS, e -> carregar(null));

    private Long idEmEdicao;                 // null = a criar uma categoria nova
    private boolean activaEmEdicao = true;
    private Long seleccaoPendente;           // id a seleccionar quando a proxima lista chegar
    private boolean aActualizarSeleccao;     // true quando e o CODIGO (e nao o utilizador) a mexer na selecao
    private boolean operacaoEmCurso;         // true enquanto se guarda ou se muda o estado
    private int numeroPedido;                // identifica a pesquisa mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public CategoriaPanel(CategoriaService servico, boolean podeAlterar) {
        super(new BorderLayout(0, 8));
        this.servico = servico;
        this.podeAlterar = podeAlterar;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        temporizadorPesquisa.setRepeats(false);
        construirInterface();
        ligarEventos();
        actualizarBotoes();
        carregar(null);
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface() {
        // Norte: pesquisa
        JPanel norte = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        norte.add(new JLabel("Pesquisar:"));
        norte.add(campoPesquisa);

        // Centro: tabela
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(0).setPreferredWidth(180);
        tabela.getColumnModel().getColumn(1).setPreferredWidth(320);
        tabela.getColumnModel().getColumn(2).setPreferredWidth(100);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                if (!seleccionada) {
                    // Categorias desactivadas aparecem a cinzento
                    c.setForeground(modelo.getCategoria(linha).isActivo() ? t.getForeground() : Color.GRAY);
                }
                return c;
            }
        });

        // Este: formulario
        JPanel formulario = new JPanel(new GridBagLayout());
        formulario.setBorder(BorderFactory.createTitledBorder("Detalhes"));
        adicionarLinha(formulario, 0, "Nome:", campoNome);
        adicionarLinha(formulario, 1, "Descricao:", campoDescricao);

        JPanel botoes = new JPanel(new GridLayout(1, 3, 6, 0));
        botoes.add(btnNovo);
        botoes.add(btnGuardar);
        botoes.add(btnEstado);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(12, 4, 4, 4);
        formulario.add(botoes, c);

        if (!podeAlterar) {
            campoNome.setEditable(false);
            campoDescricao.setEditable(false);
            botoes.setVisible(false);
            c.gridy = 3;
            formulario.add(new JLabel("So os administradores podem alterar categorias."), c);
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

    // ------------------------------------------------------------------
    // Eventos
    // ------------------------------------------------------------------

    private void ligarEventos() {
        // DocumentListener: avisa quando o texto do campo muda (por teclado, colar, apagar...)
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

        // ListSelectionListener: avisa quando a linha seleccionada muda.
        // getValueIsAdjusting() e true a meio de um arrastar: so reagimos ao valor final.
        tabela.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !aActualizarSeleccao) {
                aoSeleccionarLinha();
            }
        });

        // ActionListener: botoes, e a tecla Enter dentro dos campos de texto
        btnNovo.addActionListener(e -> novo());
        btnGuardar.addActionListener(e -> guardar());
        btnEstado.addActionListener(e -> alterarEstado());
        campoNome.addActionListener(e -> guardar());
        campoDescricao.addActionListener(e -> guardar());
    }

    private void aoSeleccionarLinha() {
        int linha = tabela.getSelectedRow();
        if (linha < 0) {
            return;
        }
        preencherFormulario(modelo.getCategoria(linha));
        mensagem.setText(" ");
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Accoes
    // ------------------------------------------------------------------

    /** Prepara o formulario para criar uma categoria nova. */
    private void novo() {
        if (!podeAlterar || operacaoEmCurso) {
            return;
        }
        idEmEdicao = null;
        activaEmEdicao = true;
        campoNome.setText("");
        campoDescricao.setText("");
        seleccaoSilenciosa(tabela::clearSelection);
        mensagem.setText(" ");
        actualizarBotoes();
        campoNome.requestFocusInWindow();
    }

    /** Cria (se nao ha categoria em edicao) ou actualiza. As regras estao no servico. */
    private void guardar() {
        if (!podeAlterar || operacaoEmCurso) {
            return;
        }
        String nome = campoNome.getText();
        String descricao = campoDescricao.getText();
        Long id = idEmEdicao;

        iniciarOperacao();
        Tarefa.<Long>executar(
                () -> {                                  // EM SEGUNDO PLANO: nao tocar em componentes
                    if (id == null) {
                        return servico.criar(nome, descricao).getId();
                    }
                    servico.actualizar(id, nome, descricao);
                    return id;
                },
                idGuardado -> {                          // NA EDT
                    if (id == null) {
                        activaEmEdicao = true;
                    }
                    idEmEdicao = idGuardado;
                    mostrarSucesso(id == null ? "Categoria criada." : "Categoria actualizada.");
                    carregar(idGuardado);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Desactiva a categoria em edicao, ou volta a activa-la. */
    private void alterarEstado() {
        if (!podeAlterar || operacaoEmCurso || idEmEdicao == null) {
            return;
        }
        long id = idEmEdicao;
        boolean desactivar = activaEmEdicao;

        iniciarOperacao();
        Tarefa.executarSemResultado(
                () -> {                                  // EM SEGUNDO PLANO
                    if (desactivar) {
                        servico.desactivar(id);
                    } else {
                        servico.activar(id);
                    }
                },
                () -> {                                  // NA EDT
                    activaEmEdicao = !desactivar;
                    mostrarSucesso(desactivar ? "Categoria desactivada." : "Categoria activada.");
                    carregar(id);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /**
     * Vai buscar a lista (filtrada pelo texto da pesquisa) e mostra-a na tabela.
     * @param idParaSeleccionar categoria a seleccionar quando a lista chegar (ou null)
     */
    private void carregar(Long idParaSeleccionar) {
        if (idParaSeleccionar != null) {
            seleccaoPendente = idParaSeleccionar;
        }
        String texto = campoPesquisa.getText();
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<List<Categoria>>executar(
                () -> servico.pesquisar(texto),          // EM SEGUNDO PLANO
                lista -> {                               // NA EDT
                    // Se entretanto se fez uma pesquisa mais recente, esta resposta ja nao interessa
                    if (pedido == numeroPedido) {
                        aplicarLista(lista);
                    }
                },
                erro -> {
                    if (pedido == numeroPedido) {
                        mostrarErro(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    private void aplicarLista(List<Categoria> lista) {
        seleccaoSilenciosa(() -> {
            modelo.setCategorias(lista);

            // Volta a destacar a categoria em edicao (ou a que acabou de ser guardada)
            Long alvo = seleccaoPendente != null ? seleccaoPendente : idEmEdicao;
            int linha = alvo == null ? -1 : modelo.indiceDe(alvo);
            if (linha >= 0) {
                tabela.setRowSelectionInterval(linha, linha);
                tabela.scrollRectToVisible(tabela.getCellRect(linha, 0, true));
                if (seleccaoPendente != null) {
                    preencherFormulario(modelo.getCategoria(linha));   // mostra os dados ja normalizados
                }
            }
        });
        seleccaoPendente = null;
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    private void preencherFormulario(Categoria c) {
        idEmEdicao = c.getId();
        activaEmEdicao = c.isActivo();
        campoNome.setText(c.getNome());
        campoDescricao.setText(c.getDescricao() == null ? "" : c.getDescricao());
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
        btnEstado.setText(idEmEdicao == null || activaEmEdicao ? "Desactivar" : "Activar");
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