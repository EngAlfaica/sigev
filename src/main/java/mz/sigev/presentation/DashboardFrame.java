package mz.sigev.presentation;

import mz.sigev.domain.Utilizador;
import mz.sigev.service.AuthService;
import mz.sigev.service.CategoriaService;
import mz.sigev.service.ClienteService;
import mz.sigev.service.DashboardService;
import mz.sigev.service.ProdutoService;
import mz.sigev.service.RelatorioService;
import mz.sigev.service.StockService;
import mz.sigev.service.UtilizadorService;
import mz.sigev.service.VendaService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

/**
 * Painel principal: cabecalho com o utilizador e o botao de terminar sessao,
 * e um separador por modulo. Os modulos novos acrescentam-se aqui, um separador de cada vez.
 * Os separadores "Stock" e "Utilizadores" so existem para administradores.
 */
public class DashboardFrame extends JFrame {

    private final AuthService authService;
    private final Navegacao navegacao;

    public DashboardFrame(Utilizador utilizador, AuthService authService,
                          CategoriaService categoriaService, ProdutoService produtoService,
                          ClienteService clienteService, UtilizadorService utilizadorService,
                          VendaService vendaService, StockService stockService,
                          DashboardService dashboardService, RelatorioService relatorioService,
                          Navegacao navegacao) {
        super("SIGEV - Painel principal");
        this.authService = authService;
        this.navegacao = navegacao;

        DashboardPanel dashboardPanel = new DashboardPanel(dashboardService, utilizador.getNomeCompleto());
        ProdutoPanel produtoPanel = new ProdutoPanel(produtoService, categoriaService, utilizador.isAdmin());
        VendaPanel vendaPanel = new VendaPanel(vendaService, produtoService, clienteService,
                utilizador.getNomeCompleto());
        // Historico e relatorio num so ecra, para todos: o administrador ve as vendas de todos, o vendedor so as suas
        HistoricoRelatorioPanel historicoRelatorioPanel = new HistoricoRelatorioPanel(relatorioService);
        // So os administradores tem o painel de stock (o StockService recusa os outros)
        StockPanel stockPanel = utilizador.isAdmin()
                ? new StockPanel(stockService, produtoService, utilizadorService)
                : null;

        JTabbedPane separadores = new JTabbedPane();
        separadores.addTab("Inicio", dashboardPanel);
        separadores.addTab("Vendas", vendaPanel);
        separadores.addTab("Historico e relatorios", historicoRelatorioPanel);
        separadores.addTab("Categorias", new CategoriaPanel(categoriaService, utilizador.isAdmin()));
        separadores.addTab("Produtos", produtoPanel);
        if (stockPanel != null) {
            separadores.addTab("Stock", stockPanel);
        }
        separadores.addTab("Clientes", new ClientePanel(clienteService, utilizador.isAdmin()));
        if (utilizador.isAdmin()) {
            separadores.addTab("Utilizadores", new UtilizadorPanel(utilizadorService, utilizador.getId()));
        }

        // ChangeListener: avisa quando se muda de separador.
        // Ao abrir "Inicio", "Produtos", "Vendas", "Historico e relatorios" ou "Stock", recarrega para ver
        // o que mudou noutro separador (vendas feitas, stock depois de uma venda ou de uma entrada, ...).
        separadores.addChangeListener(e -> {
            Object seleccionado = separadores.getSelectedComponent();
            if (seleccionado == dashboardPanel) {
                dashboardPanel.recarregar();
            } else if (seleccionado == produtoPanel) {
                produtoPanel.recarregar();
            } else if (seleccionado == vendaPanel) {
                vendaPanel.recarregar();
            } else if (seleccionado == historicoRelatorioPanel) {
                historicoRelatorioPanel.recarregar();
            } else if (stockPanel != null && seleccionado == stockPanel) {
                stockPanel.recarregar();
            }
        });

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(construirCabecalho(utilizador), BorderLayout.NORTH);
        raiz.add(separadores, BorderLayout.CENTER);
        setContentPane(raiz);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(960, 540));
        setSize(1180, 680);
        setLocationRelativeTo(null);
    }

    private JPanel construirCabecalho(Utilizador utilizador) {
        JLabel titulo = new JLabel("SIGEV");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 20f));

        JLabel quem = new JLabel(utilizador.getNomeCompleto() + "  (" + utilizador.getPerfil() + ")");

        JButton btnTerminar = new JButton("Terminar sessao");
        btnTerminar.addActionListener(e -> terminarSessao());

        JPanel direita = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        direita.setOpaque(false);
        direita.add(quem);
        direita.add(btnTerminar);

        JPanel cabecalho = new JPanel(new BorderLayout());
        cabecalho.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(8, 16, 8, 16)));
        cabecalho.add(titulo, BorderLayout.WEST);
        cabecalho.add(direita, BorderLayout.EAST);
        return cabecalho;
    }

    private void terminarSessao() {
        authService.terminarSessao();     // instantaneo: nao precisa de SwingWorker
        navegacao.mostrarLogin();
    }
}