package mz.sigev.service;

import mz.sigev.domain.Produto;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.ProdutoRepository;
import mz.sigev.repository.RepositoryException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacao FALSA de ProdutoRepository, so para testes: guarda tudo na memoria.
 * Imita a base de dados: ids gerados, codigo unico e actualizar() sem tocar no stock.
 */
class ProdutoRepositoryEmMemoria implements ProdutoRepository {

    private final Map<Long, Produto> dados = new LinkedHashMap<>();
    private long proximoId = 1;

    @Override
    public Produto inserir(Produto produto) {
        verificarCodigoUnico(produto.getCodigo(), null);
        produto.setId(proximoId++);
        dados.put(produto.getId(), copiar(produto));
        return produto;
    }

    @Override
    public void actualizar(Produto produto) {
        Produto existente = dados.get(produto.getId());
        if (existente == null) {
            throw new RepositoryException("Produto nao encontrado (id " + produto.getId() + ").");
        }
        verificarCodigoUnico(produto.getCodigo(), produto.getId());
        Produto novo = copiar(produto);
        // Como o UPDATE do JDBC: a quantidade em stock NAO e alterada por aqui
        novo.setQuantidadeStock(existente.getQuantidadeStock());
        dados.put(produto.getId(), novo);
    }

    @Override
    public Optional<Produto> procurarPorId(long id) {
        return Optional.ofNullable(dados.get(id)).map(this::copiar);
    }

    @Override
    public Optional<Produto> procurarPorCodigo(String codigo) {
        return dados.values().stream()
                .filter(p -> p.getCodigo().equals(codigo))
                .findFirst()
                .map(this::copiar);
    }

    @Override
    public List<Produto> listarTodos() {
        return dados.values().stream()
                .map(this::copiar)
                .sorted(Comparator.comparing(Produto::getNome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Produto> pesquisar(String texto) {
        String procurado = texto.toLowerCase();
        return listarTodos().stream()
                .filter(p -> p.getCodigo().toLowerCase().contains(procurado)
                          || p.getNome().toLowerCase().contains(procurado))
                .toList();
    }

    @Override
    public List<Produto> listarPorCategoria(long categoriaId) {
        return listarTodos().stream()
                .filter(p -> p.getCategoriaId() == categoriaId)
                .toList();
    }

    @Override
    public List<Produto> listarStockBaixo() {
        return listarTodos().stream()
                .filter(p -> p.isActivo() && p.getQuantidadeStock() <= p.getStockMinimo())
                .toList();
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        Produto produto = dados.get(id);
        if (produto == null) {
            throw new RepositoryException("Produto nao encontrado (id " + id + ").");
        }
        produto.setActivo(activo);
    }

    // ---- auxiliares ----

    /** Imita o UNIQUE do codigo na base de dados. */
    private void verificarCodigoUnico(String codigo, Long idIgnorado) {
        boolean repetido = dados.values().stream()
                .anyMatch(p -> p.getCodigo().equals(codigo)
                            && !p.getId().equals(idIgnorado));
        if (repetido) {
            throw new DuplicadoException("Codigo duplicado: " + codigo, null);
        }
    }

    /** Guarda e devolve COPIAS, como a base de dados faria. */
    private Produto copiar(Produto original) {
        Produto copia = new Produto();
        copia.setId(original.getId());
        copia.setCodigo(original.getCodigo());
        copia.setNome(original.getNome());
        copia.setDescricao(original.getDescricao());
        copia.setPrecoVenda(original.getPrecoVenda());
        copia.setQuantidadeStock(original.getQuantidadeStock());
        copia.setStockMinimo(original.getStockMinimo());
        copia.setCategoriaId(original.getCategoriaId());
        copia.setActivo(original.isActivo());
        return copia;
    }
}