package mz.sigev.repository;

import mz.sigev.domain.Cliente;

import java.util.List;
import java.util.Optional;

/** Contrato de persistencia de clientes. Nao existe eliminar: apenas alterarEstado. */
public interface ClienteRepository {

    /** Grava um cliente novo e preenche o id gerado pela base de dados. */
    Cliente inserir(Cliente cliente);

    /** Actualiza nome, telefone, email e estado de um cliente existente. */
    void actualizar(Cliente cliente);

    Optional<Cliente> procurarPorId(long id);

    /** Todos os clientes (activos e desactivados), ordenados pelo nome sem distinguir maiusculas. */
    List<Cliente> listarTodos();

    /** Pesquisa por parte do nome, do telefone ou do email, ordenada pelo nome. */
    List<Cliente> pesquisar(String texto);

    void alterarEstado(long id, boolean activo);
}