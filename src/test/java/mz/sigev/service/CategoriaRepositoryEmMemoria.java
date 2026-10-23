package mz.sigev.service;

import mz.sigev.domain.Categoria;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.RepositoryException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacao FALSA de CategoriaRepository, so para testes: guarda tudo na memoria.
 * Imita o comportamento da base de dados (ids gerados, nome unico sem distinguir maiusculas).
 */
class CategoriaRepositoryEmMemoria implements CategoriaRepository {

    private final Map<Long, Categoria> dados = new LinkedHashMap<>();
    private long proximoId = 1;

    @Override
    public Categoria inserir(Categoria categoria) {
        verificarNomeUnico(categoria.getNome(), null);
        categoria.setId(proximoId++);
        dados.put(categoria.getId(), copiar(categoria));
        return categoria;
    }

    @Override
    public void actualizar(Categoria categoria) {
        if (!dados.containsKey(categoria.getId())) {
            throw new RepositoryException("Categoria nao encontrada (id " + categoria.getId() + ").");
        }
        verificarNomeUnico(categoria.getNome(), categoria.getId());
        dados.put(categoria.getId(), copiar(categoria));
    }

    @Override
    public Optional<Categoria> procurarPorId(long id) {
        return Optional.ofNullable(dados.get(id)).map(this::copiar);
    }

    @Override
    public Optional<Categoria> procurarPorNome(String nome) {
        return dados.values().stream()
                .filter(c -> c.getNome().equalsIgnoreCase(nome))
                .findFirst()
                .map(this::copiar);
    }

    @Override
    public List<Categoria> listarTodas() {
        return dados.values().stream()
                .map(this::copiar)
                .sorted(Comparator.comparing(Categoria::getNome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Categoria> pesquisarPorNome(String texto) {
        String procurado = texto.toLowerCase();
        return listarTodas().stream()
                .filter(c -> c.getNome().toLowerCase().contains(procurado))
                .toList();
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        Categoria categoria = dados.get(id);
        if (categoria == null) {
            throw new RepositoryException("Categoria nao encontrada (id " + id + ").");
        }
        categoria.setActivo(activo);
    }

    // ---- auxiliares ----

    /** Imita o indice unico da base de dados (nome sem distinguir maiusculas). */
    private void verificarNomeUnico(String nome, Long idIgnorado) {
        boolean repetido = dados.values().stream()
                .anyMatch(c -> c.getNome().equalsIgnoreCase(nome)
                            && !c.getId().equals(idIgnorado));
        if (repetido) {
            throw new DuplicadoException("Categoria duplicada: " + nome, null);
        }
    }

    /** Guarda e devolve COPIAS, como a base de dados faria: alterar o objecto de fora nao mexe no guardado. */
    private Categoria copiar(Categoria original) {
        Categoria copia = new Categoria(original.getNome(), original.getDescricao());
        copia.setId(original.getId());
        copia.setActivo(original.isActivo());
        return copia;
    }
}