package mz.sigev.presentation;

import mz.sigev.domain.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Teste UNITARIO do modelo da tabela: logica pura, nao precisa de ecra nem de base de dados. */
class ClienteTableModelTest {

    private ClienteTableModel modelo;
    private Cliente maria;
    private Cliente joao;

    @BeforeEach
    void preparar() {
        modelo = new ClienteTableModel();
        maria = cliente(1L, "Maria Santos", "840000001", "maria@email.test", true);
        joao = cliente(2L, "Joao Silva", null, null, false);       // sem telefone nem email, e desactivado
        modelo.setClientes(List.of(maria, joao));
    }

    private Cliente cliente(long id, String nome, String telefone, String email, boolean activo) {
        Cliente c = new Cliente(nome, telefone, email);
        c.setId(id);
        c.setActivo(activo);
        return c;
    }

    @Test
    void tabelaNovaEstaVazia() {
        ClienteTableModel vazio = new ClienteTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(4, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Nome", modelo.getColumnName(ClienteTableModel.COL_NOME));
        assertEquals("Telefone", modelo.getColumnName(ClienteTableModel.COL_TELEFONE));
        assertEquals("Email", modelo.getColumnName(ClienteTableModel.COL_EMAIL));
        assertEquals("Estado", modelo.getColumnName(ClienteTableModel.COL_ESTADO));
    }

    @Test
    void mostraOsDadosDeCadaLinha() {
        assertEquals(2, modelo.getRowCount());
        assertEquals("Maria Santos", modelo.getValueAt(0, ClienteTableModel.COL_NOME));
        assertEquals("840000001", modelo.getValueAt(0, ClienteTableModel.COL_TELEFONE));
        assertEquals("maria@email.test", modelo.getValueAt(0, ClienteTableModel.COL_EMAIL));
        assertSame(joao, modelo.getCliente(1));
    }

    @Test
    void camposEmFaltaAparecemVaziosEmVezDeNull() {
        assertEquals("", modelo.getValueAt(1, ClienteTableModel.COL_TELEFONE));
        assertEquals("", modelo.getValueAt(1, ClienteTableModel.COL_EMAIL));
    }

    @Test
    void estadoApareceComoTextoLegivel() {
        assertEquals("Activo", modelo.getValueAt(0, ClienteTableModel.COL_ESTADO));
        assertEquals("Desactivado", modelo.getValueAt(1, ClienteTableModel.COL_ESTADO));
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

        modelo.setClientes(List.of());

        assertEquals(1, avisos[0]);           // sem este aviso a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, 0));
        assertFalse(modelo.isCellEditable(1, ClienteTableModel.COL_EMAIL));
    }
}