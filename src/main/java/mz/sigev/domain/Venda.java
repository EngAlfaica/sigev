package mz.sigev.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Uma venda. ANTES de ser registada e o CARRINHO: tem itens e total, mas id, numero, data e estado
 * sao null. Quando o repositorio a regista, preenche esses campos.
 *
 * Aqui estao as regras do proprio carrinho (juntar produtos repetidos, calcular totais).
 * Os argumentos invalidos lancam IllegalArgumentException: sao erros de programacao.
 * A validacao para o UTILIZADOR (mensagens claras, stock, produto activo...) e do VendaService.
 */
public class Venda {

    private Long id;
    private String numeroVenda;
    private LocalDateTime dataVenda;
    private BigDecimal total;              // total GUARDADO: so preenchido numa venda ja registada
    private EstadoVenda estado;            // null enquanto o carrinho nao for registado
    private Long clienteId;                // opcional: venda a cliente ocasional
    private Long utilizadorId;
    private final List<ItemVenda> itens = new ArrayList<>();

    public Venda() { }

    /**
     * Acrescenta um produto ao carrinho. Se o produto ja la estiver, SOMA a quantidade
     * (a tabela itens_venda so permite uma linha por produto em cada venda).
     */
    public void adicionarItem(Long produtoId, String codigo, String nome,
                              BigDecimal precoUnitario, int quantidade) {
        Objects.requireNonNull(produtoId, "O produto e obrigatorio.");
        validarQuantidade(quantidade);
        if (precoUnitario == null || precoUnitario.signum() <= 0) {
            throw new IllegalArgumentException("O preco unitario tem de ser maior que zero.");
        }

        Optional<ItemVenda> existente = procurarItem(produtoId);
        if (existente.isPresent()) {
            ItemVenda item = existente.get();
            if (item.getPrecoUnitario().compareTo(precoUnitario) != 0) {
                throw new IllegalArgumentException("O produto ja esta no carrinho com outro preco.");
            }
            item.setQuantidade(Math.addExact(item.getQuantidade(), quantidade));
            return;
        }

        ItemVenda novo = new ItemVenda();
        novo.setProdutoId(produtoId);
        novo.setProdutoCodigo(codigo);
        novo.setProdutoNome(nome);
        novo.setPrecoUnitario(precoUnitario);
        novo.setQuantidade(quantidade);
        itens.add(novo);
    }

    /** Muda a quantidade de um produto que ja esta no carrinho. */
    public void alterarQuantidade(Long produtoId, int novaQuantidade) {
        validarQuantidade(novaQuantidade);
        ItemVenda item = procurarItem(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("O produto nao esta no carrinho."));
        item.setQuantidade(novaQuantidade);
    }

    /** Tira um produto do carrinho. Devolve false se ele nao la estava. */
    public boolean removerItem(Long produtoId) {
        return itens.removeIf(item -> item.getProdutoId().equals(produtoId));
    }

    /** Usado pelo repositorio para reconstruir uma venda ja gravada: nao valida nem junta (a base de dados e a fonte da verdade). */
    public void carregarItem(ItemVenda item) {
        itens.add(item);
    }

    /** Soma dos subtotais dos itens, com 2 casas decimais. Um carrinho vazio vale 0.00. */
    public BigDecimal calcularTotal() {
        BigDecimal soma = new BigDecimal("0.00");
        for (ItemVenda item : getItens()) {
            soma = soma.add(item.getSubtotal());
        }
        return soma;
    }

    public boolean estaVazio() {
        return getItens().isEmpty();
    }

    /** Lista so de leitura: quem quiser mudar o carrinho tem de usar os metodos acima. */
    public List<ItemVenda> getItens() {
        return Collections.unmodifiableList(itens);
    }

    private Optional<ItemVenda> procurarItem(Long produtoId) {
        return itens.stream()
                .filter(item -> item.getProdutoId().equals(produtoId))
                .findFirst();
    }

    private static void validarQuantidade(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade tem de ser maior que zero.");
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNumeroVenda() { return numeroVenda; }
    public void setNumeroVenda(String numeroVenda) { this.numeroVenda = numeroVenda; }

    public LocalDateTime getDataVenda() { return dataVenda; }
    public void setDataVenda(LocalDateTime dataVenda) { this.dataVenda = dataVenda; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public EstadoVenda getEstado() { return estado; }
    public void setEstado(EstadoVenda estado) { this.estado = estado; }

    public Long getClienteId() { return clienteId; }
    public void setClienteId(Long clienteId) { this.clienteId = clienteId; }

    public Long getUtilizadorId() { return utilizadorId; }
    public void setUtilizadorId(Long utilizadorId) { this.utilizadorId = utilizadorId; }
}