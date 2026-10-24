package mz.sigev.service;

import mz.sigev.domain.Categoria;
import mz.sigev.domain.Produto;
import mz.sigev.repository.CategoriaRepository;
import mz.sigev.repository.DuplicadoException;
import mz.sigev.repository.ProdutoRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Regras de negocio dos produtos.
 * Depende de INTERFACES (ProdutoRepository e CategoriaRepository), nunca do JDBC.
 * O stock NAO e alterado aqui: so muda por movimentos (vendas, entradas, ajustes).
 * Permissoes: so administradores alteram; qualquer utilizador com sessao consulta.
 * A permissao e verificada ANTES da validacao dos dados.
 */
public class ProdutoService {

    private static final int MAX_CODIGO = 40;
    private static final int MAX_NOME = 120;
    private static final int MAX_DESCRICAO = 500;
    private static final int CASAS_DECIMAIS = 2;
    /** Maior valor que cabe em NUMERIC(12,2). */
    private static final BigDecimal PRECO_MAXIMO = new BigDecimal("9999999999.99");

    private static final String MSG_CODIGO_OBRIGATORIO = "O codigo do produto e obrigatorio.";
    private static final String MSG_CODIGO_LONGO = "O codigo do produto nao pode ter mais de " + MAX_CODIGO + " caracteres.";
    private static final String MSG_NOME_OBRIGATORIO = "O nome do produto e obrigatorio.";
    private static final String MSG_NOME_LONGO = "O nome do produto nao pode ter mais de " + MAX_NOME + " caracteres.";
    private static final String MSG_DESCRICAO_LONGA = "A descricao nao pode ter mais de " + MAX_DESCRICAO + " caracteres.";
    private static final String MSG_PRECO_INVALIDO = "O preco de venda tem de ser maior que zero.";
    private static final String MSG_PRECO_CASAS = "O preco de venda nao pode ter mais de " + CASAS_DECIMAIS + " casas decimais.";
    private static final String MSG_PRECO_ALTO = "O preco de venda e demasiado alto.";
    private static final String MSG_STOCK_NEGATIVO = "A quantidade em stock nao pode ser negativa.";
    private static final String MSG_MINIMO_NEGATIVO = "O stock minimo nao pode ser negativo.";
    private static final String MSG_CODIGO_REPETIDO = "Ja existe um produto com esse codigo.";
    private static final String MSG_CATEGORIA_INEXISTENTE = "A categoria seleccionada nao existe.";
    private static final String MSG_CATEGORIA_INACTIVA = "A categoria seleccionada esta desactivada.";
    private static final String MSG_NAO_ENCONTRADO = "Produto nao encontrado.";

    private final ProdutoRepository produtos;
    private final CategoriaRepository categorias;
    private final Sessao sessao;

    public ProdutoService(ProdutoRepository produtos, CategoriaRepository categorias, Sessao sessao) {
        this.produtos = produtos;
        this.categorias = categorias;
        this.sessao = sessao;
    }

    /** Cria um produto novo, com o stock inicial indicado, depois de validar tudo. So administradores. */
    public Produto criar(String codigo, String nome, String descricao, BigDecimal precoVenda,
                         int quantidadeInicial, int stockMinimo, long categoriaId) {
        sessao.exigirAdmin();
        String codigoLimpo = validarCodigo(codigo);
        String nomeLimpo = validarNome(nome);
        String descricaoLimpa = validarDescricao(descricao);
        BigDecimal preco = validarPreco(precoVenda);
        validarNaoNegativo(quantidadeInicial, MSG_STOCK_NEGATIVO);
        validarNaoNegativo(stockMinimo, MSG_MINIMO_NEGATIVO);
        validarCategoriaActiva(categoriaId);

        if (produtos.procurarPorCodigo(codigoLimpo).isPresent()) {
            throw new ValidacaoException(MSG_CODIGO_REPETIDO);
        }

        Produto produto = new Produto();
        produto.setCodigo(codigoLimpo);
        produto.setNome(nomeLimpo);
        produto.setDescricao(descricaoLimpa);
        produto.setPrecoVenda(preco);
        produto.setQuantidadeStock(quantidadeInicial);
        produto.setStockMinimo(stockMinimo);
        produto.setCategoriaId(categoriaId);

        try {
            return produtos.inserir(produto);
        } catch (DuplicadoException e) {
            // Duas pessoas a gravar o mesmo codigo ao mesmo tempo: a base de dados apanha o que a verificacao acima nao viu
            throw new ValidacaoException(MSG_CODIGO_REPETIDO);
        }
    }

    /** Altera os dados de um produto. NAO altera o stock (nao ha parametro para isso). So administradores. */
    public void actualizar(long id, String codigo, String nome, String descricao,
                           BigDecimal precoVenda, int stockMinimo, long categoriaId) {
        sessao.exigirAdmin();
        Produto produto = produtos.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));

        String codigoLimpo = validarCodigo(codigo);
        String nomeLimpo = validarNome(nome);
        String descricaoLimpa = validarDescricao(descricao);
        BigDecimal preco = validarPreco(precoVenda);
        validarNaoNegativo(stockMinimo, MSG_MINIMO_NEGATIVO);

        // So exige categoria activa se o produto MUDAR de categoria:
        // um produto que ja la estava pode continuar a ser editado mesmo que a categoria tenha sido desactivada
        boolean mudouCategoria = !Long.valueOf(categoriaId).equals(produto.getCategoriaId());
        if (mudouCategoria) {
            validarCategoriaActiva(categoriaId);
        } else {
            categorias.procurarPorId(categoriaId)
                    .orElseThrow(() -> new ValidacaoException(MSG_CATEGORIA_INEXISTENTE));
        }

        // O codigo pode repetir-se se for o PROPRIO produto
        Optional<Produto> comMesmoCodigo = produtos.procurarPorCodigo(codigoLimpo);
        if (comMesmoCodigo.isPresent() && !comMesmoCodigo.get().getId().equals(produto.getId())) {
            throw new ValidacaoException(MSG_CODIGO_REPETIDO);
        }

        produto.setCodigo(codigoLimpo);
        produto.setNome(nomeLimpo);
        produto.setDescricao(descricaoLimpa);
        produto.setPrecoVenda(preco);
        produto.setStockMinimo(stockMinimo);
        produto.setCategoriaId(categoriaId);

        try {
            produtos.actualizar(produto);
        } catch (DuplicadoException e) {
            throw new ValidacaoException(MSG_CODIGO_REPETIDO);
        }
    }

    /** Desactiva em vez de apagar: as vendas antigas continuam a apontar para o produto. So administradores. */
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
    public List<Produto> listar() {
        sessao.exigirAutenticado();
        return produtos.listarTodos();
    }

    /** Sem texto devolve todos; com texto filtra por parte do codigo ou do nome. Qualquer utilizador com sessao. */
    public List<Produto> pesquisar(String texto) {
        sessao.exigirAutenticado();
        if (texto == null || texto.isBlank()) {
            return produtos.listarTodos();
        }
        return produtos.pesquisar(texto.trim());
    }

    /** Qualquer utilizador com sessao iniciada. */
    public List<Produto> listarPorCategoria(long categoriaId) {
        sessao.exigirAutenticado();
        return produtos.listarPorCategoria(categoriaId);
    }

    /** Produtos activos que chegaram ao stock minimo ou ficaram abaixo dele. Qualquer utilizador com sessao. */
    public List<Produto> listarStockBaixo() {
        sessao.exigirAutenticado();
        return produtos.listarStockBaixo();
    }

    // ---- metodos auxiliares ----

    private void mudarEstado(long id, boolean activo) {
        produtos.procurarPorId(id)
                .orElseThrow(() -> new ValidacaoException(MSG_NAO_ENCONTRADO));
        produtos.alterarEstado(id, activo);
    }

    /** Sem espacos nas pontas e em maiusculas, para "beb001" e "BEB001" serem o mesmo codigo. */
    private String validarCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new ValidacaoException(MSG_CODIGO_OBRIGATORIO);
        }
        String limpo = codigo.trim();
        if (limpo.length() > MAX_CODIGO) {
            throw new ValidacaoException(MSG_CODIGO_LONGO);
        }
        return limpo.toUpperCase(Locale.ROOT);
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

    /** Devolve o preco com exactamente 2 casas decimais (35 passa a 35.00). */
    private BigDecimal validarPreco(BigDecimal preco) {
        if (preco == null || preco.signum() <= 0) {
            throw new ValidacaoException(MSG_PRECO_INVALIDO);
        }
        // stripTrailingZeros: 10.500 tem 3 casas mas vale 10.50, por isso nao e recusado
        if (preco.stripTrailingZeros().scale() > CASAS_DECIMAIS) {
            throw new ValidacaoException(MSG_PRECO_CASAS);
        }
        BigDecimal normalizado = preco.setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY);
        if (normalizado.compareTo(PRECO_MAXIMO) > 0) {
            throw new ValidacaoException(MSG_PRECO_ALTO);
        }
        return normalizado;
    }

    private void validarNaoNegativo(int valor, String mensagem) {
        if (valor < 0) {
            throw new ValidacaoException(mensagem);
        }
    }

    private void validarCategoriaActiva(long categoriaId) {
        Categoria categoria = categorias.procurarPorId(categoriaId)
                .orElseThrow(() -> new ValidacaoException(MSG_CATEGORIA_INEXISTENTE));
        if (!categoria.isActivo()) {
            throw new ValidacaoException(MSG_CATEGORIA_INACTIVA);
        }
    }
}