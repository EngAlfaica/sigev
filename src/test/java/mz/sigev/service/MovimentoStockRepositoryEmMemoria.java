package mz.sigev.service;

import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.TipoMovimento;
import mz.sigev.repository.MovimentoStockRepository;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.RepositoryException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacao FALSA de MovimentoStockRepository, so para testes: guarda tudo na memoria.
 * Tem o seu proprio registo do stock de cada produto, que comeca no valor que o ProdutoRepository
 * mostra a primeira vez que o produto aparece. Nao testa a transaccao (isso e trabalho dos testes
 * de integracao): serve para testar as REGRAS do StockService.
 */
class MovimentoStockRepositoryEmMemoria implements MovimentoStockRepository {

    private final ProdutoRepository produtos;
    private final Map<Long, Integer> stock = new HashMap<>();
    private final List<MovimentoStock> movimentos = new ArrayList<>();
    private long proximoId = 1;

    MovimentoStockRepositoryEmMemoria(ProdutoRepository produtos) {
        this.produtos = produtos;
    }

    @Override
    public MovimentoStock registarEntrada(long produtoId, int quantidade, String motivo, long utilizadorId) {
        int anterior = stockDe(produtoId);
        return gravar(produtoId, TipoMovimento.ENTRADA, anterior, anterior + quantidade, motivo, utilizadorId);
    }

    @Override
    public Optional<MovimentoStock> registarAjuste(long produtoId, int novaQuantidade,
                                                   String motivo, long utilizadorId) {
        int anterior = stockDe(produtoId);
        if (anterior == novaQuantidade) {
            return Optional.empty();                 // nada a registar, como o repositorio JDBC
        }
        return Optional.of(gravar(produtoId, TipoMovimento.AJUSTE, anterior, novaQuantidade, motivo, utilizadorId));
    }

    @Override
    public List<MovimentoStock> listarPorProduto(long produtoId) {
        List<MovimentoStock> resultado = new ArrayList<>();
        for (int i = movimentos.size() - 1; i >= 0; i--) {          // do mais recente para o mais antigo
            if (produtoId == movimentos.get(i).getProdutoId()) {
                resultado.add(movimentos.get(i));
            }
        }
        return resultado;
    }

    /** Quantos movimentos foram gravados no total: os testes usam-no para provar que NADA foi gravado. */
    int totalMovimentos() {
        return movimentos.size();
    }

    // ---- auxiliares ----

    private int stockDe(long produtoId) {
        return stock.computeIfAbsent(produtoId, id -> produtos.procurarPorId(id)
                .orElseThrow(() -> new RepositoryException("Produto nao encontrado (id " + id + ")."))
                .getQuantidadeStock());
    }

    private MovimentoStock gravar(long produtoId, TipoMovimento tipo, int anterior, int posterior,
                                  String motivo, long utilizadorId) {
        MovimentoStock m = new MovimentoStock();
        m.setId(proximoId++);
        m.setProdutoId(produtoId);
        m.setTipo(tipo);
        m.setQuantidade(Math.abs(posterior - anterior));
        m.setStockAnterior(anterior);
        m.setStockPosterior(posterior);
        m.setMotivo(motivo);
        m.setUtilizadorId(utilizadorId);
        m.setDataMovimento(LocalDateTime.now());
        stock.put(produtoId, posterior);
        movimentos.add(m);
        return m;
    }
}