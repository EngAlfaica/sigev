package mz.sigev.repository;

import java.util.List;
import java.util.Optional;

import mz.sigev.domain.Produto;

/** Contrato de persistencia de produtos. */
public interface ProdutoRepository {

    /** Grava um produto novo (com o stock inicial) e preenche o id gerado. */
    Produto inserir(Produto produto);

    /**
     * Actualiza codigo, nome, descricao, preco, stock minimo, categoria e estado.
     * NAO altera a quantidade em stock: o stock so muda atraves de movimentos
     * (vendas, entradas e ajustes), para existir sempre historico.
     */
    void actualizar(Produto produto);

    Optional<Produto> procurarPorId(long id);

    Optional<Produto> procurarPorCodigo(String codigo);

    List<Produto> listarTodos();

    /** Pesquisa por parte do codigo ou do nome. */
    List<Produto> pesquisar(String texto);

    List<Produto> listarPorCategoria(long categoriaId);

    /** Produtos activos com quantidade menor ou igual ao stock minimo. */
    List<Produto> listarStockBaixo();

    void alterarEstado(long id, boolean activo);
}