package mz.sigev.service;

import mz.sigev.domain.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: nao precisa de PostgreSQL, usa o repositorio em memoria. */
class ClienteServiceTest {

    private Sessao sessao;
    private ClienteService servico;

    @BeforeEach
    void preparar() {
        sessao = SessaoDeTeste.comAdmin();                       // administrador com id 1
        servico = new ClienteService(new ClienteRepositoryEmMemoria(), sessao);
    }

    @Test
    void criarGuardaOClienteComOsDadosNormalizados() {
        Cliente c = servico.criar("  Joao Silva ", " +258 84 123 4567 ", "  JOAO@Email.TEST ");

        assertNotNull(c.getId());
        assertEquals("Joao Silva", c.getNome());                 // sem espacos nas pontas
        assertEquals("+258 84 123 4567", c.getTelefone());
        assertEquals("joao@email.test", c.getEmail());           // em minusculas
        assertTrue(c.isActivo());
    }

    @Test
    void criarSoComONomeGuardaOsOpcionaisComoNull() {
        Cliente soNome = servico.criar("Maria", null, null);
        assertNull(soNome.getTelefone());
        assertNull(soNome.getEmail());

        Cliente emBranco = servico.criar("Ana", "   ", "");       // em branco e o mesmo que nao escrever
        assertNull(emBranco.getTelefone());
        assertNull(emBranco.getEmail());
    }

    @Test
    void criarRejeitaNomeVazioOuMuitoLongo() {
        ValidacaoException vazio = assertThrows(ValidacaoException.class,
                () -> servico.criar("   ", null, null));
        assertEquals("O nome do cliente e obrigatorio.", vazio.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.criar(null, null, null));

        ValidacaoException longo = assertThrows(ValidacaoException.class,
                () -> servico.criar("x".repeat(121), null, null));
        assertEquals("O nome do cliente nao pode ter mais de 120 caracteres.", longo.getMessage());

        assertTrue(servico.listar().isEmpty());
    }

    @Test
    void criarRejeitaTelefoneInvalido() {
        ValidacaoException letras = assertThrows(ValidacaoException.class,
                () -> servico.criar("Maria", "84a123456", null));
        assertEquals("O telefone nao e valido. Use pelo menos 7 digitos, "
                + "por exemplo 84 123 4567 ou +258 84 123 4567.", letras.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.criar("Maria", "abc", null));
        assertThrows(ValidacaoException.class, () -> servico.criar("Maria", "123", null));       // curto
        assertThrows(ValidacaoException.class, () -> servico.criar("Maria", "12345 6", null));   // 7 caracteres, mas so 6 digitos
        assertThrows(ValidacaoException.class, () -> servico.criar("Maria", "1".repeat(31), null)); // longo

        assertTrue(servico.listar().isEmpty());
    }

    @Test
    void criarAceitaOsFormatosHabituaisDeTelefone() {
        servico.criar("A", "840000000", null);
        servico.criar("B", "+258 84 123 4567", null);
        servico.criar("C", "(84) 123-4567", null);
        servico.criar("D", "84-000-0000", null);

        assertEquals(4, servico.listar().size());
    }

    @Test
    void criarRejeitaEmailInvalido() {
        ValidacaoException semArroba = assertThrows(ValidacaoException.class,
                () -> servico.criar("Maria", null, "semarroba"));
        assertEquals("O email nao e valido.", semArroba.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.criar("Maria", null, "a@b"));         // sem ponto no dominio
        assertThrows(ValidacaoException.class, () -> servico.criar("Maria", null, "a b@c.com"));   // espaco

        ValidacaoException longo = assertThrows(ValidacaoException.class,
                () -> servico.criar("Maria", null, "x".repeat(115) + "@a.com"));
        assertEquals("O email nao pode ter mais de 120 caracteres.", longo.getMessage());

        assertTrue(servico.listar().isEmpty());
    }

    @Test
    void doisClientesPodemTerOMesmoNome() {
        servico.criar("Maria Silva", "840000001", null);
        servico.criar("Maria Silva", "840000002", null);

        assertEquals(2, servico.listar().size());
    }

    @Test
    void actualizarAlteraOsDadosENormalizaOsNovos() {
        Cliente c = servico.criar("Joao Silva", null, null);

        servico.actualizar(c.getId(), "  Joao M. Silva ", " 840000000 ", " NOVO@Email.test ");

        Cliente lido = servico.listar().get(0);
        assertEquals("Joao M. Silva", lido.getNome());
        assertEquals("840000000", lido.getTelefone());
        assertEquals("novo@email.test", lido.getEmail());
    }

    @Test
    void actualizarRejeitaClienteInexistenteEDadosInvalidosSemAlterarNada() {
        Cliente c = servico.criar("Joao Silva", "840000000", "joao@email.test");

        ValidacaoException inexistente = assertThrows(ValidacaoException.class,
                () -> servico.actualizar(999, "Qualquer", null, null));
        assertEquals("Cliente nao encontrado.", inexistente.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.actualizar(c.getId(), "", null, null));
        assertThrows(ValidacaoException.class, () -> servico.actualizar(c.getId(), "Novo", "abc", null));
        assertThrows(ValidacaoException.class, () -> servico.actualizar(c.getId(), "Novo", null, "mau"));

        Cliente lido = servico.listar().get(0);               // continua tudo como estava
        assertEquals("Joao Silva", lido.getNome());
        assertEquals("840000000", lido.getTelefone());
        assertEquals("joao@email.test", lido.getEmail());
    }

    @Test
    void desactivarEActivarAlteramOEstado() {
        Cliente c = servico.criar("Joao Silva", null, null);

        servico.desactivar(c.getId());
        assertFalse(servico.listar().get(0).isActivo());          // continua na lista: so deixa de estar activo

        servico.activar(c.getId());
        assertTrue(servico.listar().get(0).isActivo());
    }

    @Test
    void desactivarEActivarSoSaoPermitidosAAdministradores() {
        Cliente c = servico.criar("Joao Silva", null, null);
        SessaoDeTeste.passarParaVendedor(sessao);

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.desactivar(c.getId()));
        assertEquals("Esta operacao e reservada a administradores.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.activar(c.getId()));

        assertTrue(servico.listar().get(0).isActivo());           // nada foi alterado
    }

    @Test
    void umVendedorPodeCriarEditarEConsultarClientes() {
        SessaoDeTeste.passarParaVendedor(sessao);

        Cliente c = servico.criar("Cliente do balcao", "840000000", null);
        servico.actualizar(c.getId(), "Cliente do balcao (editado)", "840000000", "novo@email.test");

        assertEquals(1, servico.listar().size());
        assertEquals(1, servico.pesquisar("balcao").size());
        assertEquals("Cliente do balcao (editado)", servico.listar().get(0).getNome());
    }

    @Test
    void pesquisarFiltraPorNomeTelefoneOuEmail() {
        servico.criar("Maria Santos", "840000001", "maria@email.test");
        servico.criar("Joao Silva", "+258 82 111 2222", "joao@empresa.test");
        servico.criar("Ana Costa", null, null);

        assertEquals(1, servico.pesquisar("santos").size());       // por nome
        assertEquals(1, servico.pesquisar("111 2222").size());     // por telefone
        assertEquals(1, servico.pesquisar("EMPRESA").size());      // por email, sem distinguir maiusculas
        assertEquals(0, servico.pesquisar("inexistente").size());
        assertEquals(3, servico.pesquisar("").size());             // sem texto: todos
        assertEquals(3, servico.pesquisar(null).size());
    }

    @Test
    void semSessaoNenhumaOperacaoDeClienteEPermitida() {
        Cliente c = servico.criar("Joao Silva", null, null);
        sessao.terminar();

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.listar());
        assertEquals("Tem de iniciar sessao para continuar.", erro.getMessage());
        assertThrows(AcessoNegadoException.class, () -> servico.pesquisar("x"));
        assertThrows(AcessoNegadoException.class, () -> servico.criar("Outro", null, null));
        assertThrows(AcessoNegadoException.class, () -> servico.actualizar(c.getId(), "Novo", null, null));
        assertThrows(AcessoNegadoException.class, () -> servico.desactivar(c.getId()));
    }
}