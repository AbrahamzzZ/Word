package word.documento;

import java.util.IdentityHashMap;
import java.util.Map;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.StyledDocument;

/**
 * Títulos numerados (1, 1.1, 1.1.1), como la lista multinivel de Word.
 * <p>
 * Los números no son texto del documento: se calculan a partir del orden de
 * los títulos y se dibujan delante de cada uno. Así no hay que actualizarlos
 * al agregar, mover o borrar títulos, y no se pueden borrar por error.
 */
public final class NumeracionTitulos {

    /** Propiedad del documento: {@code Boolean.TRUE} si los títulos llevan número. */
    public static final String PROPIEDAD = "word.titulosNumerados";

    private NumeracionTitulos() {
    }

    public static boolean activa(Document doc) {
        return Boolean.TRUE.equals(doc.getProperty(PROPIEDAD));
    }

    public static void setActiva(Document doc, boolean activa) {
        doc.putProperty(PROPIEDAD, activa ? Boolean.TRUE : null);
    }

    /** El número de cada título del documento ("1.", "1.1", "2.3.1"), en orden. */
    public static Map<Element, String> numeros(StyledDocument doc) {
        Map<Element, String> numeros = new IdentityHashMap<>();
        int[] cuenta = new int[3];
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            Element parrafo = raiz.getElement(i);
            int nivel = nivel(parrafo);
            if (nivel == 0) {
                continue;
            }
            cuenta[nivel - 1]++;
            for (int k = nivel; k < cuenta.length; k++) {
                cuenta[k] = 0; // un título nuevo reinicia los niveles de abajo
            }
            numeros.put(parrafo, texto(cuenta, nivel));
        }
        return numeros;
    }

    /** El número del título {@code parrafo}, o null si no es un título (o la numeración está apagada). */
    public static String numero(StyledDocument doc, Element parrafo) {
        if (!activa(doc) || nivel(parrafo) == 0) {
            return null;
        }
        int[] cuenta = new int[3];
        Element raiz = doc.getDefaultRootElement();
        int hasta = raiz.getElementIndex(parrafo.getStartOffset());
        for (int i = 0; i <= hasta; i++) {
            int nivel = nivel(raiz.getElement(i));
            if (nivel > 0) {
                cuenta[nivel - 1]++;
                for (int k = nivel; k < cuenta.length; k++) {
                    cuenta[k] = 0;
                }
            }
        }
        return texto(cuenta, nivel(parrafo));
    }

    /**
     * Nivel del título (1-3), o 0 si el párrafo no es un título, es parte de
     * la tabla de contenido o está vacío (la tabla de contenido tampoco lo cuenta).
     */
    public static int nivel(Element parrafo) {
        return parrafo.getEndOffset() - parrafo.getStartOffset() <= 1 ? 0 : nivelDeEstilo(parrafo);
    }

    /**
     * Como {@link #nivel}, pero sin mirar si el título está vacío: un título
     * vacío ya deja lugar para su número, que aparece al escribirlo.
     */
    public static int nivelDeEstilo(Element parrafo) {
        if (TablaDeContenido.nivel(parrafo.getAttributes()) >= 0) {
            return 0;
        }
        return Estilo.de(parrafo.getAttributes()).nivel();
    }

    /** "1." para el primer nivel; "1.2" y "1.2.3" para los demás (como Word). */
    private static String texto(int[] cuenta, int nivel) {
        StringBuilder s = new StringBuilder();
        for (int k = 0; k < nivel; k++) {
            if (k > 0) {
                s.append('.');
            }
            s.append(Math.max(1, cuenta[k]));
        }
        if (nivel == 1) {
            s.append('.');
        }
        return s.toString();
    }

    /** El texto más ancho que puede tener un número de este nivel (para reservarle lugar). */
    public static String modelo(int nivel) {
        return switch (nivel) {
            case 1 -> "00.";
            case 2 -> "00.00";
            default -> "00.00.00";
        };
    }
}
