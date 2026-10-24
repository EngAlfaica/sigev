package mz.sigev.presentation;

import mz.sigev.domain.Utilizador;
import mz.sigev.service.AuthService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;

/**
 * Painel principal (versao PROVISORIA).
 * Por agora so mostra quem tem a sessao iniciada e permite terminar a sessao.
 * Os indicadores, o menu de modulos e a navegacao por perfil vem nas proximas entregas.
 */
public class DashboardFrame extends JFrame {

    private final AuthService authService;
    private final Navegacao navegacao;

    public DashboardFrame(Utilizador utilizador, AuthService authService, Navegacao navegacao) {
        super("SIGEV - Painel principal");
        this.authService = authService;
        this.navegacao = navegacao;

        JLabel titulo = new JLabel("Sistema Integrado de Gestao de Vendas", SwingConstants.CENTER);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 22f));

        JLabel boasVindas = new JLabel("Bem-vindo, " + utilizador.getNomeCompleto(), SwingConstants.CENTER);
        JLabel perfil = new JLabel("Perfil: " + utilizador.getPerfil(), SwingConstants.CENTER);   // toString() do Perfil

        JPanel texto = new JPanel(new GridLayout(3, 1, 0, 8));
        texto.add(titulo);
        texto.add(boasVindas);
        texto.add(perfil);

        JButton btnTerminar = new JButton("Terminar sessao");
        btnTerminar.addActionListener(e -> terminarSessao());

        JPanel raiz = new JPanel(new BorderLayout(0, 24));
        raiz.setBorder(BorderFactory.createEmptyBorder(32, 40, 32, 40));
        raiz.add(texto, BorderLayout.CENTER);
        raiz.add(btnTerminar, BorderLayout.SOUTH);
        setContentPane(raiz);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(520, 260));
        pack();
        setLocationRelativeTo(null);
    }

    private void terminarSessao() {
        authService.terminarSessao();     // operacao instantanea: nao precisa de SwingWorker
        navegacao.mostrarLogin();
    }
}