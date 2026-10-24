package mz.sigev.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

import java.nio.charset.StandardCharsets;

/** Implementacao de PasswordHasher com bcrypt (salt aleatorio incluido no proprio hash). */
public class BCryptPasswordHasher implements PasswordHasher {

    /** Custo 12: cada verificacao demora cerca de um quarto de segundo, o que trava ataques por tentativa. */
    public static final int CUSTO_POR_OMISSAO = 12;

    private static final int CUSTO_MINIMO = 4;
    private static final int CUSTO_MAXIMO = 31;

    /** O bcrypt so le os primeiros 72 bytes da palavra-passe. */
    private static final int MAX_BYTES = 72;

    private final int custo;

    public BCryptPasswordHasher() {
        this(CUSTO_POR_OMISSAO);
    }

    /** O custo e configuravel para os testes poderem usar um valor baixo e correr depressa. */
    public BCryptPasswordHasher(int custo) {
        if (custo < CUSTO_MINIMO || custo > CUSTO_MAXIMO) {
            throw new IllegalArgumentException(
                    "O custo do bcrypt tem de estar entre " + CUSTO_MINIMO + " e " + CUSTO_MAXIMO + ".");
        }
        this.custo = custo;
    }

    @Override
    public String gerarHash(String palavraPasse) {
        if (palavraPasse == null || palavraPasse.isEmpty()) {
            throw new IllegalArgumentException("A palavra-passe nao pode ser vazia.");
        }
        if (tamanhoEmBytes(palavraPasse) > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "A palavra-passe nao pode ter mais de " + MAX_BYTES + " bytes.");
        }
        return BCrypt.withDefaults().hashToString(custo, palavraPasse.toCharArray());
    }

    @Override
    public boolean verificar(String palavraPasse, String hash) {
        if (palavraPasse == null || hash == null || hash.isBlank()) {
            return false;
        }
        if (tamanhoEmBytes(palavraPasse) > MAX_BYTES) {
            return false;
        }
        try {
            return BCrypt.verifyer().verify(palavraPasse.toCharArray(), hash).verified;
        } catch (RuntimeException e) {
            // Hash corrompido ou em formato desconhecido: para o login, e o mesmo que "nao corresponde"
            return false;
        }
    }

    private static int tamanhoEmBytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8).length;
    }
}