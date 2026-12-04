package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingConstants;
import javax.swing.Timer;

/** Pantalla de carga con el logo. No bloquea el hilo de la interfaz. */
public final class Splash {

    private Splash() {
    }

    /** Muestra el logo durante {@code milisegundos} y después ejecuta {@code despues}. Llamar desde el EDT. */
    public static void mostrar(int milisegundos, Runnable despues) {
        JLabel estado = new JLabel("Cargando...", SwingConstants.CENTER);
        estado.setFont(new Font("Arial", Font.PLAIN, 22));

        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        panel.add(new JLabel(Iconos.cargar("Word.png")), BorderLayout.CENTER);
        panel.add(estado, BorderLayout.SOUTH);

        JWindow ventana = new JWindow();
        ventana.setContentPane(panel);
        ventana.pack();
        ventana.setLocationRelativeTo(null);
        ventana.setVisible(true);

        Timer temporizador = new Timer(milisegundos, e -> {
            ventana.dispose();
            despues.run();
        });
        temporizador.setRepeats(false);
        temporizador.start();
    }
}
