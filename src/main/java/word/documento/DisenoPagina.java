package word.documento;

import javax.swing.text.Document;

/**
 * Tamaño de la hoja, orientación y márgenes de un documento, en puntos
 * (1/72 de pulgada, la unidad de Word).
 * <p>
 * Se guarda como propiedad del documento ({@link #PROPIEDAD}); sin ella el
 * documento usa {@link #PREDETERMINADO}: carta vertical con márgenes de 2,54 cm.
 *
 * @param ancho     ancho de la hoja (ya con la orientación aplicada)
 * @param alto      alto de la hoja
 * @param arriba    margen superior
 * @param abajo     margen inferior
 * @param izquierda margen izquierdo
 * @param derecha   margen derecho
 */
public record DisenoPagina(float ancho, float alto, float arriba, float abajo, float izquierda, float derecha) {

    public static final String PROPIEDAD = "word.disenoPagina";
    /** Puntos por centímetro. */
    public static final float CM = 72f / 2.54f;
    /** Lo mínimo que debe quedar para el texto, a lo ancho y a lo alto. */
    public static final float TEXTO_MINIMO = 72f;

    /** Tamaños de hoja comunes, en vertical. */
    public enum Tamanio {
        CARTA("Carta (21,6 × 27,9 cm)", 612f, 792f),
        A4("A4 (21 × 29,7 cm)", 595.3f, 841.9f),
        OFICIO("Oficio (21,6 × 33 cm)", 612f, 936f),
        LEGAL("Legal (21,6 × 35,6 cm)", 612f, 1008f);

        private final String descripcion;
        private final float ancho;
        private final float alto;

        Tamanio(String descripcion, float ancho, float alto) {
            this.descripcion = descripcion;
            this.ancho = ancho;
            this.alto = alto;
        }

        public float ancho() {
            return ancho;
        }

        public float alto() {
            return alto;
        }

        @Override
        public String toString() {
            return descripcion;
        }
    }

    public static final DisenoPagina PREDETERMINADO = new DisenoPagina(612f, 792f, 72f, 72f, 72f, 72f);

    public DisenoPagina {
        ancho = Math.max(2 * TEXTO_MINIMO, ancho);
        alto = Math.max(2 * TEXTO_MINIMO, alto);
        arriba = Math.max(0, arriba);
        abajo = Math.max(0, abajo);
        izquierda = Math.max(0, izquierda);
        derecha = Math.max(0, derecha);
        // Si los márgenes no dejan lugar para el texto, se achican en proporción.
        float sobraAncho = izquierda + derecha - (ancho - TEXTO_MINIMO);
        if (sobraAncho > 0) {
            float f = (ancho - TEXTO_MINIMO) / (izquierda + derecha);
            izquierda *= f;
            derecha *= f;
        }
        float sobraAlto = arriba + abajo - (alto - TEXTO_MINIMO);
        if (sobraAlto > 0) {
            float f = (alto - TEXTO_MINIMO) / (arriba + abajo);
            arriba *= f;
            abajo *= f;
        }
    }

    /** {@code true} si la hoja es más ancha que alta. */
    public boolean horizontal() {
        return ancho > alto;
    }

    /** El tamaño de hoja común que coincide con este (en cualquier orientación), o null si es otro. */
    public Tamanio tamanio() {
        float corto = Math.min(ancho, alto);
        float largo = Math.max(ancho, alto);
        for (Tamanio t : Tamanio.values()) {
            if (Math.abs(t.ancho - corto) < 2 && Math.abs(t.alto - largo) < 2) {
                return t;
            }
        }
        return null;
    }

    /** Ancho disponible para el texto. */
    public float anchoTexto() {
        return ancho - izquierda - derecha;
    }

    /** Igual, pero con otro tamaño de hoja y orientación (los márgenes no cambian). */
    public DisenoPagina con(Tamanio tamanio, boolean horizontal) {
        return horizontal
                ? new DisenoPagina(tamanio.alto, tamanio.ancho, arriba, abajo, izquierda, derecha)
                : new DisenoPagina(tamanio.ancho, tamanio.alto, arriba, abajo, izquierda, derecha);
    }

    /** El diseño de un documento; {@link #PREDETERMINADO} si no tiene uno propio. */
    public static DisenoPagina de(Document doc) {
        return doc.getProperty(PROPIEDAD) instanceof DisenoPagina d ? d : PREDETERMINADO;
    }

    /** Guarda este diseño en el documento (el predeterminado no se guarda). */
    public void aplicarA(Document doc) {
        doc.putProperty(PROPIEDAD, equals(PREDETERMINADO) ? null : this);
    }
}
