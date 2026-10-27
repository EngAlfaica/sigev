package mz.sigev.presentation;

import mz.sigev.domain.Cliente;
import mz.sigev.service.ClienteService;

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
 * Gestao de clientes: tabela com pesquisa, e formulario para criar, editar e (des)activar.
 * Qualquer utilizador com sessao cria, edita e pesquisa; so os administradores veem o botao de
 * (des)activar. Isto e so um reforco visual: a protecao a serio esta no ClienteService.
 * Esta classe so trata da interface. As regras (nome obrigatorio, telefone e email validos) estao no servico.
 * Todo o acesso ao servico corre fora da EDT, atraves de Tarefa.
 *
 * Todos os campos desta classe sao lidos e escritos APENAS na EDT.
 */
public class ClientePanel extends JPanel {

    private static final int ATRASO_PESQUISA_MS = 300;
    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    private final ClienteService servico;
    private final boolean podeGerirEstado;   // so administradores activam e desactivam

    private final ClienteTableModel modelo = new ClienteTableModel();
    private final JTable tabela = new JTable(modelo);
    private final JTextField campoPesquisa = new JTextField(24);
    private final JTextField campoNome = new JTextField(22);
    private final JTextField campoTelefone = new JTextField(22);
    private final JTextField campoEmail = new JTextField(22);
    private final JButton btnNovo = new JButton("Novo");
    private final JButton btnGuardar = new JButton("Guardar");
    private final JButton btnEstado = new JButton("Desactivar");
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    /** Espera 300 ms depois da ultima tecla antes de pesquisar (uma so consulta por pausa). */
    private final Timer temporizadorPesquisa = new Timer(ATRASO_PESQUISA_MS, e -> carregar(null));

    private Long idEmEdicao;                 // null = a criar um cliente novo
    private boolean activoEmEdicao = true;
    private Long seleccaoPendente;           // id a seleccionar quando a proxima lista chegar
    private boolean aActualizarSeleccao;     // true quando e o CODIGO (e nao o utilizador) a mexer na seleccao
    private boolean operacaoEmCurso;         // true enquanto se guarda ou se muda o estado
    private int numeroPedido;                // identifica a pesquisa mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public ClientePanel(ClienteService servico, boolean podeGerirEstado) {
        super(new BorderLayout(0, 8));
        this.servico = servico;
        this.podeGerirEstado = podeGerirEstado;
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
        tabela.getColumnModel().getColumn(ClienteTableModel.COL_NOME).setPreferredWidth(200);
        tabela.getColumnModel().getColumn(ClienteTableModel.COL_TELEFONE).setPreferredWidth(140);
        tabela.getColumnModel().getColumn(ClienteTableModel.COL_EMAIL).setPreferredWidth(200);
        tabela.getColumnModel().getColumn(ClienteTableModel.COL_ESTADO).setPreferredWidth(90);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                if (!seleccionada) {
                    // Clientes desactivados aparecem a cinzento
                    c.setForeground(modelo.getCliente(linha).isActivo() ? t.getForeground() : Color.GRAY);
                }
                return c;
            }
        });

        // Este: formulario
        JPanel formulario = new JPanel(new GridBagLayout());
        formulario.setBorder(BorderFactory.createTitledBorder("Detalhes"));
        adicionarLinha(formulario, 0, "Nome:", campoNome);
        adicionarLinha(formulario, 1, "Telefone:", campoTelefone);
        adicionarLinha(formulario, 2, "Email:", campoEmail);

        // O botao de (des)activar so existe para quem pode usa-lo: GridLayout com 0 colunas = as que forem precisas
        JPanel botoes = new JPanel(new GridLayout(1, 0, 6, 0));
        botoes.add(btnNovo);
        botoes.add(btnGuardar);
        if (podeGerirEstado) {
            botoes.add(btnEstado);
        }
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 3;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(12, 4, 4, 4);
        formulario.add(botoes, c);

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
        campoNome.addActionListener(e -> guardar());
        campoTelefone.addActionListener(e -> guardar());
        campoEmail.addActionListener(e -> guardar());
    }

    private void aoSeleccionarLinha() {
        int linha = tabela.getSelectedRow();
        if (linha < 0) {
            return;
        }
        preencherFormulario(modelo.getCliente(linha));
        mensagem.setText(" ");
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Accoes
    // ------------------------------------------------------------------

    /** Prepara o formulario para criar um cliente novo. */
    private void novo() {
        if (operacaoEmCurso) {
            return;
        }
        idEmEdicao = null;
        activoEmEdicao = true;
        campoNome.setText("");
        campoTelefone.setText("");
        campoEmail.setText("");
        seleccaoSilenciosa(tabela::clearSelection);
        mensagem.setText(" ");
        actualizarBotoes();
        campoNome.requestFocusInWindow();
    }

    /** Cria (se nao ha cliente em edicao) ou actualiza. As regras estao no servico. */
    private void guardar() {
        if (operacaoEmCurso) {
            return;
        }
        // Copiar tudo para variaveis locais ANTES de arrancar a thread:
        // o trabalho em segundo plano nunca le componentes da janela
        String nome = campoNome.getText();
        String telefone = campoTelefone.getText();
        String email = campoEmail.getText();
        Long id = idEmEdicao;

        iniciarOperacao();
        Tarefa.<Long>executar(
                () -> {                                  // EM SEGUNDO PLANO: nao tocar em componentes
                    if (id == null) {
                        return servico.criar(nome, telefone, email).getId();
                    }
                    servico.actualizar(id, nome, telefone, email);
                    return id;
                },
                idGuardado -> {                          // NA EDT
                    if (id == null) {
                        activoEmEdicao = true;
                    }
                    idEmEdicao = idGuardado;
                    mostrarSucesso(id == null ? "Cliente criado." : "Cliente actualizado.");
                    carregar(idGuardado);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Desactiva o cliente em edicao, ou volta a activa-lo. So administradores. */
    private void alterarEstado() {
        if (!podeGerirEstado || operacaoEmCurso || idEmEdicao == null) {
            return;
        }
        long id = idEmEdicao;
        boolean desactivar = activoEmEdicao;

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
                    activoEmEdicao = !desactivar;
                    mostrarSucesso(desactivar ? "Cliente desactivado." : "Cliente activado.");
                    carregar(id);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /**
     * Vai buscar a lista (filtrada pelo texto da pesquisa) e mostra-a na tabela.
     * @param idParaSeleccionar cliente a seleccionar quando a lista chegar (ou null)
     */
    private void carregar(Long idParaSeleccionar) {
        if (idParaSeleccionar != null) {
            seleccaoPendente = idParaSeleccionar;
        }
        String texto = campoPesquisa.getText();
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<List<Cliente>>executar(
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

    private void aplicarLista(List<Cliente> lista) {
        seleccaoSilenciosa(() -> {
            modelo.setClientes(lista);

            // Volta a destacar o cliente em edicao (ou o que acabou de ser guardado)
            Long alvo = seleccaoPendente != null ? seleccaoPendente : idEmEdicao;
            int linha = alvo == null ? -1 : modelo.indiceDe(alvo);
            if (linha >= 0) {
                tabela.setRowSelectionInterval(linha, linha);
                tabela.scrollRectToVisible(tabela.getCellRect(linha, 0, true));
                if (seleccaoPendente != null) {
                    preencherFormulario(modelo.getCliente(linha));   // mostra os dados ja normalizados
                }
            }
        });
        seleccaoPendente = null;
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    private void preencherFormulario(Cliente c) {
        idEmEdicao = c.getId();
        activoEmEdicao = c.isActivo();
        campoNome.setText(c.getNome());
        campoTelefone.setText(c.getTelefone() == null ? "" : c.getTelefone());
        campoEmail.setText(c.getEmail() == null ? "" : c.getEmail());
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
        btnNovo.setEnabled(!operacaoEmCurso);
        btnGuardar.setEnabled(!operacaoEmCurso);
        btnEstado.setEnabled(podeGerirEstado && !operacaoEmCurso && idEmEdicao != null);
        btnEstado.setText(idEmEdicao == null || activoEmEdicao ? "Desactivar" : "Activar");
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