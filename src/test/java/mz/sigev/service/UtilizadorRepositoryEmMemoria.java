package mz.sigev.service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.RepositoryException;
import mz.sigev.repository.UtilizadorRepository;

/**
 * Implementacao FALSA de UtilizadorRepository, so para testes: guarda tudo na memoria.
 * Imita a base de dados: ids gerados, nome de utilizador unico, e actualizar() sem
 * tocar no login nem no hash.
 */
class UtilizadorRepositoryEmMemoria implements UtilizadorRepository {

    private final Map<Long, Utilizador> dados = new LinkedHashMap<>();
    private long proximoId = 1;

    @Override
    public Utilizador inserir(Utilizador utilizador) {
        verificarNomeUnico(utilizador.getNomeUtilizador());
        utilizador.setId(proximoId++);
        dados.put(utilizador.getId(), copiar(utilizador));
        return utilizador;
    }

    @Override
    public void actualizar(Utilizador utilizador) {
        Utilizador existente = dados.get(utilizador.getId());
        if (existente == null) {
            throw new RepositoryException("Utilizador nao encontrado (id " + utilizador.getId() + ").");
        }
        Utilizador novo = copiar(utilizador);
        // Como o UPDATE do JDBC: o login e o hash NAO sao alterados por aqui
        novo.setNomeUtilizador(existente.getNomeUtilizador());
        novo.setPalavraPasseHash(existente.getPalavraPasseHash());
        dados.put(utilizador.getId(), novo);
    }

    @Override
    public void alterarPalavraPasse(long id, String novoHash) {
        Utilizador existente = dados.get(id);
        if (existente == null) {
            throw new RepositoryException("Utilizador nao encontrado (id " + id + ").");
        }
        existente.setPalavraPasseHash(novoHash);
    }

    @Override
    public Optional<Utilizador> procurarPorId(long id) {
        return Optional.ofNullable(dados.get(id)).map(this::copiar);
    }

    @Override
    public Optional<Utilizador> procurarPorNomeUtilizador(String nomeUtilizador) {
        return dados.values().stream()
                .filter(u -> u.getNomeUtilizador().equals(nomeUtilizador))
                .findFirst()
                .map(this::copiar);
    }

    @Override
    public List<Utilizador> listarTodos() {
        return dados.values().stream()
                .map(this::copiar)
                .sorted(Comparator.comparing(Utilizador::getNomeCompleto, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public void alterarEstado(long id, boolean activo) {
        Utilizador existente = dados.get(id);
        if (existente == null) {
            throw new RepositoryException("Utilizador nao encontrado (id " + id + ").");
        }
        existente.setActivo(activo);
    }

    @Override
    public long contar() {
        return dados.size();
    }

    @Override
    public long contarAdministradoresActivos() {
        return dados.values().stream()
                .filter(u -> u.getPerfil() == Perfil.ADMIN && u.isActivo())
                .count();
    }

    // ---- auxiliares ----

    /** Imita o UNIQUE do nome de utilizador na base de dados. */
    private void verificarNomeUnico(String nomeUtilizador) {
        boolean repetido = dados.values().stream()
                .anyMatch(u -> u.getNomeUtilizador().equals(nomeUtilizador));
        if (repetido) {
            throw new DuplicadoException("Nome de utilizador duplicado: " + nomeUtilizador, null);
        }
    }

    /** Guarda e devolve COPIAS, como a base de dados faria. */
    private Utilizador copiar(Utilizador original) {
        Utilizador copia = new Utilizador();
        copia.setId(original.getId());
        copia.setNomeUtilizador(original.getNomeUtilizador());
        copia.setNomeCompleto(original.getNomeCompleto());
        copia.setPalavraPasseHash(original.getPalavraPasseHash());
        copia.setPerfil(original.getPerfil());
        copia.setActivo(original.isActivo());
        return copia;
    }
}