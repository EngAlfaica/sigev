package mz.sigev.service;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.security.BCryptPasswordHasher;
import mz.sigev.security.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste UNITARIO: nao precisa de PostgreSQL.
 * Usa o BCryptPasswordHasher a serio (com custo 4, para ser rapido), por isso
 * tambem confirma que o login e o hashing funcionam em conjunto.
 */
class AuthServiceTest {

    private static final String MSG_CREDENCIAIS = "Nome de utilizador ou palavra-passe incorrectos.";

    private UtilizadorRepositoryEmMemoria repo;
    private PasswordHasher hasher;
    private Sessao sessao;
    private AuthService servico;

    @BeforeEach
    void preparar() {
        repo = new UtilizadorRepositoryEmMemoria();
        hasher = new BCryptPasswordHasher(4);
        sessao = new Sessao();
        servico = new AuthService(repo, hasher, sessao);
    }

    /** Grava um utilizador directamente no repositorio, com a palavra-passe ja transformada em hash. */
    private Utilizador gravar(String nome, String palavraPasse, Perfil perfil, boolean activo) {
        Utilizador u = new Utilizador();
        u.setNomeUtilizador(nome);
        u.setNomeCompleto("Nome de " + nome);
        u.setPalavraPasseHash(hasher.gerarHash(palavraPasse));
        u.setPerfil(perfil);
        u.setActivo(activo);
        return repo.inserir(u);
    }

    @Test
    void loginComCredenciaisCorrectasIniciaSessao() {
        gravar("maria", "segredo123", Perfil.VENDEDOR, true);

        Utilizador u = servico.iniciarSessao("maria", "segredo123");

        assertEquals("maria", u.getNomeUtilizador());
        assertTrue(sessao.estaAutenticado());
        assertEquals("maria", sessao.exigirAutenticado().getNomeUtilizador());
    }

    @Test
    void loginNormalizaONomeDeUtilizador() {
        gravar("maria", "segredo123", Perfil.VENDEDOR, true);

        // Maiusculas e espacos nas pontas nao impedem o login
        Utilizador u = servico.iniciarSessao("  MARIA ", "segredo123");

        assertEquals("maria", u.getNomeUtilizador());
    }

    @Test
    void sessaoNaoGuardaOHashDaPalavraPasse() {
        Utilizador gravado = gravar("maria", "segredo123", Perfil.VENDEDOR, true);

        servico.iniciarSessao("maria", "segredo123");

        assertNull(sessao.exigirAutenticado().getPalavraPasseHash());
        // ... e o utilizador guardado no repositorio continua com o hash
        assertNotNull(repo.procurarPorId(gravado.getId()).orElseThrow().getPalavraPasseHash());
    }

    @Test
    void loginComPalavraPasseErradaFalhaComMensagemGenerica() {
        gravar("maria", "segredo123", Perfil.VENDEDOR, true);

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.iniciarSessao("maria", "errada"));

        assertEquals(MSG_CREDENCIAIS, erro.getMessage());
    }

    @Test
    void loginComUtilizadorInexistenteFalhaComAMesmaMensagem() {
        // A mensagem e identica a da palavra-passe errada: nao revela se o nome existe
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.iniciarSessao("fantasma", "segredo123"));

        assertEquals(MSG_CREDENCIAIS, erro.getMessage());
    }

    @Test
    void loginNaoAceitaAPalavraPasseDoHashFalso() {
        // O hash falso usado para igualar os tempos nunca pode servir para entrar
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.iniciarSessao("fantasma", "palavra-passe-inexistente"));

        assertEquals(MSG_CREDENCIAIS, erro.getMessage());
        assertFalse(sessao.estaAutenticado());
    }

    @Test
    void contaDesactivadaSoRevelaOEstadoQuemAcertaAPalavraPasse() {
        gravar("ana", "segredo123", Perfil.VENDEDOR, false);

        ValidacaoException comPalavraPasseCerta = assertThrows(ValidacaoException.class,
                () -> servico.iniciarSessao("ana", "segredo123"));
        assertEquals("Esta conta esta desactivada. Contacte o administrador.",
                comPalavraPasseCerta.getMessage());

        ValidacaoException comPalavraPasseErrada = assertThrows(ValidacaoException.class,
                () -> servico.iniciarSessao("ana", "errada"));
        assertEquals(MSG_CREDENCIAIS, comPalavraPasseErrada.getMessage());

        assertFalse(sessao.estaAutenticado());
    }

    @Test
    void loginRejeitaCamposVazios() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.iniciarSessao("", "segredo123"));
        assertEquals("Indique o nome de utilizador e a palavra-passe.", erro.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.iniciarSessao("maria", ""));
        assertThrows(ValidacaoException.class, () -> servico.iniciarSessao("   ", "segredo123"));
        assertThrows(ValidacaoException.class, () -> servico.iniciarSessao(null, "segredo123"));
        assertThrows(ValidacaoException.class, () -> servico.iniciarSessao("maria", null));
    }

    @Test
    void loginFalhadoNaoIniciaSessao() {
        gravar("maria", "segredo123", Perfil.VENDEDOR, true);

        assertThrows(ValidacaoException.class, () -> servico.iniciarSessao("maria", "errada"));

        assertFalse(sessao.estaAutenticado());
    }

    @Test
    void terminarSessaoRemoveAAutenticacao() {
        gravar("maria", "segredo123", Perfil.VENDEDOR, true);
        servico.iniciarSessao("maria", "segredo123");

        servico.terminarSessao();

        assertFalse(sessao.estaAutenticado());
        assertThrows(AcessoNegadoException.class, () -> sessao.exigirAutenticado());
    }
}