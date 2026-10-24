package mz.sigev.presentation;

import mz.sigev.domain.Utilizador;

/**
 * Contrato de navegacao entre janelas.
 * As janelas dependem desta INTERFACE e nao umas das outras:
 * o LoginFrame diz "mostra o painel" sem saber como o painel e construido.
 */
public interface Navegacao {

    void mostrarLogin();

    void mostrarConfiguracaoInicial();

    void mostrarDashboard(Utilizador utilizador);
}