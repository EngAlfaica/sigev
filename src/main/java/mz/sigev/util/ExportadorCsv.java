package mz.sigev.util;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.RelatorioVendas;
import mz.sigev.domain.VendaResumo;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Exporta o historico e o relatorio para CSV, feito para abrir bem no Excel em portugues:
 * separador ponto e virgula, numeros com virgula decimal (sem separador de milhares nem "MT",
 * para o Excel os tratar como numeros) e UTF-8 com BOM (para os acentos nao se estragarem).
 *
 * Os metodos "ComoCsv" devolvem o texto (faceis de testar); os "exportar" gravam-no num ficheiro.
 *
 * Seguranca: um texto que comece por = + - @ seria executado como FORMULA pelo Excel (um nome de
 * cliente malicioso, por exemplo). Por isso esses textos levam um apostrofo a frente.
 */
public final class ExportadorCsv {

    private static final String SEPARADOR = ";";
    private static final String FIM_DE_LINHA = "\r\n";
    private static final String BOM = "\uFEFF";
    private static final String INICIOS_PERIGOSOS = "=+-@\t\r";

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ExportadorCsv() { }

    // ------------------------------------------------------------------
    // Gravar em ficheiro
    // ------------------------------------------------------------------

    public static void exportarHistorico(Path destino, List<VendaResumo> vendas) throws IOException {
        gravar(destino, historicoComoCsv(vendas));
    }

    public static void exportarRelatorio(Path destino, RelatorioVendas relatorio) throws IOException {
        gravar(destino, relatorioComoCsv(relatorio));
    }

    private static void gravar(Path destino, String csv) throws IOException {
        Files.writeString(destino, BOM + csv, StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------
    // Construir o texto
    // ------------------------------------------------------------------

    public static String historicoComoCsv(List<VendaResumo> vendas) {
        StringBuilder csv = new StringBuilder();
        acrescentar(csv, "Numero", "Data", "Vendedor", "Cliente", "Total");
        for (VendaResumo v : vendas) {
            acrescentar(csv, v.numeroVenda(), v.dataVenda().format(DATA_HORA), v.nomeVendedor(),
                    v.clienteParaMostrar(), numero(v.total()));
        }
        return csv.toString();
    }

    public static String relatorioComoCsv(RelatorioVendas relatorio) {
        StringBuilder csv = new StringBuilder();
        acrescentar(csv, "Relatorio de vendas");
        acrescentar(csv, "Periodo", relatorio.desde().format(DATA) + " a " + relatorio.ate().format(DATA));
        acrescentar(csv, "Ambito", relatorio.apenasDoUtilizador() ? "Apenas as minhas vendas" : "Todas as vendas");
        acrescentar(csv, "Numero de vendas", String.valueOf(relatorio.quantidade()));
        acrescentar(csv, "Total vendido", numero(relatorio.total()));
        acrescentar(csv, "Ticket medio", numero(relatorio.ticketMedio()));
        acrescentar(csv);                                       // linha em branco
        acrescentar(csv, "Posicao", "Codigo", "Produto", "Unidades", "Valor");
        int posicao = 1;
        for (ProdutoVendido p : relatorio.maisVendidos()) {
            acrescentar(csv, String.valueOf(posicao++), p.codigo(), p.nome(),
                    String.valueOf(p.quantidade()), numero(p.valor()));
        }
        return csv.toString();
    }

    // ------------------------------------------------------------------

    /** 1250.5 passa a "1250,50": duas casas e virgula decimal. */
    static String numero(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Uma celula pronta a escrever: protegida contra formulas e com aspas se for preciso. */
    static String celula(String texto) {
        String t = texto == null ? "" : texto;
        if (!t.isEmpty() && INICIOS_PERIGOSOS.indexOf(t.charAt(0)) >= 0) {
            t = "'" + t;
        }
        boolean precisaDeAspas = t.contains(SEPARADOR) || t.contains("\"") || t.contains("\n") || t.contains("\r");
        if (t.contains("\"")) {
            t = t.replace("\"", "\"\"");
        }
        return precisaDeAspas ? "\"" + t + "\"" : t;
    }

    private static void acrescentar(StringBuilder csv, String... celulas) {
        for (int i = 0; i < celulas.length; i++) {
            if (i > 0) {
                csv.append(SEPARADOR);
            }
            csv.append(celula(celulas[i]));
        }
        csv.append(FIM_DE_LINHA);
    }
}