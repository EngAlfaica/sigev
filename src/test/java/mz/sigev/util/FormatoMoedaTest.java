package mz.sigev.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO: logica pura, nao precisa de ecra nem de base de dados. */
class FormatoMoedaTest {

    /** Compara valores ignorando a escala (35.5 e 35.50 sao o mesmo valor). */
    private static void assertValor(String esperado, Optional<BigDecimal> obtido) {
        assertTrue(obtido.isPresent(), "devia ser um numero valido");
        assertEquals(0, new BigDecimal(esperado).compareTo(obtido.get()));
    }

    @Test
    void formatarAcrescentaDuasCasasESufixo() {
        assertEquals("35,00 MT", FormatoMoeda.formatar(new BigDecimal("35")));
        assertEquals("35,50 MT", FormatoMoeda.formatar(new BigDecimal("35.5")));
    }

    @Test
    void formatarSeparaOsMilharesComEspaco() {
        assertEquals("1 234,50 MT", FormatoMoeda.formatar(new BigDecimal("1234.5")));
        assertEquals("1 234 567,00 MT", FormatoMoeda.formatar(new BigDecimal("1234567")));
    }

    @Test
    void formatarNuloDevolveTextoVazio() {
        assertEquals("", FormatoMoeda.formatar(null));
        assertEquals("", FormatoMoeda.paraEdicao(null));
    }

    @Test
    void paraEdicaoNaoTemMilharesNemSufixo() {
        assertEquals("1234,50", FormatoMoeda.paraEdicao(new BigDecimal("1234.5")));
        assertEquals("35,00", FormatoMoeda.paraEdicao(new BigDecimal("35")));
    }

    @Test
    void interpretarAceitaVirgulaOuPonto() {
        assertValor("35", FormatoMoeda.interpretar("35"));
        assertValor("35.50", FormatoMoeda.interpretar("35,50"));
        assertValor("35.50", FormatoMoeda.interpretar("35.50"));
    }

    @Test
    void interpretarIgnoraEspacos() {
        assertValor("1234.5", FormatoMoeda.interpretar(" 1 234,5 "));
    }

    @Test
    void interpretarRejeitaTextoQueNaoESNumeroValido() {
        assertTrue(FormatoMoeda.interpretar(null).isEmpty());
        assertTrue(FormatoMoeda.interpretar("").isEmpty());
        assertTrue(FormatoMoeda.interpretar("   ").isEmpty());
        assertTrue(FormatoMoeda.interpretar("abc").isEmpty());
        assertTrue(FormatoMoeda.interpretar("-5").isEmpty());          // sem sinal
        assertTrue(FormatoMoeda.interpretar("1e3").isEmpty());         // sem expoente
        assertTrue(FormatoMoeda.interpretar("3,5,2").isEmpty());       // uma so virgula
        assertTrue(FormatoMoeda.interpretar("1.234,50").isEmpty());    // ponto de milhares nao e aceite
        assertTrue(FormatoMoeda.interpretar("35,").isEmpty());         // virgula sem decimais
    }
}