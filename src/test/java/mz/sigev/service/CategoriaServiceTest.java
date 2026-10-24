package mz.sigev.service;

import mz.sigev.domain.Categoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: nao precisa de PostgreSQL, usa o repositorio em memoria. */
class CategoriaServiceTest {

    private Sessao sessao;
    private CategoriaService servico;

    @BeforeEach
    void preparar() {
        // Cada teste comeca com um repositorio novo e vazio e com um administrador na sessao
        sessao = SessaoDeTeste.comAdmin();
        servico = new CategoriaService(new CategoriaRepositoryEmMemoria(), sessao);
    }

    @Test
    void criarGuardaCategoriaValidaSemEspacosNasPontas() {
        Categoria c = servico.criar("  Bebidas  ", "Sumos");

        assertNotNull(c.getId());
        assertEquals("Bebidas", c.getNome());
    }

    @Test
    void criarRejeitaNomeVazioOuNulo() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("", null));
        assertEquals("O nome da categoria e obrigatorio.", erro.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.criar("   ", null));
        assertThrows(ValidacaoException.class, () -> servico.criar(null, null));
    }

    @Test
    void criarRejeitaNomeRepetidoIgnorandoMaiusculas() {
        servico.criar("Bebidas", null);

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("BEBIDAS", null));
        assertEquals("Ja existe uma categoria com esse nome.", erro.getMessage());
    }

    @Test
    void criarRejeitaNomeComMaisDe80Caracteres() {
        String nomeLongo = "x".repeat(81);

        assertThrows(ValidacaoException.class, () -> servico.criar(nomeLongo, null));
    }

    @Test
    void criarGuardaDescricaoEmBrancoComoNull() {
        Categoria c = servico.criar("Higiene", "   ");

        assertNull(c.getDescricao());
    }

    @Test
    void actualizarAlteraNomeEDescricao() {
        Categoria c = servico.criar("Bebidas", "antiga");

        servico.actualizar(c.getId(), "Sumos", "nova");

        Categoria lida = servico.listar().get(0);
        assertEquals("Sumos", lida.getNome());
        assertEquals("nova", lida.getDescricao());
    }

    @Test
    void actualizarPermiteManterOMesmoNome() {
        Categoria c = servico.criar("Bebidas", "antiga");

        // So muda a descricao (e a capitalizacao): nao pode ser tratado como duplicado
        servico.actualizar(c.getId(), "bebidas", "nova");

        assertEquals("nova", servico.listar().get(0).getDescricao());
    }

    @Test
    void actualizarRejeitaNomeDeOutraCategoria() {
        servico.criar("Bebidas", null);
        Categoria mercearia = servico.criar("Mercearia", null);

        assertThrows(ValidacaoException.class,
                () -> servico.actualizar(mercearia.getId(), "bebidas", null));
    }

    @Test
    void actualizarRejeitaCategoriaInexistente() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.actualizar(999, "Qualquer", null));
        assertEquals("Categoria nao encontrada.", erro.getMessage());
    }

    @Test
    void desactivarEActivarAlteramOEstado() {
        Categoria c = servico.criar("Limpeza", null);

        servico.desactivar(c.getId());
        assertFalse(servico.listar().get(0).isActivo());

        servico.activar(c.getId());
        assertTrue(servico.listar().get(0).isActivo());
    }

    @Test
    void pesquisarSemTextoDevolveTodas() {
        servico.criar("Bebidas", null);
        servico.criar("Mercearia", null);

        assertEquals(2, servico.pesquisar("").size());
        assertEquals(2, servico.pesquisar(null).size());
    }

    @Test
    void pesquisarComTextoFiltraPorParteDoNome() {
        servico.criar("Bebidas", null);
        servico.criar("Mercearia", null);

        assertEquals(1, servico.pesquisar("merc").size());
    }

    // ---------------- permissoes ----------------

    @Test
    void vendedorPodeConsultarMasNaoAlterarCategorias() {
        Categoria c = servico.criar("Bebidas", "Sumos");
        SessaoDeTeste.passarParaVendedor(sessao);

        // Consultar e permitido
        assertEquals(1, servico.listar().size());
        assertEquals(1, servico.pesquisar("bebi").size());

        // Alterar nao e
        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.criar("Higiene", null));
        assertEquals("Esta operacao e reservada a administradores.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.actualizar(c.getId(), "Outro", null));
        assertThrows(AcessoNegadoException.class, () -> servico.desactivar(c.getId()));
        assertThrows(AcessoNegadoException.class, () -> servico.activar(c.getId()));

        // E nada foi alterado
        assertEquals(1, servico.listar().size());
        Categoria lida = servico.listar().get(0);
        assertEquals("Bebidas", lida.getNome());
        assertTrue(lida.isActivo());
    }

    @Test
    void semSessaoNenhumaOperacaoECategoriaEPermitida() {
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.listar());
        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());

        assertThrows(AcessoNegadoException.class, () -> servico.pesquisar("x"));
        assertThrows(AcessoNegadoException.class, () -> servico.criar("Bebidas", null));
    }
}