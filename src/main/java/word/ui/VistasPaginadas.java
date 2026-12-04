package word.ui;

import java.awt.Container;
import java.util.Arrays;
import javax.swing.JComponent;
import javax.swing.SizeRequirements;
import javax.swing.text.BoxView;
import javax.swing.text.Element;
import javax.swing.text.ParagraphView;
import javax.swing.text.View;

/**
 * Vistas que reparten el texto en páginas.
 * <p>
 * Swing dibuja un documento como una sola columna que crece hacia abajo.
 * Aquí se mantiene esa columna, pero cada línea que no cabe en lo que queda
 * de una página se baja al comienzo de la siguiente, dejando el espacio de
 * los márgenes y de la separación entre hojas. {@link PanelHoja} dibuja las
 * hojas blancas detrás, en esas mismas posiciones.
 * <p>
 * Las medidas de las páginas se leen del editor ({@link Paginacion#CLAVE});
 * si no están (por ejemplo, al imprimir), el texto se acomoda normalmente.
 */
final class VistasPaginadas {

    private VistasPaginadas() {
    }

    private static Paginacion paginacionDe(View vista) {
        Container editor = vista.getContainer();
        return editor instanceof JComponent c && c.getClientProperty(Paginacion.CLAVE) instanceof Paginacion p
                ? p : null;
    }

    /** Todo el documento: coloca los párrafos uno debajo de otro, saltando a la página siguiente cuando hace falta. */
    static final class Seccion extends BoxView {

        Seccion(Element elemento) {
            super(elemento, View.Y_AXIS);
        }

        /**
         * Calcula dónde va cada párrafo y cuánto mide (con los saltos de
         * página que tenga adentro).
         *
         * @return hasta dónde llega el texto
         */
        private int paginar(int[] posiciones, int[] altos) {
            Paginacion paginacion = paginacionDe(this);
            int y = 0;
            for (int i = 0; i < getViewCount(); i++) {
                View vista = getView(i);
                int alto;
                if (vista instanceof Parrafo parrafo) {
                    alto = parrafo.paginar(y, paginacion);
                } else {
                    alto = (int) Math.ceil(vista.getPreferredSpan(View.Y_AXIS));
                    if (paginacion != null) {
                        y = paginacion.ubicar(y, alto);
                    }
                }
                posiciones[i] = y;
                altos[i] = alto;
                y += alto;
            }
            return y;
        }

        @Override
        protected void layoutMajorAxis(int disponible, int eje, int[] posiciones, int[] altos) {
            paginar(posiciones, altos);
        }

        @Override
        protected SizeRequirements calculateMajorAxisRequirements(int eje, SizeRequirements r) {
            int n = getViewCount();
            int usado = paginar(new int[n], new int[n]);
            Paginacion paginacion = paginacionDe(this);
            int alto = paginacion == null ? usado : paginacion.altoDe(paginacion.paginasPara(usado));
            if (r == null) {
                r = new SizeRequirements();
            }
            r.minimum = alto;
            r.preferred = alto;
            r.maximum = Integer.MAX_VALUE;
            r.alignment = 0f;
            return r;
        }
    }

    /** Un párrafo: baja a la página siguiente las líneas que no caben en la actual. */
    static final class Parrafo extends ParagraphView {

        /** Cuánto se baja cada línea respecto de su posición sin páginas. */
        private int[] desplazamientos = new int[0];

        Parrafo(Element elemento) {
            super(elemento);
        }

        /**
         * Calcula qué líneas hay que bajar si el párrafo empieza en {@code inicio}.
         *
         * @return el alto total del párrafo, incluidos los saltos de página
         */
        int paginar(int inicio, Paginacion paginacion) {
            int n = getViewCount();
            int[] nuevos = new int[n];
            int y = inicio + getTopInset();
            int bajado = 0;
            for (int i = 0; i < n; i++) {
                int alto = altoDeLinea(i);
                if (paginacion != null) {
                    int ubicado = paginacion.ubicar(y, alto);
                    bajado += ubicado - y;
                    y = ubicado;
                }
                nuevos[i] = bajado;
                y += alto;
            }
            if (!Arrays.equals(nuevos, desplazamientos)) {
                desplazamientos = nuevos;
                layoutChanged(View.Y_AXIS); // hay que volver a ubicar las líneas
            }
            return y - inicio + getBottomInset();
        }

        private int altoDeLinea(int i) {
            return (int) Math.ceil(getView(i).getPreferredSpan(View.Y_AXIS));
        }

        @Override
        protected void layoutMajorAxis(int disponible, int eje, int[] posiciones, int[] altos) {
            boolean coincide = desplazamientos.length == posiciones.length;
            int y = 0;
            for (int i = 0; i < posiciones.length; i++) {
                altos[i] = altoDeLinea(i);
                posiciones[i] = y + (coincide ? desplazamientos[i] : 0);
                y += altos[i];
            }
        }
    }
}
