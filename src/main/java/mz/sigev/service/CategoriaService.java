package mz.sigev.service;

import mz.sigev.domain.Categoria;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.DuplicadoException;

import java.util.List;
import java.util.Optional;

/**
 * Regras de negocio das categorias.
 * Depende da INTERFACE CategoriaRepository, nunca da implementacao JDBC.
 * Permissoes: so administradores alteram; qualquer utilizador com sessao consulta.
 * A permissao e verificada ANTES da validacao dos dados.
 */
public class CategoriaService {

    private static final int MAX_NOME = 80;
    private static final int MAX_DESCRICAO = 255;

    private static final String MSG_NOME_OBRIGATORIO = "O nome da categoria e obrigatorio.";
    private static final String MSG_NOME_LONGO = "O nome da categoria nao pode ter mais de " + MAX_NOME + " caracteres.";
    private static final String MSG_DESCRICAO_LONGA = "A descricao nao pode ter mais de " + MAX_DESCRICAO + " caracteres.";
    private static final String MSG_DUPLICADA = "Ja existe uma categoria com esse nome.";
    private static final String MSG_NAO_ENCONTRADA = "Categoria nao encontrada.";

    private final CategoriaRepository repositorio;
    private final Sessao sessao;

    public CategoriaService(CategoriaRepository repositorio, Sessao sessao) {
        this.repositorio = repositorio;
        this.sessao = sessao;
    }

    /** Cria uma categoria nova depois de validar os dados. So administradores. */
    public Categoria criar(String nome, String descricao) {
        sessao.exigirAdmin();
        String nomeLimpo = validarNome(nome);
        String descricaoLimpa = validarDescricao(descricao);

        if (repositorio.procurarPorNome(nomeLimpo).isPresent()) {
            throw new ValidacaoException(MSG_DUPLICADA);
        }
        try {
            return repositorio.inserir(new Categoria(nomeLimpo, descricaoLimpa));
        } catch (DuplicadoException e) {
            // Duas pessoas a criar o mesmo nome ao mesmo tempo: a base de dados apanha o que a verificacao acima nao viu
            throw new ValidacaoException(MSG_DUPLICADA);
        }
    }

    /** Altera nome e descricao de uma categoria existente. So administradores. */
    public void actualizar(long id, String nome, String descricao) {
        sessao.exigirAdmin();
        Categoria categoria = repositorio.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADA));
        String nomeLimpo = validarNome(nome);
        String descricaoLimpa = validarDescricao(descricao);

        // O nome pode repetir-se se for a PROPRIA categoria (ex.: so mudou a descricao)
        Optional<Categoria> existente = repositorio.procurarPorNome(nomeLimpo);
        if (existente.isPresent() && !existente.get().getId().equals(categoria.getId())) {
            throw new ValidacaoException(MSG_DUPLICADA);
        }

        categoria.setNome(nomeLimpo);
        categoria.setDescricao(descricaoLimpa);
        try {
            repositorio.actualizar(categoria);
        } catch (DuplicadoException e) {
            throw new ValidacaoException(MSG_DUPLICADA);
        }
    }

    /** Desactiva em vez de apagar: os produtos ligados a esta categoria continuam validos. So administradores. */
    public void desactivar(long id) {
        sessao.exigirAdmin();
        mudarEstado(id, false);
    }

    /** So administradores. */
    public void activar(long id) {
        sessao.exigirAdmin();
        mudarEstado(id, true);
    }

    /** Qualquer utilizador com sessao iniciada. */
    public List<Categoria> listar() {
        sessao.exigirAutenticado();
        return repositorio.listarTodas();
    }

    /** Sem texto devolve todas; com texto filtra por parte do nome. Qualquer utilizador com sessao. */
    public List<Categoria> pesquisar(String texto) {
        sessao.exigirAutenticado();
        if (texto == null || texto.isBlank()) {
            return repositorio.listarTodas();
        }
        return repositorio.pesquisarPorNome(texto.trim());
    }

    // ---- metodos auxiliares ----

    private void mudarEstado(long id, boolean activo) {
        repositorio.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADA));
        repositorio.alterarEstado(id, activo);
    }

    /** Devolve o nome sem espacos nas pontas, ou lanca ValidacaoException. */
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

    /** A descricao e opcional: vazia passa a null. */
    private String validarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return null;
        }
        String limpa = descricao.trim();
        if (limpa.length() > MAX_DESCRICAO) {
            throw new ValidacaoException(MSG_DESCRICAO_LONGA);
        }
        return limpa;
    }
}