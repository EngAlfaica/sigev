package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Cliente;
import mz.sigev.repository.ClienteRepository;
import mz.sigev.repository.RepositoryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClienteRepositoryJDBCIT {

    // O tipo e a INTERFACE: o teste nao sabe que e JDBC.
    private ClienteRepository repo;

    @BeforeEach
    void preparar() throws SQLException {
        ConnectionFactory fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        repo = new ClienteRepositoryJDBC(fabrica);
    }

    @Test
    void inserirAtribuiIdEGuardaTodosOsCampos() {
        Cliente gravado = repo.inserir(new Cliente("Joao Silva", "+258 84 123 4567", "joao@email.test"));

        assertNotNull(gravado.getId());
        Cliente lido = repo.procurarPorId(gravado.getId()).orElseThrow();
        assertEquals("Joao Silva", lido.getNome());
        assertEquals("+258 84 123 4567", lido.getTelefone());
        assertEquals("joao@email.test", lido.getEmail());
        assertTrue(lido.isActivo());
    }

    @Test
    void osCamposOpcionaisPodemSerNull() {
        Cliente gravado = repo.inserir(new Cliente("Maria", null, null));

        Cliente lido = repo.procurarPorId(gravado.getId()).orElseThrow();
        assertNull(lido.getTelefone());
        assertNull(lido.getEmail());
    }

    @Test
    void actualizarAlteraTodosOsCampos() {
        Cliente c = repo.inserir(new Cliente("Joao", null, null));

        c.setNome("Joao Silva");
        c.setTelefone("840000000");
        c.setEmail("joao@email.test");
        c.setActivo(false);
        repo.actualizar(c);

        Cliente lido = repo.procurarPorId(c.getId()).orElseThrow();
        assertEquals("Joao Silva", lido.getNome());
        assertEquals("840000000", lido.getTelefone());
        assertEquals("joao@email.test", lido.getEmail());
        assertFalse(lido.isActivo());
    }

    @Test
    void actualizarClienteInexistenteLancaRepositoryException() {
        Cliente fantasma = new Cliente("Fantasma", null, null);
        fantasma.setId(999_999L);

        assertThrows(RepositoryException.class, () -> repo.actualizar(fantasma));
    }

    @Test
    void listarTodosOrdenaPeloNomeSemDistinguirMaiusculas() {
        repo.inserir(new Cliente("joao", null, null));
        repo.inserir(new Cliente("Ana", null, null));
        repo.inserir(new Cliente("bruno", null, null));

        List<Cliente> lista = repo.listarTodos();

        assertEquals(3, lista.size());
        assertEquals("Ana", lista.get(0).getNome());
        assertEquals("bruno", lista.get(1).getNome());
        assertEquals("joao", lista.get(2).getNome());
    }

    @Test
    void pesquisarEncontraPorNomeTelefoneOuEmail() {
        repo.inserir(new Cliente("Maria Santos", "840000001", "maria@email.test"));
        repo.inserir(new Cliente("Joao Silva", "+258 82 111 2222", "joao@empresa.test"));
        repo.inserir(new Cliente("Ana Costa", null, null));      // sem telefone nem email: nao pode rebentar

        assertEquals(1, repo.pesquisar("santos").size());        // por nome, sem distinguir maiusculas
        assertEquals(1, repo.pesquisar("111 2222").size());      // por telefone
        assertEquals(1, repo.pesquisar("EMPRESA").size());       // por email
        assertEquals(0, repo.pesquisar("inexistente").size());
    }

    @Test
    void alterarEstadoDesactivaEReactiva() {
        Cliente c = repo.inserir(new Cliente("Joao", null, null));

        repo.alterarEstado(c.getId(), false);
        assertFalse(repo.procurarPorId(c.getId()).orElseThrow().isActivo());

        repo.alterarEstado(c.getId(), true);
        assertTrue(repo.procurarPorId(c.getId()).orElseThrow().isActivo());
    }

    @Test
    void alterarEstadoDeClienteInexistenteLancaRepositoryException() {
        assertThrows(RepositoryException.class, () -> repo.alterarEstado(999_999L, false));
    }

    @Test
    void doisClientesComOMesmoNomeSaoPermitidos() {
        repo.inserir(new Cliente("Maria Silva", "840000001", null));
        repo.inserir(new Cliente("Maria Silva", "840000002", null));

        assertEquals(2, repo.listarTodos().size());
    }
}