package mz.sigev.presentation;

import mz.sigev.domain.Categoria;

import javax.swing.table.AbstractTableModel;
import java.util.List;

/**
 * Modelo da tabela de categorias: guarda os DADOS e diz a JTable o que mostrar em cada celula.
 * A JTable (a parte visual) pergunta ao modelo; o modelo nao sabe nada de janelas.
 * E o padrao Modelo-Vista do Swing.
 */
class CategoriaTableModel extends AbstractTableModel {

    private static final String[] COLUNAS = {"Nome", "Descricao", "Estado"};

    private List<Categoria> categorias = List.of();

    /** Substitui todos os dados e avisa a tabela para se redesenhar. */
    void setCategorias(List<Categoria> novas) {
        this.categorias = List.copyOf(novas);
        fireTableDataChanged();
    }

    Categoria getCategoria(int linha) {
        return categorias.get(linha);
    }

    /** Devolve a linha da categoria com este id, ou -1 se nao estiver na tabela. */
    int indiceDe(long id) {
        for (int i = 0; i < categorias.size(); i++) {
            if (categorias.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return categorias.size();
    }

    @Override
    public int getColumnCount() {
        return COLUNAS.length;
    }

    @Override
    public String getColumnName(int coluna) {
        return COLUNAS[coluna];
    }

    @Override
    public Object getValueAt(int linha, int coluna) {
        Categoria c = categorias.get(linha);
        return switch (coluna) {
            case 0 -> c.getNome();
            case 1 -> c.getDescricao() == null ? "" : c.getDescricao();
            case 2 -> c.isActivo() ? "Activa" : "Desactivada";
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: por omissao as celulas NAO sao editaveis.
    // Editar-se-a no formulario ao lado, onde a validacao e as permissoes se aplicam.
}