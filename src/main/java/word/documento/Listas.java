package word.documento;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Listas con viñetas o numeradas, y sangría de párrafos.
 * <p>
 * Swing no tiene listas de verdad, así que cada ítem es un párrafo que empieza
 * con un marcador de texto ("• " o "1. ") y tiene sangría izquierda. Al ser
 * texto, se conserva al guardar en cualquier formato.
 */
public final class Listas {

    public enum Tipo {
        VINETAS,
        NUMERADA
    }

    /** Sangría (en puntos) de cada nivel. */
    public static final float SANGRIA = 24f;
    private static final float SANGRIA_MAXIMA = SANGRIA * 12;
    private static final String VINETA = "• ";
    private static final Pattern NUMERO = Pattern.compile("^(\\d{1,4})\\. ");

    private Listas() {
    }

    /** Marcador encontrado al inicio de un párrafo. */
    record Marcador(Tipo tipo, int numero, int longitud) {

        String siguiente() {
            return tipo == Tipo.VINETAS ? VINETA : (numero + 1) + ". ";
        }
    }

    static Marcador marcadorDe(String parrafo) {
        if (parrafo.startsWith(VINETA)) {
            return new Marcador(Tipo.VINETAS, 0, VINETA.length());
        }
        Matcher m = NUMERO.matcher(parrafo);
        if (m.find()) {
            return new Marcador(Tipo.NUMERADA, Integer.parseInt(m.group(1)), m.end());
        }
        return null;
    }

    /**
     * Convierte los párrafos del rango en una lista del tipo indicado. Si ya
     * eran todos una lista de ese tipo, la quita (como el botón de Word).
     */
    public static void alternar(StyledDocument doc, int inicio, int fin, Tipo tipo) {
        List<Element> parrafos = parrafosEnRango(doc, inicio, fin);
        boolean yaEsLista = parrafos.stream().allMatch(p -> {
            Marcador m = marcadorDe(texto(doc, p));
            return m != null && m.tipo() == tipo;
        });
        try {
            // De atrás hacia adelante para que las posiciones sigan siendo válidas.
            for (int i = parrafos.size() - 1; i >= 0; i--) {
                int comienzo = parrafos.get(i).getStartOffset();
                AttributeSet formato = doc.getCharacterElement(comienzo).getAttributes().copyAttributes();
                Marcador actual = marcadorDe(texto(doc, parrafos.get(i)));
                if (actual != null) {
                    doc.remove(comienzo, actual.longitud());
                }
                if (!yaEsLista) {
                    String marcador = tipo == Tipo.VINETAS ? VINETA : (i + 1) + ". ";
                    doc.insertString(comienzo, marcador, formato);
                }
                fijarSangria(doc, doc.getParagraphElement(comienzo), yaEsLista ? 0 : SANGRIA);
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Maneja la tecla Enter dentro de una lista: crea el siguiente ítem, o
     * termina la lista si el ítem actual está vacío.
     *
     * @return la nueva posición del cursor, o -1 si {@code pos} no está en una
     *         lista y hay que hacer un salto de línea normal
     */
    public static int continuar(StyledDocument doc, int pos) {
        Element parrafo = doc.getParagraphElement(pos);
        String texto = texto(doc, parrafo);
        Marcador marcador = marcadorDe(texto);
        int comienzo = parrafo.getStartOffset();
        if (marcador == null || pos < comienzo + marcador.longitud()) {
            return -1;
        }
        try {
            if (texto.length() == marcador.longitud()) {
                // Ítem vacío: Enter termina la lista.
                doc.remove(comienzo, marcador.longitud());
                fijarSangria(doc, doc.getParagraphElement(comienzo), 0);
                return comienzo;
            }
            AttributeSet formatoMarcador = doc.getCharacterElement(comienzo).getAttributes().copyAttributes();
            AttributeSet formatoTexto = doc.getCharacterElement(Math.max(comienzo, pos - 1)).getAttributes().copyAttributes();
            doc.insertString(pos, "\n", formatoTexto);
            String siguiente = marcador.siguiente();
            doc.insertString(pos + 1, siguiente, formatoMarcador);
            return pos + 1 + siguiente.length();
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Suma {@code delta} puntos a la sangría izquierda de los párrafos del rango (sin bajar de 0). */
    public static void cambiarSangria(StyledDocument doc, int inicio, int fin, float delta) {
        for (Element parrafo : parrafosEnRango(doc, inicio, fin)) {
            float actual = StyleConstants.getLeftIndent(parrafo.getAttributes());
            fijarSangria(doc, parrafo, Math.max(0, Math.min(SANGRIA_MAXIMA, actual + delta)));
        }
    }

    private static void fijarSangria(StyledDocument doc, Element parrafo, float sangria) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setLeftIndent(a, sangria);
        int longitud = Math.max(0, parrafo.getEndOffset() - parrafo.getStartOffset() - 1);
        doc.setParagraphAttributes(parrafo.getStartOffset(), longitud, a, false);
    }

    /** Párrafos que tocan el rango [inicio, fin). Con un rango vacío, el párrafo del cursor. */
    static List<Element> parrafosEnRango(StyledDocument doc, int inicio, int fin) {
        Element raiz = doc.getDefaultRootElement();
        int primero = raiz.getElementIndex(inicio);
        // Si la selección termina justo al comienzo de un párrafo, ese párrafo no se incluye.
        int ultimo = raiz.getElementIndex(fin > inicio ? fin - 1 : inicio);
        List<Element> parrafos = new ArrayList<>();
        for (int i = primero; i <= ultimo; i++) {
            parrafos.add(raiz.getElement(i));
        }
        return parrafos;
    }

    /** Texto del párrafo sin el salto de línea final. */
    private static String texto(StyledDocument doc, Element parrafo) {
        int inicio = parrafo.getStartOffset();
        int fin = Math.min(parrafo.getEndOffset(), doc.getLength() + 1) - 1;
        try {
            return fin > inicio ? doc.getText(inicio, fin - inicio) : "";
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }
}
