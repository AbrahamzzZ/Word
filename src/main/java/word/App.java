package word;

import javax.swing.SwingUtilities;
import word.ui.Splash;
import word.ui.Tema;
import word.ui.VentanaPrincipal;

/**
 * Punto de entrada. Toda la interfaz se crea en el hilo de eventos de Swing (EDT).
 * La aplicación termina sola cuando se cierra la ventana.
 *
 * @author Abraham Farfan
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Tema.instalar();
            Splash.mostrar(1500, () -> VentanaPrincipal.abrir());
        });
    }
}
