package mz.sigev.presentation;

import mz.sigev.domain.ItemVenda;
import mz.sigev.util.FormatoMoeda;

import javax.swing.table.AbstractTableModel;
import java.util.List;

/**
 * Modelo da tabela do carrinho: guarda os itens e diz a JTable o que mostrar em cada celula.
 * Os valores em dinheiro aparecem ja formatados (ex.: 35,00 MT).
 */
class CarrinhoTableModel extends AbstractTableModel {

    static final int COL_CODIGO = 0;
    static final int COL_PRODUTO = 1;
    static final int COL_PRECO = 2;
    static final int COL_QUANTIDADE = 3;
    static final int COL_SUBTOTAL = 4;

    private static final String[] COLUNAS = {"Codigo", "Produto", "Preco", "Qtd", "Subtotal"};

    private List<ItemVenda> itens = List.of();

    /** Substitui os itens e avisa a tabela para se redesenhar. */
    void setItens(List<ItemVenda> novos) {
        this.itens = List.copyOf(novos);
        fireTableDataChanged();
    }

    ItemVenda getItem(int linha) {
        return itens.get(linha);
    }

    @Override
    public int getRowCount() {
        return itens.size();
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
        ItemVenda item = itens.get(linha);
        return switch (coluna) {
            case COL_CODIGO -> item.getProdutoCodigo();
            case COL_PRODUTO -> item.getProdutoNome();
            case COL_PRECO -> FormatoMoeda.formatar(item.getPrecoUnitario());
            case COL_QUANTIDADE -> String.valueOf(item.getQuantidade());
            case COL_SUBTOTAL -> FormatoMoeda.formatar(item.getSubtotal());
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: as celulas NAO sao editaveis.
    // A quantidade altera-se por um dialogo, que passa pelo VendaService (onde estao as regras).
}