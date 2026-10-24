package mz.sigev.presentation;

import mz.sigev.domain.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Teste UNITARIO do modelo da tabela: logica pura, nao precisa de ecra nem de base de dados. */
class ProdutoTableModelTest {

    private ProdutoTableModel modelo;
    private Produto agua;
    private Produto oleo;

    @BeforeEach
    void preparar() {
        modelo = new ProdutoTableModel();
        agua = produto(1L, "BEB001", "Agua mineral", "35.00", 100, 20, 10L, true);
        oleo = produto(2L, "MER002", "Oleo vegetal", "1234.5", 3, 5, 99L, false);   // categoria 99 nao existe no mapa
        modelo.setDados(List.of(agua, oleo), Map.of(10L, "Bebidas"));
    }

    private Produto produto(long id, String codigo, String nome, String preco,
                            int stock, int minimo, long categoriaId, boolean activo) {
        Produto p = new Produto();
        p.setId(id);
        p.setCodigo(codigo);
        p.setNome(nome);
        p.setPrecoVenda(new BigDecimal(preco));
        p.setQuantidadeStock(stock);
        p.setStockMinimo(minimo);
        p.setCategoriaId(categoriaId);
        p.setActivo(activo);
        return p;
    }

    @Test
    void tabelaNovaEstaVazia() {
        ProdutoTableModel vazio = new ProdutoTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(7, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Codigo", modelo.getColumnName(ProdutoTableModel.COL_CODIGO));
        assertEquals("Nome", modelo.getColumnName(ProdutoTableModel.COL_NOME));
        assertEquals("Categoria", modelo.getColumnName(ProdutoTableModel.COL_CATEGORIA));
        assertEquals("Preco", modelo.getColumnName(ProdutoTableModel.COL_PRECO));
        assertEquals("Stock", modelo.getColumnName(ProdutoTableModel.COL_STOCK));
        assertEquals("Minimo", modelo.getColumnName(ProdutoTableModel.COL_MINIMO));
        assertEquals("Estado", modelo.getColumnName(ProdutoTableModel.COL_ESTADO));
    }

    @Test
    void mostraOsDadosDeCadaLinha() {
        assertEquals(2, modelo.getRowCount());
        assertEquals("BEB001", modelo.getValueAt(0, ProdutoTableModel.COL_CODIGO));
        assertEquals("Agua mineral", modelo.getValueAt(0, ProdutoTableModel.COL_NOME));
        assertEquals("Bebidas", modelo.getValueAt(0, ProdutoTableModel.COL_CATEGORIA));
        assertEquals("100", modelo.getValueAt(0, ProdutoTableModel.COL_STOCK));
        assertEquals("20", modelo.getValueAt(0, ProdutoTableModel.COL_MINIMO));
        assertSame(oleo, modelo.getProduto(1));
    }

    @Test
    void precoApareceFormatadoComoDinheiro() {
        assertEquals("35,00 MT", modelo.getValueAt(0, ProdutoTableModel.COL_PRECO));
        assertEquals("1 234,50 MT", modelo.getValueAt(1, ProdutoTableModel.COL_PRECO));
    }

    @Test
    void categoriaDesconhecidaApareceComoSemCategoria() {
        assertEquals("(sem categoria)", modelo.getValueAt(1, ProdutoTableModel.COL_CATEGORIA));
    }

    @Test
    void estadoApareceComoTextoLegivel() {
        assertEquals("Activo", modelo.getValueAt(0, ProdutoTableModel.COL_ESTADO));
        assertEquals("Desactivado", modelo.getValueAt(1, ProdutoTableModel.COL_ESTADO));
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

        modelo.setDados(List.of(), Map.of());

        assertEquals(1, avisos[0]);           // sem este aviso a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, 0));
        assertFalse(modelo.isCellEditable(1, ProdutoTableModel.COL_PRECO));
    }
}