package mz.sigev.presentation;

import mz.sigev.domain.MovimentoStock;

import javax.swing.table.AbstractTableModel;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Modelo da tabela do historico de stock: guarda os movimentos e diz a JTable o que mostrar.
 * O movimento so guarda o id de quem o fez, por isso o modelo recebe tambem um mapa id -> nome.
 */
class MovimentoStockTableModel extends AbstractTableModel {

    static final int COL_DATA = 0;
    static final int COL_TIPO = 1;
    static final int COL_VARIACAO = 2;
    static final int COL_ANTES = 3;
    static final int COL_DEPOIS = 4;
    static final int COL_MOTIVO = 5;
    static final int COL_UTILIZADOR = 6;

    private static final String[] COLUNAS =
            {"Data", "Tipo", "Variacao", "Antes", "Depois", "Motivo", "Utilizador"};

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private List<MovimentoStock> movimentos = List.of();
    private Map<Long, String> nomesUtilizadores = Map.of();

    /** Substitui os movimentos e avisa a tabela para se redesenhar. */
    void setMovimentos(List<MovimentoStock> novos) {
        this.movimentos = List.copyOf(novos);
        fireTableDataChanged();
    }

    /** Substitui os nomes e avisa a tabela: os movimentos ja mostrados passam a ter o nome em vez do numero. */
    void setNomesUtilizadores(Map<Long, String> nomes) {
        this.nomesUtilizadores = Map.copyOf(nomes);
        fireTableDataChanged();
    }

    MovimentoStock getMovimento(int linha) {
        return movimentos.get(linha);
    }

    @Override
    public int getRowCount() {
        return movimentos.size();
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
        MovimentoStock m = movimentos.get(linha);
        return switch (coluna) {
            case COL_DATA -> m.getDataMovimento() == null ? "" : m.getDataMovimento().format(DATA_HORA);
            case COL_TIPO -> m.getTipo().getDescricao();
            case COL_VARIACAO -> String.format(Locale.ROOT, "%+d", m.variacao());   // +5 ou -6, sempre com sinal
            case COL_ANTES -> String.valueOf(m.getStockAnterior());
            case COL_DEPOIS -> String.valueOf(m.getStockPosterior());
            case COL_MOTIVO -> m.getMotivo() == null ? "" : m.getMotivo();
            case COL_UTILIZADOR -> nomesUtilizadores.getOrDefault(m.getUtilizadorId(), "#" + m.getUtilizadorId());
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: o historico NAO se edita (e um registo de auditoria).
}