package mz.sigev.presentation;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import mz.sigev.domain.Venda;

/** Teste UNITARIO do modelo da tabela do carrinho: logica pura, nao precisa de ecra nem de base de dados. */
class CarrinhoTableModelTest {

    private CarrinhoTableModel modelo;

    @BeforeEach
    void preparar() {
        Venda venda = new Venda();
        venda.adicionarItem(1L, "BEB001", "Agua mineral", new BigDecimal("35.00"), 3);
        venda.adicionarItem(2L, "MER001", "Arroz 5kg", new BigDecimal("450.50"), 2);
        modelo = new CarrinhoTableModel();
        modelo.setItens(venda.getItens());
    }

    @Test
    void tabelaNovaEstaVazia() {
        CarrinhoTableModel vazio = new CarrinhoTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(5, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Codigo", modelo.getColumnName(CarrinhoTableModel.COL_CODIGO));
        assertEquals("Produto", modelo.getColumnName(CarrinhoTableModel.COL_PRODUTO));
        assertEquals("Preco", modelo.getColumnName(CarrinhoTableModel.COL_PRECO));
        assertEquals("Qtd", modelo.getColumnName(CarrinhoTableModel.COL_QUANTIDADE));
        assertEquals("Subtotal", modelo.getColumnName(CarrinhoTableModel.COL_SUBTOTAL));
    }

    @Test
    void mostraOsDadosDeCadaLinhaComODinheiroFormatado() {
        assertEquals(2, modelo.getRowCount());

        assertEquals("BEB001", modelo.getValueAt(0, CarrinhoTableModel.COL_CODIGO));
        assertEquals("Agua mineral", modelo.getValueAt(0, CarrinhoTableModel.COL_PRODUTO));
        assertEquals("35,00 MT", modelo.getValueAt(0, CarrinhoTableModel.COL_PRECO));
        assertEquals("3", modelo.getValueAt(0, CarrinhoTableModel.COL_QUANTIDADE));
        assertEquals("105,00 MT", modelo.getValueAt(0, CarrinhoTableModel.COL_SUBTOTAL));

        assertEquals("901,00 MT", modelo.getValueAt(1, CarrinhoTableModel.COL_SUBTOTAL));
        assertEquals(2L, modelo.getItem(1).getProdutoId());
    }

    @Test
    void substituirOsItensAvisaATabela() {
        int[] avisos = {0};
        modelo.addTableModelListener(e -> avisos[0]++);

        modelo.setItens(List.of());

        assertEquals(1, avisos[0]);           // sem este aviso a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, CarrinhoTableModel.COL_QUANTIDADE));
        assertFalse(modelo.isCellEditable(1, CarrinhoTableModel.COL_PRECO));
    }
}