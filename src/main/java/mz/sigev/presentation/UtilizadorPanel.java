package mz.sigev.presentation;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.service.UtilizadorService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Gestao de utilizadores (so para administradores): tabela, e formulario para criar, editar,
 * (des)activar e redefinir a palavra-passe.
 * Esta classe so trata da interface. As regras (login valido, politica de palavras-passe, nao
 * desactivar o ultimo administrador, nao alterar a propria conta...) estao no UtilizadorService.
 * Todo o acesso ao servico corre fora da EDT, atraves de Tarefa: o bcrypt e lento de proposito.
 *
 * Todos os campos desta classe sao lidos e escritos APENAS na EDT.
 */
public class UtilizadorPanel extends JPanel {

    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    private final UtilizadorService servico;
    private final Long idDaSessao;           // quem tem a sessao iniciada (para bloquear acoes sobre a propria conta)

    private final UtilizadorTableModel modelo = new UtilizadorTableModel();
    private final JTable tabela = new JTable(modelo);
    private final JTextField campoUtilizador = new JTextField(20);
    private final JTextField campoNomeCompleto = new JTextField(20);
    private final JComboBox<Perfil> comboPerfil = new JComboBox<>(Perfil.values());
    private final JPasswordField campoPalavraPasse = new JPasswordField(20);
    private final JPasswordField campoConfirmacao = new JPasswordField(20);
    private final JLabel notaPalavraPasse =
            new JLabel("Para mudar a palavra-passe, use \"Redefinir palavra-passe\".");
    private final JLabel ajudaPalavraPasse = new JLabel(
            "<html><body style='width:250px; color:gray'>Palavra-passe: pelo menos 8 caracteres, "
          + "com uma letra e um numero.</body></html>");

    private final JButton btnNovo = new JButton("Novo");
    private final JButton btnGuardar = new JButton("Guardar");
    private final JButton btnEstado = new JButton("Desactivar");
    private final JButton btnRedefinir = new JButton("Redefinir palavra-passe");
    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    private Long idEmEdicao;                 // null = a criar um utilizador novo
    private boolean activoEmEdicao = true;
    private Long seleccaoPendente;           // id a seleccionar quando a proxima lista chegar
    private boolean aActualizarSeleccao;     // true quando e o CODIGO (e nao o utilizador) a mexer na seleccao
    private boolean operacaoEmCurso;         // true enquanto se guarda, se muda o estado ou se redefine
    private int numeroPedido;                // identifica a consulta mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public UtilizadorPanel(UtilizadorService servico, Long idDaSessao) {
        super(new BorderLayout(0, 8));
        this.servico = servico;
        this.idDaSessao = idDaSessao;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        construirInterface();
        ligarEventos();
        comboPerfil.setSelectedItem(Perfil.VENDEDOR);        // menor privilegio por omissao
        actualizarEstadoDoFormulario();
        actualizarBotoes();
        carregar(null);
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface() {
        // Centro: tabela
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(UtilizadorTableModel.COL_UTILIZADOR).setPreferredWidth(140);
        tabela.getColumnModel().getColumn(UtilizadorTableModel.COL_NOME_COMPLETO).setPreferredWidth(240);
        tabela.getColumnModel().getColumn(UtilizadorTableModel.COL_PERFIL).setPreferredWidth(110);
        tabela.getColumnModel().getColumn(UtilizadorTableModel.COL_ESTADO).setPreferredWidth(100);
        tabela.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                if (!seleccionada) {
                    // Utilizadores desactivados aparecem a cinzento
                    c.setForeground(modelo.getUtilizador(linha).isActivo() ? t.getForeground() : Color.GRAY);
                }
                return c;
            }
        });

        // Este: formulario
        JPanel formulario = new JPanel(new GridBagLayout());
        formulario.setBorder(BorderFactory.createTitledBorder("Detalhes"));
        adicionarLinha(formulario, 0, "Utilizador:", campoUtilizador);
        adicionarLinha(formulario, 1, "Nome completo:", campoNomeCompleto);
        adicionarLinha(formulario, 2, "Perfil:", comboPerfil);
        adicionarLinha(formulario, 3, "Palavra-passe:", campoPalavraPasse);
        adicionarLinha(formulario, 4, "Confirmar:", campoConfirmacao);

        notaPalavraPasse.setForeground(Color.GRAY);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 5;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 4, 4, 4);
        formulario.add(notaPalavraPasse, c);       // so se ve num utilizador existente
        formulario.add(ajudaPalavraPasse, c);      // so se ve a criar (o mesmo sitio: nunca estao visiveis os dois)

        JPanel botoes = new JPanel(new GridLayout(2, 2, 6, 6));
        botoes.add(btnNovo);
        botoes.add(btnGuardar);
        botoes.add(btnEstado);
        botoes.add(btnRedefinir);
        c.gridy = 6;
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
        btnRedefinir.addActionListener(e -> redefinirPalavraPasse());
        campoUtilizador.addActionListener(e -> guardar());
        campoNomeCompleto.addActionListener(e -> guardar());
        campoPalavraPasse.addActionListener(e -> guardar());
        campoConfirmacao.addActionListener(e -> guardar());
    }

    private void aoSeleccionarLinha() {
        int linha = tabela.getSelectedRow();
        if (linha < 0) {
            return;
        }
        preencherFormulario(modelo.getUtilizador(linha));
        mensagem.setText(" ");
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Accoes
    // ------------------------------------------------------------------

    /** Prepara o formulario para criar um utilizador novo. */
    private void novo() {
        if (operacaoEmCurso) {
            return;
        }
        idEmEdicao = null;
        activoEmEdicao = true;
        campoUtilizador.setText("");
        campoNomeCompleto.setText("");
        comboPerfil.setSelectedItem(Perfil.VENDEDOR);
        limparPalavrasPasse();
        seleccaoSilenciosa(tabela::clearSelection);
        actualizarEstadoDoFormulario();
        mensagem.setText(" ");
        actualizarBotoes();
        campoUtilizador.requestFocusInWindow();
    }

    /** Cria (se nao ha utilizador em edicao) ou actualiza nome completo e perfil. As regras estao no servico. */
    private void guardar() {
        if (operacaoEmCurso) {
            return;
        }
        String nomeCompleto = campoNomeCompleto.getText();
        Perfil perfil = (Perfil) comboPerfil.getSelectedItem();
        Long id = idEmEdicao;

        if (id == null) {
            String nomeUtilizador = campoUtilizador.getText();
            String palavraPasse = new String(campoPalavraPasse.getPassword());
            String confirmacao = new String(campoConfirmacao.getPassword());

            // Verificacao simples de formulario (nao e regra de negocio): as duas palavras-passe tem de coincidir
            if (!palavraPasse.equals(confirmacao)) {
                mostrarErro("As palavras-passe nao coincidem.");
                campoConfirmacao.setText("");
                campoConfirmacao.requestFocusInWindow();
                return;
            }

            iniciarOperacao();
            Tarefa.<Long>executar(
                    () -> servico.criar(nomeUtilizador, nomeCompleto, palavraPasse, perfil).getId(),   // EM SEGUNDO PLANO
                    idCriado -> {                                                                      // NA EDT
                        limparPalavrasPasse();
                        idEmEdicao = idCriado;
                        activoEmEdicao = true;
                        mostrarSucesso("Utilizador criado.");
                        carregar(idCriado);
                    },
                    erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                    this::terminarOperacao);
        } else {
            iniciarOperacao();
            Tarefa.<Long>executar(
                    () -> {                                                                            // EM SEGUNDO PLANO
                        servico.actualizar(id, nomeCompleto, perfil);
                        return id;
                    },
                    idGuardado -> {                                                                    // NA EDT
                        mostrarSucesso("Utilizador actualizado.");
                        carregar(idGuardado);
                    },
                    erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                    this::terminarOperacao);
        }
    }

    /** Desactiva o utilizador em edicao, ou volta a activa-lo. */
    private void alterarEstado() {
        if (operacaoEmCurso || idEmEdicao == null) {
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
                    mostrarSucesso(desactivar ? "Utilizador desactivado." : "Utilizador activado.");
                    carregar(id);
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Pede uma palavra-passe nova num dialogo e redefine-a. So administradores (o servico recusa os outros). */
    private void redefinirPalavraPasse() {
        if (operacaoEmCurso || idEmEdicao == null) {
            return;
        }
        long id = idEmEdicao;
        char[] nova = pedirNovaPalavraPasse(campoUtilizador.getText());
        if (nova == null) {
            return;                                      // cancelou, ou as duas nao coincidiam
        }
        String novaPalavraPasse = new String(nova);
        Arrays.fill(nova, ' ');                          // boa pratica: nao deixar a palavra-passe num array

        iniciarOperacao();
        Tarefa.executarSemResultado(
                () -> servico.redefinirPalavraPasse(id, novaPalavraPasse),    // EM SEGUNDO PLANO
                () -> mostrarSucesso("Palavra-passe redefinida."),            // NA EDT
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /**
     * Dialogo MODAL: enquanto esta aberto, o resto da janela nao responde. O JOptionPane constroi-o
     * e so volta quando o utilizador carrega em OK ou em Cancelar.
     * @return a palavra-passe nova, ou null se cancelou ou se as duas caixas nao coincidem
     */
    private char[] pedirNovaPalavraPasse(String nomeUtilizador) {
        JPasswordField nova = new JPasswordField(20);
        JPasswordField confirmacao = new JPasswordField(20);
        JPanel painel = new JPanel(new GridLayout(0, 1, 0, 4));
        painel.add(new JLabel("Nova palavra-passe para " + nomeUtilizador + ":"));
        painel.add(nova);
        painel.add(new JLabel("Confirmar:"));
        painel.add(confirmacao);

        int opcao = JOptionPane.showConfirmDialog(this, painel, "Redefinir palavra-passe",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcao != JOptionPane.OK_OPTION) {
            return null;
        }
        if (!Arrays.equals(nova.getPassword(), confirmacao.getPassword())) {
            mostrarErro("As palavras-passe nao coincidem.");
            return null;
        }
        return nova.getPassword();
    }

    /**
     * Vai buscar a lista de utilizadores e mostra-a na tabela.
     * @param idParaSeleccionar utilizador a seleccionar quando a lista chegar (ou null)
     */
    private void carregar(Long idParaSeleccionar) {
        if (idParaSeleccionar != null) {
            seleccaoPendente = idParaSeleccionar;
        }
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<List<Utilizador>>executar(
                servico::listar,                         // EM SEGUNDO PLANO
                lista -> {                               // NA EDT
                    // Se entretanto se fez uma consulta mais recente, esta resposta ja nao interessa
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

    private void aplicarLista(List<Utilizador> lista) {
        seleccaoSilenciosa(() -> {
            modelo.setUtilizadores(lista);

            // Volta a destacar o utilizador em edicao (ou o que acabou de ser guardado)
            Long alvo = seleccaoPendente != null ? seleccaoPendente : idEmEdicao;
            int linha = alvo == null ? -1 : modelo.indiceDe(alvo);
            if (linha >= 0) {
                tabela.setRowSelectionInterval(linha, linha);
                tabela.scrollRectToVisible(tabela.getCellRect(linha, 0, true));
                if (seleccaoPendente != null) {
                    preencherFormulario(modelo.getUtilizador(linha));   // mostra os dados ja normalizados
                }
            }
        });
        seleccaoPendente = null;
        actualizarBotoes();
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    private void preencherFormulario(Utilizador u) {
        idEmEdicao = u.getId();
        activoEmEdicao = u.isActivo();
        campoUtilizador.setText(u.getNomeUtilizador());
        campoNomeCompleto.setText(u.getNomeCompleto());
        comboPerfil.setSelectedItem(u.getPerfil());
        limparPalavrasPasse();
        actualizarEstadoDoFormulario();
    }

    /**
     * Um utilizador novo: login e palavra-passe editaveis. Um utilizador existente: o login e a
     * palavra-passe so se mostram. Na PROPRIA conta, o perfil fica bloqueado (o servico nao deixa mudar).
     */
    private void actualizarEstadoDoFormulario() {
        boolean novo = idEmEdicao == null;
        boolean propriaConta = !novo && Objects.equals(idEmEdicao, idDaSessao);

        campoUtilizador.setEditable(novo);
        campoPalavraPasse.setEnabled(novo);
        campoConfirmacao.setEnabled(novo);
        notaPalavraPasse.setVisible(!novo);
        ajudaPalavraPasse.setVisible(novo);
        comboPerfil.setEnabled(!propriaConta);
    }

    private void limparPalavrasPasse() {
        campoPalavraPasse.setText("");
        campoConfirmacao.setText("");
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
        boolean livre = !operacaoEmCurso;
        boolean temSeleccao = idEmEdicao != null;
        boolean propriaConta = temSeleccao && Objects.equals(idEmEdicao, idDaSessao);

        btnNovo.setEnabled(livre);
        btnGuardar.setEnabled(livre);
        btnEstado.setEnabled(livre && temSeleccao && !propriaConta);   // ninguem desactiva a propria conta
        btnRedefinir.setEnabled(livre && temSeleccao);
        btnEstado.setText(!temSeleccao || activoEmEdicao ? "Desactivar" : "Activar");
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