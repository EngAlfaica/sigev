package mz.sigev.security;

/**
 * Contrato para guardar e verificar palavras-passe.
 * O resto do sistema depende desta interface, e nao de um algoritmo concreto.
 */
public interface PasswordHasher {

    /** Devolve o hash (com salt incluido) da palavra-passe. */
    String gerarHash(String palavraPasse);

    /** Devolve true se a palavra-passe corresponde ao hash. Nunca lanca excepcao por dados invalidos. */
    boolean verificar(String palavraPasse, String hash);
}