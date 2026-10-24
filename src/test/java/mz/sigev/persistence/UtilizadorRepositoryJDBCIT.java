package mz.sigev.persistence;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.RepositoryException;
import mz.sigev.repository.UtilizadorRepository;

class UtilizadorRepositoryJDBCIT {

    // O tipo e a INTERFACE: o teste nao sabe que e JDBC.
    private UtilizadorRepository repo;

    @BeforeEach
    void preparar() throws SQLException {
        ConnectionFactory fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        repo = new UtilizadorRepositoryJDBC(fabrica);
    }

    /** Fabrica um utilizador valido. O "hash" e um texto qualquer: aqui nao se testa o bcrypt. */
    private Utilizador novo(String nomeUtilizador, Perfil perfil) {
        Utilizador u = new Utilizador();
        u.setNomeUtilizador(nomeUtilizador);
        u.setNomeCompleto("Nome de " + nomeUtilizador);
        u.setPalavraPasseHash("hash-de-teste-" + nomeUtilizador);
        u.setPerfil(perfil);
        return u;
    }

    @Test
    void inserirAtribuiIdEGuardaTodosOsCampos() {
        Utilizador gravado = repo.inserir(novo("maria", Perfil.VENDEDOR));

        assertNotNull(gravado.getId());
        Utilizador lido = repo.procurarPorId(gravado.getId()).orElseThrow();
        assertEquals("maria", lido.getNomeUtilizador());
        assertEquals("Nome de maria", lido.getNomeCompleto());
        assertEquals("hash-de-teste-maria", lido.getPalavraPasseHash());
        assertEquals(Perfil.VENDEDOR, lido.getPerfil());
        assertTrue(lido.isActivo());
        assertFalse(lido.isAdmin());
    }

    @Test
    void nomeDeUtilizadorDuplicadoLancaDuplicadoException() {
        repo.inserir(novo("maria", Perfil.VENDEDOR));

        assertThrows(DuplicadoException.class,
                () -> repo.inserir(novo("maria", Perfil.ADMIN)));
    }

    @Test
    void procurarPorNomeUtilizadorDistingueExistenteDeInexistente() {
        repo.inserir(novo("joao", Perfil.ADMIN));

        assertTrue(repo.procurarPorNomeUtilizador("joao").orElseThrow().isAdmin());
        assertFalse(repo.procurarPorNomeUtilizador("ninguem").isPresent());
    }

    @Test
    void actualizarAlteraNomeCompletoEPerfilMasNaoOHashNemOLogin() {
        Utilizador u = repo.inserir(novo("maria", Perfil.VENDEDOR));

        u.setNomeCompleto("Maria Silva");
        u.setPerfil(Perfil.ADMIN);
        u.setPalavraPasseHash("tentativa-de-mudar-o-hash");   // nao deve ser gravado
        u.setNomeUtilizador("outro-login");                   // nao deve ser gravado
        repo.actualizar(u);

        Utilizador lido = repo.procurarPorId(u.getId()).orElseThrow();
        assertEquals("Maria Silva", lido.getNomeCompleto());
        assertEquals(Perfil.ADMIN, lido.getPerfil());
        assertEquals("hash-de-teste-maria", lido.getPalavraPasseHash());   // continua o original
        assertEquals("maria", lido.getNomeUtilizador());                   // continua o original
    }

    @Test
    void alterarPalavraPasseGuardaOHashNovo() {
        Utilizador u = repo.inserir(novo("maria", Perfil.VENDEDOR));

        repo.alterarPalavraPasse(u.getId(), "hash-novo");

        assertEquals("hash-novo", repo.procurarPorId(u.getId()).orElseThrow().getPalavraPasseHash());
    }

    @Test
    void alterarEstadoDesactivaOUtilizador() {
        Utilizador u = repo.inserir(novo("maria", Perfil.VENDEDOR));

        repo.alterarEstado(u.getId(), false);

        assertFalse(repo.procurarPorId(u.getId()).orElseThrow().isActivo());
    }

    @Test
    void contarEContarAdministradoresActivosDevolvemOsNumerosCertos() {
        assertEquals(0, repo.contar());                       // base vazia: ainda nao ha primeiro admin

        repo.inserir(novo("admin1", Perfil.ADMIN));
        Utilizador admin2 = repo.inserir(novo("admin2", Perfil.ADMIN));
        repo.inserir(novo("vendedor1", Perfil.VENDEDOR));

        assertEquals(3, repo.contar());
        assertEquals(2, repo.contarAdministradoresActivos());

        repo.alterarEstado(admin2.getId(), false);            // um admin desactivado nao conta
        assertEquals(3, repo.contar());
        assertEquals(1, repo.contarAdministradoresActivos());
    }

    @Test
    void operacoesComIdInexistenteLancamRepositoryException() {
        assertThrows(RepositoryException.class, () -> repo.alterarEstado(999, false));
        assertThrows(RepositoryException.class, () -> repo.alterarPalavraPasse(999, "hash"));
    }
}