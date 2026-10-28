package mz.sigev.presentation;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;

/** Teste UNITARIO do modelo da tabela: logica pura, nao precisa de ecra nem de base de dados. */
class UtilizadorTableModelTest {

    private UtilizadorTableModel modelo;
    private Utilizador admin;
    private Utilizador maria;

    @BeforeEach
    void preparar() {
        modelo = new UtilizadorTableModel();
        admin = utilizador(1L, "admin", "Administrador", Perfil.ADMIN, true);
        maria = utilizador(2L, "maria", "Maria Vendedora", Perfil.VENDEDOR, false);
        modelo.setUtilizadores(List.of(admin, maria));
    }

    private Utilizador utilizador(long id, String login, String nome, Perfil perfil, boolean activo) {
        Utilizador u = new Utilizador();
        u.setId(id);
        u.setNomeUtilizador(login);
        u.setNomeCompleto(nome);
        u.setPerfil(perfil);
        u.setActivo(activo);
        return u;
    }

    @Test
    void tabelaNovaEstaVazia() {
        UtilizadorTableModel vazio = new UtilizadorTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(4, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Utilizador", modelo.getColumnName(UtilizadorTableModel.COL_UTILIZADOR));
        assertEquals("Nome completo", modelo.getColumnName(UtilizadorTableModel.COL_NOME_COMPLETO));
        assertEquals("Perfil", modelo.getColumnName(UtilizadorTableModel.COL_PERFIL));
        assertEquals("Estado", modelo.getColumnName(UtilizadorTableModel.COL_ESTADO));
    }

    @Test
    void mostraOsDadosDeCadaLinha() {
        assertEquals(2, modelo.getRowCount());
        assertEquals("admin", modelo.getValueAt(0, UtilizadorTableModel.COL_UTILIZADOR));
        assertEquals("Administrador", modelo.getValueAt(0, UtilizadorTableModel.COL_NOME_COMPLETO));
        assertEquals("maria", modelo.getValueAt(1, UtilizadorTableModel.COL_UTILIZADOR));
        assertSame(maria, modelo.getUtilizador(1));
    }

    @Test
    void operfilApareceComoDescricaoLegivel() {
        assertEquals("Administrador", modelo.getValueAt(0, UtilizadorTableModel.COL_PERFIL));
        assertEquals("Vendedor", modelo.getValueAt(1, UtilizadorTableModel.COL_PERFIL));
    }

    @Test
    void estadoApareceComoTextoLegivel() {
        assertEquals("Activo", modelo.getValueAt(0, UtilizadorTableModel.COL_ESTADO));
        assertEquals("Desactivado", modelo.getValueAt(1, UtilizadorTableModel.COL_ESTADO));
    }

    @Test
    void indiceDeDevolveALinhaOuMenosUm() {
        assertEquals(0, modelo.indiceDe(1L));
        assertEquals(1, modelo.indiceDe(2L));
        assertEquals(-1, modelo.indiceDe(999L));
    }

    @Test
    void substituirOsDadosAvisaATabela() {
        int[] avisos = {0};
        modelo.addTableModelListener(e -> avisos[0]++);

        modelo.setUtilizadores(List.of());

        assertEquals(1, avisos[0]);           // sem este aviso a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, 0));
        assertFalse(modelo.isCellEditable(1, UtilizadorTableModel.COL_PERFIL));
    }
}