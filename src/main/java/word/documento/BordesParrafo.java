package word.documento;

import java.awt.Color;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Bordes y sombreado de párrafo, y la línea horizontal (un párrafo vacío con
 * borde abajo, como hace Word).
 */
public final class BordesParrafo {

    /** Atributo de párrafo con el borde ({@link Borde}). */
    public static final String BORDE = "word.bordeParrafo";
    /** Atributo de párrafo con el color de fondo. */
    public static final String SOMBRA = "word.sombraParrafo";
    public static final Color COLOR_LINEA = new Color(0x40, 0x40, 0x40);

    public enum Borde {
        /** Sin borde. */
        NINGUNO,
        /** Un cuadro alrededor del párrafo. */
        CUADRO,
        /** Solo una línea debajo. */
        ABAJO
    }

    private BordesParrafo() {
    }

    public static Borde borde(AttributeSet parrafo) {
        return parrafo != null && parrafo.getAttribute(BORDE) instanceof Borde b ? b : Borde.NINGUNO;
    }

    public static Color sombra(AttributeSet parrafo) {
        return parrafo != null && parrafo.getAttribute(SOMBRA) instanceof Color c ? c : null;
    }

    /** Pone el borde a los párrafos del rango. */
    public static void ponerBorde(StyledDocument doc, int inicio, int fin, Borde borde) {
        cambiar(doc, inicio, fin, BORDE, borde == Borde.NINGUNO ? null : borde);
    }

    /** Pone el sombreado (o lo quita con {@code null}) a los párrafos del rango. */
    public static void sombrear(StyledDocument doc, int inicio, int fin, Color color) {
        cambiar(doc, inicio, fin, SOMBRA, color);
    }

    private static void cambiar(StyledDocument doc, int inicio, int fin, String atributo, Object valor) {
        for (Element parrafo : Listas.parrafosEnRango(doc, inicio, fin)) {
            if (Tablas.posicionDeFila(doc, parrafo) >= 0) {
                continue;
            }
            SimpleAttributeSet nuevo = new SimpleAttributeSet(parrafo.getAttributes());
            nuevo.removeAttribute(atributo);
            if (valor != null) {
                nuevo.addAttribute(atributo, valor);
            }
            doc.setParagraphAttributes(parrafo.getStartOffset(), 0, nuevo, true);
        }
    }

    /**
     * Inserta una línea horizontal en {@code pos}: un párrafo vacío con borde
     * abajo. Si el cursor está en medio de un párrafo, lo corta.
     *
     * @return dónde queda el cursor (el párrafo que sigue a la línea)
     */
    public static int insertarLinea(StyledDocument doc, int pos) throws BadLocationException {
        Element parrafo = doc.getParagraphElement(pos);
        int inicio = pos;
        if (pos > parrafo.getStartOffset()) {
            doc.insertString(pos, "\n", null);
            inicio = pos + 1;
        }
        doc.insertString(inicio, "\n", null);
        SimpleAttributeSet linea = new SimpleAttributeSet();
        linea.addAttribute(BORDE, Borde.ABAJO);
        StyleConstants.setSpaceAbove(linea, 0);
        StyleConstants.setSpaceBelow(linea, 6);
        linea.setResolveParent(doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE));
        doc.setParagraphAttributes(inicio, 0, linea, true);
        // El párrafo de abajo no hereda la línea.
        Element siguiente = doc.getParagraphElement(inicio + 1);
        if (borde(siguiente.getAttributes()) != Borde.NINGUNO) {
            ponerBorde(doc, inicio + 1, inicio + 1, Borde.NINGUNO);
        }
        return inicio + 1;
    }
}
