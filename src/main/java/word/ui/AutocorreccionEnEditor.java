package word.ui;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import word.documento.Autocorreccion;
import word.documento.Listas;

/**
 * Aplica la {@link Autocorreccion} en un editor justo después de cada tecla.
 * Cada corrección es una edición aparte: Ctrl+Z la deshace y deja lo que se
 * escribió, como en Word.
 */
final class AutocorreccionEnEditor extends KeyAdapter {

    private static final Preferences PREFERENCIAS = Preferences.userNodeForPackage(AutocorreccionEnEditor.class);
    private static final String CLAVE = "autocorreccion";
    private static final String TECLAS = "\"'->) .,;:!?";

    private final JTextPane editor;
    private final Consumer<Runnable> comoUnaEdicion;

    private AutocorreccionEnEditor(JTextPane editor, Consumer<Runnable> comoUnaEdicion) {
        this.editor = editor;
        this.comoUnaEdicion = comoUnaEdicion;
    }

    static void instalar(JTextPane editor, Consumer<Runnable> comoUnaEdicion) {
        editor.addKeyListener(new AutocorreccionEnEditor(editor, comoUnaEdicion));
    }

    static boolean activada() {
        return PREFERENCIAS.getBoolean(CLAVE, true);
    }

    static void setActivada(boolean valor) {
        PREFERENCIAS.putBoolean(CLAVE, valor);
    }

    @Override
    public void keyTyped(KeyEvent e) {
        char tecla = e.getKeyChar();
        if (!activada() || !editor.isEditable() || TECLAS.indexOf(tecla) < 0 || e.isControlDown() || e.isAltDown()) {
            return;
        }
        // Cuando esto se ejecuta la tecla ya está en el documento.
        SwingUtilities.invokeLater(() -> corregir(tecla));
    }

    private void corregir(char tecla) {
        StyledDocument doc = editor.getStyledDocument();
        int cursor = editor.getCaretPosition();
        if (editor.getSelectionStart() != editor.getSelectionEnd() || cursor == 0) {
            return;
        }
        Element parrafo = doc.getParagraphElement(cursor);
        int inicio = parrafo.getStartOffset();
        String texto;
        try {
            texto = doc.getText(inicio, cursor - inicio);
        } catch (BadLocationException ex) {
            return;
        }
        Autocorreccion.Cambio cambio = Autocorreccion.despuesDe(texto, tecla);
        if (cambio == null) {
            return;
        }
        int desde = inicio + cambio.inicio();
        int[] nuevoCursor = {cursor + cambio.texto().length() - cambio.largo()};
        comoUnaEdicion.accept(() -> {
            try {
                if (!doc.getText(desde, cambio.largo()).equals(cambio.texto())) {
                    AttributeSet formato = doc.getCharacterElement(desde).getAttributes().copyAttributes();
                    doc.remove(desde, cambio.largo());
                    doc.insertString(desde, cambio.texto(), formato);
                }
                if (cambio.lista() && StyleConstants.getLeftIndent(parrafo.getAttributes()) == 0) {
                    SimpleAttributeSet sangria = new SimpleAttributeSet();
                    StyleConstants.setLeftIndent(sangria, Listas.SANGRIA);
                    doc.setParagraphAttributes(inicio, 0, sangria, false);
                }
            } catch (BadLocationException ex) {
                nuevoCursor[0] = -1;
            }
        });
        if (nuevoCursor[0] >= 0) {
            editor.setCaretPosition(Math.min(nuevoCursor[0], doc.getLength()));
        }
    }
}
