package word.ui;

import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.KeyStroke;

/** Utilidades para crear {@link Action}s de Swing con ícono, atajo y descripción. */
final class Acciones {

    private Acciones() {
    }

    static Action crear(String nombre, String icono, KeyStroke atajo, String ayuda, ActionListener alEjecutar) {
        Action accion = new AbstractAction(nombre, icono == null ? null : Iconos.adaptable(icono)) {
            @Override
            public void actionPerformed(ActionEvent e) {
                alEjecutar.actionPerformed(e);
            }
        };
        return configurar(accion, nombre, atajo, ayuda);
    }

    /** Pone nombre, atajo y descripción a una acción existente (p. ej. las de {@code DefaultEditorKit}). */
    static Action configurar(Action accion, String nombre, KeyStroke atajo, String ayuda) {
        accion.putValue(Action.NAME, nombre);
        accion.putValue(Action.ACCELERATOR_KEY, atajo);
        accion.putValue(Action.SHORT_DESCRIPTION, ayuda);
        return accion;
    }

    /**
     * Quita los íconos de todos los ítems de un menú (y sus submenús). Las
     * acciones compartidas con la cinta conservan su ícono allá.
     */
    static void quitarIconos(javax.swing.MenuElement menu) {
        for (javax.swing.MenuElement elemento : menu.getSubElements()) {
            if (elemento instanceof javax.swing.JMenuItem item) {
                item.setIcon(null);
            }
            quitarIconos(elemento);
        }
    }

    /** Ctrl + tecla (Cmd + tecla en macOS). */
    static KeyStroke ctrl(int tecla) {
        return KeyStroke.getKeyStroke(tecla, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
    }

    static KeyStroke ctrlShift(int tecla) {
        return KeyStroke.getKeyStroke(tecla,
                Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() | InputEvent.SHIFT_DOWN_MASK);
    }
}
