package mz.sigev.service;

import mz.sigev.domain.Cliente;
import mz.sigev.domain.ItemVenda;
import mz.sigev.domain.Produto;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.Venda;
import mz.sigev.repository.ClienteRepository;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.VendaRecusadaException;
import mz.sigev.repository.VendaRepository;
import mz.sigev.util.FormatoMoeda;

import java.util.Objects;
import java.util.Optional;

/**
 * Regras do carrinho e da confirmacao da venda.
 * Depende de INTERFACES, nunca do JDBC.
 *
 * A janela so passa o id do produto e a quantidade: o PRECO vem sempre da base de dados.
 * As verificacoes de stock feitas aqui sao um AVISO CEDO ao vendedor; a decisao final e da
 * transaccao do VendaRepository, que verifica tudo com os produtos bloqueados.
 *
 * O cliente e opcional (venda a cliente ocasional). Se houver cliente, tem de existir e estar activo:
 * verifica-se ao escolhe-lo (definirCliente) e DE NOVO ao confirmar, porque pode ter sido
 * desactivado entretanto.
 *
 * Permissoes: qualquer utilizador com sessao pode vender. Cada carrinho pertence a quem o criou.
 * Cancelar uma venda e simplesmente deitar fora o carrinho (nada foi gravado).
 */
public class VendaService {

    private static final int MAX_QUANTIDADE = 1_000_000;

    private static final String MSG_QUANTIDADE_INVALIDA = "A quantidade tem de ser maior que zero.";
    private static final String MSG_QUANTIDADE_ALTA = "A quantidade nao pode ser superior a " + MAX_QUANTIDADE + ".";
    private static final String MSG_PRODUTO_NAO_ENCONTRADO = "Produto nao encontrado.";
    private static final String MSG_NAO_ESTA_NO_CARRINHO = "O produto nao esta no carrinho.";
    private static final String MSG_CARRINHO_VAZIO = "O carrinho esta vazio.";
    private static final String MSG_JA_REGISTADA = "Esta venda ja foi registada: comece uma venda nova.";
    private static final String MSG_OUTRO_UTILIZADOR = "Este carrinho pertence a outro utilizador.";
    private static final String MSG_CLIENTE_NAO_ENCONTRADO = "Cliente nao encontrado.";

    private final VendaRepository vendas;
    private final ProdutoRepository produtos;
    private final ClienteRepository clientes;
    private final Sessao sessao;

    public VendaService(VendaRepository vendas, ProdutoRepository produtos,
                        ClienteRepository clientes, Sessao sessao) {
        this.vendas = vendas;
        this.produtos = produtos;
        this.clientes = clientes;
        this.sessao = sessao;
    }

    /** Um carrinho vazio, ja associado a quem tem a sessao iniciada. */
    public Venda novoCarrinho() {
        Utilizador actor = sessao.exigirAutenticado();
        Venda carrinho = new Venda();
        carrinho.setUtilizadorId(actor.getId());
        return carrinho;
    }

    /** Acrescenta um produto ao carrinho (ou soma a quantidade, se ja la estiver). */
    public void adicionarProduto(Venda carrinho, long produtoId, int quantidade) {
        validarCarrinhoDoUtilizador(carrinho);
        validarQuantidade(quantidade);
        Produto produto = obterProdutoActivo(produtoId);

        Optional<ItemVenda> existente = procurarItem(carrinho, produtoId);
        existente.ifPresent(item -> verificarPrecoNaoMudou(item, produto));
        int jaNoCarrinho = existente.map(ItemVenda::getQuantidade).orElse(0);
        verificarStock(produto, jaNoCarrinho, quantidade);

        carrinho.adicionarItem(produto.getId(), produto.getCodigo(), produto.getNome(),
                produto.getPrecoVenda(), quantidade);
    }

    /** Muda a quantidade de um produto que ja esta no carrinho. */
    public void alterarQuantidade(Venda carrinho, long produtoId, int novaQuantidade) {
        validarCarrinhoDoUtilizador(carrinho);
        ItemVenda item = procurarItem(carrinho, produtoId)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ESTA_NO_CARRINHO));
        validarQuantidade(novaQuantidade);
        Produto produto = obterProdutoActivo(produtoId);

        verificarPrecoNaoMudou(item, produto);
        verificarStock(produto, 0, novaQuantidade);

        carrinho.alterarQuantidade(produtoId, novaQuantidade);
    }

    /** Tira um produto do carrinho. */
    public void removerProduto(Venda carrinho, long produtoId) {
        validarCarrinhoDoUtilizador(carrinho);
        if (!carrinho.removerItem(produtoId)) {
            throw new ValidacaoException(MSG_NAO_ESTA_NO_CARRINHO);
        }
    }

    /**
     * Associa um cliente ao carrinho. O cliente tem de existir e estar activo.
     * Com {@code null}, a venda volta a ser a um cliente ocasional.
     */
    public void definirCliente(Venda carrinho, Long clienteId) {
        validarCarrinhoDoUtilizador(carrinho);
        if (clienteId != null) {
            validarClienteActivo(clienteId);
        }
        carrinho.setClienteId(clienteId);
    }

    /**
     * Confirma a venda: regista-a numa transaccao (venda, itens, desconto de stock e movimentos).
     * Se a transaccao recusar a venda (sem stock, preco alterado, produto indisponivel),
     * traduz a recusa numa mensagem clara e NADA fica gravado.
     * Devolve o proprio carrinho, ja preenchido com o id, o numero, a data e o total.
     */
    public Venda confirmar(Venda carrinho) {
        validarCarrinhoDoUtilizador(carrinho);
        if (carrinho.estaVazio()) {
            throw new ValidacaoException(MSG_CARRINHO_VAZIO);
        }
        // O cliente pode ter sido desactivado desde que foi escolhido: verifica-se de novo, no ultimo momento
        if (carrinho.getClienteId() != null) {
            validarClienteActivo(carrinho.getClienteId());
        }
        try {
            return vendas.registar(carrinho);
        } catch (VendaRecusadaException e) {
            throw new ValidacaoException(mensagemDaRecusa(e));
        }
        // Qualquer outra RepositoryException (falha tecnica) sobe tal como esta
    }

    // ---- metodos auxiliares ----

    /** O carrinho tem de existir, ainda nao ter sido registado e pertencer a quem tem a sessao. */
    private void validarCarrinhoDoUtilizador(Venda carrinho) {
        Utilizador actor = sessao.exigirAutenticado();      // sem sessao: AcessoNegadoException
        Objects.requireNonNull(carrinho, "O carrinho e obrigatorio.");
        if (carrinho.getId() != null) {
            throw new ValidacaoException(MSG_JA_REGISTADA);
        }
        if (!Objects.equals(carrinho.getUtilizadorId(), actor.getId())) {
            throw new ValidacaoException(MSG_OUTRO_UTILIZADOR);
        }
    }

    private void validarQuantidade(int quantidade) {
        if (quantidade <= 0) {
            throw new ValidacaoException(MSG_QUANTIDADE_INVALIDA);
        }
        if (quantidade > MAX_QUANTIDADE) {
            throw new ValidacaoException(MSG_QUANTIDADE_ALTA);
        }
    }

    private Produto obterProdutoActivo(long produtoId) {
        Produto produto = produtos.procurarPorId(produtoId)
                .orElseThrow(() -> new ValidacaoException(MSG_PRODUTO_NAO_ENCONTRADO));
        if (!produto.isActivo()) {
            throw new ValidacaoException("O produto " + produto.getNome() + " esta desactivado.");
        }
        return produto;
    }

    private void validarClienteActivo(long clienteId) {
        Cliente cliente = clientes.procurarPorId(clienteId)
                .orElseThrow(() -> new ValidacaoException(MSG_CLIENTE_NAO_ENCONTRADO));
        if (!cliente.isActivo()) {
            throw new ValidacaoException("O cliente " + cliente.getNome() + " esta desactivado.");
        }
    }

    private Optional<ItemVenda> procurarItem(Venda carrinho, long produtoId) {
        return carrinho.getItens().stream()
                .filter(item -> item.getProdutoId().equals(produtoId))
                .findFirst();
    }

    /** Se o preco do produto mudou desde que foi para o carrinho, o vendedor tem de o tirar e voltar a pôr. */
    private void verificarPrecoNaoMudou(ItemVenda item, Produto produto) {
        if (item.getPrecoUnitario().compareTo(produto.getPrecoVenda()) != 0) {
            throw new ValidacaoException("O preco de " + produto.getNome()
                    + " mudou desde que o adicionou ao carrinho. Remova-o e adicione-o de novo.");
        }
    }

    /** Aviso cedo: a quantidade que ja esta no carrinho, mais a que se quer, nao pode passar do stock. */
    private void verificarStock(Produto produto, int jaNoCarrinho, int quantidade) {
        long total = (long) jaNoCarrinho + quantidade;
        if (total > produto.getQuantidadeStock()) {
            String complemento = jaNoCarrinho > 0 ? ", ja tem " + jaNoCarrinho + " no carrinho" : "";
            throw new ValidacaoException("Stock insuficiente de " + produto.getNome()
                    + ": disponivel " + produto.getQuantidadeStock() + complemento + ".");
        }
    }

    /** Traduz a recusa da transaccao (com dados lidos sob bloqueio) numa frase para o vendedor. */
    private static String mensagemDaRecusa(VendaRecusadaException e) {
        String nome = e.getNomeProduto();
        return switch (e.getMotivo()) {
            case STOCK_INSUFICIENTE ->
                    "Stock insuficiente de " + nome + ": disponivel " + e.getStockDisponivel()
                            + ", pedido " + e.getQuantidadePedida() + ".";
            case PRECO_ALTERADO ->
                    "O preco de " + nome + " mudou para " + FormatoMoeda.formatar(e.getPrecoActual())
                            + ". Remova-o do carrinho e adicione-o de novo.";
            case PRODUTO_INDISPONIVEL -> nome == null
                    ? "Um dos produtos do carrinho ja nao existe. Remova-o do carrinho."
                    : "O produto " + nome + " ja nao esta disponivel para venda. Remova-o do carrinho.";
        };
    }
}