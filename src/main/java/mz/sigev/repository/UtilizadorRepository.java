package mz.sigev.repository;

import java.util.List;
import java.util.Optional;

import mz.sigev.domain.Utilizador;

/** Contrato de persistencia de utilizadores. Nao existe eliminar: apenas alterarEstado. */
public interface UtilizadorRepository {

    /** Grava um utilizador novo (com o hash ja calculado) e preenche o id gerado. */
    Utilizador inserir(Utilizador utilizador);

    /**
     * Actualiza nome completo, perfil e estado.
     * NAO altera o nome de utilizador (e o identificador de login)
     * NEM o hash da palavra-passe (ver alterarPalavraPasse).
     */
    void actualizar(Utilizador utilizador);

    /** Substitui o hash da palavra-passe. Recebe sempre um HASH, nunca a palavra-passe. */
    void alterarPalavraPasse(long id, String novoHash);

    Optional<Utilizador> procurarPorId(long id);

    /** Procura pelo nome de utilizador exacto (o servico guarda-o sempre em minusculas). */
    Optional<Utilizador> procurarPorNomeUtilizador(String nomeUtilizador);

    List<Utilizador> listarTodos();

    void alterarEstado(long id, boolean activo);

    /** Numero total de utilizadores (usado para saber se ja existe o primeiro administrador). */
    long contar();

    /** Numero de administradores activos (usado para nao desactivar o ultimo). */
    long contarAdministradoresActivos();
}