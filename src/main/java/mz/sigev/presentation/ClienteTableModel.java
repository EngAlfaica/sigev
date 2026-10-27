package mz.sigev.presentation;

import mz.sigev.domain.Cliente;

import javax.swing.table.AbstractTableModel;
import java.util.List;

/**
 * Modelo da tabela de clientes: guarda os DADOS e diz a JTable o que mostrar em cada celula.
 * O telefone e o email sao opcionais: quando faltam, a celula aparece vazia (e nao "null").
 */
class ClienteTableModel extends AbstractTableModel {

    static final int COL_NOME = 0;
    static final int COL_TELEFONE = 1;
    static final int COL_EMAIL = 2;
    static final int COL_ESTADO = 3;

    private static final String[] COLUNAS = {"Nome", "Telefone", "Email", "Estado"};

    private List<Cliente> clientes = List.of();

    /** Substitui todos os dados e avisa a tabela para se redesenhar. */
    void setClientes(List<Cliente> novos) {
        this.clientes = List.copyOf(novos);
        fireTableDataChanged();
    }

    Cliente getCliente(int linha) {
        return clientes.get(linha);
    }

    /** Devolve a linha do cliente com este id, ou -1 se nao estiver na tabela. */
    int indiceDe(long id) {
        for (int i = 0; i < clientes.size(); i++) {
            if (Long.valueOf(id).equals(clientes.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return clientes.size();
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
        Cliente c = clientes.get(linha);
        return switch (coluna) {
            case COL_NOME -> c.getNome();
            case COL_TELEFONE -> c.getTelefone() == null ? "" : c.getTelefone();
            case COL_EMAIL -> c.getEmail() == null ? "" : c.getEmail();
            case COL_ESTADO -> c.isActivo() ? "Activo" : "Desactivado";
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: as celulas NAO sao editaveis.
    // Edita-se no formulario ao lado, onde a validacao e as permissoes se aplicam.
}