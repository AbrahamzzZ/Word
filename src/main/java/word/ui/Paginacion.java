package word.ui;

/**
 * Medidas de las páginas en píxeles de pantalla (ya con el zoom aplicado).
 * <p>
 * El texto se acomoda como si fuera una sola columna larga dividida en
 * tramos de {@code altoContenido}, separados por {@code separacion}: el
 * margen inferior de una página, el espacio gris entre hojas y el margen
 * superior de la siguiente.
 *
 * @param altoContenido alto del área de texto de cada página (sin márgenes)
 * @param separacion    distancia entre el final del texto de una página y
 *                      el comienzo del texto de la siguiente
 */
record Paginacion(int altoContenido, int separacion) {

    /** Clave con la que se guarda en el editor (client property) para que la lean sus vistas. */
    static final String CLAVE = "word.paginacion";

    Paginacion {
        altoContenido = Math.max(1, altoContenido);
    }

    /** Distancia entre el comienzo del texto de una página y el de la siguiente. */
    int paso() {
        return altoContenido + separacion;
    }

    /**
     * Dónde hay que poner una línea de {@code alto} píxeles que debería ir en
     * {@code y}: ahí mismo si cabe en la página, o al comienzo de la
     * siguiente si no. Una línea más alta que una página entera (una imagen
     * grande) se deja donde está si ya es la primera de la página.
     */
    int ubicar(int y, int alto) {
        int pagina = y / paso();
        int dentro = y - pagina * paso();
        boolean enElHueco = dentro >= altoContenido;
        boolean noCabe = dentro > 0 && dentro + alto > altoContenido;
        return enElHueco || noCabe ? (pagina + 1) * paso() : y;
    }

    /** Cuántas páginas hacen falta para un texto que llega hasta {@code usado}. */
    int paginasPara(int usado) {
        return usado <= 0 ? 1 : (usado - 1) / paso() + 1;
    }

    /** Alto del texto con todas sus páginas completas (la última también llega hasta abajo). */
    int altoDe(int paginas) {
        return (paginas - 1) * paso() + altoContenido;
    }

    /**
     * Página en la que está el punto {@code y} de un editor y cuántas páginas tiene.
     *
     * @return {página (desde 1), total}; {1, 1} si el editor no está paginado
     */
    static int[] paginaYTotal(javax.swing.JComponent editor, int y) {
        if (!(editor.getClientProperty(CLAVE) instanceof Paginacion p)) {
            return new int[] {1, 1};
        }
        java.awt.Insets margenes = editor.getInsets();
        int total = p.paginasPara(editor.getHeight() - margenes.top - margenes.bottom);
        return new int[] {Math.min(total, p.paginaEn(y - margenes.top) + 1), total};
    }

    /** Página (desde 0) en la que está el punto {@code y} del texto. */
    int paginaEn(int y) {
        return Math.max(0, y) / paso();
    }
}
