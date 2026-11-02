package mz.sigev.presentation;

import mz.sigev.service.DashboardService;
import mz.sigev.service.DashboardService.Indicadores;
import mz.sigev.util.FormatoMoeda;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Pagina inicial: os numeros do dia (produtos activos, stock baixo, vendas e valor de hoje) e as vendas
 * recentes. So MOSTRA: os numeros e a regra de quem ve o que (um vendedor so ve as suas vendas)
 * vem do DashboardService. Os dados carregam fora da EDT, atraves de Tarefa.
 *
 * Todos os campos desta classe sao lidos e escritos APENAS na EDT.
 */
public class DashboardPanel extends JPanel {

    private static final Color COR_ERRO = new Color(180, 30, 30);
    private static final Color COR_NOTA = Color.GRAY;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final DashboardService servico;
    private final Color corNormal = new JLabel().getForeground();    // a cor de texto por omissao do aspecto

    private final JLabel subtitulo = new JLabel(" ");
    private final JLabel actualizadoEm = new JLabel(" ");
    private final JButton btnActualizar = new JButton("Actualizar");

    // Os quatro cartoes: cada um tem um valor grande e uma nota pequena por baixo
    private final JLabel valorActivos = new JLabel("-", SwingConstants.CENTER);
    private final JLabel notaActivos = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel valorBaixo = new JLabel("-", SwingConstants.CENTER);
    private final JLabel notaBaixo = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel valorVendas = new JLabel("-", SwingConstants.CENTER);
    private final JLabel notaVendas = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel valorTotal = new JLabel("-", SwingConstants.CENTER);
    private final JLabel notaTotal = new JLabel(" ", SwingConstants.CENTER);

    private final VendaResumoTableModel modelo = new VendaResumoTableModel();
    private final JTable tabela = new JTable(modelo);
    private final JLabel tituloTabela = new JLabel("Vendas recentes");

    private final JLabel mensagem = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();

    private int numeroPedido;                // identifica o carregamento mais recente
    private int tarefasEmCurso;              // para a barra de progresso

    public DashboardPanel(DashboardService servico, String nomeUtilizador) {
        super(new BorderLayout(0, 16));
        this.servico = servico;
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        construirInterface(nomeUtilizador);
        btnActualizar.addActionListener(e -> recarregar());
        recarregar();
    }

    /** O painel de separadores chama isto ao mostrar este separador: os numeros ficam sempre actuais. */
    public void recarregar() {
        int pedido = ++numeroPedido;

        iniciarTarefa();
        Tarefa.<Indicadores>executar(
                servico::carregar,                       // EM SEGUNDO PLANO
                indicadores -> {                         // NA EDT
                    // Se entretanto se pediu outro carregamento, esta resposta ja nao interessa
                    if (pedido == numeroPedido) {
                        mostrar(indicadores);
                    }
                },
                erro -> {
                    if (pedido == numeroPedido) {
                        mensagem.setForeground(COR_ERRO);
                        mensagem.setText(MensagensErro.paraUtilizador(erro));
                    }
                },
                this::terminarTarefa);
    }

    // ------------------------------------------------------------------
    // Construcao da interface
    // ------------------------------------------------------------------

    private void construirInterface(String nomeUtilizador) {
        // ---- Cabecalho ----
        JLabel titulo = new JLabel("Resumo de hoje");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 24f));
        JLabel boasVindas = new JLabel("Bem-vindo, " + nomeUtilizador);
        subtitulo.setForeground(COR_NOTA);

        JPanel textos = new JPanel(new GridLayout(3, 1, 0, 2));
        textos.setOpaque(false);
        textos.add(titulo);
        textos.add(boasVindas);
        textos.add(subtitulo);

        actualizadoEm.setForeground(COR_NOTA);
        JPanel accoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        accoes.setOpaque(false);
        accoes.add(actualizadoEm);
        accoes.add(btnActualizar);

        JPanel cabecalho = new JPanel(new BorderLayout());
        cabecalho.setOpaque(false);
        cabecalho.add(textos, BorderLayout.WEST);
        cabecalho.add(accoes, BorderLayout.EAST);

        // ---- Cartoes ----
        JPanel cartoes = new JPanel(new GridLayout(1, 4, 12, 0));
        cartoes.add(criarCartao("Produtos activos", valorActivos, notaActivos));
        cartoes.add(criarCartao("Stock baixo", valorBaixo, notaBaixo));
        cartoes.add(criarCartao("Vendas de hoje", valorVendas, notaVendas));
        cartoes.add(criarCartao("Valor das vendas de hoje", valorTotal, notaTotal));

        // ---- Tabela de vendas recentes ----
        tabela.getTableHeader().setReorderingAllowed(false);
        tabela.setFillsViewportHeight(true);
        tabela.setRowHeight(24);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_NUMERO).setPreferredWidth(90);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_DATA).setPreferredWidth(130);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_VENDEDOR).setPreferredWidth(160);
        tabela.getColumnModel().getColumn(VendaResumoTableModel.COL_CLIENTE).setPreferredWidth(160);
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

        tituloTabela.setFont(tituloTabela.getFont().deriveFont(Font.BOLD, 14f));
        JPanel painelTabela = new JPanel(new BorderLayout(0, 6));
        painelTabela.setOpaque(false);
        painelTabela.add(tituloTabela, BorderLayout.NORTH);
        painelTabela.add(new JScrollPane(tabela), BorderLayout.CENTER);

        JPanel centro = new JPanel(new BorderLayout(0, 16));
        centro.setOpaque(false);
        centro.add(cartoes, BorderLayout.NORTH);
        centro.add(painelTabela, BorderLayout.CENTER);

        // ---- Rodape ----
        barra.setIndeterminate(true);
        barra.setPreferredSize(new Dimension(140, 14));
        barra.setVisible(false);
        JPanel sul = new JPanel(new BorderLayout(8, 0));
        sul.setOpaque(false);
        sul.add(mensagem, BorderLayout.CENTER);
        sul.add(barra, BorderLayout.EAST);

        add(cabecalho, BorderLayout.NORTH);
        add(centro, BorderLayout.CENTER);
        add(sul, BorderLayout.SOUTH);
    }

    /** Um cartao: titulo pequeno, valor grande e uma nota. As etiquetas do valor e da nota mudam depois. */
    private JPanel criarCartao(String titulo, JLabel valor, JLabel nota) {
        JLabel etiqueta = new JLabel(titulo, SwingConstants.CENTER);
        etiqueta.setForeground(COR_NOTA);
        valor.setFont(valor.getFont().deriveFont(Font.BOLD, 30f));
        nota.setForeground(COR_NOTA);
        nota.setFont(nota.getFont().deriveFont(Font.PLAIN, 11f));

        JPanel cartao = new JPanel(new GridLayout(3, 1, 0, 4));
        // Borda composta: uma linha por fora e uma margem por dentro
        cartao.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(14, 12, 14, 12)));
        cartao.add(etiqueta);
        cartao.add(valor);
        cartao.add(nota);
        return cartao;
    }

    // ------------------------------------------------------------------
    // Mostrar os dados
    // ------------------------------------------------------------------

    private void mostrar(Indicadores indicadores) {
        valorActivos.setText(String.valueOf(indicadores.produtosActivos()));
        notaActivos.setText("No catalogo");

        boolean haStockBaixo = indicadores.produtosComStockBaixo() > 0;
        valorBaixo.setText(String.valueOf(indicadores.produtosComStockBaixo()));
        valorBaixo.setForeground(haStockBaixo ? COR_ERRO : corNormal);   // vermelho quando ha a repor
        notaBaixo.setText(haStockBaixo ? "Ha produtos a repor" : "Tudo em ordem");

        valorVendas.setText(String.valueOf(indicadores.vendasHoje()));
        notaVendas.setText(indicadores.apenasDoUtilizador() ? "As suas vendas" : "De todos os vendedores");

        valorTotal.setText(FormatoMoeda.formatar(indicadores.valorHoje()));
        notaTotal.setText("Vendas concluidas");

        subtitulo.setText(indicadores.apenasDoUtilizador()
                ? "Os numeros e as vendas abaixo sao so as suas."
                : "Os numeros e as vendas abaixo sao de todos os vendedores.");

        modelo.setVendas(indicadores.vendasRecentes());
        tituloTabela.setText(indicadores.vendasRecentes().isEmpty()
                ? "Vendas recentes: ainda nao ha vendas."
                : "Vendas recentes");

        actualizadoEm.setText("Actualizado as " + LocalTime.now().format(HORA));
        mensagem.setText(" ");
    }

    private void iniciarTarefa() {
        tarefasEmCurso++;
        barra.setVisible(true);
        btnActualizar.setEnabled(false);
    }

    private void terminarTarefa() {
        tarefasEmCurso--;
        if (tarefasEmCurso == 0) {
            barra.setVisible(false);
            btnActualizar.setEnabled(true);
        }
    }
}