package mz.sigev.service;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.security.BCryptPasswordHasher;
import mz.sigev.security.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste UNITARIO: nao precisa de PostgreSQL.
 * Cada teste comeca com a "instalacao nova" ja configurada: um administrador chamado "admin"
 * criado pelo procedimento do primeiro administrador, e com a sessao iniciada.
 */
class UtilizadorServiceTest {

    private static final String PP = "Segredo123";   // palavra-passe valida usada nos testes

    private UtilizadorRepositoryEmMemoria repo;
    private PasswordHasher hasher;
    private Sessao sessao;
    private UtilizadorService servico;
    private Utilizador admin;

    @BeforeEach
    void preparar() {
        repo = new UtilizadorRepositoryEmMemoria();
        hasher = new BCryptPasswordHasher(4);   // custo minimo: testes rapidos
        sessao = new Sessao();
        servico = new UtilizadorService(repo, hasher, sessao);

        admin = servico.criarPrimeiroAdministrador("admin", "Administrador", PP);
        sessao.iniciar(admin);
    }

    private Utilizador criarVendedor(String nome) {
        return servico.criar(nome, "Nome de " + nome, PP, Perfil.VENDEDOR);
    }

    /**
     * Sessao de um administrador que ja nao esta activo no repositorio (por exemplo, foi desactivado
     * por outro administrador depois de ter entrado). Serve para testar a regra do ultimo
     * administrador sem esbarrar na regra da propria conta.
     */
    private void sessaoDeAdminDesactualizada() {
        Utilizador fantasma = new Utilizador();
        fantasma.setId(999L);
        fantasma.setNomeUtilizador("fantasma");
        fantasma.setPerfil(Perfil.ADMIN);
        sessao.iniciar(fantasma);
    }

    // ---------------- primeiro administrador ----------------

    @Test
    void precisaDePrimeiroAdministradorSoComABaseVazia() {
        UtilizadorService instalacaoNova =
                new UtilizadorService(new UtilizadorRepositoryEmMemoria(), hasher, new Sessao());

        assertTrue(instalacaoNova.precisaDePrimeiroAdministrador());
        assertFalse(servico.precisaDePrimeiroAdministrador());   // este ja tem o "admin"
    }

    @Test
    void criarPrimeiroAdministradorGuardaAdminActivoComHashEmVezDePalavraPasse() {
        Utilizador guardado = repo.procurarPorNomeUtilizador("admin").orElseThrow();

        assertEquals(Perfil.ADMIN, guardado.getPerfil());
        assertTrue(guardado.isActivo());
        assertNotEquals(PP, guardado.getPalavraPasseHash());
        assertTrue(hasher.verificar(PP, guardado.getPalavraPasseHash()));
        assertNull(admin.getPalavraPasseHash());   // o que o servico devolve nao traz o hash
    }

    @Test
    void criarPrimeiroAdministradorRecusadoQuandoJaHaUtilizadores() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criarPrimeiroAdministrador("outro", "Outro Admin", PP));

        assertEquals("O sistema ja tem utilizadores. O primeiro administrador so pode ser criado numa instalacao nova.",
                erro.getMessage());
        assertEquals(1, repo.contar());
    }

    @Test
    void criarPrimeiroAdministradorValidaOsDadosENadaGravaSeForemInvalidos() {
        UtilizadorRepositoryEmMemoria vazio = new UtilizadorRepositoryEmMemoria();
        UtilizadorService instalacaoNova = new UtilizadorService(vazio, hasher, new Sessao());

        assertThrows(ValidacaoException.class,
                () -> instalacaoNova.criarPrimeiroAdministrador("admin", "Administrador", "curta1"));

        assertEquals(0, vazio.contar());
        assertTrue(instalacaoNova.precisaDePrimeiroAdministrador());
    }

    // ---------------- criar ----------------

    @Test
    void criarGuardaUtilizadorComDadosNormalizadosESemDevolverOHash() {
        Utilizador criado = servico.criar("  Maria.Silva ", "  Maria Silva ", PP, Perfil.VENDEDOR);

        assertEquals("maria.silva", criado.getNomeUtilizador());   // minusculas, sem espacos
        assertEquals("Maria Silva", criado.getNomeCompleto());
        assertEquals(Perfil.VENDEDOR, criado.getPerfil());
        assertTrue(criado.isActivo());
        assertNull(criado.getPalavraPasseHash());

        Utilizador guardado = repo.procurarPorNomeUtilizador("maria.silva").orElseThrow();
        assertTrue(hasher.verificar(PP, guardado.getPalavraPasseHash()));
    }

    @Test
    void criarSoEPermitidoAAdministradores() {
        sessao.iniciar(criarVendedor("maria"));

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> servico.criar("joao", "Joao", PP, Perfil.VENDEDOR));
        assertEquals("Esta operacao e reservada a administradores.", erro.getMessage());

        sessao.terminar();
        assertThrows(AcessoNegadoException.class,
                () -> servico.criar("joao", "Joao", PP, Perfil.VENDEDOR));

        assertEquals(2, repo.contar());   // so o admin e a maria: o "joao" nao foi criado
    }

    @Test
    void criarRejeitaNomeDeUtilizadorInvalido() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("ab", "Nome", PP, Perfil.VENDEDOR));
        assertEquals("O nome de utilizador deve ter entre 3 e 50 caracteres e usar apenas letras minusculas "
                   + "sem acentos, numeros, ponto, hifen ou sublinhado.", erro.getMessage());

        assertThrows(ValidacaoException.class, () -> servico.criar("maria silva", "Nome", PP, Perfil.VENDEDOR));
        assertThrows(ValidacaoException.class, () -> servico.criar("joão", "Nome", PP, Perfil.VENDEDOR));
        assertThrows(ValidacaoException.class, () -> servico.criar("", "Nome", PP, Perfil.VENDEDOR));
        assertThrows(ValidacaoException.class, () -> servico.criar(null, "Nome", PP, Perfil.VENDEDOR));
    }

    @Test
    void criarRejeitaNomeCompletoVazioOuLongoEPerfilNulo() {
        ValidacaoException semNome = assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "   ", PP, Perfil.VENDEDOR));
        assertEquals("O nome completo e obrigatorio.", semNome.getMessage());

        assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "x".repeat(121), PP, Perfil.VENDEDOR));

        ValidacaoException semPerfil = assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "Maria", PP, null));
        assertEquals("O perfil e obrigatorio.", semPerfil.getMessage());
    }

    @Test
    void criarRejeitaNomeDeUtilizadorRepetidoIgnorandoMaiusculas() {
        criarVendedor("maria");

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.criar("MARIA", "Outra Maria", PP, Perfil.VENDEDOR));
        assertEquals("Ja existe um utilizador com esse nome de utilizador.", erro.getMessage());
    }

    @Test
    void criarRejeitaPalavraPasseForaDaPolitica() {
        ValidacaoException curta = assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "Maria", "curta1", Perfil.VENDEDOR));
        assertEquals("A palavra-passe deve ter pelo menos 8 caracteres.", curta.getMessage());

        ValidacaoException semNumero = assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "Maria", "abcdefghij", Perfil.VENDEDOR));
        assertEquals("A palavra-passe deve conter pelo menos uma letra e um numero.", semNumero.getMessage());

        assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "Maria", "12345678", Perfil.VENDEDOR));   // sem letras

        ValidacaoException igualAoLogin = assertThrows(ValidacaoException.class,
                () -> servico.criar("silva2024", "Silva", "SILVA2024", Perfil.VENDEDOR));
        assertEquals("A palavra-passe nao pode ser igual ao nome de utilizador.", igualAoLogin.getMessage());

        ValidacaoException longa = assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "Maria", "a1".repeat(37), Perfil.VENDEDOR));   // 74 bytes
        assertEquals("A palavra-passe nao pode ter mais de 72 bytes.", longa.getMessage());

        ValidacaoException vazia = assertThrows(ValidacaoException.class,
                () -> servico.criar("maria", "Maria", "", Perfil.VENDEDOR));
        assertEquals("A palavra-passe e obrigatoria.", vazia.getMessage());

        assertEquals(1, repo.contar());   // nenhum dos casos acima gravou nada
    }

    // ---------------- actualizar ----------------

    @Test
    void actualizarAlteraNomeCompletoEPerfil() {
        Utilizador maria = criarVendedor("maria");

        Utilizador resultado = servico.actualizar(maria.getId(), "  Maria Santos ", Perfil.ADMIN);

        assertEquals("Maria Santos", resultado.getNomeCompleto());
        assertEquals(Perfil.ADMIN, resultado.getPerfil());
        assertNull(resultado.getPalavraPasseHash());

        Utilizador guardada = repo.procurarPorId(maria.getId()).orElseThrow();
        assertEquals("Maria Santos", guardada.getNomeCompleto());
        assertEquals(Perfil.ADMIN, guardada.getPerfil());
        assertEquals("maria", guardada.getNomeUtilizador());   // o login nao muda
    }

    @Test
    void actualizarSoEPermitidoAAdministradores() {
        Utilizador maria = criarVendedor("maria");
        sessao.iniciar(maria);

        assertThrows(AcessoNegadoException.class,
                () -> servico.actualizar(maria.getId(), "Maria", Perfil.ADMIN));   // nao se promove a si propria

        assertEquals(Perfil.VENDEDOR, repo.procurarPorId(maria.getId()).orElseThrow().getPerfil());
    }

    @Test
    void actualizarNaoPermiteAlterarOProprioPerfilMasPermiteOProprioNome() {
        // O proprio nome pode mudar, e a sessao passa a mostra-lo
        servico.actualizar(admin.getId(), "Admin Principal", Perfil.ADMIN);
        assertEquals("Admin Principal", sessao.exigirAutenticado().getNomeCompleto());

        // O proprio perfil nao
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.actualizar(admin.getId(), "Admin Principal", Perfil.VENDEDOR));
        assertEquals("Nao pode alterar o seu proprio perfil.", erro.getMessage());
    }

    @Test
    void naoPermiteDespromoverOUltimoAdministradorActivo() {
        sessaoDeAdminDesactualizada();

        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.actualizar(admin.getId(), "Administrador", Perfil.VENDEDOR));

        assertEquals("Nao pode desactivar nem despromover o ultimo administrador activo.", erro.getMessage());
        assertEquals(Perfil.ADMIN, repo.procurarPorId(admin.getId()).orElseThrow().getPerfil());
    }

    // ---------------- desactivar e activar ----------------

    @Test
    void desactivarEActivarAlteramOEstado() {
        Utilizador maria = criarVendedor("maria");

        servico.desactivar(maria.getId());
        assertFalse(repo.procurarPorId(maria.getId()).orElseThrow().isActivo());

        servico.activar(maria.getId());
        assertTrue(repo.procurarPorId(maria.getId()).orElseThrow().isActivo());
    }

    @Test
    void naoPermiteDesactivarASiProprio() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.desactivar(admin.getId()));

        assertEquals("Nao pode desactivar a sua propria conta.", erro.getMessage());
        assertTrue(repo.procurarPorId(admin.getId()).orElseThrow().isActivo());
    }

    @Test
    void naoPermiteDesactivarOUltimoAdministradorActivo() {
        // Com dois administradores, desactivar o segundo e permitido...
        Utilizador admin2 = servico.criar("admin2", "Segundo Admin", PP, Perfil.ADMIN);
        servico.desactivar(admin2.getId());
        assertEquals(1, repo.contarAdministradoresActivos());

        // ... mas o ultimo que resta ja nao
        sessaoDeAdminDesactualizada();
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.desactivar(admin.getId()));

        assertEquals("Nao pode desactivar nem despromover o ultimo administrador activo.", erro.getMessage());
        assertTrue(repo.procurarPorId(admin.getId()).orElseThrow().isActivo());
    }

    @Test
    void desactivarEActivarSoSaoPermitidosAAdministradores() {
        Utilizador maria = criarVendedor("maria");
        sessao.iniciar(maria);

        assertThrows(AcessoNegadoException.class, () -> servico.desactivar(admin.getId()));
        assertThrows(AcessoNegadoException.class, () -> servico.activar(admin.getId()));
        assertTrue(repo.procurarPorId(admin.getId()).orElseThrow().isActivo());
    }

    // ---------------- palavras-passe ----------------

    @Test
    void alterarPropriaPalavraPassePermiteEntrarComANovaEJaNaoComAAntiga() {
        servico.alterarPropriaPalavraPasse(PP, "NovaSenha456");

        String hash = repo.procurarPorId(admin.getId()).orElseThrow().getPalavraPasseHash();
        assertTrue(hasher.verificar("NovaSenha456", hash));
        assertFalse(hasher.verificar(PP, hash));
    }

    @Test
    void alterarPropriaPalavraPasseExigeAActualCorrecta() {
        ValidacaoException erro = assertThrows(ValidacaoException.class,
                () -> servico.alterarPropriaPalavraPasse("errada123", "NovaSenha456"));
        assertEquals("A palavra-passe actual esta incorrecta.", erro.getMessage());

        String hash = repo.procurarPorId(admin.getId()).orElseThrow().getPalavraPasseHash();
        assertTrue(hasher.verificar(PP, hash));   // continua a antiga
    }

    @Test
    void alterarPropriaPalavraPasseRejeitaIgualAActualEForaDaPolitica() {
        ValidacaoException igual = assertThrows(ValidacaoException.class,
                () -> servico.alterarPropriaPalavraPasse(PP, PP));
        assertEquals("A nova palavra-passe tem de ser diferente da actual.", igual.getMessage());

        assertThrows(ValidacaoException.class,
                () -> servico.alterarPropriaPalavraPasse(PP, "curta1"));

        String hash = repo.procurarPorId(admin.getId()).orElseThrow().getPalavraPasseHash();
        assertTrue(hasher.verificar(PP, hash));   // nenhuma das tentativas alterou nada
    }

    @Test
    void alterarPropriaPalavraPasseExigeSessao() {
        sessao.terminar();

        assertThrows(AcessoNegadoException.class,
                () -> servico.alterarPropriaPalavraPasse(PP, "NovaSenha456"));
    }

    @Test
    void redefinirPalavraPasseSoPorAdministradores() {
        Utilizador maria = criarVendedor("maria");

        servico.redefinirPalavraPasse(maria.getId(), "OutraSenha789");
        String hash = repo.procurarPorId(maria.getId()).orElseThrow().getPalavraPasseHash();
        assertTrue(hasher.verificar("OutraSenha789", hash));

        sessao.iniciar(maria);
        assertThrows(AcessoNegadoException.class,
                () -> servico.redefinirPalavraPasse(admin.getId(), "Invasor12345"));
        String hashAdmin = repo.procurarPorId(admin.getId()).orElseThrow().getPalavraPasseHash();
        assertTrue(hasher.verificar(PP, hashAdmin));   // a palavra-passe do admin nao mudou
    }

    // ---------------- listar ----------------

    @Test
    void listarSoParaAdministradoresESemHash() {
        Utilizador maria = criarVendedor("maria");

        List<Utilizador> lista = servico.listar();
        assertEquals(2, lista.size());
        lista.forEach(u -> assertNull(u.getPalavraPasseHash()));

        sessao.iniciar(maria);
        assertThrows(AcessoNegadoException.class, () -> servico.listar());
    }
}