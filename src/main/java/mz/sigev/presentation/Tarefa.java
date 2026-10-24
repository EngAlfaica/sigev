package mz.sigev.presentation;

import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Executa trabalho demorado FORA da Event Dispatch Thread, usando SwingWorker, e devolve
 * o resultado (ou o erro) a EDT. Evita repetir o mesmo SwingWorker em cada painel.
 *
 * Regra de ouro: o "trabalho" corre noutra thread e NAO pode mexer em componentes Swing.
 * Os tres Consumer/Runnable seguintes correm na EDT e ja podem.
 */
final class Tarefa {

    private Tarefa() { }

    /**
     * @param trabalho    corre em segundo plano e devolve o resultado
     * @param aoConcluir  corre na EDT se o trabalho correu bem
     * @param aoFalhar    corre na EDT se o trabalho lancou uma excepcao
     * @param aoTerminar  corre na EDT no fim, haja sucesso ou erro (para restaurar a interface)
     */
    static <T> void executar(Supplier<T> trabalho, Consumer<T> aoConcluir,
                             Consumer<Throwable> aoFalhar, Runnable aoTerminar) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return trabalho.get();
            }

            @Override
            protected void done() {                   // volta a correr na EDT
                try {
                    aoConcluir.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    aoFalhar.accept(e);
                } catch (ExecutionException e) {
                    aoFalhar.accept(e.getCause());    // o erro original lancado dentro do trabalho
                } finally {
                    aoTerminar.run();
                }
            }
        }.execute();
    }

    /** Variante para trabalho que nao devolve nada (por exemplo, desactivar). */
    static void executarSemResultado(Runnable trabalho, Runnable aoConcluir,
                                     Consumer<Throwable> aoFalhar, Runnable aoTerminar) {
        Tarefa.<Void>executar(
                () -> {
                    trabalho.run();
                    return null;
                },
                resultado -> aoConcluir.run(),
                aoFalhar,
                aoTerminar);
    }
}