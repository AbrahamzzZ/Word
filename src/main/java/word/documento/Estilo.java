package word.documento;

import java.awt.Color;
import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Estilos de párrafo: "Normal" y los títulos, como en Word.
 * <p>
 * Aplicar un estilo cambia de una vez el tamaño, la negrita, el color y el
 * espacio alrededor del párrafo. Además el párrafo queda marcado con el
 * nombre del estilo ({@link #ATRIBUTO}), lo que permite reconocer los
 * títulos (por ejemplo, para guardarlos como títulos de Word).
 */
public enum Estilo {

    NORMAL("Normal", 14, false, Color.BLACK, 0, 0),
    TITULO_1("Título 1", 24, true, new Color(0x2F, 0x54, 0x96), 18, 6),
    TITULO_2("Título 2", 18, true, new Color(0x2F, 0x54, 0x96), 12, 4),
    TITULO_3("Título 3", 15, true, new Color(0x1F, 0x37, 0x63), 10, 4);

    /** Atributo de párrafo con el nombre del estilo (los párrafos Normal no lo llevan). */
    public static final String ATRIBUTO = "word.estilo";

    private final String nombre;
    private final int tamanio;
    private final boolean negrita;
    private final Color color;
    private final float espacioAntes;
    private final float espacioDespues;

    Estilo(String nombre, int tamanio, boolean negrita, Color color, float espacioAntes, float espacioDespues) {
        this.nombre = nombre;
        this.tamanio = tamanio;
        this.negrita = negrita;
        this.color = color;
        this.espacioAntes = espacioAntes;
        this.espacioDespues = espacioDespues;
    }

    public String nombre() {
        return nombre;
    }

    public int tamanio() {
        return tamanio;
    }

    public boolean negrita() {
        return negrita;
    }

    public Color color() {
        return color;
    }

    /** Espacio antes del párrafo, en puntos. */
    public float espacioAntes() {
        return espacioAntes;
    }

    /** Espacio después del párrafo, en puntos. */
    public float espacioDespues() {
        return espacioDespues;
    }

    public boolean esTitulo() {
        return this != NORMAL;
    }

    /** Nivel del título (1, 2, 3), o 0 si es Normal. */
    public int nivel() {
        return ordinal();
    }

    /** Formato de letra del estilo. */
    public SimpleAttributeSet formatoDeLetra() {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setFontSize(a, tamanio);
        StyleConstants.setBold(a, negrita);
        StyleConstants.setForeground(a, color);
        return a;
    }

    /** Formato de letra del estilo en {@code doc} (con los cambios que se le hayan hecho al estilo). */
    public SimpleAttributeSet formatoDeLetra(javax.swing.text.Document doc) {
        return EstilosPropios.formato(doc, this).letra();
    }

    /** Estilo de un párrafo según su atributo; Normal si no tiene. */
    public static Estilo de(AttributeSet parrafo) {
        Object valor = parrafo.getAttribute(ATRIBUTO);
        for (Estilo e : values()) {
            if (e.nombre.equals(valor)) {
                return e;
            }
        }
        return NORMAL;
    }

    /** Estilo por su nombre en un .docx ("heading 1", "Título 1"...), o null si no es uno de estos. */
    public static Estilo deNombreWord(String nombreWord) {
        if (nombreWord == null) {
            return null;
        }
        String n = nombreWord.toLowerCase(java.util.Locale.ROOT).replace("í", "i").replaceAll("\\s+", "");
        return switch (n) {
            case "heading1", "titulo1", "ttulo1" -> TITULO_1;
            case "heading2", "titulo2", "ttulo2" -> TITULO_2;
            case "heading3", "titulo3", "ttulo3" -> TITULO_3;
            default -> null;
        };
    }

    /** Aplica este estilo a todos los párrafos que toca el rango [inicio, fin]. */
    public void aplicar(StyledDocument doc, int inicio, int fin) {
        EstilosPropios.Formato formato = EstilosPropios.formato(doc, this);
        for (Element parrafo : Listas.parrafosEnRango(doc, inicio, fin)) {
            int desde = parrafo.getStartOffset();
            int largo = Math.min(parrafo.getEndOffset(), doc.getLength() + 1) - desde;
            doc.setCharacterAttributes(desde, largo, formato.letra(), false);

            SimpleAttributeSet formatoParrafo = new SimpleAttributeSet();
            StyleConstants.setSpaceAbove(formatoParrafo, formato.antes());
            StyleConstants.setSpaceBelow(formatoParrafo, formato.despues());
            if (esTitulo()) {
                formatoParrafo.addAttribute(ATRIBUTO, nombre);
                doc.setParagraphAttributes(desde, 0, formatoParrafo, false);
            } else {
                // Normal: se quita la marca de título dejando el resto del formato del párrafo.
                SimpleAttributeSet sinMarca = new SimpleAttributeSet(parrafo.getAttributes());
                sinMarca.removeAttribute(ATRIBUTO);
                sinMarca.addAttributes(formatoParrafo);
                doc.setParagraphAttributes(desde, 0, sinMarca, true);
            }
        }
    }
}
