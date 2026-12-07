package word.documento;

import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyledDocument;

/**
 * Saltos de página manuales (Ctrl+Enter).
 * <p>
 * Un salto es el carácter {@code '\f'} al final de un párrafo: lo que viene
 * después empieza en la hoja siguiente. Al insertarlo queda solo en su
 * propio párrafo, como en Word.
 */
public final class SaltoDePagina {

    /** Carácter que marca el salto (form feed, el mismo que usan los .txt). */
    public static final char CARACTER = '\f';

    private SaltoDePagina() {
    }

    /**
     * Inserta un salto de página en {@code posicion}. Si el cursor está en
     * medio de un párrafo, el párrafo se corta ahí.
     *
     * @return dónde queda el cursor: al comienzo del texto de la hoja siguiente
     */
    public static int insertar(StyledDocument doc, int posicion) throws BadLocationException {
        Element parrafo = doc.getParagraphElement(posicion);
        String antes = posicion > parrafo.getStartOffset() ? "\n" : "";
        doc.insertString(posicion, antes + CARACTER + "\n", null);
        int salto = posicion + antes.length();
        // El párrafo del salto no lleva formato (ni lista, ni título, ni espaciado).
        doc.setParagraphAttributes(salto, 1, SimpleAttributeSet.EMPTY, true);
        return salto + 2;
    }

    /** {@code true} si el párrafo termina con un salto de página. */
    public static boolean terminaConSalto(Document doc, Element parrafo) {
        int ultimo = parrafo.getEndOffset() - 2; // el último carácter antes del salto de línea
        if (ultimo < parrafo.getStartOffset() || ultimo >= doc.getLength()) {
            return false;
        }
        try {
            return doc.getText(ultimo, 1).charAt(0) == CARACTER;
        } catch (BadLocationException e) {
            return false;
        }
    }

    /**
     * Si justo antes de {@code posicion} hay un párrafo que es solo un salto,
     * lo borra (Retroceso al comienzo de la hoja siguiente).
     *
     * @return {@code true} si borró un salto
     */
    public static boolean borrarAnterior(Document doc, int posicion) throws BadLocationException {
        if (posicion < 2) {
            return false;
        }
        if (!doc.getText(posicion - 2, 2).equals(CARACTER + "\n")) {
            return false;
        }
        doc.remove(posicion - 2, 2);
        return true;
    }

    /** {@code true} si el documento tiene algún salto de página. */
    public static boolean contiene(Document doc) {
        try {
            return doc.getText(0, doc.getLength()).indexOf(CARACTER) >= 0;
        } catch (BadLocationException e) {
            return false;
        }
    }
}
