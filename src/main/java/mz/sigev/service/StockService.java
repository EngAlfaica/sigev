package mz.sigev.service;

import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.Produto;
import mz.sigev.domain.Utilizador;
import mz.sigev.repository.MovimentoStockRepository;
import mz.sigev.repository.ProdutoRepository;

import java.util.List;

/**
 * Regras de negocio do stock: entradas, ajustes e historico.
 * Depende de INTERFACES, nunca do JDBC. A atomicidade (stock + movimento na mesma transaccao,
 * com bloqueio da linha) e garantida pelo MovimentoStockRepository; este servico decide
 * QUEM pode e O QUE e aceitavel.
 * Permissoes: so administradores. A permissao e verificada ANTES da validacao dos dados.
 */
public class StockService {

    private static final int MAX_QUANTIDADE = 1_000_000;
    private static final int MAX_MOTIVO = 200;

    private static final String MSG_QUANTIDADE_ENTRADA = "A quantidade da entrada tem de ser maior que zero.";
    private static final String MSG_QUANTIDADE_ALTA = "A quantidade nao pode ser superior a " + MAX_QUANTIDADE + ".";
    private static final String MSG_QUANTIDADE_CONTADA = "A quantidade contada nao pode ser negativa.";
    private static final String MSG_MOTIVO_OBRIGATORIO = "O motivo do ajuste e obrigatorio: fica registado no historico.";
    private static final String MSG_MOTIVO_LONGO = "O motivo nao pode ter mais de " + MAX_MOTIVO + " caracteres.";
    private static final String MSG_PRODUTO_NAO_ENCONTRADO = "Produto nao encontrado.";
    private static final String MSG_PRODUTO_DESACTIVADO = "Nao se pode alterar o stock de um produto desactivado.";
    private static final String MSG_SEM_ALTERACAO = "O stock ja e igual a essa quantidade: nada a ajustar.";

    private final MovimentoStockRepository movimentos;
    private final ProdutoRepository produtos;
    private final Sessao sessao;

    public StockService(MovimentoStockRepository movimentos, ProdutoRepository produtos, Sessao sessao) {
        this.movimentos = movimentos;
        this.produtos = produtos;
        this.sessao = sessao;
    }

    /** Soma {@code quantidade} ao stock do produto. O motivo e opcional. So administradores. */
    public MovimentoStock registarEntrada(long produtoId, int quantidade, String motivo) {
        Utilizador actor = sessao.exigirAdmin();

        if (quantidade <= 0) {
            throw new ValidacaoException(MSG_QUANTIDADE_ENTRADA);
        }
        validarQuantidadeMaxima(quantidade);
        String motivoLimpo = validarMotivo(motivo, false);
        Produto produto = obterProdutoActivo(produtoId);

        return movimentos.registarEntrada(produto.getId(), quantidade, motivoLimpo, actor.getId());
    }

    /**
     * Fixa o stock em {@code novaQuantidade} (o que se contou). O motivo e OBRIGATORIO.
     * Recusa se o stock ja for essa quantidade. So administradores.
     */
    public MovimentoStock registarAjuste(long produtoId, int novaQuantidade, String motivo) {
        Utilizador actor = sessao.exigirAdmin();

        if (novaQuantidade < 0) {
            throw new ValidacaoException(MSG_QUANTIDADE_CONTADA);
        }
        validarQuantidadeMaxima(novaQuantidade);
        String motivoLimpo = validarMotivo(motivo, true);
        Produto produto = obterProdutoActivo(produtoId);

        return movimentos.registarAjuste(produto.getId(), novaQuantidade, motivoLimpo, actor.getId())
                .orElseThrow(() -> new ValidacaoException(MSG_SEM_ALTERACAO));
    }

    /** Historico de um produto, do mais recente para o mais antigo. Permitido tambem para produtos desactivados. */
    public List<MovimentoStock> listarHistorico(long produtoId) {
        sessao.exigirAdmin();
        produtos.procurarPorId(produtoId)
                .orElseThrow(() -> new ValidacaoException(MSG_PRODUTO_NAO_ENCONTRADO));
        return movimentos.listarPorProduto(produtoId);
    }

    // ---- metodos auxiliares ----

    private void validarQuantidadeMaxima(int quantidade) {
        if (quantidade > MAX_QUANTIDADE) {
            throw new ValidacaoException(MSG_QUANTIDADE_ALTA);
        }
    }

    /**
     * Devolve o motivo sem espacos nas pontas. Em branco passa a null (se for opcional)
     * ou e recusado (se for obrigatorio).
     */
    private String validarMotivo(String motivo, boolean obrigatorio) {
        if (motivo == null || motivo.isBlank()) {
            if (obrigatorio) {
                throw new ValidacaoException(MSG_MOTIVO_OBRIGATORIO);
            }
            return null;
        }
        String limpo = motivo.trim();
        if (limpo.length() > MAX_MOTIVO) {
            throw new ValidacaoException(MSG_MOTIVO_LONGO);
        }
        return limpo;
    }

    private Produto obterProdutoActivo(long produtoId) {
        Produto produto = produtos.procurarPorId(produtoId)
                .orElseThrow(() -> new ValidacaoException(MSG_PRODUTO_NAO_ENCONTRADO));
        if (!produto.isActivo()) {
            throw new ValidacaoException(MSG_PRODUTO_DESACTIVADO);
        }
        return produto;
    }
}