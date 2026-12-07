package word.documento;

import java.util.List;
import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * "Copiar formato" (la brocha de Word): toma el formato de letra y de párrafo
 * de un lugar del documento y lo aplica a otro texto, sin cambiar el texto.
 *
 * @param letra   formato de letra completo (fuente, tamaño, estilos, colores)
 * @param parrafo formato de párrafo (alineación, sangrías, espaciado, estilo)
 */
public record CopiaDeFormato(AttributeSet letra, AttributeSet parrafo) {

    /** Atributos de letra que se copian (el resto, como imágenes o vínculos, no). */
    private static final List<Object> CLAVES_LETRA = List.of(
            StyleConstants.FontFamily, StyleConstants.FontSize, StyleConstants.Bold, StyleConstants.Italic,
            StyleConstants.Underline, StyleConstants.StrikeThrough, StyleConstants.Subscript,
            StyleConstants.Superscript, StyleConstants.Foreground, StyleConstants.Background);

    /** Atributos de párrafo que se copian. */
    private static final List<Object> CLAVES_PARRAFO = List.of(
            StyleConstants.Alignment, StyleConstants.LeftIndent, StyleConstants.RightIndent,
            StyleConstants.FirstLineIndent, StyleConstants.SpaceAbove, StyleConstants.SpaceBelow,
            StyleConstants.LineSpacing, Estilo.ATRIBUTO);

    /**
     * Toma el formato del texto en {@code posicion} (el carácter que empieza
     * ahí) y el de su párrafo.
     */
    public static CopiaDeFormato tomar(StyledDocument doc, int posicion) {
        AttributeSet letra = doc.getCharacterElement(posicion).getAttributes();
        // Si en esa posición hay una imagen o un vínculo, se toma lo que se pueda.
        return new CopiaDeFormato(solo(letra, CLAVES_LETRA), solo(doc.getParagraphElement(posicion).getAttributes(),
                CLAVES_PARRAFO));
    }

    /** Copia solo las claves pedidas que estén definidas (incluso heredadas). */
    private static SimpleAttributeSet solo(AttributeSet origen, List<Object> claves) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        for (Object clave : claves) {
            Object valor = origen.getAttribute(clave);
            if (valor != null) {
                a.addAttribute(clave, valor);
            }
        }
        return a;
    }

    /** Aplica el formato al texto [inicio, fin) y a sus párrafos. */
    public void aplicar(StyledDocument doc, int inicio, int fin) {
        for (int pos = inicio; pos < fin; ) {
            Element tramo = doc.getCharacterElement(pos);
            int desde = Math.max(inicio, tramo.getStartOffset());
            int hasta = Math.min(fin, tramo.getEndOffset());
            if (StyleConstants.getIcon(tramo.getAttributes()) == null) { // las imágenes no tienen formato de letra
                doc.setCharacterAttributes(desde, hasta - desde, reemplazar(tramo.getAttributes(), letra, CLAVES_LETRA),
                        true);
            }
            pos = Math.max(hasta, pos + 1);
        }
        for (Element parrafo : Listas.parrafosEnRango(doc, inicio, fin)) {
            doc.setParagraphAttributes(parrafo.getStartOffset(), 0,
                    reemplazar(parrafo.getAttributes(), this.parrafo, CLAVES_PARRAFO), true);
        }
    }

    /** {@code actual} sin las {@code claves} que maneja la copia, más las de {@code nuevo}. */
    private static SimpleAttributeSet reemplazar(AttributeSet actual, AttributeSet nuevo, List<Object> claves) {
        SimpleAttributeSet a = new SimpleAttributeSet(actual);
        for (Object clave : claves) {
            a.removeAttribute(clave);
        }
        a.addAttributes(nuevo);
        return a;
    }
}
