package mz.sigev.service;

import java.util.Locale;
import java.util.Optional;

import mz.sigev.domain.Utilizador;
import mz.sigev.repository.UtilizadorRepository;
import mz.sigev.security.PasswordHasher;

/**
 * Autenticacao: iniciar e terminar sessao.
 * Depende de INTERFACES (UtilizadorRepository e PasswordHasher), nunca de JDBC nem de bcrypt.
 */
public class AuthService {

    private static final String MSG_CAMPOS_VAZIOS = "Indique o nome de utilizador e a palavra-passe.";
    private static final String MSG_CREDENCIAIS = "Nome de utilizador ou palavra-passe incorrectos.";
    private static final String MSG_DESACTIVADA = "Esta conta esta desactivada. Contacte o administrador.";

    private final UtilizadorRepository utilizadores;
    private final PasswordHasher hasher;
    private final Sessao sessao;

    /**
     * Hash de uma palavra-passe que ninguem conhece. Quando o utilizador nao existe, verificamos
     * a palavra-passe contra este hash na mesma: o tempo de resposta fica igual ao de um utilizador
     * que existe, e quem ataca nao consegue descobrir que nomes existem medindo o tempo.
     */
    private final String hashFalso;

    public AuthService(UtilizadorRepository utilizadores, PasswordHasher hasher, Sessao sessao) {
        this.utilizadores = utilizadores;
        this.hasher = hasher;
        this.sessao = sessao;
        this.hashFalso = hasher.gerarHash("palavra-passe-inexistente");
    }

    /**
     * Valida as credenciais e inicia a sessao.
     * Devolve o utilizador (sem o hash da palavra-passe) ou lanca ValidacaoException.
     */
    public Utilizador iniciarSessao(String nomeUtilizador, String palavraPasse) {
        if (nomeUtilizador == null || nomeUtilizador.isBlank()
                || palavraPasse == null || palavraPasse.isEmpty()) {
            throw new ValidacaoException(MSG_CAMPOS_VAZIOS);
        }

        String nome = nomeUtilizador.trim().toLowerCase(Locale.ROOT);
        Optional<Utilizador> encontrado = utilizadores.procurarPorNomeUtilizador(nome);

        // Verifica SEMPRE um hash, exista ou nao o utilizador (ver hashFalso)
        String hash = encontrado.map(Utilizador::getPalavraPasseHash).orElse(hashFalso);
        boolean palavraPasseCorrecta = hasher.verificar(palavraPasse, hash);

        if (encontrado.isEmpty() || !palavraPasseCorrecta) {
            // A mesma mensagem nos dois casos: nao revela se o nome de utilizador existe
            throw new ValidacaoException(MSG_CREDENCIAIS);
        }

        Utilizador utilizador = encontrado.get();
        if (!utilizador.isActivo()) {
            // So chega aqui quem acertou na palavra-passe
            throw new ValidacaoException(MSG_DESACTIVADA);
        }

        Utilizador paraSessao = copiaSemHash(utilizador);
        sessao.iniciar(paraSessao);
        return paraSessao;
    }

    public void terminarSessao() {
        sessao.terminar();
    }

    /** O hash serve so para verificar o login: nao anda pela memoria da aplicacao durante a sessao. */
    private Utilizador copiaSemHash(Utilizador original) {
        Utilizador copia = new Utilizador();
        copia.setId(original.getId());
        copia.setNomeUtilizador(original.getNomeUtilizador());
        copia.setNomeCompleto(original.getNomeCompleto());
        copia.setPerfil(original.getPerfil());
        copia.setActivo(original.isActivo());
        return copia;
    }
}