package mz.sigev.service;

import mz.sigev.domain.Cliente;
import mz.sigev.repository.ClienteRepository;
import mz.sigev.repository.RepositoryException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacao FALSA de ClienteRepository, so para testes: guarda tudo na memoria.
 * Imita a base de dados: ids gerados, pesquisa por nome, telefone ou email, e ordenacao pelo nome.
 */
class ClienteRepositoryEmMemoria implements ClienteRepository {

    private final Map<Long, Cliente> dados = new LinkedHashMap<>();
    private long proximoId = 1;

    @Override
    public Cliente inserir(Cliente cliente) {
        cliente.setId(proximoId++);
        dados.put(cliente.getId(), copiar(cliente));
        return cliente;
    }

    @Override
    public void actualizar(Cliente cliente) {
        if (!dados.containsKey(cliente.getId())) {
            throw new RepositoryException("Cliente nao encontrado (id " + cliente.getId() + ").");
        }
        dados.put(cliente.getId(), copiar(cliente));
    }

    @Override
    public Optional<Cliente> procurarPorId(long id) {
        return Optional.ofNullable(dados.get(id)).map(this::copiar);
    }

    @Override
    public List<Cliente> listarTodos() {
        return dados.values().stream()
                .map(this::copiar)
                .sorted(Comparator.comparing(Cliente::getNome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Cliente> pesquisar(String texto) {
        String minusculas = texto.toLowerCase();
        return listarTodos().stream()
                .filter(c -> c.getNome().toLowerCase().contains(minusculas)
                          || (c.getTelefone() != null && c.getTelefone().contains(texto))
                          || (c.getEmail() != null && c.getEmail().toLowerCase().contains(minusculas)))
                .toList();
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        Cliente cliente = dados.get(id);
        if (cliente == null) {
            throw new RepositoryException("Cliente nao encontrado (id " + id + ").");
        }
        cliente.setActivo(activo);
    }

    /** Guarda e devolve COPIAS, como a base de dados faria. */
    private Cliente copiar(Cliente original) {
        Cliente copia = new Cliente(original.getNome(), original.getTelefone(), original.getEmail());
        copia.setId(original.getId());
        copia.setActivo(original.isActivo());
        return copia;
    }
}