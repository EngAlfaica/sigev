package mz.sigev.repository;

import java.util.List;
import java.util.Optional;

import mz.sigev.domain.Categoria;

/** Contrato de persistencia de categorias. Nao existe eliminar: apenas alterarEstado. */
public interface CategoriaRepository {

    /** Grava uma categoria nova e preenche o id gerado pela base de dados. */
    Categoria inserir(Categoria categoria);

    /** Actualiza nome, descricao e estado de uma categoria existente. */
    void actualizar(Categoria categoria);

    Optional<Categoria> procurarPorId(long id);

    /** Procura pelo nome exacto, ignorando maiusculas e minusculas. */
    Optional<Categoria> procurarPorNome(String nome);

    List<Categoria> listarTodas();

    /** Pesquisa por parte do nome, ignorando maiusculas e minusculas. */
    List<Categoria> pesquisarPorNome(String texto);

    void alterarEstado(long id, boolean activo);
}