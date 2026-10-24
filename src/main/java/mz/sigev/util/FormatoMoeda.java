package mz.sigev.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Formata e le valores em dinheiro no formato usado em Mocambique: virgula decimal,
 * espaco a separar os milhares e o sufixo "MT" (metical). Ex.: 1 234,50 MT.
 * Trabalha sempre com BigDecimal: nunca passa por double.
 */
public final class FormatoMoeda {

    private static final String SUFIXO = " MT";

    /** Digitos, e opcionalmente uma virgula ou um ponto seguido de mais digitos. Sem sinal, sem expoente. */
    private static final Pattern NUMERO_VALIDO = Pattern.compile("\\d+([.,]\\d+)?");

    private FormatoMoeda() { }

    /** Para mostrar: 1234.5 -> "1 234,50 MT". */
    public static String formatar(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return criar("#,##0.00").format(valor) + SUFIXO;
    }

    /** Para pr num campo de texto a editar: 1234.5 -> "1234,50" (sem milhares nem "MT"). */
    public static String paraEdicao(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return criar("0.00").format(valor);
    }

    /**
     * Le o texto que o utilizador escreveu. Aceita "35", "35,5" e "35.50", e ignora espacos
     * ("1 234,50"). Devolve vazio se nao for um numero valido (letras, sinal, expoente, varias virgulas).
     * Nao decide se o valor e aceitavel: isso e regra de negocio, do servico.
     */
    public static Optional<BigDecimal> interpretar(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        String limpo = texto.trim().replace(" ", "");
        if (!NUMERO_VALIDO.matcher(limpo).matches()) {
            return Optional.empty();
        }
        return Optional.of(new BigDecimal(limpo.replace(',', '.')));
    }

    /** Um DecimalFormat novo de cada vez: esta classe nao e thread-safe, e assim a nossa tambem e. */
    private static DecimalFormat criar(String padrao) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.ROOT);
        simbolos.setDecimalSeparator(',');
        simbolos.setGroupingSeparator(' ');
        DecimalFormat formato = new DecimalFormat(padrao, simbolos);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        return formato;
    }
}