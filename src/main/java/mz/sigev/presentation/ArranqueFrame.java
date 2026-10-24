package mz.sigev.presentation;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;

/** Janela de arranque: aparece enquanto se verifica a ligacao a base de dados. */
public class ArranqueFrame extends JFrame {

    public ArranqueFrame() {
        super("SIGEV");

        JLabel titulo = new JLabel("SIGEV", SwingConstants.CENTER);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 28f));

        JLabel estado = new JLabel("A ligar a base de dados...", SwingConstants.CENTER);

        JProgressBar barra = new JProgressBar();
        barra.setIndeterminate(true);                    // barra "sem fim": nao sabemos quanto vai demorar
        barra.setPreferredSize(new Dimension(280, 16));

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBorder(BorderFactory.createEmptyBorder(24, 40, 24, 40));
        raiz.add(titulo, BorderLayout.NORTH);
        raiz.add(estado, BorderLayout.CENTER);
        raiz.add(barra, BorderLayout.SOUTH);
        setContentPane(raiz);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(null);                     // centrada no ecra
    }
}