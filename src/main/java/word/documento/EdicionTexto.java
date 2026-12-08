package word.documento;

import java.util.ArrayList;
import java.util.List;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Operaciones de edición sobre un {@link StyledDocument} que conservan el
 * formato (negrita, color, fuente...) del texto afectado.
 * <p>
 * No depende de ningún componente gráfico, por lo que se puede probar sin UI.
 */
public final class EdicionTexto {

    private EdicionTexto() {
    }

    /** Devuelve la posición de cada aparición exacta de {@code buscado} en el documento. */
    public static List<Integer> buscar(StyledDocument doc, String buscado) {
        return buscar(doc, buscado, true);
    }

    /**
     * Devuelve la posición de cada aparición de {@code buscado} en el documento.
     *
     * @param distinguirMayusculas si es {@code false}, "Hola" también encuentra "hola" y "HOLA"
     */
    public static List<Integer> buscar(StyledDocument doc, String buscado, boolean distinguirMayusculas) {
        return buscar(doc, buscado, distinguirMayusculas, false);
    }

    /**
     * Como {@link #buscar(StyledDocument, String, boolean)}; con
     * {@code palabraCompleta}, "sol" no encuentra "soldado" ni "girasol".
     */
    public static List<Integer> buscar(StyledDocument doc, String buscado, boolean distinguirMayusculas,
                                       boolean palabraCompleta) {
        List<Integer> posiciones = new ArrayList<>();
        if (buscado == null || buscado.isEmpty()) {
            return posiciones;
        }
        String texto = textoCompleto(doc);
        int i = 0;
        while (i <= texto.length() - buscado.length()) {
            if (texto.regionMatches(!distinguirMayusculas, i, buscado, 0, buscado.length())
                    && (!palabraCompleta || esPalabraSuelta(texto, i, i + buscado.length()))) {
                posiciones.add(i);
                i += buscado.length();
            } else {
                i++;
            }
        }
        return posiciones;
    }

    /** Reemplaza todas las apariciones exactas de {@code buscado}. Ver {@link #reemplazar(StyledDocument, String, String, boolean)}. */
    public static int reemplazar(StyledDocument doc, String buscado, String reemplazo) {
        return reemplazar(doc, buscado, reemplazo, true);
    }

    /**
     * Reemplaza todas las apariciones de {@code buscado} por {@code reemplazo}.
     * El texto nuevo toma el formato del primer carácter de cada coincidencia.
     *
     * @return cuántos reemplazos se hicieron
     */
    public static int reemplazar(StyledDocument doc, String buscado, String reemplazo, boolean distinguirMayusculas) {
        return reemplazar(doc, buscado, reemplazo, distinguirMayusculas, false);
    }

    /** Como {@link #reemplazar(StyledDocument, String, String, boolean)}, solo en palabras completas si se pide. */
    public static int reemplazar(StyledDocument doc, String buscado, String reemplazo, boolean distinguirMayusculas,
                                 boolean palabraCompleta) {
        List<Integer> posiciones = buscar(doc, buscado, distinguirMayusculas, palabraCompleta);
        // De atrás hacia adelante para que las posiciones sigan siendo válidas.
        for (int i = posiciones.size() - 1; i >= 0; i--) {
            reemplazarEn(doc, posiciones.get(i), buscado.length(), reemplazo);
        }
        return posiciones.size();
    }

    /** {@code true} si el texto en [inicio, fin) no está pegado a letras o números (ni antes ni después). */
    private static boolean esPalabraSuelta(String texto, int inicio, int fin) {
        boolean libreAntes = inicio == 0 || !esDePalabra(texto.charAt(inicio - 1))
                || !esDePalabra(texto.charAt(inicio));
        boolean libreDespues = fin >= texto.length() || !esDePalabra(texto.charAt(fin))
                || !esDePalabra(texto.charAt(fin - 1));
        return libreAntes && libreDespues;
    }

    private static boolean esDePalabra(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    /** Reemplaza el texto en [pos, pos + longitud) conservando el formato de su primer carácter. */
    public static void reemplazarEn(StyledDocument doc, int pos, int longitud, String reemplazo) {
        try {
            AttributeSet formato = doc.getCharacterElement(pos).getAttributes().copyAttributes();
            doc.remove(pos, longitud);
            if (!reemplazo.isEmpty()) {
                doc.insertString(pos, reemplazo, formato);
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException("Posición inválida al reemplazar", e);
        }
    }

    /**
     * Lo que se perdería al guardar en un formato distinto de .docx (el único
     * que guarda todo), para avisar al usuario. Lista vacía si no se pierde nada.
     */
    public static java.util.List<String> perdidasFueraDeDocx(StyledDocument doc) {
        java.util.List<String> perdidas = new java.util.ArrayList<>();
        if (Tablas.contiene(doc)) {
            perdidas.add("las tablas (quedan como texto)");
        }
        if (contieneImagenes(doc)) {
            perdidas.add("las imágenes");
        }
        if (SaltoDePagina.contiene(doc)) {
            perdidas.add("los saltos de página");
        }
        if (Espaciado.usaInterlineado(doc)) {
            perdidas.add("el interlineado");
        }
        if (!EncabezadoPie.de(doc).vacio()) {
            perdidas.add("el encabezado y pie de página");
        }
        if (Vinculos.contiene(doc)) {
            perdidas.add("los vínculos");
        }
        if (!DisenoPagina.de(doc).equals(DisenoPagina.PREDETERMINADO)) {
            perdidas.add("el tamaño de hoja y los márgenes");
        }
        if (NotasAlPie.hay(doc, 0, doc.getLength())) {
            perdidas.add("las notas al pie (queda un * en su lugar)");
        }
        if (NumeracionTitulos.activa(doc)) {
            perdidas.add("la numeración de los títulos");
        }
        if (usaBordesOSombreado(doc)) {
            perdidas.add("los bordes y el sombreado de los párrafos");
        }
        if (!EstilosPropios.todos(doc).isEmpty()) {
            perdidas.add("los estilos cambiados o nuevos");
        }
        return perdidas;
    }

    private static boolean usaBordesOSombreado(StyledDocument doc) {
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            AttributeSet a = raiz.getElement(i).getAttributes();
            if (BordesParrafo.borde(a) != BordesParrafo.Borde.NINGUNO || BordesParrafo.sombra(a) != null) {
                return true;
            }
        }
        return false;
    }

    /** {@code true} si el documento tiene alguna imagen insertada. */
    public static boolean contieneImagenes(StyledDocument doc) {
        return contieneImagenes(doc.getDefaultRootElement());
    }

    private static boolean contieneImagenes(Element elemento) {
        if (elemento.isLeaf()) {
            return StyleConstants.getIcon(elemento.getAttributes()) != null;
        }
        for (int i = 0; i < elemento.getElementCount(); i++) {
            if (contieneImagenes(elemento.getElement(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Aplica {@code transformacion} al rango [inicio, fin). Si el rango está
     * vacío se aplica a todo el documento.
     */
    public static void transformar(StyledDocument doc, int inicio, int fin, Transformacion transformacion) {
        if (inicio >= fin) {
            inicio = 0;
            fin = doc.getLength();
        }
        try {
            String original = doc.getText(inicio, fin - inicio);
            char anterior = inicio > 0 ? doc.getText(inicio - 1, 1).charAt(0) : '\n';
            String nuevo = transformacion.aplicar(original, anterior);

            // Solo se reescriben los tramos que cambian, y nunca cruzando el
            // límite de un tramo con formato distinto, para conservar el estilo.
            int i = 0;
            while (i < original.length()) {
                if (original.charAt(i) == nuevo.charAt(i)) {
                    i++;
                    continue;
                }
                int pos = inicio + i;
                Element tramo = doc.getCharacterElement(pos);
                int limite = Math.min(tramo.getEndOffset() - inicio, original.length());
                int j = i;
                while (j < limite && original.charAt(j) != nuevo.charAt(j)) {
                    j++;
                }
                AttributeSet formato = tramo.getAttributes().copyAttributes();
                doc.remove(pos, j - i);
                doc.insertString(pos, nuevo.substring(i, j), formato);
                i = j;
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException("Posición inválida al transformar", e);
        }
    }

    /**
     * Activa o desactiva el resaltado (color de fondo) en el rango indicado.
     * Si el primer carácter ya está resaltado con ese color, se quita; si no, se aplica.
     */
    public static void alternarResaltado(StyledDocument doc, int inicio, int fin, java.awt.Color color) {
        if (inicio >= fin) {
            return;
        }
        AttributeSet actual = doc.getCharacterElement(inicio).getAttributes();
        boolean yaResaltado = actual.isDefined(StyleConstants.Background)
                && color.equals(StyleConstants.getBackground(actual));
        if (!yaResaltado) {
            SimpleAttributeSet fondo = new SimpleAttributeSet();
            StyleConstants.setBackground(fondo, color);
            doc.setCharacterAttributes(inicio, fin - inicio, fondo, false);
            return;
        }
        // setCharacterAttributes no permite quitar un atributo, así que se
        // reemplaza el formato de cada tramo por una copia sin el fondo.
        int pos = inicio;
        while (pos < fin) {
            Element tramo = doc.getCharacterElement(pos);
            int finTramo = Math.min(tramo.getEndOffset(), fin);
            MutableAttributeSet sinFondo = new SimpleAttributeSet(tramo.getAttributes());
            sinFondo.removeAttribute(StyleConstants.Background);
            doc.setCharacterAttributes(pos, finTramo - pos, sinFondo, true);
            pos = finTramo;
        }
    }

    /** Cuenta las palabras, entendidas como grupos de caracteres separados por espacios o saltos de línea. */
    public static int contarPalabras(String texto) {
        int palabras = 0;
        boolean dentroDePalabra = false;
        for (int i = 0; i < texto.length(); i++) {
            boolean espacio = Character.isWhitespace(texto.charAt(i));
            if (!espacio && !dentroDePalabra) {
                palabras++;
            }
            dentroDePalabra = !espacio;
        }
        return palabras;
    }

    public static String textoCompleto(StyledDocument doc) {
        try {
            return doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }
}
