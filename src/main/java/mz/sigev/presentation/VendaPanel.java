package mz.sigev.presentation;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;

import mz.sigev.domain.Cliente;
import mz.sigev.domain.ItemVenda;
import mz.sigev.domain.Produto;
import mz.sigev.domain.Venda;
import mz.sigev.service.ClienteService;
import mz.sigev.service.ProdutoService;
import mz.sigev.service.VendaService;
import mz.sigev.util.ComprovativoVenda;
import mz.sigev.util.FormatoMoeda;

/**
 * Ecra de vendas: a esquerda procura-se e escolhe-se o produto; a direita esta o carrinho, o cliente,
 * o total e os botoes de confirmar e cancelar.
 *
 * Esta classe so trata da interface. As REGRAS (preco vindo da base de dados, stock, cliente activo,
 * carrinho do utilizador, transaccao) estao no VendaService. Todo o acesso aos servicos corre fora
 * da EDT, atraves de Tarefa.
 *
 * Regra de concorrencia: o carrinho so e alterado por UMA tarefa de cada vez (operacaoEmCurso).
 * Enquanto uma corre, a janela nao toca no carrinho; a interface so o le quando a tarefa termina.
 * Todos os outros campos sao lidos e escritos APENAS na EDT.
 */
public class VendaPanel extends JPanel {

    private static final int ATRASO_PESQUISA_MS = 300;
    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_SUCESSO = new Color(20, 120, 50);

    /** Numero inteiro sem sinal, ate 9 digitos (cabe sempre num int). */
    private static final Pattern INTEIRO = Pattern.compile("\\d{1,9}");

    /** Opcao "sem cliente" do combo: tem id null, e a venda fica a um cliente ocasional. */
    private static final Cliente OCASIONAL = new Cliente("Cliente ocasional", null, null);

    private final VendaService vendaServico;
    private final ProdutoService produtoServico;
    private final ClienteService clienteServico;
    private final String nomeVendedor;       // para o comprovativo

    // Produtos (esquerda)
    private final ProdutoTableModel modeloProdutos = new ProdutoTableModel();
    private final JTable tabelaProdutos = new JTable(modeloProdutos);
    private final JTextField campoPesquisa = new JTextField(18);
    private final JTextField campoQuantidade = new JTextField("1", 5);
    private final JButton btnAdicionar = new JButton("Adicionar ao carrinho");

    // Carrinho (direita)
    private final CarrinhoTableModel modeloCarrinho = new CarrinhoTableModel();
    private final JTable tabelaCarrinho = new JTable(modeloCarrinho);
    private final JButton btnAlterar = new JButton("Alterar quantidade");
    private final JButton btnRemover = new JButton("Remover");
    private final JComboBox<Cliente> comboCliente = new JComboBox<>();
    private final JLabel etiquetaTotal = new JLabel("0,00 MT", SwingConstants.RIGHT);
    private final JButton btnConfirmar = new JButton("Confirmar venda");
    private final JButton btnCancelar = new JButton("Cancelar venda");

    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    /** Espera 300 ms depois da ultima tecla antes de pesquisar (uma so consulta por pausa). */
    private final Timer temporizadorPesquisa = new Timer(ATRASO_PESQUISA_MS, e -> carregarProdutos());

    private Venda carrinho;                  // o carrinho actual: so uma tarefa de cada vez o altera
    private boolean operacaoEmCurso;         // true enquanto o carrinho e alterado ou a venda e confirmada
    private int numeroPedido;                // identifica a pesquisa de produtos mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public VendaPanel(VendaService vendaServico, ProdutoService produtoServico,
                      ClienteService clienteServico, String nomeVendedor) {
        super(new BorderLayout(0, 8));
        this.vendaServico = vendaServico;
        this.produtoServico = produtoServico;
        this.clienteServico = clienteServico;
        this.nomeVendedor = nomeVendedor;
        this.carrinho = vendaServico.novoCarrinho();     // so le a sessao: nao vai a base de dados
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        temporizadorPesquisa.setRepeats(false);
        construirInterface();
        ligarEventos();
        comboCliente.addItem(OCASIONAL);
        actualizarCarrinho();
        recarregar();
    }

    /** O painel de separadores chama isto ao mostrar este separador: produtos e clientes ficam actuais. */
    public void recarregar() {
        carregarProdutos();
        carregarClientes();
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface() {
        // ---- Esquerda: produtos ----
        tabelaProdutos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaProdutos.getTableHeader().setReorderingAllowed(false);
        tabelaProdutos.setFillsViewportHeight(true);
        tabelaProdutos.setRowHeight(24);
        esconderColunasQueAVendaNaoUsa();
        TableColumnModel colunas = tabelaProdutos.getColumnModel();    // agora so ha 4: codigo, nome, preco, stock
        colunas.getColumn(0).setPreferredWidth(80);
        colunas.getColumn(1).setPreferredWidth(180);
        colunas.getColumn(2).setPreferredWidth(100);
        colunas.getColumn(3).setPreferredWidth(60);
        tabelaProdutos.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                // O indice recebido e o da VISTA; como ha colunas escondidas, converte-se para o do MODELO
                int colunaDoModelo = t.convertColumnIndexToModel(coluna);
                setHorizontalAlignment(colunaDoModelo == ProdutoTableModel.COL_PRECO
                        || colunaDoModelo == ProdutoTableModel.COL_STOCK ? RIGHT : LEFT);
                if (!seleccionada) {
                    boolean stockBaixo = colunaDoModelo == ProdutoTableModel.COL_STOCK
                            && modeloProdutos.getProduto(linha).isStockBaixo();
                    c.setForeground(stockBaixo ? COR_ERRO : t.getForeground());
                }
                return c;
            }
        });

        JPanel pesquisa = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pesquisa.add(new JLabel("Pesquisar:"));
        pesquisa.add(campoPesquisa);

        JPanel acrescentar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        acrescentar.add(new JLabel("Quantidade:"));
        acrescentar.add(campoQuantidade);
        acrescentar.add(btnAdicionar);

        JPanel esquerda = new JPanel(new BorderLayout(0, 8));
        esquerda.setBorder(BorderFactory.createTitledBorder("Produtos"));
        esquerda.add(pesquisa, BorderLayout.NORTH);
        esquerda.add(new JScrollPane(tabelaProdutos), BorderLayout.CENTER);
        esquerda.add(acrescentar, BorderLayout.SOUTH);

        // ---- Direita: carrinho ----
        tabelaCarrinho.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabelaCarrinho.getTableHeader().setReorderingAllowed(false);
        tabelaCarrinho.setFillsViewportHeight(true);
        tabelaCarrinho.setRowHeight(24);
        tabelaCarrinho.getColumnModel().getColumn(CarrinhoTableModel.COL_CODIGO).setPreferredWidth(70);
        tabelaCarrinho.getColumnModel().getColumn(CarrinhoTableModel.COL_PRODUTO).setPreferredWidth(150);
        tabelaCarrinho.getColumnModel().getColumn(CarrinhoTableModel.COL_PRECO).setPreferredWidth(90);
        tabelaCarrinho.getColumnModel().getColumn(CarrinhoTableModel.COL_QUANTIDADE).setPreferredWidth(40);
        tabelaCarrinho.getColumnModel().getColumn(CarrinhoTableModel.COL_SUBTOTAL).setPreferredWidth(100);
        tabelaCarrinho.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valor, boolean seleccionada,
                                                           boolean comFoco, int linha, int coluna) {
                Component c = super.getTableCellRendererComponent(t, valor, seleccionada, comFoco, linha, coluna);
                setHorizontalAlignment(coluna >= CarrinhoTableModel.COL_PRECO ? RIGHT : LEFT);
                return c;
            }
        });

        JPanel botoesDoItem = new JPanel(new GridLayout(1, 2, 6, 0));
        botoesDoItem.add(btnAlterar);
        botoesDoItem.add(btnRemover);

        JPanel linhaCliente = new JPanel(new BorderLayout(8, 0));
        linhaCliente.add(new JLabel("Cliente:"), BorderLayout.WEST);
        linhaCliente.add(comboCliente, BorderLayout.CENTER);

        etiquetaTotal.setFont(etiquetaTotal.getFont().deriveFont(Font.BOLD, 26f));
        JPanel linhaTotal = new JPanel(new BorderLayout(8, 0));
        linhaTotal.add(new JLabel("Total:"), BorderLayout.WEST);
        linhaTotal.add(etiquetaTotal, BorderLayout.CENTER);

        JPanel botoesDaVenda = new JPanel(new GridLayout(1, 2, 6, 0));
        botoesDaVenda.add(btnConfirmar);
        botoesDaVenda.add(btnCancelar);

        JPanel rodapeDoCarrinho = new JPanel(new GridLayout(0, 1, 0, 8));
        rodapeDoCarrinho.add(botoesDoItem);
        rodapeDoCarrinho.add(linhaCliente);
        rodapeDoCarrinho.add(linhaTotal);
        rodapeDoCarrinho.add(botoesDaVenda);

        JPanel direita = new JPanel(new BorderLayout(0, 8));
        direita.setBorder(BorderFactory.createTitledBorder("Carrinho"));
        direita.add(new JScrollPane(tabelaCarrinho), BorderLayout.CENTER);
        direita.add(rodapeDoCarrinho, BorderLayout.SOUTH);

        // ---- Juntar: JSplitPane com uma divisoria que se arrasta ----
        JSplitPane divisao = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, esquerda, direita);
        divisao.setResizeWeight(0.5);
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

    /**
     * O ProdutoTableModel tem 7 colunas, mas a venda so precisa de 4. Em vez de criar outro modelo,
     * esconde-se as outras na VISTA (o modelo continua a te-las). Esconde-se pelo indice do modelo.
     */
    private void esconderColunasQueAVendaNaoUsa() {
        TableColumnModel colunas = tabelaProdutos.getColumnModel();
        int[] aEsconder = {ProdutoTableModel.COL_ESTADO, ProdutoTableModel.COL_MINIMO,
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

        // ListSelectionListener: os botoes so se activam quando ha uma linha seleccionada
        tabelaProdutos.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarBotoes();
            }
        });
        tabelaCarrinho.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarBotoes();
            }
        });

        // MouseListener: duplo clique num produto acrescenta-o ao carrinho
        tabelaProdutos.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    adicionar();
                }
            }
        });

        // ActionListener: botoes, e a tecla Enter no campo da quantidade
        btnAdicionar.addActionListener(e -> adicionar());
        campoQuantidade.addActionListener(e -> adicionar());
        btnAlterar.addActionListener(e -> alterarQuantidade());
        btnRemover.addActionListener(e -> remover());
        btnConfirmar.addActionListener(e -> confirmar());
        btnCancelar.addActionListener(e -> cancelar());
    }

    // ------------------------------------------------------------------
    // Accoes sobre o carrinho
    // ------------------------------------------------------------------

    /** Acrescenta o produto seleccionado ao carrinho, na quantidade escrita. */
    private void adicionar() {
        int linha = tabelaProdutos.getSelectedRow();
        if (operacaoEmCurso || linha < 0) {
            return;
        }
        Integer quantidade = lerInteiro(campoQuantidade.getText());
        if (quantidade == null) {
            mostrarErro("A quantidade tem de ser um numero inteiro, por exemplo 2.");
            campoQuantidade.requestFocusInWindow();
            return;
        }
        Produto produto = modeloProdutos.getProduto(linha);
        long produtoId = produto.getId();
        String nome = produto.getNome();
        Venda alvo = carrinho;

        iniciarOperacao();
        Tarefa.executarSemResultado(
                () -> vendaServico.adicionarProduto(alvo, produtoId, quantidade),   // EM SEGUNDO PLANO
                () -> {                                                             // NA EDT
                    campoQuantidade.setText("1");
                    mostrarSucesso("Acrescentado: " + quantidade + " x " + nome + ".");
                    actualizarCarrinho();
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Muda a quantidade do item seleccionado, num dialogo modal. */
    private void alterarQuantidade() {
        int linha = tabelaCarrinho.getSelectedRow();
        if (operacaoEmCurso || linha < 0) {
            return;
        }
        ItemVenda item = modeloCarrinho.getItem(linha);
        // Dialogo MODAL: enquanto esta aberto, o resto da janela nao responde. Devolve null se se cancelar.
        String texto = JOptionPane.showInputDialog(this,
                "Nova quantidade de " + item.getProdutoNome() + ":", String.valueOf(item.getQuantidade()));
        if (texto == null) {
            return;
        }
        Integer novaQuantidade = lerInteiro(texto);
        if (novaQuantidade == null) {
            mostrarErro("A quantidade tem de ser um numero inteiro, por exemplo 2.");
            return;
        }
        long produtoId = item.getProdutoId();
        Venda alvo = carrinho;

        iniciarOperacao();
        Tarefa.executarSemResultado(
                () -> vendaServico.alterarQuantidade(alvo, produtoId, novaQuantidade),   // EM SEGUNDO PLANO
                () -> {                                                                   // NA EDT
                    mostrarSucesso("Quantidade actualizada.");
                    actualizarCarrinho();
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Tira o item seleccionado do carrinho. */
    private void remover() {
        int linha = tabelaCarrinho.getSelectedRow();
        if (operacaoEmCurso || linha < 0) {
            return;
        }
        long produtoId = modeloCarrinho.getItem(linha).getProdutoId();
        Venda alvo = carrinho;

        iniciarOperacao();
        Tarefa.executarSemResultado(
                () -> vendaServico.removerProduto(alvo, produtoId),   // EM SEGUNDO PLANO
                () -> {                                               // NA EDT
                    mostrarSucesso("Produto removido do carrinho.");
                    actualizarCarrinho();
                },
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarOperacao);
    }

    /** Deita fora o carrinho (nada foi gravado, por isso nao ha nada para desfazer). */
    private void cancelar() {
        if (operacaoEmCurso || carrinho.estaVazio()) {
            return;
        }
        int opcao = JOptionPane.showConfirmDialog(this, "Deitar fora o carrinho e comecar de novo?",
                "Cancelar venda", JOptionPane.YES_NO_OPTION);
        if (opcao == JOptionPane.YES_OPTION) {
            novaVenda();
            mostrarSucesso("Venda cancelada.");
        }
    }

    /**
     * Confirma a venda. Num SO trabalho de segundo plano: associa o cliente e regista (transaccao).
     * Se correr bem, mostra o comprovativo e comeca uma venda nova. Se for recusada (sem stock,
     * preco alterado...), mostra a mensagem do servico e recarrega, para o vendedor ver os numeros actuais.
     */
    private void confirmar() {
        if (operacaoEmCurso || carrinho.estaVazio()) {
            return;
        }
        Venda alvo = carrinho;
        Cliente escolhido = (Cliente) comboCliente.getSelectedItem();
        Long clienteId = escolhido == null ? null : escolhido.getId();      // OCASIONAL tem id null
        String nomeCliente = clienteId == null ? null : escolhido.getNome();

        iniciarOperacao();
        Tarefa.<Venda>executar(
                () -> {                                                     // EM SEGUNDO PLANO
                    vendaServico.definirCliente(alvo, clienteId);
                    return vendaServico.confirmar(alvo);
                },
                registada -> {                                              // NA EDT
                    mostrarComprovativo(registada, nomeCliente);
                    novaVenda();
                    mostrarSucesso("Venda " + registada.getNumeroVenda() + " registada.");
                    recarregar();                                           // o stock mudou
                },
                erro -> {
                    mostrarErro(MensagensErro.paraUtilizador(erro));
                    recarregar();                                           // pode ter mudado stock, preco ou cliente
                },
                this::terminarOperacao);
    }

    /** Mostra o comprovativo num dialogo modal, com letra monoespacada para os valores ficarem alinhados. */
    private void mostrarComprovativo(Venda venda, String nomeCliente) {
        JTextArea area = new JTextArea(ComprovativoVenda.gerar(venda, nomeVendedor, nomeCliente));
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(460, 420));
        JOptionPane.showMessageDialog(this, scroll,
                "Venda " + venda.getNumeroVenda() + " registada", JOptionPane.INFORMATION_MESSAGE);
    }

    // ------------------------------------------------------------------
    // Carregar dados
    // ------------------------------------------------------------------

    /** Procura os produtos pelo texto escrito. So os activos: um produto desactivado nao se vende. */
    private void carregarProdutos() {
        String texto = campoPesquisa.getText();
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<List<Produto>>executar(
                () -> produtoServico.pesquisar(texto).stream().filter(Produto::isActivo).toList(),   // EM SEGUNDO PLANO
                lista -> {                                                                           // NA EDT
                    // Se entretanto se fez uma pesquisa mais recente, esta resposta ja nao interessa
                    if (pedido == numeroPedido) {
                        modeloProdutos.setDados(lista, Map.of());      // os nomes das categorias nao se mostram aqui
                        actualizarBotoes();
                    }
                },
                erro -> {
                    if (pedido == numeroPedido) {
                        mostrarErro(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    /** Vai buscar os clientes activos para o combo, conservando a escolha actual. */
    private void carregarClientes() {
        Cliente escolhido = (Cliente) comboCliente.getSelectedItem();
        Long idEscolhido = escolhido == null ? null : escolhido.getId();

        iniciarTarefa();
        Tarefa.<List<Cliente>>executar(
                () -> clienteServico.listar().stream().filter(Cliente::isActivo).toList(),   // EM SEGUNDO PLANO
                lista -> aplicarClientes(lista, idEscolhido),                                // NA EDT
                erro -> mostrarErro(MensagensErro.paraUtilizador(erro)),
                this::terminarTarefa);
    }

    private void aplicarClientes(List<Cliente> clientes, Long idEscolhido) {
        DefaultComboBoxModel<Cliente> novo = new DefaultComboBoxModel<>();
        novo.addElement(OCASIONAL);
        Cliente aSeleccionar = OCASIONAL;
        for (Cliente c : clientes) {
            novo.addElement(c);
            if (c.getId().equals(idEscolhido)) {
                aSeleccionar = c;
            }
        }
        comboCliente.setModel(novo);
        novo.setSelectedItem(aSeleccionar);
    }

    // ------------------------------------------------------------------
    // Estado da interface
    // ------------------------------------------------------------------

    /** Comeca uma venda nova: carrinho vazio, cliente ocasional, quantidade 1. */
    private void novaVenda() {
        carrinho = vendaServico.novoCarrinho();
        comboCliente.setSelectedItem(OCASIONAL);
        campoQuantidade.setText("1");
        actualizarCarrinho();
    }

    /** Mostra o carrinho na tabela e o total. So se chama quando nenhuma tarefa esta a alterar o carrinho. */
    private void actualizarCarrinho() {
        modeloCarrinho.setItens(carrinho.getItens());
        etiquetaTotal.setText(FormatoMoeda.formatar(carrinho.calcularTotal()));
        actualizarBotoes();
    }

    private void actualizarBotoes() {
        boolean livre = !operacaoEmCurso;
        boolean produtoSeleccionado = tabelaProdutos.getSelectedRow() >= 0;
        boolean itemSeleccionado = tabelaCarrinho.getSelectedRow() >= 0;
        // O "livre &&" vem primeiro de proposito: com uma tarefa a mexer no carrinho, nao se le o carrinho
        boolean carrinhoComItens = livre && !carrinho.estaVazio();

        btnAdicionar.setEnabled(livre && produtoSeleccionado);
        btnAlterar.setEnabled(livre && itemSeleccionado);
        btnRemover.setEnabled(livre && itemSeleccionado);
        btnConfirmar.setEnabled(carrinhoComItens);
        btnCancelar.setEnabled(carrinhoComItens);
        campoQuantidade.setEnabled(livre);
        comboCliente.setEnabled(livre);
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