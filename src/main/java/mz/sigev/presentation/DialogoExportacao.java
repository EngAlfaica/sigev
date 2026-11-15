package mz.sigev.presentation;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.io.File;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Locale;

/** O dialogo de "Guardar como" dos CSV, partilhado pelo historico e pelo relatorio. */
final class DialogoExportacao {

    private DialogoExportacao() { }

    /**
     * Pergunta onde gravar. Acrescenta ".csv" se faltar e pede confirmacao antes de substituir um
     * ficheiro que ja existe.
     *
     * @return o destino escolhido, ou null se o utilizador cancelou
     */
    static Path escolherDestino(Component pai, String nomeSugerido) {
        JFileChooser escolha = new JFileChooser();
        escolha.setDialogTitle("Exportar para CSV");
        escolha.setFileFilter(new FileNameExtensionFilter("Ficheiro CSV (*.csv)", "csv"));
        escolha.setSelectedFile(new File(nomeSugerido));
        if (escolha.showSaveDialog(pai) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        File ficheiro = escolha.getSelectedFile();
        if (!ficheiro.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            ficheiro = new File(ficheiro.getPath() + ".csv");
        }
        if (ficheiro.exists()) {
            int opcao = JOptionPane.showConfirmDialog(pai,
                    "O ficheiro " + ficheiro.getName() + " ja existe. Substituir?",
                    "Exportar para CSV", JOptionPane.YES_NO_OPTION);
            if (opcao != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        return ficheiro.toPath();
    }

    /** O motivo de uma falha ao gravar, em texto simples (por exemplo, "o ficheiro esta aberto no Excel"). */
    static String descreverFalha(Throwable erro) {
        Throwable causa = (erro instanceof UncheckedIOException && erro.getCause() != null)
                ? erro.getCause() : erro;
        String texto = causa.getMessage();
        return (texto == null || texto.isBlank()) ? "erro desconhecido" : texto;
    }
}