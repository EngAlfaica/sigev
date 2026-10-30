package mz.sigev.presentation;

import mz.sigev.domain.MovimentoStock;
import mz.sigev.domain.TipoMovimento;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Teste UNITARIO do modelo da tabela: logica pura, nao precisa de ecra nem de base de dados. */
class MovimentoStockTableModelTest {

    private MovimentoStockTableModel modelo;
    private MovimentoStock entrada;
    private MovimentoStock ajuste;

    @BeforeEach
    void preparar() {
        modelo = new MovimentoStockTableModel();
        entrada = movimento(TipoMovimento.ENTRADA, 10, 15, "Compra ao fornecedor", 7L);
        ajuste = movimento(TipoMovimento.AJUSTE, 15, 4, null, 8L);          // sem motivo
        modelo.setMovimentos(List.of(entrada, ajuste));
        modelo.setNomesUtilizadores(Map.of(7L, "Maria Vendedora"));         // o 8 fica sem nome conhecido
    }

    private MovimentoStock movimento(TipoMovimento tipo, int anterior, int posterior,
                                     String motivo, long utilizadorId) {
        MovimentoStock m = new MovimentoStock();
        m.setTipo(tipo);
        m.setQuantidade(Math.abs(posterior - anterior));
        m.setStockAnterior(anterior);
        m.setStockPosterior(posterior);
        m.setMotivo(motivo);
        m.setUtilizadorId(utilizadorId);
        m.setDataMovimento(LocalDateTime.of(2026, 10, 29, 9, 5));
        return m;
    }

    @Test
    void tabelaNovaEstaVazia() {
        MovimentoStockTableModel vazio = new MovimentoStockTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(7, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Data", modelo.getColumnName(MovimentoStockTableModel.COL_DATA));
        assertEquals("Tipo", modelo.getColumnName(MovimentoStockTableModel.COL_TIPO));
        assertEquals("Variacao", modelo.getColumnName(MovimentoStockTableModel.COL_VARIACAO));
        assertEquals("Antes", modelo.getColumnName(MovimentoStockTableModel.COL_ANTES));
        assertEquals("Depois", modelo.getColumnName(MovimentoStockTableModel.COL_DEPOIS));
        assertEquals("Motivo", modelo.getColumnName(MovimentoStockTableModel.COL_MOTIVO));
        assertEquals("Utilizador", modelo.getColumnName(MovimentoStockTableModel.COL_UTILIZADOR));
    }

    @Test
    void mostraOsDadosDeCadaLinha() {
        assertEquals(2, modelo.getRowCount());
        assertEquals("29/10/2026 09:05", modelo.getValueAt(0, MovimentoStockTableModel.COL_DATA));
        assertEquals("Entrada", modelo.getValueAt(0, MovimentoStockTableModel.COL_TIPO));
        assertEquals("10", modelo.getValueAt(0, MovimentoStockTableModel.COL_ANTES));
        assertEquals("15", modelo.getValueAt(0, MovimentoStockTableModel.COL_DEPOIS));
        assertEquals("Compra ao fornecedor", modelo.getValueAt(0, MovimentoStockTableModel.COL_MOTIVO));
        assertEquals("Ajuste", modelo.getValueAt(1, MovimentoStockTableModel.COL_TIPO));
        assertSame(ajuste, modelo.getMovimento(1));
    }

    @Test
    void aVariacaoApareceSempreComSinal() {
        assertEquals("+5", modelo.getValueAt(0, MovimentoStockTableModel.COL_VARIACAO));    // 10 -> 15
        assertEquals("-11", modelo.getValueAt(1, MovimentoStockTableModel.COL_VARIACAO));   // 15 -> 4
    }

    @Test
    void motivoEmFaltaApareceVazioEmVezDeNull() {
        assertEquals("", modelo.getValueAt(1, MovimentoStockTableModel.COL_MOTIVO));
    }

    @Test
    void utilizadorDesconhecidoApareceComoNumero() {
        assertEquals("Maria Vendedora", modelo.getValueAt(0, MovimentoStockTableModel.COL_UTILIZADOR));
        assertEquals("#8", modelo.getValueAt(1, MovimentoStockTableModel.COL_UTILIZADOR));
    }

    @Test
    void substituirOsMovimentosOuOsNomesAvisaATabela() {
        int[] avisos = {0};
        modelo.addTableModelListener(e -> avisos[0]++);

        modelo.setMovimentos(List.of());
        modelo.setNomesUtilizadores(Map.of());

        assertEquals(2, avisos[0]);           // sem estes avisos a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, 0));
        assertFalse(modelo.isCellEditable(1, MovimentoStockTableModel.COL_MOTIVO));
    }
}