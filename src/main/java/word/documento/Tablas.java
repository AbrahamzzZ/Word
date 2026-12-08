package word.documento;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.DocumentFilter;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;

/**
 * Tablas, como en Word.
 * <p>
 * Cada fila de una tabla es un párrafo del documento con un único carácter
 * ({@link #CARACTER}) que lleva la fila entera como atributo ({@link Fila}):
 * sus celdas (cada una con su propio texto con formato), el ancho de las
 * columnas y si se dibujan los bordes. Las filas seguidas con el mismo
 * identificador de tabla forman una tabla. Así cada fila se reparte en las
 * páginas como un renglón más, se imprime, se deshace con Ctrl+Z y se borra
 * seleccionándola, sin que el resto del editor tenga que saber de tablas.
 * <p>
 * Los objetos {@link Fila} y {@link Celda} no se modifican nunca: cada cambio
 * reemplaza la fila por otra nueva (por eso se puede deshacer).
 */
public final class Tablas {

    /** Atributo de carácter con la {@link Fila}. */
    public static final String ATRIBUTO = "word.fila";
    /** Nombre del elemento: el editor lo dibuja con su propia vista. */
    public static final String ELEMENTO = "fila";
    /** El carácter que ocupa la fila en el texto ("objeto"; no se escribe con el teclado). */
    public static final char CARACTER = '￼';
    /** Espacio entre el borde de la celda y su texto, a los costados y arriba/abajo (píxeles). */
    public static final float RELLENO_HORIZONTAL = 7f;
    public static final float RELLENO_VERTICAL = 2f;
    /** Ancho mínimo de una columna (píxeles). */
    public static final float ANCHO_MINIMO = 24f;
    /** Cuántas filas y columnas se pueden pedir al insertar una tabla. */
    public static final int MAXIMO = 60;
    /** Letra base de los documentos (la del editor). */
    public static final String FUENTE = "Calibri";
    public static final int TAMANIO = 14;

    private Tablas() {
    }

    // =============================================================== modelo

    /** Cómo participa una celda en una combinación vertical (celdas unidas hacia abajo). */
    public enum Combinacion {
        NINGUNA,
        /** Primera celda de un grupo unido hacia abajo: tiene el texto. */
        INICIO,
        /** Sigue a la celda de arriba (no tiene texto propio ni borde superior). */
        CONTINUA
    }

    /**
     * Una celda.
     *
     * @param contenido texto con formato (no se modifica: para cambiarlo se crea otra celda)
     * @param fondo     color de sombreado, o null
     * @param columnas  cuántas columnas ocupa (más de una si está combinada a lo ancho)
     * @param vertical  si está unida con las de abajo
     */
    public record Celda(StyledDocument contenido, Color fondo, int columnas, Combinacion vertical) {

        public Celda {
            Objects.requireNonNull(contenido);
            columnas = Math.max(1, columnas);
            vertical = vertical == null ? Combinacion.NINGUNA : vertical;
        }

        public static Celda vacia() {
            return new Celda(contenidoNuevo(), null, 1, Combinacion.NINGUNA);
        }

        public static Celda conTexto(String texto) {
            DefaultStyledDocument doc = contenidoNuevo();
            try {
                doc.insertString(0, texto, null);
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
            return new Celda(doc, null, 1, Combinacion.NINGUNA);
        }

        public Celda conContenido(StyledDocument nuevo) {
            return new Celda(nuevo, fondo, columnas, vertical);
        }

        public Celda conFondo(Color nuevo) {
            return new Celda(contenido, nuevo, columnas, vertical);
        }

        public Celda conColumnas(int nuevas) {
            return new Celda(contenido, fondo, nuevas, vertical);
        }

        public Celda conVertical(Combinacion nueva) {
            return new Celda(contenido, fondo, columnas, nueva);
        }

        /** El texto de la celda, sin formato. */
        public String texto() {
            return textoDe(contenido);
        }

        public boolean estaVacia() {
            return texto().isBlank() && !tieneImagenes(contenido);
        }
    }

    /**
     * Una fila.
     *
     * @param tabla  identifica la tabla: las filas seguidas con el mismo número son una tabla
     * @param celdas las celdas, de izquierda a derecha
     * @param anchos ancho de cada columna de la tabla, en píxeles (iguales en todas sus filas)
     * @param bordes si se dibujan los bordes
     */
    public record Fila(long tabla, List<Celda> celdas, float[] anchos, boolean bordes) {

        public Fila {
            celdas = List.copyOf(celdas);
            anchos = anchos.clone();
        }

        @Override
        public float[] anchos() {
            return anchos.clone();
        }

        public int columnas() {
            return anchos.length;
        }

        /** Ancho total de la tabla. */
        public float ancho() {
            float total = 0;
            for (float a : anchos) {
                total += a;
            }
            return total;
        }

        /** Columna (desde 0) donde empieza la celda {@code indice}. */
        public int columnaDe(int indice) {
            int columna = 0;
            for (int i = 0; i < indice; i++) {
                columna += celdas.get(i).columnas();
            }
            return columna;
        }

        /** Índice de la celda que cubre la columna {@code columna}, o -1 si la fila no llega hasta ahí. */
        public int celdaEn(int columna) {
            int inicio = 0;
            for (int i = 0; i < celdas.size(); i++) {
                int fin = inicio + celdas.get(i).columnas();
                if (columna >= inicio && columna < fin) {
                    return i;
                }
                inicio = fin;
            }
            return -1;
        }

        /** Distancia desde el borde izquierdo de la tabla hasta el comienzo de la columna. */
        public float x(int columna) {
            float x = 0;
            for (int i = 0; i < Math.min(columna, anchos.length); i++) {
                x += anchos[i];
            }
            return x;
        }

        /** Ancho de la celda {@code indice} (la suma de las columnas que ocupa). */
        public float anchoDe(int indice) {
            int desde = columnaDe(indice);
            return x(Math.min(anchos.length, desde + celdas.get(indice).columnas())) - x(desde);
        }

        public Fila conCeldas(List<Celda> nuevas) {
            return new Fila(tabla, nuevas, anchos, bordes);
        }

        public Fila conCelda(int indice, Celda nueva) {
            List<Celda> lista = new ArrayList<>(celdas);
            lista.set(indice, nueva);
            return conCeldas(lista);
        }

        public Fila conAnchos(float[] nuevos) {
            return new Fila(tabla, celdas, nuevos, bordes);
        }

        public Fila conBordes(boolean nuevos) {
            return new Fila(tabla, celdas, anchos, nuevos);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Fila f && f.tabla == tabla && f.bordes == bordes && f.celdas.equals(celdas)
                    && Arrays.equals(f.anchos, anchos);
        }

        @Override
        public int hashCode() {
            return Objects.hash(tabla, celdas, bordes, Arrays.hashCode(anchos));
        }

        @Override
        public String toString() {
            List<String> textos = new ArrayList<>();
            for (Celda c : celdas) {
                textos.add(c.texto());
            }
            return "Fila" + textos;
        }
    }

    /** Un rectángulo de celdas de una tabla: filas (desde 0, dentro de la tabla) y columnas, inclusive. */
    public record Rango(int filaDesde, int filaHasta, int columnaDesde, int columnaHasta) {

        public Rango {
            if (filaHasta < filaDesde) {
                int f = filaDesde;
                filaDesde = filaHasta;
                filaHasta = f;
            }
            if (columnaHasta < columnaDesde) {
                int c = columnaDesde;
                columnaDesde = columnaHasta;
                columnaHasta = c;
            }
        }

        public boolean contiene(int fila, int columna) {
            return fila >= filaDesde && fila <= filaHasta && columna >= columnaDesde && columna <= columnaHasta;
        }

        public boolean variasCeldas() {
            return filaHasta > filaDesde || columnaHasta > columnaDesde;
        }
    }

    /** Una tabla nueva, con todas las columnas del mismo ancho. */
    public static List<Fila> nueva(int filas, int columnas, float anchoTotal) {
        filas = Math.max(1, Math.min(MAXIMO, filas));
        columnas = Math.max(1, Math.min(MAXIMO, columnas));
        float[] anchos = new float[columnas];
        Arrays.fill(anchos, Math.max(ANCHO_MINIMO, anchoTotal / columnas));
        long id = nuevoId();
        List<Fila> lista = new ArrayList<>();
        for (int f = 0; f < filas; f++) {
            List<Celda> celdas = new ArrayList<>();
            for (int c = 0; c < columnas; c++) {
                celdas.add(Celda.vacia());
            }
            lista.add(new Fila(id, celdas, anchos, true));
        }
        return lista;
    }

    /**
     * Un texto de celda vacío, con la letra base del documento (la que pone el
     * editor; si no, Swing usaría su letra de máquina de escribir).
     */
    public static DefaultStyledDocument contenidoNuevo() {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        javax.swing.text.Style base = doc.getStyle(StyleContext.DEFAULT_STYLE);
        StyleConstants.setFontFamily(base, FUENTE);
        StyleConstants.setFontSize(base, TAMANIO);
        return doc;
    }

    public static long nuevoId() {
        return ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
    }

    // ======================================================= en el documento

    /** La fila guardada en los atributos de un carácter, o null. */
    public static Fila fila(AttributeSet atributos) {
        return atributos != null && atributos.getAttribute(ATRIBUTO) instanceof Fila f ? f : null;
    }

    /** La fila del carácter en {@code posicion}, o null si ahí no hay una fila. */
    public static Fila filaEn(StyledDocument doc, int posicion) {
        if (posicion < 0 || posicion >= doc.getLength()) {
            return null;
        }
        return fila(doc.getCharacterElement(posicion).getAttributes());
    }

    /** Si el párrafo es una fila de tabla, la posición de su carácter; si no, -1. */
    public static int posicionDeFila(StyledDocument doc, Element parrafo) {
        int inicio = parrafo.getStartOffset();
        return filaEn(doc, inicio) != null ? inicio : -1;
    }

    /** La posición de la fila del párrafo donde está {@code posicion}, o -1 si no es una fila. */
    public static int filaDelParrafo(StyledDocument doc, int posicion) {
        return posicionDeFila(doc, doc.getParagraphElement(Math.max(0, Math.min(posicion, doc.getLength()))));
    }

    /** Atributos del carácter de una fila. */
    public static SimpleAttributeSet atributos(Fila fila) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        a.addAttribute(AbstractDocument.ElementNameAttribute, ELEMENTO);
        a.addAttribute(ATRIBUTO, fila);
        return a;
    }

    /** {@code true} si el documento tiene alguna tabla. */
    public static boolean contiene(StyledDocument doc) {
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            if (posicionDeFila(doc, raiz.getElement(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Posiciones de todas las filas de la tabla que tiene una fila en {@code posicionFila}, de arriba abajo. */
    public static List<Integer> filasDeTabla(StyledDocument doc, int posicionFila) {
        Fila fila = filaEn(doc, posicionFila);
        List<Integer> posiciones = new ArrayList<>();
        if (fila == null) {
            return posiciones;
        }
        Element raiz = doc.getDefaultRootElement();
        int indice = raiz.getElementIndex(posicionFila);
        int primero = indice;
        while (primero > 0 && mismaTabla(doc, raiz.getElement(primero - 1), fila.tabla())) {
            primero--;
        }
        for (int i = primero; i < raiz.getElementCount() && mismaTabla(doc, raiz.getElement(i), fila.tabla()); i++) {
            posiciones.add(raiz.getElement(i).getStartOffset());
        }
        return posiciones;
    }

    private static boolean mismaTabla(StyledDocument doc, Element parrafo, long tabla) {
        int pos = posicionDeFila(doc, parrafo);
        return pos >= 0 && filaEn(doc, pos).tabla() == tabla;
    }

    /** Las filas (en orden) de la tabla. */
    public static List<Fila> filas(StyledDocument doc, List<Integer> posiciones) {
        List<Fila> filas = new ArrayList<>();
        for (int p : posiciones) {
            filas.add(filaEn(doc, p));
        }
        return filas;
    }

    /** La fila que sigue a la de {@code posicionFila} en la misma tabla, o null. */
    public static Fila siguiente(StyledDocument doc, int posicionFila) {
        Fila fila = filaEn(doc, posicionFila);
        Element parrafo = doc.getParagraphElement(posicionFila);
        if (fila == null || parrafo.getEndOffset() >= doc.getLength()) {
            return null;
        }
        Fila otra = filaEn(doc, parrafo.getEndOffset());
        return otra != null && otra.tabla() == fila.tabla() ? otra : null;
    }

    /** Formato de párrafo de una fila: sin espacios antes ni después ni sangrías propias. */
    private static SimpleAttributeSet formatoDeParrafo(StyledDocument doc, int alineacion) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setAlignment(a, alineacion);
        StyleConstants.setSpaceAbove(a, 0f);
        StyleConstants.setSpaceBelow(a, 0f);
        if (doc.getStyle(StyleContext.DEFAULT_STYLE) != null) {
            a.setResolveParent(doc.getStyle(StyleContext.DEFAULT_STYLE));
        }
        return a;
    }

    /**
     * Inserta una tabla en {@code posicion}. Si la posición está en medio de un
     * párrafo, lo corta; la tabla siempre queda seguida de un párrafo de texto.
     *
     * @return la posición de su primera fila
     */
    public static int insertar(StyledDocument doc, int posicion, List<Fila> filas) throws BadLocationException {
        Element parrafo = doc.getParagraphElement(posicion);
        int inicio = posicion;
        if (posicion > parrafo.getStartOffset()) {
            doc.insertString(posicion, "\n", null);
            inicio++;
        } else if (posicionDeFila(doc, parrafo) >= 0) {
            // Justo antes de otra tabla: un párrafo en medio para que no se junten.
            doc.insertString(inicio, "\n", null);
            doc.setParagraphAttributes(inicio, 0, formatoDeParrafo(doc, StyleConstants.ALIGN_LEFT), true);
        }
        int alineacion = StyleConstants.ALIGN_LEFT;
        int pos = inicio;
        for (Fila fila : filas) {
            insertarFilaEn(doc, pos, fila, alineacion);
            pos += 2;
        }
        // Siempre queda un párrafo de texto después de la tabla.
        if (posicionDeFila(doc, doc.getParagraphElement(pos)) >= 0) {
            doc.insertString(pos, "\n", null);
            doc.setParagraphAttributes(pos, 0, formatoDeParrafo(doc, StyleConstants.ALIGN_LEFT), true);
        }
        return inicio;
    }

    /** Inserta una fila al comienzo del párrafo que empieza en {@code inicioParrafo}. */
    private static void insertarFilaEn(StyledDocument doc, int inicioParrafo, Fila fila, int alineacion)
            throws BadLocationException {
        doc.insertString(inicioParrafo, String.valueOf(CARACTER), atributos(fila));
        doc.insertString(inicioParrafo + 1, "\n", null);
        doc.setCharacterAttributes(inicioParrafo, 1, atributos(fila), true);
        doc.setParagraphAttributes(inicioParrafo, 0, formatoDeParrafo(doc, alineacion), true);
    }

    /** Cambia la fila que está en {@code posicion}. */
    public static void reemplazar(StyledDocument doc, int posicion, Fila nueva) {
        if (!nueva.equals(filaEn(doc, posicion))) {
            doc.setCharacterAttributes(posicion, 1, atributos(nueva), true);
        }
    }

    /** Cambia el contenido de una celda. */
    public static void reemplazarCelda(StyledDocument doc, int posicionFila, int indice, StyledDocument contenido) {
        Fila fila = filaEn(doc, posicionFila);
        reemplazar(doc, posicionFila, fila.conCelda(indice, fila.celdas().get(indice).conContenido(contenido)));
    }

    // ============================================================ filas

    /**
     * Agrega una fila vacía arriba o abajo de la fila en {@code posicionFila}.
     *
     * @return la posición de la fila nueva
     */
    public static int insertarFila(StyledDocument doc, int posicionFila, boolean abajo) throws BadLocationException {
        Fila modelo = filaEn(doc, posicionFila);
        List<Celda> celdas = new ArrayList<>();
        for (Celda c : modelo.celdas()) {
            celdas.add(new Celda(contenidoNuevo(), c.fondo(), c.columnas(), Combinacion.NINGUNA));
        }
        Fila nueva = modelo.conCeldas(celdas);
        int alineacion = StyleConstants.getAlignment(doc.getParagraphElement(posicionFila).getAttributes());
        int destino = abajo ? posicionFila + 2 : posicionFila;
        if (destino > doc.getLength()) {
            // La fila es el último párrafo del documento: se agrega un párrafo al final para la nueva.
            doc.insertString(doc.getLength(), "\n", null);
        }
        insertarFilaEn(doc, destino, nueva, alineacion);
        normalizar(doc, destino);
        return destino;
    }

    /** Borra las filas (posiciones de filas de una misma tabla). */
    public static void eliminarFilas(StyledDocument doc, List<Integer> posiciones) throws BadLocationException {
        sinProteccion++;
        try {
            eliminar(doc, posiciones);
        } finally {
            sinProteccion--;
        }
    }

    private static void eliminar(StyledDocument doc, List<Integer> posiciones) throws BadLocationException {
        List<Integer> orden = new ArrayList<>(posiciones);
        orden.sort(null);
        int vecina = -1;
        for (int i = orden.size() - 1; i >= 0; i--) {
            int pos = orden.get(i);
            Element parrafo = doc.getParagraphElement(pos);
            if (parrafo.getEndOffset() > doc.getLength()) {
                // Último párrafo: se borra junto con el salto de línea anterior.
                if (pos > 0) {
                    doc.remove(pos - 1, 2);
                } else {
                    doc.remove(pos, 1);
                }
            } else {
                doc.remove(pos, 2);
            }
            vecina = pos;
        }
        // Las celdas unidas que quedaron sin su comienzo se separan.
        if (vecina >= 0) {
            for (int p : new int[] {vecina, vecina - 2}) {
                if (filaEn(doc, p) != null) {
                    normalizar(doc, p);
                }
            }
        }
    }

    /** Borra la tabla entera. @return dónde estaba */
    public static int eliminarTabla(StyledDocument doc, int posicionFila) throws BadLocationException {
        List<Integer> filas = filasDeTabla(doc, posicionFila);
        int inicio = filas.get(0);
        eliminarFilas(doc, filas);
        return Math.min(inicio, doc.getLength());
    }

    // ========================================================== columnas

    /** Agrega una columna vacía a la izquierda o a la derecha de la columna {@code columna}. */
    public static void insertarColumna(StyledDocument doc, int posicionFila, int columna, boolean derecha) {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        List<Fila> filas = filas(doc, posiciones);
        float[] anchos = filas.get(0).anchos();
        int borde = derecha ? columna + 1 : columna; // la columna nueva empieza en este borde
        float total = filas.get(0).ancho();
        float[] nuevos = new float[anchos.length + 1];
        for (int i = 0, j = 0; i < nuevos.length; i++) {
            nuevos[i] = i == borde ? anchos[Math.min(columna, anchos.length - 1)] : anchos[j++];
        }
        // La tabla mantiene su ancho: las columnas se angostan un poco.
        escalar(nuevos, total);
        for (int f = 0; f < filas.size(); f++) {
            Fila fila = filas.get(f);
            List<Celda> celdas = new ArrayList<>(fila.celdas());
            int inicio = 0;
            boolean hecho = false;
            for (int i = 0; i < celdas.size() && !hecho; i++) {
                Celda c = celdas.get(i);
                int fin = inicio + c.columnas();
                if (borde > inicio && borde < fin) {
                    celdas.set(i, c.conColumnas(c.columnas() + 1)); // el borde cae dentro de una celda unida
                    hecho = true;
                } else if (borde == inicio) {
                    celdas.add(i, new Celda(contenidoNuevo(), c.fondo(), 1, Combinacion.NINGUNA));
                    hecho = true;
                }
                inicio = fin;
            }
            if (!hecho) {
                Celda ultima = celdas.isEmpty() ? null : celdas.get(celdas.size() - 1);
                celdas.add(new Celda(contenidoNuevo(), ultima == null ? null : ultima.fondo(), 1,
                        Combinacion.NINGUNA));
            }
            reemplazar(doc, posiciones.get(f), new Fila(fila.tabla(), celdas, nuevos, fila.bordes()));
        }
        normalizar(doc, posicionFila);
    }

    /** Borra las columnas {@code desde}..{@code hasta}; si no queda ninguna, borra la tabla. */
    public static void eliminarColumnas(StyledDocument doc, int posicionFila, int desde, int hasta)
            throws BadLocationException {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        List<Fila> filas = filas(doc, posiciones);
        float[] anchos = filas.get(0).anchos();
        desde = Math.max(0, desde);
        hasta = Math.min(anchos.length - 1, hasta);
        int quitadas = hasta - desde + 1;
        if (quitadas >= anchos.length) {
            eliminarTabla(doc, posicionFila);
            return;
        }
        float[] nuevos = new float[anchos.length - quitadas];
        for (int i = 0, j = 0; i < anchos.length; i++) {
            if (i < desde || i > hasta) {
                nuevos[j++] = anchos[i];
            }
        }
        for (int f = 0; f < filas.size(); f++) {
            Fila fila = filas.get(f);
            List<Celda> celdas = new ArrayList<>();
            int inicio = 0;
            for (Celda c : fila.celdas()) {
                int fin = inicio + c.columnas();
                int tapadas = Math.max(0, Math.min(fin, hasta + 1) - Math.max(inicio, desde));
                if (tapadas < c.columnas()) {
                    celdas.add(c.conColumnas(c.columnas() - tapadas));
                }
                inicio = fin;
            }
            if (celdas.isEmpty()) {
                celdas.add(Celda.vacia());
            }
            reemplazar(doc, posiciones.get(f), new Fila(fila.tabla(), celdas, nuevos, fila.bordes()));
        }
        normalizar(doc, posicionFila);
    }

    /** Cambia el ancho de las columnas (por ejemplo, al arrastrar un borde). */
    public static void cambiarAnchos(StyledDocument doc, int posicionFila, float[] anchos) {
        float[] limpios = anchos.clone();
        for (int i = 0; i < limpios.length; i++) {
            limpios[i] = Math.max(ANCHO_MINIMO, limpios[i]);
        }
        for (int p : filasDeTabla(doc, posicionFila)) {
            reemplazar(doc, p, filaEn(doc, p).conAnchos(limpios));
        }
    }

    /** Todas las columnas del mismo ancho, ocupando {@code anchoTotal}. */
    public static void distribuirColumnas(StyledDocument doc, int posicionFila, float anchoTotal) {
        Fila fila = filaEn(doc, posicionFila);
        float[] anchos = new float[fila.columnas()];
        Arrays.fill(anchos, anchoTotal / anchos.length);
        cambiarAnchos(doc, posicionFila, anchos);
    }

    private static void escalar(float[] anchos, float total) {
        float suma = 0;
        for (float a : anchos) {
            suma += a;
        }
        if (suma <= 0) {
            return;
        }
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = Math.max(ANCHO_MINIMO, anchos[i] * total / suma);
        }
    }

    // ===================================================== formato de celdas

    /** Pone (o quita, con null) el color de fondo de las celdas del rango. */
    public static void sombrear(StyledDocument doc, int posicionFila, Rango rango, Color color) {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        for (int f = rango.filaDesde(); f <= Math.min(rango.filaHasta(), posiciones.size() - 1); f++) {
            Fila fila = filaEn(doc, posiciones.get(f));
            List<Celda> celdas = new ArrayList<>(fila.celdas());
            for (int i = 0; i < celdas.size(); i++) {
                int inicio = fila.columnaDe(i);
                int fin = inicio + celdas.get(i).columnas() - 1;
                if (fin >= rango.columnaDesde() && inicio <= rango.columnaHasta()) {
                    celdas.set(i, celdas.get(i).conFondo(color));
                }
            }
            reemplazar(doc, posiciones.get(f), fila.conCeldas(celdas));
        }
    }

    /** Borra el texto de las celdas del rango (las celdas quedan). */
    public static void vaciar(StyledDocument doc, int posicionFila, Rango rango) {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        for (int f = rango.filaDesde(); f <= Math.min(rango.filaHasta(), posiciones.size() - 1); f++) {
            Fila fila = filaEn(doc, posiciones.get(f));
            List<Celda> celdas = new ArrayList<>(fila.celdas());
            for (int i = 0; i < celdas.size(); i++) {
                int inicio = fila.columnaDe(i);
                if (rango.contiene(f, inicio) && !celdas.get(i).estaVacia()) {
                    celdas.set(i, celdas.get(i).conContenido(contenidoNuevo()));
                }
            }
            reemplazar(doc, posiciones.get(f), fila.conCeldas(celdas));
        }
    }

    /** Muestra u oculta los bordes de la tabla. */
    public static void ponerBordes(StyledDocument doc, int posicionFila, boolean bordes) {
        for (int p : filasDeTabla(doc, posicionFila)) {
            reemplazar(doc, p, filaEn(doc, p).conBordes(bordes));
        }
    }

    // ========================================================= combinar

    /**
     * Agranda el rango para que no corte ninguna celda combinada (a lo ancho o
     * hacia abajo), como hace Word al seleccionar.
     */
    public static Rango ajustar(List<Fila> filas, Rango rango) {
        int f0 = Math.max(0, rango.filaDesde());
        int f1 = Math.min(filas.size() - 1, rango.filaHasta());
        int c0 = rango.columnaDesde();
        int c1 = rango.columnaHasta();
        boolean cambio = true;
        while (cambio) {
            cambio = false;
            for (int f = f0; f <= f1; f++) {
                Fila fila = filas.get(f);
                for (int i = 0; i < fila.celdas().size(); i++) {
                    int inicio = fila.columnaDe(i);
                    int fin = inicio + fila.celdas().get(i).columnas() - 1;
                    if (fin < c0 || inicio > c1) {
                        continue;
                    }
                    if (inicio < c0) {
                        c0 = inicio;
                        cambio = true;
                    }
                    if (fin > c1) {
                        c1 = fin;
                        cambio = true;
                    }
                    Combinacion v = fila.celdas().get(i).vertical();
                    if (v == Combinacion.CONTINUA && f == f0 && f0 > 0) {
                        f0--;
                        cambio = true;
                    }
                    if (v != Combinacion.NINGUNA && f == f1 && f1 < filas.size() - 1
                            && continuaAbajo(filas.get(f1 + 1), inicio)) {
                        f1++;
                        cambio = true;
                    }
                }
            }
        }
        return new Rango(f0, f1, c0, c1);
    }

    private static boolean continuaAbajo(Fila siguiente, int columna) {
        int i = siguiente.celdaEn(columna);
        return i >= 0 && siguiente.columnaDe(i) == columna
                && siguiente.celdas().get(i).vertical() == Combinacion.CONTINUA;
    }

    /**
     * Une las celdas del rango en una sola; su texto queda junto en la celda
     * nueva, un párrafo debajo del otro.
     *
     * @return el rango combinado (ajustado a las celdas que ya estaban unidas)
     */
    public static Rango combinar(StyledDocument doc, int posicionFila, Rango pedido) {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        List<Fila> filas = filas(doc, posiciones);
        Rango rango = ajustar(filas, pedido);
        if (!rango.variasCeldas()) {
            return rango;
        }
        int ancho = rango.columnaHasta() - rango.columnaDesde() + 1;
        List<StyledDocument> textos = new ArrayList<>();
        Color fondo = null;
        boolean primero = true;
        for (int f = rango.filaDesde(); f <= rango.filaHasta(); f++) {
            Fila fila = filas.get(f);
            for (int i = 0; i < fila.celdas().size(); i++) {
                int inicio = fila.columnaDe(i);
                if (inicio >= rango.columnaDesde() && inicio <= rango.columnaHasta()) {
                    Celda c = fila.celdas().get(i);
                    if (primero) {
                        fondo = c.fondo();
                        primero = false;
                    }
                    if (!c.estaVacia()) {
                        textos.add(c.contenido());
                    }
                }
            }
        }
        StyledDocument unido = unir(textos);
        for (int f = rango.filaDesde(); f <= rango.filaHasta(); f++) {
            Fila fila = filas.get(f);
            List<Celda> celdas = new ArrayList<>();
            boolean puesta = false;
            for (int i = 0; i < fila.celdas().size(); i++) {
                int inicio = fila.columnaDe(i);
                if (inicio >= rango.columnaDesde() && inicio <= rango.columnaHasta()) {
                    if (!puesta) {
                        boolean arriba = f == rango.filaDesde();
                        Combinacion v = rango.filaHasta() == rango.filaDesde() ? Combinacion.NINGUNA
                                : arriba ? Combinacion.INICIO : Combinacion.CONTINUA;
                        celdas.add(new Celda(arriba ? unido : contenidoNuevo(), fondo, ancho, v));
                        puesta = true;
                    }
                } else {
                    celdas.add(fila.celdas().get(i));
                }
            }
            reemplazar(doc, posiciones.get(f), fila.conCeldas(celdas));
        }
        return rango;
    }

    /**
     * Separa la celda: si estaba unida hacia abajo, cada fila vuelve a tener su
     * celda; si estaba unida a lo ancho, se divide en una celda por columna.
     */
    public static void dividir(StyledDocument doc, int posicionFila, int indiceCelda) {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        int numeroFila = posiciones.indexOf(posicionFila);
        Fila fila = filaEn(doc, posicionFila);
        Celda celda = fila.celdas().get(indiceCelda);
        int columna = fila.columnaDe(indiceCelda);
        if (celda.vertical() == Combinacion.CONTINUA) {
            // Se divide desde la celda de arriba del grupo.
            for (int f = numeroFila - 1; f >= 0; f--) {
                Fila arriba = filaEn(doc, posiciones.get(f));
                int i = arriba.celdaEn(columna);
                if (i >= 0 && arriba.celdas().get(i).vertical() == Combinacion.INICIO) {
                    dividir(doc, posiciones.get(f), i);
                    return;
                }
            }
        }
        if (celda.vertical() == Combinacion.INICIO) {
            for (int f = numeroFila; f < posiciones.size(); f++) {
                Fila otra = filaEn(doc, posiciones.get(f));
                int i = otra.celdaEn(columna);
                if (i < 0 || (f > numeroFila && otra.celdas().get(i).vertical() != Combinacion.CONTINUA)) {
                    break;
                }
                reemplazar(doc, posiciones.get(f),
                        otra.conCelda(i, otra.celdas().get(i).conVertical(Combinacion.NINGUNA)));
            }
            return;
        }
        if (celda.columnas() > 1) {
            List<Celda> celdas = new ArrayList<>(fila.celdas());
            celdas.set(indiceCelda, celda.conColumnas(1));
            for (int k = 1; k < celda.columnas(); k++) {
                celdas.add(indiceCelda + k, new Celda(contenidoNuevo(), celda.fondo(), 1,
                        Combinacion.NINGUNA));
            }
            reemplazar(doc, posicionFila, fila.conCeldas(celdas));
        }
    }

    /**
     * Arregla las celdas unidas hacia abajo que quedaron sueltas (por borrar o
     * agregar filas): una celda "continúa" sin una celda unida arriba vuelve a
     * ser una celda normal, y un "comienzo" sin continuación también.
     */
    public static void normalizar(StyledDocument doc, int posicionFila) {
        List<Integer> posiciones = filasDeTabla(doc, posicionFila);
        Fila anterior = null;
        for (int f = 0; f < posiciones.size(); f++) {
            Fila fila = filaEn(doc, posiciones.get(f));
            Fila siguiente = f + 1 < posiciones.size() ? filaEn(doc, posiciones.get(f + 1)) : null;
            List<Celda> celdas = new ArrayList<>(fila.celdas());
            for (int i = 0; i < celdas.size(); i++) {
                Celda c = celdas.get(i);
                int columna = fila.columnaDe(i);
                if (c.vertical() == Combinacion.CONTINUA && !unidaArriba(anterior, columna, c.columnas())) {
                    celdas.set(i, c = c.conVertical(Combinacion.NINGUNA));
                }
                if (c.vertical() == Combinacion.INICIO && (siguiente == null || !continuaAbajo(siguiente, columna))) {
                    celdas.set(i, c.conVertical(Combinacion.NINGUNA));
                }
            }
            Fila arreglada = fila.conCeldas(celdas);
            reemplazar(doc, posiciones.get(f), arreglada);
            anterior = arreglada;
        }
    }

    private static boolean unidaArriba(Fila anterior, int columna, int columnas) {
        if (anterior == null) {
            return false;
        }
        int i = anterior.celdaEn(columna);
        if (i < 0 || anterior.columnaDe(i) != columna || anterior.celdas().get(i).columnas() != columnas) {
            return false;
        }
        return anterior.celdas().get(i).vertical() != Combinacion.NINGUNA;
    }

    // ======================================================== contenidos

    /** Copia un documento con su formato (para editar una celda sin tocar la original). */
    public static DefaultStyledDocument copia(StyledDocument origen) {
        DefaultStyledDocument copia = contenidoNuevo();
        try {
            agregar(copia, origen, false);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        return copia;
    }

    /** Une varios textos en uno, un párrafo debajo del otro. */
    public static DefaultStyledDocument unir(List<StyledDocument> textos) {
        DefaultStyledDocument unido = contenidoNuevo();
        try {
            for (int i = 0; i < textos.size(); i++) {
                agregar(unido, textos.get(i), i > 0);
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        return unido;
    }

    /** Agrega el contenido de {@code origen} al final de {@code destino} (en un párrafo nuevo si se pide). */
    private static void agregar(DefaultStyledDocument destino, StyledDocument origen, boolean parrafoNuevo)
            throws BadLocationException {
        if (parrafoNuevo) {
            destino.insertString(destino.getLength(), "\n", null);
        }
        Element raiz = origen.getDefaultRootElement();
        for (int p = 0; p < raiz.getElementCount(); p++) {
            Element parrafo = raiz.getElement(p);
            int inicioParrafo = destino.getLength();
            for (int j = 0; j < parrafo.getElementCount(); j++) {
                Element tramo = parrafo.getElement(j);
                int fin = Math.min(tramo.getEndOffset(), origen.getLength());
                if (fin <= tramo.getStartOffset()) {
                    continue;
                }
                String texto = origen.getText(tramo.getStartOffset(), fin - tramo.getStartOffset());
                destino.insertString(destino.getLength(), texto, new SimpleAttributeSet(tramo.getAttributes()));
            }
            SimpleAttributeSet formato = new SimpleAttributeSet(parrafo.getAttributes());
            formato.removeAttribute(StyleConstants.ResolveAttribute);
            formato.setResolveParent(destino.getStyle(StyleContext.DEFAULT_STYLE));
            destino.setParagraphAttributes(inicioParrafo, 0, formato, true);
        }
    }

    /** El texto de un documento, sin el salto de línea final. */
    public static String textoDe(StyledDocument doc) {
        try {
            return doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean tieneImagenes(StyledDocument doc) {
        return EdicionTexto.contieneImagenes(doc);
    }

    /** Una fila como texto plano: las celdas separadas por tabulaciones. */
    public static String comoTexto(Fila fila) {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < fila.celdas().size(); i++) {
            if (i > 0) {
                texto.append('\t');
            }
            Celda c = fila.celdas().get(i);
            if (c.vertical() != Combinacion.CONTINUA) {
                texto.append(c.texto().replace('\n', ' ').replace('\t', ' '));
            }
        }
        return texto.toString();
    }

    /** El texto del documento con cada fila escrita como texto (celdas separadas por tabulaciones). */
    public static String textoPlano(StyledDocument doc) {
        String texto = textoDe(doc);
        if (texto.indexOf(CARACTER) < 0) {
            return texto;
        }
        StringBuilder resultado = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            Fila fila = c == CARACTER ? filaEn(doc, i) : null;
            resultado.append(fila != null ? comoTexto(fila) : String.valueOf(c));
        }
        return resultado.toString();
    }

    /** Una copia del documento con las tablas convertidas en texto (para los formatos que no tienen tablas). */
    public static DefaultStyledDocument conTablasComoTexto(StyledDocument doc) throws BadLocationException {
        DefaultStyledDocument copia = copia(doc);
        String texto = textoDe(copia);
        for (int i = texto.length() - 1; i >= 0; i--) {
            Fila fila = texto.charAt(i) == CARACTER ? filaEn(copia, i) : null;
            if (fila != null) {
                copia.remove(i, 1);
                copia.insertString(i, comoTexto(fila), null);
            }
        }
        return copia;
    }

    // ========================================================= protección

    /** Mientras es mayor que cero, las operaciones de esta clase pasan sin revisar. */
    private static int sinProteccion;

    /**
     * Evita que el texto se mezcle con las filas: una fila tiene que quedar
     * sola en su párrafo. Se ignoran las ediciones que pondrían texto al lado
     * de una fila (escribir sobre ella, unir un párrafo con ella) y el
     * carácter de fila pegado como texto. Las filas se agregan solo con su
     * atributo, desde esta clase.
     * <p>
     * Lo que la tabla hace por su cuenta (borrar filas) pasa sin revisar.
     */
    public static final class Proteccion extends DocumentFilter {

        @Override
        public void insertString(FilterBypass fb, int offset, String texto, AttributeSet atributos)
                throws BadLocationException {
            if (fila(atributos) != null || sinProteccion > 0) {
                fb.insertString(offset, texto, atributos);
                return;
            }
            String limpio = texto.replace(String.valueOf(CARACTER), "");
            if (!limpio.isEmpty() && valido((StyledDocument) fb.getDocument(), offset, offset, limpio)) {
                fb.insertString(offset, limpio, atributos);
            }
        }

        @Override
        public void remove(FilterBypass fb, int offset, int largo) throws BadLocationException {
            StyledDocument doc = (StyledDocument) fb.getDocument();
            if (sinProteccion > 0 || valido(doc, offset, offset + largo, "")) {
                fb.remove(offset, largo);
            }
        }

        @Override
        public void replace(FilterBypass fb, int offset, int largo, String texto, AttributeSet atributos)
                throws BadLocationException {
            StyledDocument doc = (StyledDocument) fb.getDocument();
            if (fila(atributos) != null || sinProteccion > 0) {
                fb.replace(offset, largo, texto, atributos);
                return;
            }
            String limpio = texto == null ? "" : texto.replace(String.valueOf(CARACTER), "");
            if (largo == 0 && limpio.isEmpty()) {
                return;
            }
            if (valido(doc, offset, offset + largo, limpio)) {
                fb.replace(offset, largo, limpio, atributos);
            }
        }
    }

    /**
     * Si al reemplazar [desde, hasta) por {@code texto} cada fila sigue sola en
     * su párrafo. Solo cambian los párrafos de los extremos: el comienzo del
     * primero se junta con la primera línea del texto, y la última línea con
     * el final del último.
     */
    static boolean valido(StyledDocument doc, int desde, int hasta, String texto) throws BadLocationException {
        Element primero = doc.getParagraphElement(desde);
        Element ultimo = doc.getParagraphElement(hasta);
        int fila = posicionDeFila(doc, primero);
        if (fila >= 0 && hasta > desde) {
            boolean quitaSalto = hasta >= primero.getEndOffset();
            if (desde > fila && quitaSalto) {
                return false; // se uniría el párrafo siguiente con la fila
            }
            if (desde == fila && !quitaSalto) {
                return false; // se borraría la fila pero no su párrafo (Retroceso o Supr sobre ella)
            }
        }
        String antes = doc.getText(primero.getStartOffset(), desde - primero.getStartOffset());
        int finUltimo = Math.min(ultimo.getEndOffset(), doc.getLength());
        String despues = hasta >= finUltimo ? "" : doc.getText(hasta, finUltimo - hasta);
        if (despues.endsWith("\n")) {
            despues = despues.substring(0, despues.length() - 1);
        }
        int salto = texto.indexOf('\n');
        if (salto < 0) {
            return sinMezcla(doc, primero.getStartOffset(), antes + texto + despues, antes.length(),
                    hasta, texto.length());
        }
        String primeraLinea = texto.substring(0, salto);
        String ultimaLinea = texto.substring(texto.lastIndexOf('\n') + 1);
        return sinMezcla(doc, primero.getStartOffset(), antes + primeraLinea, antes.length(), hasta,
                primeraLinea.length())
                && sinMezcla(doc, hasta - ultimaLinea.length(), ultimaLinea + despues, ultimaLinea.length(),
                hasta, 0);
    }

    /**
     * Un párrafo resultante es válido si no tiene filas, o si tiene solo una
     * fila y nada más. Las filas se reconocen en el documento: en la parte
     * {@code [0, largoAntes)} (que viene de {@code inicioAntes}) y después de
     * {@code largoAntes + largoNuevo} (que viene de {@code hasta}).
     */
    private static boolean sinMezcla(StyledDocument doc, int inicioAntes, String parrafo, int largoAntes,
                                     int hasta, int largoNuevo) {
        int filas = 0;
        for (int i = 0; i < parrafo.length(); i++) {
            if (parrafo.charAt(i) != CARACTER) {
                continue;
            }
            int enDocumento;
            if (i < largoAntes) {
                enDocumento = inicioAntes + i;
            } else if (i >= largoAntes + largoNuevo) {
                enDocumento = hasta + (i - largoAntes - largoNuevo);
            } else {
                continue;
            }
            if (filaEn(doc, enDocumento) != null) {
                filas++;
            }
        }
        return filas == 0 || (filas == 1 && parrafo.length() == 1);
    }
}
