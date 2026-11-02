package mz.sigev.presentation;

import mz.sigev.domain.VendaResumo;
import mz.sigev.util.FormatoMoeda;

import javax.swing.table.AbstractTableModel;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Modelo da tabela de vendas recentes do dashboard. Cada linha e um VendaResumo: ja traz o nome do
 * vendedor e do cliente, por isso o modelo so tem de formatar.
 */
class VendaResumoTableModel extends AbstractTableModel {

    static final int COL_NUMERO = 0;
    static final int COL_DATA = 1;
    static final int COL_VENDEDOR = 2;
    static final int COL_CLIENTE = 3;
    static final int COL_TOTAL = 4;

    private static final String[] COLUNAS = {"Numero", "Data", "Vendedor", "Cliente", "Total"};

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private List<VendaResumo> vendas = List.of();

    /** Substitui as vendas e avisa a tabela para se redesenhar. */
    void setVendas(List<VendaResumo> novas) {
        this.vendas = List.copyOf(novas);
        fireTableDataChanged();
    }

    VendaResumo getVenda(int linha) {
        return vendas.get(linha);
    }

    @Override
    public int getRowCount() {
        return vendas.size();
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
        VendaResumo v = vendas.get(linha);
        return switch (coluna) {
            case COL_NUMERO -> v.numeroVenda();
            case COL_DATA -> v.dataVenda().format(DATA_HORA);
            case COL_VENDEDOR -> v.nomeVendedor();
            case COL_CLIENTE -> v.clienteParaMostrar();            // "Cliente ocasional" quando nao ha cliente
            case COL_TOTAL -> FormatoMoeda.formatar(v.total());
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: as celulas NAO sao editaveis.
}