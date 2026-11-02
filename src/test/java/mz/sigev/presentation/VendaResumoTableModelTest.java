package mz.sigev.presentation;

import mz.sigev.domain.VendaResumo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Teste UNITARIO do modelo da tabela: logica pura, nao precisa de ecra nem de base de dados. */
class VendaResumoTableModelTest {

    private VendaResumoTableModel modelo;
    private VendaResumo comCliente;
    private VendaResumo semCliente;

    @BeforeEach
    void preparar() {
        modelo = new VendaResumoTableModel();
        comCliente = new VendaResumo(2, "V000002", LocalDateTime.of(2026, 10, 30, 11, 0),
                new BigDecimal("105.00"), "Maria Vendedora", "Maria Santos");
        semCliente = new VendaResumo(1, "V000001", LocalDateTime.of(2026, 10, 29, 9, 5),
                new BigDecimal("1006.50"), "Joao Vendedor", null);
        modelo.setVendas(List.of(comCliente, semCliente));
    }

    @Test
    void tabelaNovaEstaVazia() {
        VendaResumoTableModel vazio = new VendaResumoTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(5, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Numero", modelo.getColumnName(VendaResumoTableModel.COL_NUMERO));
        assertEquals("Data", modelo.getColumnName(VendaResumoTableModel.COL_DATA));
        assertEquals("Vendedor", modelo.getColumnName(VendaResumoTableModel.COL_VENDEDOR));
        assertEquals("Cliente", modelo.getColumnName(VendaResumoTableModel.COL_CLIENTE));
        assertEquals("Total", modelo.getColumnName(VendaResumoTableModel.COL_TOTAL));
    }

    @Test
    void mostraOsDadosDeCadaLinha() {
        assertEquals(2, modelo.getRowCount());
        assertEquals("V000002", modelo.getValueAt(0, VendaResumoTableModel.COL_NUMERO));
        assertEquals("30/10/2026 11:00", modelo.getValueAt(0, VendaResumoTableModel.COL_DATA));
        assertEquals("Maria Vendedora", modelo.getValueAt(0, VendaResumoTableModel.COL_VENDEDOR));
        assertEquals("Maria Santos", modelo.getValueAt(0, VendaResumoTableModel.COL_CLIENTE));
        assertEquals("105,00 MT", modelo.getValueAt(0, VendaResumoTableModel.COL_TOTAL));
        assertSame(semCliente, modelo.getVenda(1));
    }

    @Test
    void semClienteAparecClienteOcasional() {
        assertEquals("Cliente ocasional", modelo.getValueAt(1, VendaResumoTableModel.COL_CLIENTE));
    }

    @Test
    void oTotalAparecComOsMilharesSeparados() {
        assertEquals("1 006,50 MT", modelo.getValueAt(1, VendaResumoTableModel.COL_TOTAL));
    }

    @Test
    void substituirAsVendasAvisaATabela() {
        int[] avisos = {0};
        modelo.addTableModelListener(e -> avisos[0]++);

        modelo.setVendas(List.of());

        assertEquals(1, avisos[0]);           // sem este aviso a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, 0));
        assertFalse(modelo.isCellEditable(1, VendaResumoTableModel.COL_TOTAL));
    }
}