package mz.sigev.service;

import mz.sigev.domain.Cliente;
import mz.sigev.domain.EstadoVenda;
import mz.sigev.domain.ItemVenda;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Produto;
import mz.sigev.domain.Venda;
import mz.sigev.repository.RepositoryException;
import mz.sigev.repository.VendaRecusadaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: nao precisa de PostgreSQL, usa repositorios em memoria. */
class VendaServiceTest {

    private Sessao sessao;
    private ProdutoRepositoryEmMemoria produtos;
    private ClienteRepositoryEmMemoria clientes;
    private VendaRepositoryEmMemoria vendas;
    private VendaService servico;
    private Long agua;       // 10 em stock, a 35.00
    private Long arroz;      // 10 em stock, a 450.50

    @BeforeEach
    void preparar() {
        sessao = new Sessao();
        SessaoDeTeste.passarParaVendedor(sessao);                // vendedor "maria", com id 2
        produtos = new ProdutoRepositoryEmMemoria();
        clientes = new ClienteRepositoryEmMemoria();
        vendas = new VendaRepositoryEmMemoria();
        servico = new VendaService(vendas, produtos, clientes, sessao);

        agua = produtos.inserir(produto("BEB001", "Agua mineral", "35.00", true)).getId();
        arroz = produtos.inserir(produto("MER001", "Arroz 5kg", "450.50", true)).getId();
    }

    private Produto produto(String codigo, String nome, String preco, boolean activo) {
        Produto p = new Produto();
        p.setCodigo(codigo);
        p.setNome(nome);
        p.setPrecoVenda(new BigDecimal(preco));
        p.setQuantidadeStock(10);
        p.setStockMinimo(2);
        p.setCategoriaId(1L);
        p.setActivo(activo);
        return p;
    }

    private Long novoCliente(String nome, boolean activo) {
        Cliente c = new Cliente(nome, null, null);
        c.setActivo(activo);
        return clientes.inserir(c).getId();
    }

    // ---------------- carrinho ----------------

    @Test
    void novoCarrinhoPertenceAoUtilizadorDaSessaoEEstaVazio() {
        Venda carrinho = servico.novoCarrinho();

        assertEquals(2L, carrinho.getUtilizadorId());
        assertTrue(carrinho.estaVazio());
        assertNull(carrinho.getId());                            // ainda nao esta registado
    }

    @Test
    void oPrecoVemDaBaseDeDadosEMaisNadaEPassadoPelaJanela() {
        Venda carrinho = servico.novoCarrinho();

        servico.adicionarProduto(carrinho, agua, 3);             // so o id e a quantidade

        ItemVenda item = carrinho.getItens().get(0);
        assertEquals("BEB001", item.getProdutoCodigo());
        assertEquals("Agua mineral", item.getProdutoNome());
        assertEquals(3, item.getQuantidade());
        assertEquals(0, new BigDecimal("35.00").compareTo(item.getPrecoUnitario()));
        assertEquals(new BigDecimal("105.00"), carrinho.calcularTotal());
    }

    @Test
    void adicionarOMesmoProdutoSomaAQuantidade() {
        Venda carrinho = servico.novoCarrinho();

        servico.adicionarProduto(carrinho, agua, 3);
        servico.adicionarProduto(carrinho, agua, 2);

        assertEquals(1, carrinho.getItens().size());
        assertEquals(5, carrinho.getItens().get(0).getQuantidade());
    }

    @Test
    void adicionarRejeitaQuantidadeZeroNegativaOuExcessiva() {
        Venda carrinho = servico.novoCarrinho();

        ValidacaoException zero = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, agua, 0));
        assertEquals("A quantidade tem de ser maior que zero.", zero.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.adicionarProduto(carrinho, agua, -1));

        ValidacaoException alta = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, agua, 1_000_001));
        assertEquals("A quantidade nao pode ser superior a 1000000.", alta.getMessage());

        assertTrue(carrinho.estaVazio());
    }

    @Test
    void adicionarRejeitaProdutoInexistenteOuDesactivado() {
        Venda carrinho = servico.novoCarrinho();
        Long desactivado = produtos.inserir(produto("HIG001", "Sabonete", "30.00", false)).getId();

        ValidacaoException inexistente = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, 999L, 1));
        assertEquals("Produto nao encontrado.", inexistente.getMessage());

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, desactivado, 1));
        assertEquals("O produto Sabonete esta desactivado.", erro.getMessage());

        assertTrue(carrinho.estaVazio());
    }

    @Test
    void adicionarRejeitaQuantidadeMaiorQueOStock() {
        Venda carrinho = servico.novoCarrinho();

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, agua, 11));

        assertEquals("Stock insuficiente de Agua mineral: disponivel 10.", erro.getMessage());
        assertTrue(carrinho.estaVazio());
    }

    @Test
    void oStockContaOQueJaEstaNoCarrinho() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 8);

        // 8 que ja la estao + 3 = 11, mas so ha 10
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, agua, 3));

        assertEquals("Stock insuficiente de Agua mineral: disponivel 10, ja tem 8 no carrinho.",
                erro.getMessage());
        assertEquals(8, carrinho.getItens().get(0).getQuantidade());   // nada mudou
    }

    @Test
    void adicionarRecusaSeOPrecoMudouDesdeQueOProdutoFoiParaOCarrinho() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);

        Produto p = produtos.procurarPorId(agua).orElseThrow();
        p.setPrecoVenda(new BigDecimal("40.00"));                // um administrador muda o preco
        produtos.actualizar(p);

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, agua, 1));

        assertEquals("O preco de Agua mineral mudou desde que o adicionou ao carrinho. "
                + "Remova-o e adicione-o de novo.", erro.getMessage());
        assertEquals(1, carrinho.getItens().get(0).getQuantidade());
    }

    @Test
    void alterarQuantidadeMudaOCarrinho() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 3);

        servico.alterarQuantidade(carrinho, agua, 5);

        assertEquals(5, carrinho.getItens().get(0).getQuantidade());
        assertEquals(new BigDecimal("175.00"), carrinho.calcularTotal());
    }

    @Test
    void alterarQuantidadeRejeitaProdutoForaDoCarrinhoZeroEAcimaDoStock() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 3);

        ValidacaoException foraDoCarrinho = assertThrows(ValidacaoException.class,
                () -> servico.alterarQuantidade(carrinho, arroz, 1));
        assertEquals("O produto nao esta no carrinho.", foraDoCarrinho.getMessage());

        ValidacaoException zero = assertThrows(ValidacaoException.class,
                () -> servico.alterarQuantidade(carrinho, agua, 0));
        assertEquals("A quantidade tem de ser maior que zero.", zero.getMessage());

        ValidacaoException acimaDoStock = assertThrows(ValidacaoException.class,
                () -> servico.alterarQuantidade(carrinho, agua, 11));
        assertEquals("Stock insuficiente de Agua mineral: disponivel 10.", acimaDoStock.getMessage());

        assertEquals(3, carrinho.getItens().get(0).getQuantidade());   // continua a quantidade original
    }

    @Test
    void removerProdutoTiraDoCarrinhoERecusaSeNaoEstiver() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 3);
        servico.adicionarProduto(carrinho, arroz, 2);

        servico.removerProduto(carrinho, agua);

        assertEquals(1, carrinho.getItens().size());
        assertEquals(new BigDecimal("901.00"), carrinho.calcularTotal());

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.removerProduto(carrinho, agua));
        assertEquals("O produto nao esta no carrinho.", erro.getMessage());
    }

    // ---------------- confirmar ----------------

    @Test
    void confirmarRegistaAVendaComOTotalCertoEOUtilizadorDaSessao() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 3);             // 105.00
        servico.adicionarProduto(carrinho, arroz, 2);            // 901.00

        Venda registada = servico.confirmar(carrinho);

        assertSame(carrinho, registada);
        assertNotNull(registada.getId());
        assertEquals(EstadoVenda.CONCLUIDA, registada.getEstado());
        assertEquals(new BigDecimal("1006.00"), registada.getTotal());
        assertEquals(2L, registada.getUtilizadorId());
        assertEquals(1, vendas.totalVendas());
    }

    @Test
    void confirmarRecusaUmCarrinhoVazio() {
        Venda carrinho = servico.novoCarrinho();

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));

        assertEquals("O carrinho esta vazio.", erro.getMessage());
        assertEquals(0, vendas.totalVendas());
    }

    @Test
    void confirmarTraduzARecusaPorStockInsuficiente() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, arroz, 5);
        // Entretanto outra venda levou o arroz: a transaccao descobre que so restam 3
        vendas.programarFalha(VendaRecusadaException.stockInsuficiente(arroz, "Arroz 5kg", 3, 5));

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));

        assertEquals("Stock insuficiente de Arroz 5kg: disponivel 3, pedido 5.", erro.getMessage());
        assertNull(carrinho.getId());                            // nada foi registado
        assertEquals(0, vendas.totalVendas());
    }

    @Test
    void confirmarTraduzARecusaPorPrecoAlterado() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);
        vendas.programarFalha(
                VendaRecusadaException.precoAlterado(agua, "Agua mineral", new BigDecimal("40.00")));

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));

        assertEquals("O preco de Agua mineral mudou para 40,00 MT. "
                + "Remova-o do carrinho e adicione-o de novo.", erro.getMessage());
    }

    @Test
    void confirmarTraduzARecusaPorProdutoIndisponivel() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);

        vendas.programarFalha(VendaRecusadaException.produtoIndisponivel(agua, "Agua mineral"));
        ValidacaoException comNome = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));
        assertEquals("O produto Agua mineral ja nao esta disponivel para venda. "
                + "Remova-o do carrinho.", comNome.getMessage());

        vendas.programarFalha(VendaRecusadaException.produtoIndisponivel(agua, null));
        ValidacaoException semNome = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));
        assertEquals("Um dos produtos do carrinho ja nao existe. Remova-o do carrinho.",
                semNome.getMessage());
    }

    @Test
    void umaFalhaTecnicaNaoETraduzidaESobeTalComoEstava() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);
        vendas.programarFalha(new RepositoryException("Erro ao registar a venda"));

        RepositoryException erro = assertThrows(RepositoryException.class,
                () -> servico.confirmar(carrinho));

        assertEquals("Erro ao registar a venda", erro.getMessage());
        assertEquals(0, vendas.totalVendas());
    }

    @Test
    void umaVendaJaRegistadaNaoPodeSerAlteradaNemConfirmadaDeNovo() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);
        servico.confirmar(carrinho);

        String mensagem = "Esta venda ja foi registada: comece uma venda nova.";
        assertEquals(mensagem, assertThrows(ValidacaoException.class,
                () -> servico.adicionarProduto(carrinho, arroz, 1)).getMessage());
        assertThrows(ValidacaoException.class, () -> servico.alterarQuantidade(carrinho, agua, 2));
        assertThrows(ValidacaoException.class, () -> servico.removerProduto(carrinho, agua));
        assertEquals(mensagem, assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho)).getMessage());     // um duplo clique nao regista duas vezes

        assertEquals(1, vendas.totalVendas());
    }

    // ---------------- permissoes ----------------

    @Test
    void umCarrinhoDeOutroUtilizadorERecusado() {
        Venda carrinhoDaMaria = servico.novoCarrinho();
        servico.adicionarProduto(carrinhoDaMaria, agua, 1);

        // Outra pessoa (o administrador, id 1) inicia sessao com o carrinho da Maria ainda em memoria
        sessao.iniciar(SessaoDeTeste.utilizador(1L, "admin", Perfil.ADMIN));

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinhoDaMaria));
        assertEquals("Este carrinho pertence a outro utilizador.", erro.getMessage());
        assertThrows(ValidacaoException.class, () -> servico.adicionarProduto(carrinhoDaMaria, agua, 1));

        assertEquals(0, vendas.totalVendas());
    }

    @Test
    void semSessaoNenhumaOperacaoDeVendaEPermitida() {
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.novoCarrinho());
        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.adicionarProduto(carrinho, agua, 1));
        assertThrows(AcessoNegadoException.class, () -> servico.alterarQuantidade(carrinho, agua, 2));
        assertThrows(AcessoNegadoException.class, () -> servico.removerProduto(carrinho, agua));
        assertThrows(AcessoNegadoException.class, () -> servico.confirmar(carrinho));

        assertEquals(0, vendas.totalVendas());
    }

    @Test
    void umAdministradorTambemPodeVender() {
        sessao.iniciar(SessaoDeTeste.utilizador(1L, "admin", Perfil.ADMIN));
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 2);

        servico.confirmar(carrinho);

        assertEquals(1L, carrinho.getUtilizadorId());
        assertEquals(1, vendas.totalVendas());
    }

    // ---------------- cliente ----------------

    @Test
    void definirClienteAssociaUmClienteActivoAoCarrinho() {
        Long maria = novoCliente("Maria Santos", true);
        Venda carrinho = servico.novoCarrinho();

        servico.definirCliente(carrinho, maria);

        assertEquals(maria, carrinho.getClienteId());
    }

    @Test
    void definirClienteNuloVoltaAVendaAClienteOcasional() {
        Long maria = novoCliente("Maria Santos", true);
        Venda carrinho = servico.novoCarrinho();
        servico.definirCliente(carrinho, maria);

        servico.definirCliente(carrinho, null);

        assertNull(carrinho.getClienteId());
    }

    @Test
    void definirClienteRejeitaClienteInexistenteOuDesactivado() {
        Long desactivado = novoCliente("Joao Antigo", false);
        Venda carrinho = servico.novoCarrinho();

        ValidacaoException inexistente = assertThrows(ValidacaoException.class,
                () -> servico.definirCliente(carrinho, 999L));
        assertEquals("Cliente nao encontrado.", inexistente.getMessage());

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.definirCliente(carrinho, desactivado));
        assertEquals("O cliente Joao Antigo esta desactivado.", erro.getMessage());

        assertNull(carrinho.getClienteId());                     // o carrinho nao ficou com nenhum dos dois
    }

    @Test
    void confirmarVerificaDeNovoOClienteDesactivadoEntretanto() {
        Long maria = novoCliente("Maria Santos", true);
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 1);
        servico.definirCliente(carrinho, maria);

        clientes.alterarEstado(maria, false);                    // um administrador desactiva-a entretanto

        ValidacaoException desactivada = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));
        assertEquals("O cliente Maria Santos esta desactivado.", desactivada.getMessage());

        // Mesmo um cliente posto directamente no carrinho (sem passar por definirCliente) e verificado
        carrinho.setClienteId(999L);
        ValidacaoException inexistente = assertThrows(ValidacaoException.class,
                () -> servico.confirmar(carrinho));
        assertEquals("Cliente nao encontrado.", inexistente.getMessage());

        assertEquals(0, vendas.totalVendas());                   // nenhuma das duas tentativas registou nada
    }

    @Test
    void umaVendaComClienteFicaRegistadaComOClienteCerto() {
        Long maria = novoCliente("Maria Santos", true);
        Venda carrinho = servico.novoCarrinho();
        servico.adicionarProduto(carrinho, agua, 2);
        servico.definirCliente(carrinho, maria);

        servico.confirmar(carrinho);

        assertEquals(maria, carrinho.getClienteId());
        assertEquals(maria, vendas.procurarPorId(carrinho.getId()).orElseThrow().getClienteId());
    }

    @Test
    void definirClienteExigeSessaoECarrinhoProprio() {
        Long maria = novoCliente("Maria Santos", true);
        Venda carrinho = servico.novoCarrinho();

        // Outro utilizador com o carrinho da Maria ainda em memoria
        sessao.iniciar(SessaoDeTeste.utilizador(1L, "admin", Perfil.ADMIN));
        ValidacaoException outro = assertThrows(ValidacaoException.class,
                () -> servico.definirCliente(carrinho, maria));
        assertEquals("Este carrinho pertence a outro utilizador.", outro.getMessage());

        // Sem sessao
        sessao.terminar();
        assertThrows(AcessoNegadoException.class, () -> servico.definirCliente(carrinho, maria));

        assertNull(carrinho.getClienteId());
    }
}