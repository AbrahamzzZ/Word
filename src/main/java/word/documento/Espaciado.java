package word.documento;

import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Interlineado y espacio antes y después de los párrafos.
 * <p>
 * Swing guarda el interlineado como el espacio extra entre líneas, en
 * fracción del alto de la línea: 0 es sencillo (1,0), 0,5 es 1,5 y 1 es doble.
 * Aquí se trabaja con el múltiplo que muestra Word (1,0; 1,15; 1,5...).
 */
public final class Espaciado {

    /** Opciones de interlineado del menú, como en Word. */
    public static final float[] INTERLINEADOS = {1f, 1.15f, 1.5f, 2f, 2.5f, 3f};
    /** Espacio que agrega "Agregar espacio antes del párrafo" (en puntos). */
    public static final float ESPACIO_ANTES = 12f;
    /** Espacio que agrega "Agregar espacio después del párrafo" (en puntos). */
    public static final float ESPACIO_DESPUES = 8f;

    private Espaciado() {
    }

    /** Interlineado de un párrafo como múltiplo (1 = sencillo). */
    public static float interlineado(AttributeSet parrafo) {
        return 1f + StyleConstants.getLineSpacing(parrafo);
    }

    /** Pone el interlineado {@code multiplo} (1 = sencillo, 2 = doble) a los párrafos del rango. */
    public static void setInterlineado(StyledDocument doc, int inicio, int fin, float multiplo) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setLineSpacing(a, Math.max(0f, multiplo - 1f));
        aplicar(doc, inicio, fin, a);
    }

    /** Cambia el espacio antes (o después) de los párrafos del rango, en puntos. */
    public static void setEspacio(StyledDocument doc, int inicio, int fin, boolean antes, float puntos) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        if (antes) {
            StyleConstants.setSpaceAbove(a, puntos);
        } else {
            StyleConstants.setSpaceBelow(a, puntos);
        }
        aplicar(doc, inicio, fin, a);
    }

    /** {@code true} si algún párrafo tiene un interlineado distinto de sencillo. */
    public static boolean usaInterlineado(StyledDocument doc) {
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            if (StyleConstants.getLineSpacing(raiz.getElement(i).getAttributes()) != 0f) {
                return true;
            }
        }
        return false;
    }

    private static void aplicar(StyledDocument doc, int inicio, int fin, AttributeSet a) {
        for (Element parrafo : Listas.parrafosEnRango(doc, inicio, fin)) {
            doc.setParagraphAttributes(parrafo.getStartOffset(), 0, a, false);
        }
    }
}
