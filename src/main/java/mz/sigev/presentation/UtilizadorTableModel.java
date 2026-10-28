package mz.sigev.presentation;

import mz.sigev.domain.Utilizador;

import javax.swing.table.AbstractTableModel;
import java.util.List;

/**
 * Modelo da tabela de utilizadores: guarda os DADOS e diz a JTable o que mostrar em cada celula.
 * Os utilizadores chegam aqui SEM o hash da palavra-passe (o servico devolve copias sem ele).
 */
class UtilizadorTableModel extends AbstractTableModel {

    static final int COL_UTILIZADOR = 0;
    static final int COL_NOME_COMPLETO = 1;
    static final int COL_PERFIL = 2;
    static final int COL_ESTADO = 3;

    private static final String[] COLUNAS = {"Utilizador", "Nome completo", "Perfil", "Estado"};

    private List<Utilizador> utilizadores = List.of();

    /** Substitui todos os dados e avisa a tabela para se redesenhar. */
    void setUtilizadores(List<Utilizador> novos) {
        this.utilizadores = List.copyOf(novos);
        fireTableDataChanged();
    }

    Utilizador getUtilizador(int linha) {
        return utilizadores.get(linha);
    }

    /** Devolve a linha do utilizador com este id, ou -1 se nao estiver na tabela. */
    int indiceDe(long id) {
        for (int i = 0; i < utilizadores.size(); i++) {
            if (Long.valueOf(id).equals(utilizadores.get(i).getId())) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return utilizadores.size();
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
        Utilizador u = utilizadores.get(linha);
        return switch (coluna) {
            case COL_UTILIZADOR -> u.getNomeUtilizador();
            case COL_NOME_COMPLETO -> u.getNomeCompleto();
            case COL_PERFIL -> u.getPerfil().getDescricao();      // "Administrador" e nao "ADMIN"
            case COL_ESTADO -> u.isActivo() ? "Activo" : "Desactivado";
            default -> throw new IllegalArgumentException("Coluna invalida: " + coluna);
        };
    }

    // isCellEditable nao e redefinido: as celulas NAO sao editaveis.
    // Edita-se no formulario ao lado, onde a validacao e as permissoes se aplicam.
}