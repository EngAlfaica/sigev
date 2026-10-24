package mz.sigev.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/** Teste UNITARIO. Usa custo 4 (o minimo) para correr em milissegundos. */
class BCryptPasswordHasherTest {

    private final PasswordHasher hasher = new BCryptPasswordHasher(4);

    @Test
    void hashNaoGuardaAPalavraPasseEmTextoSimplesETemFormatoBcrypt() {
        String hash = hasher.gerarHash("segredo123");

        assertNotEquals("segredo123", hash);
        assertFalse(hash.contains("segredo123"));
        assertTrue(hash.startsWith("$2"));
        assertEquals(60, hash.length());   // cabe nas 100 posicoes da coluna palavra_passe_hash
    }

    @Test
    void mesmaPalavraPasseGeraHashesDiferentesPorCausaDoSalt() {
        String primeiro = hasher.gerarHash("segredo123");
        String segundo = hasher.gerarHash("segredo123");

        assertNotEquals(primeiro, segundo);
        // ... mas os dois continuam a corresponder a palavra-passe original
        assertTrue(hasher.verificar("segredo123", primeiro));
        assertTrue(hasher.verificar("segredo123", segundo));
    }

    @Test
    void verificarAceitaAPalavraPasseCorrecta() {
        String hash = hasher.gerarHash("segredo123");

        assertTrue(hasher.verificar("segredo123", hash));
    }

    @Test
    void verificarRejeitaPalavraPasseErradaOuComOutraCapitalizacao() {
        String hash = hasher.gerarHash("segredo123");

        assertFalse(hasher.verificar("segredo124", hash));
        assertFalse(hasher.verificar("SEGREDO123", hash));
        assertFalse(hasher.verificar("segredo123 ", hash));   // espaco no fim conta
    }

    @Test
    void verificarDevolveFalseParaValoresInvalidosSemLancarExcepcao() {
        String hash = hasher.gerarHash("segredo123");

        assertFalse(hasher.verificar(null, hash));
        assertFalse(hasher.verificar("segredo123", null));
        assertFalse(hasher.verificar("segredo123", ""));
        assertDoesNotThrow(() -> hasher.verificar("segredo123", "isto-nao-e-um-hash"));
        assertFalse(hasher.verificar("segredo123", "isto-nao-e-um-hash"));
    }

    @Test
    void gerarHashRejeitaPalavraPasseNulaOuVazia() {
        assertThrows(IllegalArgumentException.class, () -> hasher.gerarHash(null));
        assertThrows(IllegalArgumentException.class, () -> hasher.gerarHash(""));
    }

    @Test
    void gerarHashRejeitaMaisDe72Bytes() {
        assertThrows(IllegalArgumentException.class, () -> hasher.gerarHash("a".repeat(73)));

        // 37 letras "ã" sao 37 caracteres mas 74 bytes em UTF-8
        assertThrows(IllegalArgumentException.class, () -> hasher.gerarHash("ã".repeat(37)));
    }

    @Test
    void gerarHashAceitaExactamente72Bytes() {
        String palavraPasse = "a".repeat(72);

        String hash = hasher.gerarHash(palavraPasse);

        assertTrue(hasher.verificar(palavraPasse, hash));
    }

    @Test
    void construtorRejeitaCustoForaDoIntervalo() {
        assertThrows(IllegalArgumentException.class, () -> new BCryptPasswordHasher(3));
        assertThrows(IllegalArgumentException.class, () -> new BCryptPasswordHasher(32));
    }
}