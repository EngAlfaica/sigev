package mz.sigev.service;

import mz.sigev.domain.Cliente;
import mz.sigev.repository.ClienteRepository;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Regras de negocio dos clientes.
 * Depende da INTERFACE ClienteRepository, nunca da implementacao JDBC.
 * Permissoes: qualquer utilizador com sessao cria, edita e consulta
 * (o vendedor regista o cliente novo no balcao); so administradores desactivam e activam.
 * A permissao e verificada ANTES da validacao dos dados.
 */
public class ClienteService {

    private static final int MAX_NOME = 120;
    private static final int MAX_EMAIL = 120;
    private static final int MIN_DIGITOS_TELEFONE = 7;

    /** Digitos, espacos e os simbolos + ( ) -, de 7 a 30 caracteres (cabe nas 30 posicoes da coluna). */
    private static final Pattern TELEFONE = Pattern.compile("[0-9+() -]{7,30}");

    /** Algo@algo.algo, sem espacos. E so para apanhar erros de escrita, nao uma validacao completa. */
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private static final String MSG_NOME_OBRIGATORIO = "O nome do cliente e obrigatorio.";
    private static final String MSG_NOME_LONGO = "O nome do cliente nao pode ter mais de " + MAX_NOME + " caracteres.";
    private static final String MSG_TELEFONE_INVALIDO =
            "O telefone nao e valido. Use pelo menos 7 digitos, por exemplo 84 123 4567 ou +258 84 123 4567.";
    private static final String MSG_EMAIL_INVALIDO = "O email nao e valido.";
    private static final String MSG_EMAIL_LONGO = "O email nao pode ter mais de " + MAX_EMAIL + " caracteres.";
    private static final String MSG_NAO_ENCONTRADO = "Cliente nao encontrado.";

    private final ClienteRepository repositorio;
    private final Sessao sessao;

    public ClienteService(ClienteRepository repositorio, Sessao sessao) {
        this.repositorio = repositorio;
        this.sessao = sessao;
    }

    /** Cria um cliente novo depois de validar os dados. Qualquer utilizador com sessao. */
    public Cliente criar(String nome, String telefone, String email) {
        sessao.exigirAutenticado();
        String nomeLimpo = validarNome(nome);
        String telefoneLimpo = validarTelefone(telefone);
        String emailLimpo = validarEmail(email);

        return repositorio.inserir(new Cliente(nomeLimpo, telefoneLimpo, emailLimpo));
    }

    /** Altera os dados de um cliente existente. Qualquer utilizador com sessao. */
    public void actualizar(long id, String nome, String telefone, String email) {
        sessao.exigirAutenticado();
        Cliente cliente = repositorio.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));
        String nomeLimpo = validarNome(nome);
        String telefoneLimpo = validarTelefone(telefone);
        String emailLimpo = validarEmail(email);

        cliente.setNome(nomeLimpo);
        cliente.setTelefone(telefoneLimpo);
        cliente.setEmail(emailLimpo);
        repositorio.actualizar(cliente);
    }

    /** Desactiva em vez de apagar: as vendas antigas continuam a apontar para o cliente. So administradores. */
    public void desactivar(long id) {
        sessao.exigirAdmin();
        mudarEstado(id, false);
    }

    /** So administradores. */
    public void activar(long id) {
        sessao.exigirAdmin();
        mudarEstado(id, true);
    }

    /** Qualquer utilizador com sessao. */
    public List<Cliente> listar() {
        sessao.exigirAutenticado();
        return repositorio.listarTodos();
    }

    /** Sem texto devolve todos; com texto filtra por nome, telefone ou email. Qualquer utilizador com sessao. */
    public List<Cliente> pesquisar(String texto) {
        sessao.exigirAutenticado();
        if (texto == null || texto.isBlank()) {
            return repositorio.listarTodos();
        }
        return repositorio.pesquisar(texto.trim());
    }

    // ---- metodos auxiliares ----

    private void mudarEstado(long id, boolean activo) {
        repositorio.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));
        repositorio.alterarEstado(id, activo);
    }

    private String validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new ValidacaoException(MSG_NOME_OBRIGATORIO);
        }
        String limpo = nome.trim();
        if (limpo.length() > MAX_NOME) {
            throw new ValidacaoException(MSG_NOME_LONGO);
        }
        return limpo;
    }

    /** Opcional: em branco passa a null. Se vier escrito, tem de ser um telefone com sentido. */
    private String validarTelefone(String telefone) {
        if (telefone == null || telefone.isBlank()) {
            return null;
        }
        String limpo = telefone.trim();
        long digitos = limpo.chars().filter(Character::isDigit).count();
        if (!TELEFONE.matcher(limpo).matches() || digitos < MIN_DIGITOS_TELEFONE) {
            throw new ValidacaoException(MSG_TELEFONE_INVALIDO);
        }
        return limpo;
    }

    /** Opcional: em branco passa a null. Guarda-se em minusculas. */
    private String validarEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String limpo = email.trim().toLowerCase(Locale.ROOT);
        if (limpo.length() > MAX_EMAIL) {
            throw new ValidacaoException(MSG_EMAIL_LONGO);
        }
        if (!EMAIL.matcher(limpo).matches()) {
            throw new ValidacaoException(MSG_EMAIL_INVALIDO);
        }
        return limpo;
    }
}