package mz.sigev.presentation;

import mz.sigev.repository.RepositoryException;
import mz.sigev.service.AcessoNegadoException;
import mz.sigev.service.ValidacaoException;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Converte uma excepcao num texto para mostrar ao utilizador.
 * Erros de regra de negocio: mostra a mensagem do servico, que ja foi escrita para ele.
 * Erros tecnicos: mostra uma frase generica, e regista os detalhes no log (para o programador).
 */
final class MensagensErro {

    private static final Logger LOG = Logger.getLogger(MensagensErro.class.getName());

    private MensagensErro() { }

    static String paraUtilizador(Throwable erro) {
        if (erro instanceof ValidacaoException || erro instanceof AcessoNegadoException) {
            return erro.getMessage();
        }
        if (erro instanceof RepositoryException) {
            LOG.log(Level.SEVERE, "Erro de base de dados", erro);
            return "Nao foi possivel aceder a base de dados. "
                 + "Verifique se o PostgreSQL esta a funcionar e tente de novo.";
        }
        LOG.log(Level.SEVERE, "Erro inesperado", erro);
        return "Ocorreu um erro inesperado. Tente de novo.";
    }
}