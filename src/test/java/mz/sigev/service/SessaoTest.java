package mz.sigev.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;

/** Teste UNITARIO das permissoes: nao precisa de base de dados nem de hashing. */
class SessaoTest {

    private Sessao sessao;

    @BeforeEach
    void preparar() {
        sessao = new Sessao();
    }

    private Utilizador utilizador(String nome, Perfil perfil) {
        Utilizador u = new Utilizador();
        u.setNomeUtilizador(nome);
        u.setPerfil(perfil);
        return u;
    }

    @Test
    void sessaoNovaNaoEstaAutenticada() {
        assertFalse(sessao.estaAutenticado());
        assertTrue(sessao.getUtilizador().isEmpty());
    }

    @Test
    void semSessaoAsOperacoesProtegidasSaoNegadas() {
        AcessoNegadoException semSessao = assertThrows(AcessoNegadoException.class,
                () -> sessao.exigirAutenticado());
        assertEquals("Tem de iniciar sessao para continuar.", semSessao.getMessage());

        assertThrows(AcessoNegadoException.class, () -> sessao.exigirAdmin());
    }

    @Test
    void vendedorEstaAutenticadoMasNaoPodeFazerOperacoesDeAdministrador() {
        Utilizador vendedor = utilizador("maria", Perfil.VENDEDOR);
        sessao.iniciar(vendedor);

        assertSame(vendedor, sessao.exigirAutenticado());

        AcessoNegadoException erro = assertThrows(AcessoNegadoException.class,
                () -> sessao.exigirAdmin());
        assertEquals("Esta operacao e reservada a administradores.", erro.getMessage());
    }

    @Test
    void administradorPodeFazerOperacoesDeAdministrador() {
        Utilizador admin = utilizador("joao", Perfil.ADMIN);
        sessao.iniciar(admin);

        assertSame(admin, sessao.exigirAdmin());
    }

    @Test
    void depoisDeTerminarAsPermissoesDeixamDeExistir() {
        sessao.iniciar(utilizador("joao", Perfil.ADMIN));

        sessao.terminar();

        assertFalse(sessao.estaAutenticado());
        assertThrows(AcessoNegadoException.class, () -> sessao.exigirAdmin());
    }
}