package mz.sigev;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.config.DatabaseConfig;
import mz.sigev.persistence.CategoriaRepositoryJDBC;
import mz.sigev.persistence.ClienteRepositoryJDBC;
import mz.sigev.persistence.ConsultaVendasRepositoryJDBC;
import mz.sigev.persistence.MovimentoStockRepositoryJDBC;
import mz.sigev.persistence.ProdutoRepositoryJDBC;
import mz.sigev.persistence.UtilizadorRepositoryJDBC;
import mz.sigev.persistence.VendaRepositoryJDBC;
import mz.sigev.presentation.Aplicacao;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.ClienteRepository;
import mz.sigev.repository.ConsultaVendasRepository;
import mz.sigev.repository.MovimentoStockRepository;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.UtilizadorRepository;
import mz.sigev.repository.VendaRepository;
import mz.sigev.security.BCryptPasswordHasher;
import mz.sigev.security.PasswordHasher;
import mz.sigev.service.AuthService;
import mz.sigev.service.CategoriaService;
import mz.sigev.service.ClienteService;
import mz.sigev.service.DashboardService;
import mz.sigev.service.ProdutoService;
import mz.sigev.service.RelatorioService;
import mz.sigev.service.Sessao;
import mz.sigev.service.StockService;
import mz.sigev.service.UtilizadorService;
import mz.sigev.service.VendaService;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.time.Clock;

/**
 * Ponto de entrada. Monta as pecas, uma dentro da outra, passando cada dependencia pelo construtor:
 * configuracao -> fabrica de ligacoes -> repositorios -> servicos -> aplicacao (janelas).
 */
public class Main {

    public static void main(String[] args) {
        try {
            DatabaseConfig config = DatabaseConfig.carregar();
            ConnectionFactory fabrica = new ConnectionFactory(config);

            // Repositorios: o tipo das variaveis e a INTERFACE, so aqui se escolhe a implementacao JDBC
            UtilizadorRepository utilizadores = new UtilizadorRepositoryJDBC(fabrica);
            CategoriaRepository categorias = new CategoriaRepositoryJDBC(fabrica);
            ProdutoRepository produtos = new ProdutoRepositoryJDBC(fabrica);
            ClienteRepository clientes = new ClienteRepositoryJDBC(fabrica);
            VendaRepository vendas = new VendaRepositoryJDBC(fabrica);
            MovimentoStockRepository movimentos = new MovimentoStockRepositoryJDBC(fabrica);
            ConsultaVendasRepository consultas = new ConsultaVendasRepositoryJDBC(fabrica);

            PasswordHasher hasher = new BCryptPasswordHasher();
            Sessao sessao = new Sessao();     // partilhada: o login inicia-a e todos os servicos a consultam

            AuthService authService = new AuthService(utilizadores, hasher, sessao);
            UtilizadorService utilizadorService = new UtilizadorService(utilizadores, hasher, sessao);
            CategoriaService categoriaService = new CategoriaService(categorias, sessao);
            ProdutoService produtoService = new ProdutoService(produtos, categorias, sessao);
            ClienteService clienteService = new ClienteService(clientes, sessao);
            VendaService vendaService = new VendaService(vendas, produtos, clientes, sessao);
            StockService stockService = new StockService(movimentos, produtos, sessao);
            // O relogio do sistema: nos testes usa-se um relogio parado, aqui o verdadeiro
            DashboardService dashboardService =
                    new DashboardService(consultas, produtos, sessao, Clock.systemDefaultZone());
            // Historico de vendas e relatorio por datas (usa as mesmas consultas e a mesma sessao)
            RelatorioService relatorioService = new RelatorioService(consultas, sessao);

            Aplicacao aplicacao = new Aplicacao(authService, utilizadorService, categoriaService,
                    produtoService, clienteService, vendaService, stockService, dashboardService,
                    relatorioService);

            // Toda a criacao de componentes Swing acontece na Event Dispatch Thread
            SwingUtilities.invokeLater(() -> {
                usarAspectoDoSistema();
                aplicacao.arrancar();
            });
        } catch (IllegalStateException e) {
            // Falta o ficheiro de configuracao (ou o utilizador/palavra-passe da base de dados)
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, e.getMessage(),
                    "Erro de configuracao", JOptionPane.ERROR_MESSAGE));
        }
    }

    /** Usa o aspecto nativo do Windows em vez do aspecto Java por omissao. Se falhar, fica o por omissao. */
    private static void usarAspectoDoSistema() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // Sem problema: a aplicacao funciona com o aspecto por omissao
        }
    }
}