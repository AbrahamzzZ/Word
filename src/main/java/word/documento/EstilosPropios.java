package word.documento;

import java.awt.Color;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import javax.swing.text.AttributeSet;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Estilos de un documento: los de siempre (Normal, Título 1-3) con los
 * cambios que haya hecho el usuario, y los estilos nuevos que creó.
 * <p>
 * Se guardan como propiedad del documento ({@link #PROPIEDAD}); un estilo
 * que no está ahí se ve como en {@link Estilo}. Un párrafo con un estilo
 * propio lleva su nombre en {@link Estilo#ATRIBUTO} (para {@link Estilo#de}
 * es un párrafo Normal: los estilos propios no son títulos).
 */
public final class EstilosPropios {

    /** Propiedad del documento: {@code Map<String, Formato>} con los estilos cambiados y los nuevos. */
    public static final String PROPIEDAD = "word.estilos";

    /**
     * Cómo se ve un estilo.
     *
     * @param fuente null para dejar la letra que tenga el texto
     * @param antes  espacio antes del párrafo, en puntos
     * @param despues espacio después del párrafo, en puntos
     */
    public record Formato(String fuente, int tamanio, boolean negrita, boolean cursiva, Color color,
                          float antes, float despues) {

        public Formato {
            tamanio = Math.max(1, tamanio);
            color = color == null ? Color.BLACK : color;
            fuente = fuente == null || fuente.isBlank() ? null : fuente;
        }

        /** El formato de un estilo de siempre, sin cambios. */
        public static Formato de(Estilo estilo) {
            return new Formato(null, estilo.tamanio(), estilo.negrita(), false, estilo.color(),
                    estilo.espacioAntes(), estilo.espacioDespues());
        }

        /** El formato del texto en {@code posicion} y de su párrafo (para crear un estilo "como este"). */
        public static Formato delTexto(StyledDocument doc, int posicion) {
            AttributeSet letra = doc.getCharacterElement(Math.max(0, Math.min(posicion, doc.getLength() - 1)))
                    .getAttributes();
            AttributeSet parrafo = doc.getParagraphElement(posicion).getAttributes();
            return new Formato(StyleConstants.getFontFamily(letra), StyleConstants.getFontSize(letra),
                    StyleConstants.isBold(letra), StyleConstants.isItalic(letra), StyleConstants.getForeground(letra),
                    StyleConstants.getSpaceAbove(parrafo), StyleConstants.getSpaceBelow(parrafo));
        }

        /** Atributos de letra del estilo. */
        public SimpleAttributeSet letra() {
            SimpleAttributeSet a = new SimpleAttributeSet();
            if (fuente != null) {
                StyleConstants.setFontFamily(a, fuente);
            }
            StyleConstants.setFontSize(a, tamanio);
            StyleConstants.setBold(a, negrita);
            StyleConstants.setItalic(a, cursiva);
            StyleConstants.setForeground(a, color);
            return a;
        }
    }

    private EstilosPropios() {
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Formato> guardados(Document doc) {
        return doc.getProperty(PROPIEDAD) instanceof Map<?, ?> m ? (Map<String, Formato>) m : Map.of();
    }

    /** Todos los estilos que el documento cambió o creó (en orden), para guardarlos. */
    public static Map<String, Formato> todos(Document doc) {
        return new LinkedHashMap<>(guardados(doc));
    }

    /** Los estilos nuevos del documento (no los de siempre), en el orden en que se crearon. */
    public static Map<String, Formato> nuevos(Document doc) {
        Map<String, Formato> nuevos = new LinkedHashMap<>();
        guardados(doc).forEach((nombre, formato) -> {
            if (deSiempre(nombre) == null) {
                nuevos.put(nombre, formato);
            }
        });
        return nuevos;
    }

    /** El estilo de siempre con ese nombre, o null si es un estilo nuevo. */
    public static Estilo deSiempre(String nombre) {
        for (Estilo e : Estilo.values()) {
            if (e.nombre().equalsIgnoreCase(nombre)) {
                return e;
            }
        }
        return null;
    }

    /** Cómo se ve el estilo {@code nombre} en este documento; null si no existe. */
    public static Formato formato(Document doc, String nombre) {
        Formato guardado = guardados(doc).get(nombre);
        if (guardado != null) {
            return guardado;
        }
        Estilo deSiempre = deSiempre(nombre);
        return deSiempre == null ? null : Formato.de(deSiempre);
    }

    /** Cómo se ve un estilo de siempre en este documento. */
    public static Formato formato(Document doc, Estilo estilo) {
        return formato(doc, estilo.nombre());
    }

    /** Nombre del estilo de un párrafo ("Normal" si no tiene). */
    public static String nombreDe(AttributeSet parrafo) {
        return parrafo.getAttribute(Estilo.ATRIBUTO) instanceof String s ? s : Estilo.NORMAL.nombre();
    }

    /** Guarda los estilos tal cual (al abrir un archivo); no toca el texto. */
    public static void cargar(Document doc, Map<String, Formato> estilos) {
        doc.putProperty(PROPIEDAD, estilos == null || estilos.isEmpty() ? null : new LinkedHashMap<>(estilos));
    }

    /**
     * Cambia cómo se ve un estilo (o crea uno nuevo) y actualiza los párrafos
     * que lo usan. Solo cambia lo que el texto tenía igual que el estilo: lo
     * que el usuario cambió a mano (una palabra en otro color) se respeta.
     */
    public static void definir(StyledDocument doc, String nombre, Formato nuevo) {
        Formato anterior = formato(doc, nombre);
        Map<String, Formato> estilos = new LinkedHashMap<>(guardados(doc));
        Estilo deSiempre = deSiempre(nombre);
        if (deSiempre != null && nuevo.equals(Formato.de(deSiempre))) {
            estilos.remove(deSiempre.nombre()); // volvió a ser como siempre
        } else {
            estilos.put(deSiempre != null ? deSiempre.nombre() : nombre, nuevo);
        }
        cargar(doc, estilos);
        if (anterior == null || anterior.equals(nuevo)) {
            return;
        }
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            Element parrafo = raiz.getElement(i);
            if (!nombreDe(parrafo.getAttributes()).equalsIgnoreCase(nombre)
                    || Tablas.fila(parrafo.getAttributes()) != null
                    || TablaDeContenido.nivel(parrafo.getAttributes()) >= 0) {
                continue;
            }
            actualizarParrafo(doc, parrafo, anterior, nuevo);
        }
    }

    private static void actualizarParrafo(StyledDocument doc, Element parrafo, Formato anterior, Formato nuevo) {
        for (int j = 0; j < parrafo.getElementCount(); j++) {
            Element tramo = parrafo.getElement(j);
            AttributeSet a = tramo.getAttributes();
            SimpleAttributeSet cambios = new SimpleAttributeSet();
            if (nuevo.fuente() != null && (anterior.fuente() == null
                    || anterior.fuente().equals(StyleConstants.getFontFamily(a)))) {
                StyleConstants.setFontFamily(cambios, nuevo.fuente());
            }
            if (StyleConstants.getFontSize(a) == anterior.tamanio()) {
                StyleConstants.setFontSize(cambios, nuevo.tamanio());
            }
            if (StyleConstants.isBold(a) == anterior.negrita()) {
                StyleConstants.setBold(cambios, nuevo.negrita());
            }
            if (StyleConstants.isItalic(a) == anterior.cursiva()) {
                StyleConstants.setItalic(cambios, nuevo.cursiva());
            }
            if (Objects.equals(StyleConstants.getForeground(a), anterior.color())
                    || !a.isDefined(StyleConstants.Foreground)) {
                StyleConstants.setForeground(cambios, nuevo.color());
            }
            if (cambios.getAttributeCount() > 0) {
                doc.setCharacterAttributes(tramo.getStartOffset(),
                        tramo.getEndOffset() - tramo.getStartOffset(), cambios, false);
            }
        }
        AttributeSet p = parrafo.getAttributes();
        SimpleAttributeSet espacio = new SimpleAttributeSet();
        if (StyleConstants.getSpaceAbove(p) == anterior.antes()) {
            StyleConstants.setSpaceAbove(espacio, nuevo.antes());
        }
        if (StyleConstants.getSpaceBelow(p) == anterior.despues()) {
            StyleConstants.setSpaceBelow(espacio, nuevo.despues());
        }
        if (espacio.getAttributeCount() > 0) {
            doc.setParagraphAttributes(parrafo.getStartOffset(), 0, espacio, false);
        }
    }

    /** Borra un estilo nuevo; sus párrafos quedan como están, pero pasan a ser Normal. */
    public static void borrar(StyledDocument doc, String nombre) {
        if (deSiempre(nombre) != null) {
            return;
        }
        Map<String, Formato> estilos = new LinkedHashMap<>(guardados(doc));
        estilos.remove(nombre);
        cargar(doc, estilos);
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            Element parrafo = raiz.getElement(i);
            if (nombre.equals(parrafo.getAttributes().getAttribute(Estilo.ATRIBUTO))) {
                SimpleAttributeSet sinEstilo = new SimpleAttributeSet(parrafo.getAttributes());
                sinEstilo.removeAttribute(Estilo.ATRIBUTO);
                doc.setParagraphAttributes(parrafo.getStartOffset(), 0, sinEstilo, true);
            }
        }
    }

    /** Aplica el estilo {@code nombre} (de siempre o nuevo) a los párrafos del rango. */
    public static void aplicar(StyledDocument doc, String nombre, int inicio, int fin) {
        Estilo deSiempre = deSiempre(nombre);
        if (deSiempre != null) {
            deSiempre.aplicar(doc, inicio, fin);
            return;
        }
        Formato formato = formato(doc, nombre);
        if (formato == null) {
            return;
        }
        for (Element parrafo : Listas.parrafosEnRango(doc, inicio, fin)) {
            int desde = parrafo.getStartOffset();
            int largo = Math.min(parrafo.getEndOffset(), doc.getLength() + 1) - desde;
            doc.setCharacterAttributes(desde, largo, formato.letra(), false);
            SimpleAttributeSet formatoParrafo = new SimpleAttributeSet();
            StyleConstants.setSpaceAbove(formatoParrafo, formato.antes());
            StyleConstants.setSpaceBelow(formatoParrafo, formato.despues());
            formatoParrafo.addAttribute(Estilo.ATRIBUTO, nombre);
            doc.setParagraphAttributes(desde, 0, formatoParrafo, false);
        }
    }
}
