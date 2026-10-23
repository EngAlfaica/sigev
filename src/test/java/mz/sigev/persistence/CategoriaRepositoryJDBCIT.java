package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.DuplicadoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CategoriaRepositoryJDBCIT {

    // O tipo e a INTERFACE: o teste nao sabe que e JDBC.
    private CategoriaRepository repo;

    @BeforeEach
    void preparar() throws SQLException {
        ConnectionFactory fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        repo = new CategoriaRepositoryJDBC(fabrica);
    }

    @Test
    void inserirDeveAtribuirIdGeradoPelaBase() {
        Categoria c = repo.inserir(new Categoria("Bebidas", "Sumos e aguas"));

        assertNotNull(c.getId());
        assertEquals("Bebidas", repo.procurarPorId(c.getId()).orElseThrow().getNome());
    }

    @Test
    void procurarPorNomeIgnoraMaiusculas() {
        repo.inserir(new Categoria("Higiene", null));

        assertTrue(repo.procurarPorNome("hIGIENE").isPresent());
        assertFalse(repo.procurarPorNome("Inexistente").isPresent());
    }

    @Test
    void nomeDuplicadoLancaDuplicadoException() {
        repo.inserir(new Categoria("Mercearia", null));

        assertThrows(DuplicadoException.class,
                () -> repo.inserir(new Categoria("MERCEARIA", null)));
    }

    @Test
    void alterarEstadoDesactivaACategoria() {
        Categoria c = repo.inserir(new Categoria("Limpeza", null));

        repo.alterarEstado(c.getId(), false);

        assertFalse(repo.procurarPorId(c.getId()).orElseThrow().isActivo());
    }

    @Test
    void pesquisarPorNomeEncontraPorParteDoNome() {
        repo.inserir(new Categoria("Bebidas", null));
        repo.inserir(new Categoria("Mercearia", null));

        List<Categoria> resultado = repo.pesquisarPorNome("bebi");

        assertEquals(1, resultado.size());
        assertEquals("Bebidas", resultado.get(0).getNome());
    }
}