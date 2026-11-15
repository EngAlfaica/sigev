package mz.sigev.presentation;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.util.FormatoMoeda;

import javax.swing.table.AbstractTableModel;
import java.util.List;

/** Modelo da tabela dos produtos mais vendidos do relatorio. Cada linha e um ProdutoVendido. */
class ProdutoVendidoTableModel extends AbstractTableModel {

    static final int COL_POSICAO = 0;
    static final int COL_CODIGO = 1;
    static final int COL_PRODUTO = 2;
    static final int COL_UNIDADES = 3;
    static final int COL_VALOR = 4;

    private static final String[] COLUNAS = {"#", "Codigo", "Produto", "Unidades", "Valor"};

    private List<ProdutoVendido> produtos = List.of();

    /** Substitui os produtos e avisa a tabela para se redesenhar. */
    void setProdutos(List<ProdutoVendido> novos) {
        this.produtos = List.copyOf(novos);
        fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return produtos.size();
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
        ProdutoVendido p = produtos.get(linha);
        return switch (coluna) {
            case COL_POSICAO -> String.valueOf(linha + 1);      // a ordem ja vem do repositorio
            case COL_CODIGO -> p.codigo();
            case COL_PRODUTO -> p.nome();
            case COL_UNIDADES -> String.valueOf(p.quantidade());
            case COL_VALOR -> FormatoMoeda.formatar(p.valor());
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }
}