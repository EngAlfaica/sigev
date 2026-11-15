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

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;

/**
 * Coordena as janelas: sabe qual esta aberta, abre a seguinte e fecha a anterior.
 * Implementa Navegacao, por isso as janelas so conhecem o contrato.
 */
public class Aplicacao implements Navegacao {

    private final AuthService authService;
    private final UtilizadorService utilizadorService;
    private final CategoriaService categoriaService;
    private final ProdutoService produtoService;
    private final ClienteService clienteService;
    private final VendaService vendaService;
    private final StockService stockService;
    private final DashboardService dashboardService;
    private final RelatorioService relatorioService;

    private JFrame janelaActual;

    public Aplicacao(AuthService authService, UtilizadorService utilizadorService,
                     CategoriaService categoriaService, ProdutoService produtoService,
                     ClienteService clienteService, VendaService vendaService,
                     StockService stockService, DashboardService dashboardService,
                     RelatorioService relatorioService) {
        this.authService = authService;
        this.utilizadorService = utilizadorService;
        this.categoriaService = categoriaService;
        this.produtoService = produtoService;
        this.clienteService = clienteService;
        this.vendaService = vendaService;
        this.stockService = stockService;
        this.dashboardService = dashboardService;
        this.relatorioService = relatorioService;
    }

    /**
     * Mostra a janela de arranque e, em segundo plano, pergunta se ja existe algum utilizador.
     * Sem utilizadores: configuracao inicial. Com utilizadores: login.
     */
    public void arrancar() {
        mostrar(new ArranqueFrame());

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return utilizadorService.precisaDePrimeiroAdministrador();   // consulta a base de dados
            }

            @Override
            protected void done() {
                try {
                    if (get()) {
                        mostrarConfiguracaoInicial();
                    } else {
                        mostrarLogin();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.exit(1);
                } catch (ExecutionException e) {
                    falhaNoArranque(e.getCause());
                }
            }
        }.execute();
    }

    @Override
    public void mostrarLogin() {
        mostrar(new LoginFrame(authService, this));
    }

    @Override
    public void mostrarConfiguracaoInicial() {
        mostrar(new ConfiguracaoInicialFrame(utilizadorService, this));
    }

    @Override
    public void mostrarDashboard(Utilizador utilizador) {
        // O ULTIMO argumento (this) e a Navegacao: sem ele o DashboardFrame nao compila
        mostrar(new DashboardFrame(utilizador, authService, categoriaService, produtoService,
                clienteService, utilizadorService, vendaService, stockService, dashboardService,
                relatorioService, this));
    }

    /** Mostra a nova janela ANTES de fechar a anterior: assim nunca ha um instante sem janelas abertas. */
    private void mostrar(JFrame nova) {
        JFrame anterior = janelaActual;
        janelaActual = nova;
        nova.setVisible(true);
        if (anterior != null) {
            anterior.dispose();
        }
    }

    private void falhaNoArranque(Throwable causa) {
        String[] opcoes = {"Tentar de novo", "Sair"};
        int escolha = JOptionPane.showOptionDialog(janelaActual,
                MensagensErro.paraUtilizador(causa),
                "Erro ao iniciar o SIGEV",
                JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE,
                null, opcoes, opcoes[0]);
        if (escolha == 0) {
            arrancar();
        } else {
            System.exit(0);
        }
    }
}