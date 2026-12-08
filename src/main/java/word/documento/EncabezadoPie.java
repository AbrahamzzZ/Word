package word.documento;

import javax.swing.text.Document;

/**
 * Encabezado y pie de página de un documento: un texto que se repite arriba
 * y abajo de cada hoja, y opcionalmente el número de página.
 * <p>
 * Como en Word, la primera hoja (una portada) y las hojas pares pueden
 * llevar otros textos. En la primera hoja distinta no va el número.
 * <p>
 * Se guarda como propiedad del documento ({@link #PROPIEDAD}), así viaja con
 * él al abrir, guardar e imprimir.
 *
 * @param encabezado texto arriba de cada hoja (vacío si no hay)
 * @param pie        texto abajo de cada hoja (vacío si no hay)
 * @param numeracion cómo se muestra el número de página en el pie
 * @param primera    textos de la primera hoja, o null si es como las demás
 * @param pares      textos de las hojas pares, o null si son como las demás
 */
public record EncabezadoPie(String encabezado, String pie, Numeracion numeracion, Textos primera, Textos pares) {

    /** Clave de la propiedad del documento. */
    public static final String PROPIEDAD = "word.encabezadoPie";

    /** Sin encabezado, sin pie y sin número. */
    public static final EncabezadoPie NINGUNO = new EncabezadoPie("", "", Numeracion.NINGUNA);

    /** Encabezado y pie de un grupo de hojas. */
    public record Textos(String encabezado, String pie) {
        public Textos {
            encabezado = encabezado == null ? "" : encabezado.strip();
            pie = pie == null ? "" : pie.strip();
        }
    }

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

    /** El mismo encabezado y pie en todas las hojas. */
    public EncabezadoPie(String encabezado, String pie, Numeracion numeracion) {
        this(encabezado, pie, numeracion, null, null);
    }

    /** {@code true} si no hay nada que mostrar. */
    public boolean vacio() {
        return encabezado.isEmpty() && pie.isEmpty() && numeracion == Numeracion.NINGUNA
                && primera == null && pares == null;
    }

    /** Encabezado y pie de la hoja {@code pagina} (desde 1). */
    public Textos textos(int pagina) {
        if (pagina == 1 && primera != null) {
            return primera;
        }
        if (pagina % 2 == 0 && pares != null) {
            return pares;
        }
        return new Textos(encabezado, pie);
    }

    /** El número de la hoja {@code pagina} tal como se muestra en el pie; vacío si esa hoja no lleva número. */
    public String numero(int pagina, int total) {
        return pagina == 1 && primera != null ? "" : numeracion.texto(pagina, total);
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
