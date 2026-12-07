package word.documento;

import javax.swing.text.Document;

/**
 * Encabezado y pie de página de un documento: un texto que se repite arriba
 * y abajo de cada hoja, y opcionalmente el número de página.
 * <p>
 * Se guarda como propiedad del documento ({@link #PROPIEDAD}), así viaja con
 * él al abrir, guardar e imprimir.
 *
 * @param encabezado texto arriba de cada hoja (vacío si no hay)
 * @param pie        texto abajo de cada hoja (vacío si no hay)
 * @param numeracion cómo se muestra el número de página en el pie
 */
public record EncabezadoPie(String encabezado, String pie, Numeracion numeracion) {

    /** Clave de la propiedad del documento. */
    public static final String PROPIEDAD = "word.encabezadoPie";

    /** Sin encabezado, sin pie y sin número. */
    public static final EncabezadoPie NINGUNO = new EncabezadoPie("", "", Numeracion.NINGUNA);

    /** Formatos del número de página. */
    public enum Numeracion {
        NINGUNA("Sin número"),
        NUMERO("1, 2, 3..."),
        PAGINA("Página 1"),
        PAGINA_DE_TOTAL("Página 1 de 5");

        private final String descripcion;

        Numeracion(String descripcion) {
            this.descripcion = descripcion;
        }

        /** Texto del número para la página {@code pagina} (desde 1) de {@code total}; vacío si es NINGUNA. */
        public String texto(int pagina, int total) {
            return switch (this) {
                case NINGUNA -> "";
                case NUMERO -> String.valueOf(pagina);
                case PAGINA -> "Página " + pagina;
                case PAGINA_DE_TOTAL -> "Página " + pagina + " de " + total;
            };
        }

        @Override
        public String toString() {
            return descripcion;
        }
    }

    public EncabezadoPie {
        encabezado = encabezado == null ? "" : encabezado.strip();
        pie = pie == null ? "" : pie.strip();
        numeracion = numeracion == null ? Numeracion.NINGUNA : numeracion;
    }

    /** {@code true} si no hay nada que mostrar. */
    public boolean vacio() {
        return encabezado.isEmpty() && pie.isEmpty() && numeracion == Numeracion.NINGUNA;
    }

    /** Encabezado y pie de un documento; {@link #NINGUNO} si no tiene. */
    public static EncabezadoPie de(Document doc) {
        return doc.getProperty(PROPIEDAD) instanceof EncabezadoPie e ? e : NINGUNO;
    }

    /** Guarda este encabezado y pie en el documento (o lo quita si está vacío). */
    public void aplicarA(Document doc) {
        doc.putProperty(PROPIEDAD, vacio() ? null : this);
    }
}
