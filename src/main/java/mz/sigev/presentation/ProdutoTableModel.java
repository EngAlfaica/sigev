package mz.sigev.presentation;

import mz.sigev.domain.Produto;
import mz.sigev.util.FormatoMoeda;

import javax.swing.table.AbstractTableModel;
import java.util.List;
import java.util.Map;

/**
 * Modelo da tabela de produtos: guarda os DADOS e diz a JTable o que mostrar em cada celula.
 * Todas as celulas sao devolvidas como texto ja formatado (o preco em "MT", etc.).
 * Precisa dos nomes das categorias porque o Produto so guarda o id da categoria.
 */
class ProdutoTableModel extends AbstractTableModel {

    static final int COL_CODIGO = 0;
    static final int COL_NOME = 1;
    static final int COL_CATEGORIA = 2;
    static final int COL_PRECO = 3;
    static final int COL_STOCK = 4;
    static final int COL_MINIMO = 5;
    static final int COL_ESTADO = 6;

    private static final String[] COLUNAS =
            {"Codigo", "Nome", "Categoria", "Preco", "Stock", "Minimo", "Estado"};

    private List<Produto> produtos = List.of();
    private Map<Long, String> nomesCategorias = Map.of();

    /** Substitui todos os dados e avisa a tabela para se redesenhar. */
    void setDados(List<Produto> novos, Map<Long, String> nomes) {
        this.produtos = List.copyOf(novos);
        this.nomesCategorias = Map.copyOf(nomes);
        fireTableDataChanged();
    }

    Produto getProduto(int linha) {
        return produtos.get(linha);
    }

    /** Devolve a linha do produto com este id, ou -1 se nao estiver na tabela. */
    int indiceDe(long id) {
        for (int i = 0; i < produtos.size(); i++) {
            if (Long.valueOf(id).equals(produtos.get(i).getId())) {
                return i;
            }
        }
        return -1;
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
        Produto p = produtos.get(linha);
        return switch (coluna) {
            case COL_CODIGO -> p.getCodigo();
            case COL_NOME -> p.getNome();
            case COL_CATEGORIA -> nomesCategorias.getOrDefault(p.getCategoriaId(), "(sem categoria)");
            case COL_PRECO -> FormatoMoeda.formatar(p.getPrecoVenda());
            case COL_STOCK -> String.valueOf(p.getQuantidadeStock());
            case COL_MINIMO -> String.valueOf(p.getStockMinimo());
            case COL_ESTADO -> p.isActivo() ? "Activo" : "Desactivado";
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: as celulas NAO sao editaveis.
    // Edita-se no formulario ao lado, onde a validacao e as permissoes se aplicam.
}