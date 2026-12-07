package word.documento;

import java.awt.Color;
import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Hipervínculos: un tramo de texto con una dirección ({@link #ATRIBUTO}),
 * en azul y subrayado como en Word. Una dirección que empieza con "#" lleva
 * a un título del mismo documento (la usa la tabla de contenido).
 */
public final class Vinculos {

    /** Atributo de carácter con la dirección del vínculo. */
    public static final String ATRIBUTO = "word.vinculo";
    /** Azul de los vínculos de Word. */
    public static final Color COLOR = new Color(0x05, 0x63, 0xC1);

    private Vinculos() {
    }

    /** Dirección del vínculo en {@code posicion}, o null si ahí no hay vínculo. */
    public static String en(StyledDocument doc, int posicion) {
        return direccion(doc.getCharacterElement(posicion).getAttributes());
    }

    /** Dirección del vínculo de un formato de letra, o null. */
    public static String direccion(AttributeSet atributos) {
        return atributos.getAttribute(ATRIBUTO) instanceof String d ? d : null;
    }

    /** Formato de un vínculo a {@code direccion}. */
    public static SimpleAttributeSet formato(String direccion) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        a.addAttribute(ATRIBUTO, direccion);
        StyleConstants.setForeground(a, COLOR);
        StyleConstants.setUnderline(a, true);
        return a;
    }

    /** Convierte el rango [inicio, fin) en un vínculo a {@code direccion}. */
    public static void aplicar(StyledDocument doc, int inicio, int fin, String direccion) {
        if (fin > inicio) {
            doc.setCharacterAttributes(inicio, fin - inicio, formato(direccion), false);
        }
    }

    /** Quita los vínculos del rango [inicio, fin), con su color y subrayado. */
    public static void quitar(StyledDocument doc, int inicio, int fin) {
        for (int pos = inicio; pos < fin; ) {
            Element tramo = doc.getCharacterElement(pos);
            int desde = Math.max(inicio, tramo.getStartOffset());
            int hasta = Math.min(fin, tramo.getEndOffset());
            AttributeSet actual = tramo.getAttributes();
            if (direccion(actual) != null) {
                SimpleAttributeSet sin = new SimpleAttributeSet(actual);
                sin.removeAttribute(ATRIBUTO);
                sin.removeAttribute(StyleConstants.Underline);
                sin.removeAttribute(StyleConstants.Foreground);
                doc.setCharacterAttributes(desde, hasta - desde, sin, true);
            }
            pos = Math.max(hasta, pos + 1);
        }
    }

    /** El tramo completo del vínculo que pasa por {@code posicion}: {inicio, fin}, o null si no hay vínculo. */
    public static int[] rango(StyledDocument doc, int posicion) {
        String direccion = en(doc, posicion);
        if (direccion == null) {
            return null;
        }
        int inicio = posicion;
        while (inicio > 0 && direccion.equals(en(doc, inicio - 1))) {
            inicio--;
        }
        int fin = posicion;
        while (fin < doc.getLength() && direccion.equals(en(doc, fin))) {
            fin++;
        }
        return new int[] {inicio, fin};
    }

    /**
     * Completa una dirección escrita a mano: "www.algo.com" → "https://www.algo.com",
     * "alguien@correo.com" → "mailto:alguien@correo.com".
     */
    public static String normalizar(String direccion) {
        String d = direccion == null ? "" : direccion.strip();
        if (d.isEmpty() || d.startsWith("#") || d.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) {
            return d;
        }
        if (d.matches("[^\\s@/]+@[^\\s@/]+\\.[^\\s@/]+")) {
            return "mailto:" + d;
        }
        return "https://" + d;
    }

    /** {@code true} si el documento tiene algún vínculo. */
    public static boolean contiene(StyledDocument doc) {
        for (int pos = 0; pos < doc.getLength(); ) {
            Element tramo = doc.getCharacterElement(pos);
            if (direccion(tramo.getAttributes()) != null) {
                return true;
            }
            pos = Math.max(tramo.getEndOffset(), pos + 1);
        }
        return false;
    }
}
