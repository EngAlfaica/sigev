package mz.sigev.presentation;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * A barra de escolha do periodo (De / Ate), partilhada pelo historico e pelo relatorio: campos de data
 * dd/mm/aaaa, botoes de atalho (Hoje, Ultimos 7 dias, Este mes) e o botao Pesquisar.
 * Sempre que o utilizador pede uma pesquisa, chama o Runnable recebido; o painel depois le o periodo
 * com {@link #ler()}.
 */
final class SeletorPeriodo extends JPanel {

    /** Um periodo com os dois extremos INCLUSIVOS. */
    record Periodo(LocalDate desde, LocalDate ate) { }

    // STRICT: "31/02/2026" e recusado, em vez de ser corrigido sem avisar para 03/03
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final JTextField campoDesde = new JTextField(9);
    private final JTextField campoAte = new JTextField(9);

    SeletorPeriodo(Runnable aoPesquisar) {
        super(new FlowLayout(FlowLayout.LEFT, 8, 0));

        JButton btnPesquisar = new JButton("Pesquisar");
        JButton btnHoje = new JButton("Hoje");
        JButton btn7Dias = new JButton("Ultimos 7 dias");
        JButton btnMes = new JButton("Este mes");

        campoDesde.setToolTipText("dd/mm/aaaa");
        campoAte.setToolTipText("dd/mm/aaaa");

        add(new JLabel("De:"));
        add(campoDesde);
        add(new JLabel("Ate:"));
        add(campoAte);
        add(btnPesquisar);
        add(btnHoje);
        add(btn7Dias);
        add(btnMes);

        LocalDate hoje = LocalDate.now();
        definir(hoje.withDayOfMonth(1), hoje);        // por defeito: o mes actual

        btnPesquisar.addActionListener(e -> aoPesquisar.run());
        campoDesde.addActionListener(e -> aoPesquisar.run());     // Enter num campo tambem pesquisa
        campoAte.addActionListener(e -> aoPesquisar.run());
        btnHoje.addActionListener(e -> {
            LocalDate d = LocalDate.now();
            definir(d, d);
            aoPesquisar.run();
        });
        btn7Dias.addActionListener(e -> {
            LocalDate d = LocalDate.now();
            definir(d.minusDays(6), d);               // hoje e os 6 dias anteriores
            aoPesquisar.run();
        });
        btnMes.addActionListener(e -> {
            LocalDate d = LocalDate.now();
            definir(d.withDayOfMonth(1), d);
            aoPesquisar.run();
        });
    }

    /**
     * Le e valida os dois campos.
     * @throws IllegalArgumentException com uma mensagem pronta a mostrar ao utilizador
     */
    Periodo ler() {
        LocalDate desde = lerData(campoDesde, "inicial");
        LocalDate ate = lerData(campoAte, "final");
        if (desde.isAfter(ate)) {
            campoDesde.requestFocusInWindow();
            throw new IllegalArgumentException("A data inicial nao pode ser depois da data final.");
        }
        return new Periodo(desde, ate);
    }

    private void definir(LocalDate desde, LocalDate ate) {
        campoDesde.setText(desde.format(FORMATO));
        campoAte.setText(ate.format(FORMATO));
    }

    private static LocalDate lerData(JTextField campo, String qual) {
        try {
            return LocalDate.parse(campo.getText().trim(), FORMATO);
        } catch (DateTimeParseException e) {
            campo.requestFocusInWindow();
            throw new IllegalArgumentException(
                    "A data " + qual + " e invalida. Use dd/mm/aaaa, por exemplo 14/11/2026.");
        }
    }
}