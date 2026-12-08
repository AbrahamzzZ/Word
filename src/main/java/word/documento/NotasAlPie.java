package word.documento;

import java.util.ArrayList;
import java.util.List;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyledDocument;

/**
 * Notas al pie numeradas solas, como en Word.
 * <p>
 * La llamada de la nota es un carácter del texto ({@link #CARACTER}) con el
 * atributo {@link #ATRIBUTO}, que guarda el texto de la nota. El número no se
 * guarda: es el orden de la llamada en el documento, así que al agregar o
 * borrar una nota las demás se renumeran solas. El editor dibuja la llamada
 * como un número elevado y la nota abajo de la hoja donde está.
 */
public final class NotasAlPie {

    /** Atributo de carácter: el texto de la nota (String). */
    public static final String ATRIBUTO = "word.notaAlPie";
    /** Carácter que ocupa el lugar de la llamada (en texto plano queda como un asterisco). */
    public static final char CARACTER = '*';

    /** Una nota: dónde está su llamada, su número y su texto. */
    public record Nota(int posicion, int numero, String texto) {
    }

    private NotasAlPie() {
    }

    /** Texto de la nota si {@code atributos} son los de una llamada; si no, null. */
    public static String texto(AttributeSet atributos) {
        return atributos != null && atributos.getAttribute(ATRIBUTO) instanceof String s ? s : null;
    }

    /** La nota cuya llamada está en {@code posicion}, o null. */
    public static String textoEn(StyledDocument doc, int posicion) {
        if (posicion < 0 || posicion >= doc.getLength()) {
            return null;
        }
        return texto(doc.getCharacterElement(posicion).getAttributes());
    }

    /** Todas las notas del documento, en orden. */
    public static List<Nota> notas(StyledDocument doc) {
        return notasEntre(doc, 0, doc.getLength(), 1);
    }

    /**
     * Las notas cuyas llamadas están entre {@code inicio} y {@code fin}, con
     * su número en todo el documento.
     */
    public static List<Nota> notasEntre(StyledDocument doc, int inicio, int fin) {
        int antes = notasEntre(doc, 0, inicio, 1).size();
        return notasEntre(doc, inicio, fin, antes + 1);
    }

    private static List<Nota> notasEntre(StyledDocument doc, int inicio, int fin, int primerNumero) {
        List<Nota> notas = new ArrayList<>();
        Element raiz = doc.getDefaultRootElement();
        int desde = raiz.getElementIndex(Math.max(0, inicio));
        int hasta = raiz.getElementIndex(Math.max(0, Math.min(fin, doc.getLength())));
        for (int p = desde; p <= hasta; p++) {
            Element parrafo = raiz.getElement(p);
            for (int i = 0; i < parrafo.getElementCount(); i++) {
                Element tramo = parrafo.getElement(i);
                String texto = texto(tramo.getAttributes());
                if (texto == null) {
                    continue;
                }
                for (int pos = tramo.getStartOffset(); pos < tramo.getEndOffset(); pos++) {
                    if (pos >= inicio && pos < fin) {
                        notas.add(new Nota(pos, primerNumero + notas.size(), texto));
                    }
                }
            }
        }
        return notas;
    }

    /** Si hay alguna llamada entre {@code inicio} y {@code fin}. */
    public static boolean hay(StyledDocument doc, int inicio, int fin) {
        return !notasEntre(doc, inicio, fin, 1).isEmpty();
    }

    /** Número de la nota cuya llamada está en {@code posicion} (desde 1). */
    public static int numero(StyledDocument doc, int posicion) {
        return notasEntre(doc, 0, posicion, 1).size() + 1;
    }

    /** Inserta una llamada a una nota con {@code texto} en {@code posicion}, con la letra del texto de alrededor. */
    public static void insertar(StyledDocument doc, int posicion, String texto, AttributeSet letra)
            throws BadLocationException {
        SimpleAttributeSet atributos = new SimpleAttributeSet(letra == null ? SimpleAttributeSet.EMPTY : letra);
        quitarLlamada(atributos);
        atributos.addAttribute(ATRIBUTO, texto.strip());
        doc.insertString(posicion, String.valueOf(CARACTER), atributos);
    }

    /** Cambia el texto de la nota cuya llamada está en {@code posicion}. */
    public static void cambiarTexto(StyledDocument doc, int posicion, String texto) {
        SimpleAttributeSet atributos = new SimpleAttributeSet();
        atributos.addAttribute(ATRIBUTO, texto.strip());
        doc.setCharacterAttributes(posicion, 1, atributos, false);
    }

    /** Lo que se escribe después de una llamada no es otra llamada. */
    public static void quitarLlamada(MutableAttributeSet atributos) {
        atributos.removeAttribute(ATRIBUTO);
    }
}
