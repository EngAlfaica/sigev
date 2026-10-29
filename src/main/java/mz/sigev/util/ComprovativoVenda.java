package mz.sigev.util;

import mz.sigev.domain.ItemVenda;
import mz.sigev.domain.Venda;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/**
 * Gera o comprovativo de uma venda registada: um texto de 40 colunas, para letra monoespacada.
 * Logica pura (sem Swing nem base de dados): testa-se com JUnit, e o mesmo texto serve para ecra ou impressao.
 */
public final class ComprovativoVenda {

    /** Largura do comprovativo, em caracteres. */
    static final int LARGURA = 40;

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private ComprovativoVenda() { }

    /**
     * @param venda        venda JA registada (com numero, data e itens)
     * @param nomeVendedor nome de quem fez a venda
     * @param nomeCliente  nome do cliente, ou null/em branco para um cliente ocasional
     */
    public static String gerar(Venda venda, String nomeVendedor, String nomeCliente) {
        String duplo = "=".repeat(LARGURA);
        String simples = "-".repeat(LARGURA);
        BigDecimal total = venda.getTotal() != null ? venda.getTotal() : venda.calcularTotal();

        StringBuilder texto = new StringBuilder();
        texto.append(duplo).append('\n');
        texto.append(centrar("SIGEV")).append('\n');
        texto.append(centrar("Comprovativo de venda")).append('\n');
        texto.append(duplo).append('\n');
        texto.append("Venda:    ").append(venda.getNumeroVenda()).append('\n');
        texto.append("Data:     ").append(venda.getDataVenda().format(DATA_HORA)).append('\n');
        texto.append("Vendedor: ").append(valorOu(nomeVendedor, "-")).append('\n');
        texto.append("Cliente:  ").append(valorOu(nomeCliente, "Cliente ocasional")).append('\n');
        texto.append(simples).append('\n');
        for (ItemVenda item : venda.getItens()) {
            texto.append(cortar(item.getProdutoNome())).append('\n');
            String esquerda = "  " + item.getQuantidade() + " x " + FormatoMoeda.formatar(item.getPrecoUnitario());
            texto.append(linhaComValor(esquerda, FormatoMoeda.formatar(item.getSubtotal()))).append('\n');
        }
        texto.append(simples).append('\n');
        texto.append(linhaComValor("TOTAL", FormatoMoeda.formatar(total))).append('\n');
        texto.append(duplo).append('\n');
        return texto.toString();
    }

    /** Texto a esquerda e valor a direita, na mesma linha, com espacos pelo meio. */
    private static String linhaComValor(String esquerda, String direita) {
        int espacos = Math.max(1, LARGURA - esquerda.length() - direita.length());
        return esquerda + " ".repeat(espacos) + direita;
    }

    private static String centrar(String texto) {
        int margem = Math.max(0, (LARGURA - texto.length()) / 2);
        return " ".repeat(margem) + texto;
    }

    /** Um nome maior que a largura e cortado, para nao estragar o alinhamento. */
    private static String cortar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.length() <= LARGURA ? texto : texto.substring(0, LARGURA);
    }

    private static String valorOu(String valor, String omissao) {
        return valor == null || valor.isBlank() ? omissao : valor.trim();
    }
}