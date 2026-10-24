package mz.sigev.service;

import mz.sigev.domain.Perfil;
import mz.sigev.domain.Utilizador;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.UtilizadorRepository;
import mz.sigev.security.PasswordHasher;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Gestao de utilizadores. As permissoes sao verificadas AQUI (sessao.exigirAdmin),
 * e nao apenas escondendo botoes na janela.
 * Nenhum metodo devolve o hash da palavra-passe.
 */
public class UtilizadorService {

    private static final int MAX_NOME_COMPLETO = 120;
    private static final int MIN_PALAVRA_PASSE = 8;
    private static final int MAX_BYTES_PALAVRA_PASSE = 72;

    /** Minusculas sem acentos, numeros, ponto, hifen e sublinhado; de 3 a 50 caracteres. */
    private static final Pattern NOME_UTILIZADOR_VALIDO = Pattern.compile("[a-z0-9._-]{3,50}");

    private static final String MSG_JA_CONFIGURADO =
            "O sistema ja tem utilizadores. O primeiro administrador so pode ser criado numa instalacao nova.";
    private static final String MSG_NOME_UTILIZADOR_INVALIDO =
            "O nome de utilizador deve ter entre 3 e 50 caracteres e usar apenas letras minusculas "
          + "sem acentos, numeros, ponto, hifen ou sublinhado.";
    private static final String MSG_LOGIN_REPETIDO = "Ja existe um utilizador com esse nome de utilizador.";
    private static final String MSG_NOME_COMPLETO_OBRIGATORIO = "O nome completo e obrigatorio.";
    private static final String MSG_NOME_COMPLETO_LONGO =
            "O nome completo nao pode ter mais de " + MAX_NOME_COMPLETO + " caracteres.";
    private static final String MSG_PERFIL_OBRIGATORIO = "O perfil e obrigatorio.";
    private static final String MSG_NAO_ENCONTRADO = "Utilizador nao encontrado.";
    private static final String MSG_PROPRIO_PERFIL = "Nao pode alterar o seu proprio perfil.";
    private static final String MSG_PROPRIA_CONTA = "Nao pode desactivar a sua propria conta.";
    private static final String MSG_ULTIMO_ADMIN =
            "Nao pode desactivar nem despromover o ultimo administrador activo.";

    private static final String MSG_PP_OBRIGATORIA = "A palavra-passe e obrigatoria.";
    private static final String MSG_PP_CURTA =
            "A palavra-passe deve ter pelo menos " + MIN_PALAVRA_PASSE + " caracteres.";
    private static final String MSG_PP_LONGA =
            "A palavra-passe nao pode ter mais de " + MAX_BYTES_PALAVRA_PASSE + " bytes.";
    private static final String MSG_PP_FRACA = "A palavra-passe deve conter pelo menos uma letra e um numero.";
    private static final String MSG_PP_IGUAL_UTILIZADOR =
            "A palavra-passe nao pode ser igual ao nome de utilizador.";
    private static final String MSG_PP_ACTUAL_ERRADA = "A palavra-passe actual esta incorrecta.";
    private static final String MSG_PP_IGUAL_ACTUAL = "A nova palavra-passe tem de ser diferente da actual.";

    private final UtilizadorRepository utilizadores;
    private final PasswordHasher hasher;
    private final Sessao sessao;

    public UtilizadorService(UtilizadorRepository utilizadores, PasswordHasher hasher, Sessao sessao) {
        this.utilizadores = utilizadores;
        this.hasher = hasher;
        this.sessao = sessao;
    }

    // ---------------- primeiro administrador ----------------

    /** A janela usa isto no arranque: sem utilizadores, mostra a configuracao inicial em vez do login. */
    public boolean precisaDePrimeiroAdministrador() {
        return utilizadores.contar() == 0;
    }

    /**
     * Cria o primeiro administrador. Nao exige sessao (ainda ninguem pode ter entrado),
     * mas so funciona enquanto a base de dados nao tiver NENHUM utilizador.
     */
    public Utilizador criarPrimeiroAdministrador(String nomeUtilizador, String nomeCompleto,
                                                 String palavraPasse) {
        if (utilizadores.contar() > 0) {
            throw new ValidacaoException(MSG_JA_CONFIGURADO);
        }
        return gravarNovo(nomeUtilizador, nomeCompleto, palavraPasse, Perfil.ADMIN);
    }

    // ---------------- operacoes de administrador ----------------

    /** Cria um utilizador. So administradores. */
    public Utilizador criar(String nomeUtilizador, String nomeCompleto, String palavraPasse, Perfil perfil) {
        sessao.exigirAdmin();
        return gravarNovo(nomeUtilizador, nomeCompleto, palavraPasse, perfil);
    }

    /** Altera nome completo e perfil. Nao altera o login nem a palavra-passe. So administradores. */
    public Utilizador actualizar(long id, String nomeCompleto, Perfil perfil) {
        Utilizador actor = sessao.exigirAdmin();
        Utilizador alvo = utilizadores.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));
        String nomeLimpo = validarNomeCompleto(nomeCompleto);
        validarPerfil(perfil);

        boolean eAPropriaConta = Objects.equals(actor.getId(), alvo.getId());
        boolean mudaPerfil = perfil != alvo.getPerfil();

        if (mudaPerfil && eAPropriaConta) {
            throw new ValidacaoException(MSG_PROPRIO_PERFIL);
        }
        if (mudaPerfil && eUltimoAdministradorActivo(alvo)) {
            throw new ValidacaoException(MSG_ULTIMO_ADMIN);
        }

        alvo.setNomeCompleto(nomeLimpo);
        alvo.setPerfil(perfil);
        utilizadores.actualizar(alvo);

        Utilizador resultado = alvo.copiaSemHash();
        if (eAPropriaConta) {
            sessao.iniciar(resultado);   // a sessao mostra o nome completo actualizado
        }
        return resultado;
    }

    /** Desactiva em vez de apagar: as vendas antigas continuam a apontar para o utilizador. */
    public void desactivar(long id) {
        Utilizador actor = sessao.exigirAdmin();
        Utilizador alvo = utilizadores.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));

        if (Objects.equals(actor.getId(), alvo.getId())) {
            throw new ValidacaoException(MSG_PROPRIA_CONTA);
        }
        if (eUltimoAdministradorActivo(alvo)) {
            throw new ValidacaoException(MSG_ULTIMO_ADMIN);
        }
        utilizadores.alterarEstado(id, false);
    }

    public void activar(long id) {
        sessao.exigirAdmin();
        utilizadores.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));
        utilizadores.alterarEstado(id, true);
    }

    /** Define uma palavra-passe nova para outro utilizador (ex.: esqueceu-se dela). So administradores. */
    public void redefinirPalavraPasse(long id, String palavraPasseNova) {
        sessao.exigirAdmin();
        Utilizador alvo = utilizadores.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));
        validarPalavraPasse(palavraPasseNova, alvo.getNomeUtilizador());
        utilizadores.alterarPalavraPasse(id, hasher.gerarHash(palavraPasseNova));
    }

    /** Lista todos os utilizadores, sem hash. So administradores. */
    public List<Utilizador> listar() {
        sessao.exigirAdmin();
        return utilizadores.listarTodos().stream()
                .map(Utilizador::copiaSemHash)
                .toList();
    }

    // ---------------- qualquer utilizador com sessao ----------------

    /** Muda a palavra-passe de quem tem a sessao iniciada. Exige a palavra-passe actual. */
    public void alterarPropriaPalavraPasse(String palavraPasseActual, String palavraPasseNova) {
        Utilizador actor = sessao.exigirAutenticado();
        // A sessao nao guarda o hash: vai-se buscar ao repositorio
        Utilizador guardado = utilizadores.procurarPorId(actor.getId())
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));

        if (!hasher.verificar(palavraPasseActual, guardado.getPalavraPasseHash())) {
            throw new ValidacaoException(MSG_PP_ACTUAL_ERRADA);
        }
        validarPalavraPasse(palavraPasseNova, guardado.getNomeUtilizador());
        if (palavraPasseNova.equals(palavraPasseActual)) {
            throw new ValidacaoException(MSG_PP_IGUAL_ACTUAL);
        }
        utilizadores.alterarPalavraPasse(guardado.getId(), hasher.gerarHash(palavraPasseNova));
    }

    // ---------------- metodos auxiliares ----------------

    /** Validacoes + hash + gravacao. Partilhado por criar() e criarPrimeiroAdministrador(). */
    private Utilizador gravarNovo(String nomeUtilizador, String nomeCompleto,
                                  String palavraPasse, Perfil perfil) {
        String login = validarNomeUtilizador(nomeUtilizador);
        String nomeLimpo = validarNomeCompleto(nomeCompleto);
        validarPerfil(perfil);
        validarPalavraPasse(palavraPasse, login);

        if (utilizadores.procurarPorNomeUtilizador(login).isPresent()) {
            throw new ValidacaoException(MSG_LOGIN_REPETIDO);
        }

        Utilizador novo = new Utilizador();
        novo.setNomeUtilizador(login);
        novo.setNomeCompleto(nomeLimpo);
        novo.setPerfil(perfil);
        novo.setPalavraPasseHash(hasher.gerarHash(palavraPasse));

        try {
            return utilizadores.inserir(novo).copiaSemHash();
        } catch (DuplicadoException e) {
            // Duas pessoas a criar o mesmo login ao mesmo tempo: a base de dados apanha o que a verificacao acima nao viu
            throw new ValidacaoException(MSG_LOGIN_REPETIDO);
        }
    }

    /** E administrador, esta activo e e o unico: desactiva-lo ou despromove-lo deixava o sistema sem gestor. */
    private boolean eUltimoAdministradorActivo(Utilizador alvo) {
        return alvo.isAdmin() && alvo.isActivo()
                && utilizadores.contarAdministradoresActivos() <= 1;
    }

    /** Devolve o login normalizado (sem espacos nas pontas, em minusculas), ou lanca ValidacaoException. */
    private String validarNomeUtilizador(String nomeUtilizador) {
        if (nomeUtilizador == null) {
            throw new ValidacaoException(MSG_NOME_UTILIZADOR_INVALIDO);
        }
        String normalizado = nomeUtilizador.trim().toLowerCase(Locale.ROOT);
        if (!NOME_UTILIZADOR_VALIDO.matcher(normalizado).matches()) {
            throw new ValidacaoException(MSG_NOME_UTILIZADOR_INVALIDO);
        }
        return normalizado;
    }

    private String validarNomeCompleto(String nomeCompleto) {
        if (nomeCompleto == null || nomeCompleto.isBlank()) {
            throw new ValidacaoException(MSG_NOME_COMPLETO_OBRIGATORIO);
        }
        String limpo = nomeCompleto.trim();
        if (limpo.length() > MAX_NOME_COMPLETO) {
            throw new ValidacaoException(MSG_NOME_COMPLETO_LONGO);
        }
        return limpo;
    }

    private void validarPerfil(Perfil perfil) {
        if (perfil == null) {
            throw new ValidacaoException(MSG_PERFIL_OBRIGATORIO);
        }
    }

    /** Politica de palavras-passe. O hasher tambem recusa mais de 72 bytes, mas aqui a mensagem e para o utilizador. */
    private void validarPalavraPasse(String palavraPasse, String nomeUtilizador) {
        if (palavraPasse == null || palavraPasse.isEmpty()) {
            throw new ValidacaoException(MSG_PP_OBRIGATORIA);
        }
        if (palavraPasse.length() < MIN_PALAVRA_PASSE) {
            throw new ValidacaoException(MSG_PP_CURTA);
        }
        if (palavraPasse.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES_PALAVRA_PASSE) {
            throw new ValidacaoException(MSG_PP_LONGA);
        }
        boolean temLetra = palavraPasse.chars().anyMatch(Character::isLetter);
        boolean temNumero = palavraPasse.chars().anyMatch(Character::isDigit);
        if (!temLetra || !temNumero) {
            throw new ValidacaoException(MSG_PP_FRACA);
        }
        if (palavraPasse.equalsIgnoreCase(nomeUtilizador)) {
            throw new ValidacaoException(MSG_PP_IGUAL_UTILIZADOR);
        }
    }
}