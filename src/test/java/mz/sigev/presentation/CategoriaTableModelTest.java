package mz.sigev.presentation;

import mz.sigev.domain.Categoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Teste UNITARIO do modelo da tabela: e logica pura, nao precisa de ecra nem de base de dados. */
class CategoriaTableModelTest {

    private CategoriaTableModel modelo;
    private Categoria bebidas;
    private Categoria limpeza;

    @BeforeEach
    void preparar() {
        modelo = new CategoriaTableModel();
        bebidas = categoria(1L, "Bebidas", "Sumos", true);
        limpeza = categoria(2L, "Limpeza", null, false);
        modelo.setCategorias(List.of(bebidas, limpeza));
    }

    private Categoria categoria(long id, String nome, String descricao, boolean activo) {
        Categoria c = new Categoria(nome, descricao);
        c.setId(id);
        c.setActivo(activo);
        return c;
    }

    @Test
    void tabelaNovaEstaVazia() {
        CategoriaTableModel vazio = new CategoriaTableModel();

        assertEquals(0, vazio.getRowCount());
        assertEquals(3, vazio.getColumnCount());
    }

    @Test
    void nomesDasColunas() {
        assertEquals("Nome", modelo.getColumnName(0));
        assertEquals("Descricao", modelo.getColumnName(1));
        assertEquals("Estado", modelo.getColumnName(2));
    }

    @Test
    void mostraOsDadosDeCadaLinha() {
        assertEquals(2, modelo.getRowCount());
        assertEquals("Bebidas", modelo.getValueAt(0, 0));
        assertEquals("Sumos", modelo.getValueAt(0, 1));
        assertEquals("Limpeza", modelo.getValueAt(1, 0));
        assertSame(limpeza, modelo.getCategoria(1));
    }

    @Test
    void descricaoEmFaltaApareceVazia() {
        assertEquals("", modelo.getValueAt(1, 1));   // a "Limpeza" nao tem descricao (null)
    }

    @Test
    void estadoApareceComoTextoLegivel() {
        assertEquals("Activa", modelo.getValueAt(0, 2));
        assertEquals("Desactivada", modelo.getValueAt(1, 2));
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

        modelo.setCategorias(List.of());

        assertEquals(1, avisos[0]);           // sem este aviso a JTable nao se redesenhava
        assertEquals(0, modelo.getRowCount());
    }

    @Test
    void asCelulasNaoSaoEditaveis() {
        assertFalse(modelo.isCellEditable(0, 0));
        assertFalse(modelo.isCellEditable(1, 1));
    }
}