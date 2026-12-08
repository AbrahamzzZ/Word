package word.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.util.Arrays;
import java.util.function.DoubleSupplier;
import javax.swing.JComponent;
import javax.swing.SizeRequirements;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.BoxView;
import javax.swing.text.Element;
import javax.swing.text.ParagraphView;
import javax.swing.text.Position;
import javax.swing.text.StyleConstants;
import javax.swing.text.View;
import word.documento.BordesParrafo;
import word.documento.SaltoDePagina;

/**
 * Vistas que reparten el texto en páginas.
 * <p>
 * Swing dibuja un documento como una sola columna que crece hacia abajo.
 * Aquí se mantiene esa columna, pero cada línea que no cabe en lo que queda
 * de una página se baja al comienzo de la siguiente, dejando el espacio de
 * los márgenes y de la separación entre hojas. {@link PanelHoja} dibuja las
 * hojas blancas detrás, en esas mismas posiciones. Después de un salto de
 * página manual, el párrafo siguiente empieza en la hoja siguiente.
 * <p>
 * Las medidas de las páginas se leen del editor ({@link Paginacion#CLAVE});
 * si no están, el texto se acomoda normalmente.
 */
final class VistasPaginadas {

    /**
     * Propiedad del editor: con {@code true} no se dibujan las marcas que
     * solo sirven en pantalla (la línea "Salto de página"). Se usa al imprimir.
     */
    static final String SIN_MARCAS = "word.sinMarcas";

    private VistasPaginadas() {
    }

    private static Paginacion paginacionDe(View vista) {
        Container editor = vista.getContainer();
        return editor instanceof JComponent c && c.getClientProperty(Paginacion.CLAVE) instanceof Paginacion p
                ? p : null;
    }

    /** Todo el documento: coloca los párrafos uno debajo de otro, saltando a la página siguiente cuando hace falta. */
    static final class Seccion extends BoxView {

        private final DoubleSupplier zoom;
        /** Notas al pie de cada hoja, de la última paginación. */
        private NotasPorHoja notas;

        Seccion(Element elemento, DoubleSupplier zoom) {
            super(elemento, View.Y_AXIS);
            this.zoom = zoom;
        }

        /** Notas al pie vacías para una paginación nueva (null si el documento no tiene notas). */
        private NotasPorHoja nuevasNotas(Paginacion paginacion) {
            if (paginacion == null || !(getDocument() instanceof javax.swing.text.StyledDocument doc)
                    || !word.documento.NotasAlPie.hay(doc, 0, doc.getLength())
                    || !(getContainer() instanceof javax.swing.text.JTextComponent editor)) {
                return null;
            }
            java.awt.Insets margenes = editor.getInsets();
            int ancho = editor.getWidth() - margenes.left - margenes.right;
            javax.swing.text.Style normal = doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE);
            String familia = normal == null ? Font.SERIF : StyleConstants.getFontFamily(normal);
            float z = zoom == null ? 1f : (float) zoom.getAsDouble();
            return new NotasPorHoja(editor, familia, editor.getForeground(), z, ancho > 0 ? ancho : 400);
        }

        @Override
        public void paint(Graphics g, Shape lugar) {
            super.paint(g, lugar);
            Paginacion paginacion = paginacionDe(this);
            if (notas != null && paginacion != null) {
                notas.dibujar(g, lugar.getBounds(), paginacion);
            }
        }

        /**
         * Calcula dónde va cada párrafo y cuánto mide (con los saltos de
         * página que tenga adentro).
         *
         * @return hasta dónde llega el texto
         */
        private int paginar(int[] posiciones, int[] altos) {
            Paginacion paginacion = paginacionDe(this);
            notas = nuevasNotas(paginacion);
            int y = 0;
            for (int i = 0; i < getViewCount(); i++) {
                View vista = getView(i);
                int alto;
                if (vista instanceof Parrafo parrafo) {
                    alto = parrafo.paginar(y, paginacion, notas);
                    if (paginacion != null && parrafo.terminaConSalto()) {
                        // El párrafo ocupa hasta el comienzo de la hoja siguiente.
                        int siguiente = (paginacion.paginaEn(y + alto - 1) + 1) * paginacion.paso();
                        alto = Math.max(alto, siguiente - y);
                    }
                } else {
                    alto = (int) Math.ceil(vista.getPreferredSpan(View.Y_AXIS));
                    if (paginacion != null) {
                        y = notas != null ? notas.ubicar(paginacion, y, alto, java.util.List.of())
                                : paginacion.ubicar(y, alto);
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

    /**
     * Un párrafo: baja a la página siguiente las líneas que no caben en la
     * actual. Sus sangrías y espacios antes/después se agrandan con el zoom,
     * igual que el texto, para que las páginas no cambien al hacer zoom.
     */
    static final class Parrafo extends ParagraphView {

        private static final Color COLOR_MARCA = new Color(0x8A, 0x8F, 0x99);

        /** Cuánto se baja cada línea respecto de su posición sin páginas. */
        private int[] desplazamientos = new int[0];
        private final DoubleSupplier zoom;

        Parrafo(Element elemento, DoubleSupplier zoom) {
            super(elemento);
            this.zoom = zoom;
            setPropertiesFromAttributes(); // el constructor de Swing lo llamó antes de tener el zoom
        }

        @Override
        protected void setPropertiesFromAttributes() {
            super.setPropertiesFromAttributes();
            float z = zoom == null ? 1f : (float) zoom.getAsDouble();
            AttributeSet a = getAttributes();
            if (a == null) {
                return;
            }
            // Con borde o sombreado, el texto se separa un poco de las líneas.
            BordesParrafo.Borde borde = BordesParrafo.borde(a);
            boolean enCaja = borde == BordesParrafo.Borde.CUADRO || BordesParrafo.sombra(a) != null;
            float lado = enCaja ? RELLENO_LADO : 0;
            float arriba = enCaja ? RELLENO_ALTO : 0;
            float abajo = enCaja ? RELLENO_ALTO : borde == BordesParrafo.Borde.ABAJO ? RELLENO_LINEA : 0;
            setInsets(escalar(StyleConstants.getSpaceAbove(a) + arriba, z),
                    escalar(StyleConstants.getLeftIndent(a) + lado, z),
                    escalar(StyleConstants.getSpaceBelow(a) + abajo, z),
                    escalar(StyleConstants.getRightIndent(a) + lado, z));
            reservaNumero = 0;
            Font numero = fuenteDelNumero();
            if (numero != null) {
                // El número del título va delante de la primera línea: se le reserva lugar.
                java.awt.font.FontRenderContext frc = new java.awt.font.FontRenderContext(null, true, true);
                String modelo = word.documento.NumeracionTitulos.modelo(
                        word.documento.NumeracionTitulos.nivelDeEstilo(getElement()));
                reservaNumero = (int) Math.ceil(numero.getStringBounds(modelo, frc).getWidth()) + Math.round(10 * z);
            }
            setFirstLineIndent(StyleConstants.getFirstLineIndent(a) * z + reservaNumero);
        }

        /** Lugar reservado para el número del título (0 si no lleva número). */
        private int reservaNumero;

        /** Letra del número del título (la del texto del título), o null si el párrafo no lleva número. */
        private Font fuenteDelNumero() {
            if (!(getDocument() instanceof javax.swing.text.StyledDocument doc)
                    || !word.documento.NumeracionTitulos.activa(doc)
                    || word.documento.NumeracionTitulos.nivelDeEstilo(getElement()) == 0) {
                return null;
            }
            float z = zoom == null ? 1f : (float) zoom.getAsDouble();
            Font letra = doc.getFont(doc.getCharacterElement(getStartOffset()).getAttributes());
            return letra.deriveFont(letra.getSize2D() * z);
        }

        /** Dibuja el número del título ("1.", "2.3") delante de su primera línea, con su misma letra y color. */
        private void dibujarNumero(Graphics g, Shape lugar) {
            Font letra = fuenteDelNumero();
            if (letra == null || reservaNumero == 0) {
                return;
            }
            javax.swing.text.StyledDocument doc = (javax.swing.text.StyledDocument) getDocument();
            String numero = word.documento.NumeracionTitulos.numero(doc, getElement());
            if (numero == null) {
                return;
            }
            try {
                Rectangle primera = modelToView(getStartOffset(), lugar, Position.Bias.Forward).getBounds();
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(letra);
                    g2.setColor(doc.getForeground(doc.getCharacterElement(getStartOffset()).getAttributes()));
                    FontMetrics fm = g2.getFontMetrics();
                    // La línea mide lo que su letra más alta: el número se apoya en la misma base que el texto.
                    int base = primera.y + primera.height - fm.getDescent();
                    g2.drawString(numero, primera.x - reservaNumero, base);
                } finally {
                    g2.dispose();
                }
            } catch (BadLocationException e) {
                // sin número
            }
        }

        /** Separación del texto con el borde, a los lados y arriba/abajo (sin zoom). */
        private static final float RELLENO_LADO = 5f;
        private static final float RELLENO_ALTO = 3f;
        /** Espacio para la línea de abajo. */
        private static final float RELLENO_LINEA = 5f;

        /**
         * Fondo y bordes del párrafo, línea por línea (así se cortan bien
         * cuando el párrafo sigue en la hoja siguiente).
         */
        private void dibujarCaja(Graphics g, Shape lugar) {
            AttributeSet a = getAttributes();
            BordesParrafo.Borde borde = BordesParrafo.borde(a);
            java.awt.Color fondo = BordesParrafo.sombra(a);
            int n = getViewCount();
            if ((borde == BordesParrafo.Borde.NINGUNO && fondo == null) || n == 0) {
                return;
            }
            float z = zoom == null ? 1f : (float) zoom.getAsDouble();
            Rectangle area = lugar.getBounds();
            int izquierda = area.x + escalar(StyleConstants.getLeftIndent(a), z);
            int derecha = area.x + area.width - escalar(StyleConstants.getRightIndent(a), z);
            int relleno = escalar(RELLENO_ALTO, z);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setStroke(new BasicStroke(Math.max(1f, z)));
                for (int i = 0; i < n; i++) {
                    Rectangle linea = getChildAllocation(i, lugar).getBounds();
                    boolean primera = i == 0;
                    boolean ultima = i == n - 1;
                    // La primera y la última línea se estiran hasta el borde (el relleno de arriba/abajo).
                    int arriba = linea.y - (primera ? relleno : 0);
                    int abajo = linea.y + linea.height + (ultima ? (borde == BordesParrafo.Borde.ABAJO
                            && fondo == null ? escalar(RELLENO_LINEA, z) / 2 : relleno) : 0);
                    if (fondo != null) {
                        g2.setColor(fondo);
                        g2.fillRect(izquierda, arriba, derecha - izquierda, abajo - arriba);
                    }
                    g2.setColor(BordesParrafo.COLOR_LINEA);
                    if (borde == BordesParrafo.Borde.CUADRO) {
                        g2.drawLine(izquierda, arriba, izquierda, abajo);
                        g2.drawLine(derecha - 1, arriba, derecha - 1, abajo);
                        if (primera) {
                            g2.drawLine(izquierda, arriba, derecha - 1, arriba);
                        }
                    }
                    if (ultima && borde != BordesParrafo.Borde.NINGUNO) {
                        g2.drawLine(izquierda, abajo, derecha - 1, abajo);
                    }
                }
            } finally {
                g2.dispose();
            }
        }

        private static short escalar(float valor, float zoom) {
            return (short) Math.round(valor * zoom);
        }

        /** Las tabulaciones (las de la tabla de contenido) también se agrandan con el zoom. */
        @Override
        protected javax.swing.text.TabSet getTabSet() {
            javax.swing.text.TabSet tabs = super.getTabSet();
            float z = zoom == null ? 1f : (float) zoom.getAsDouble();
            if (tabs == null || z == 1f) {
                return tabs;
            }
            javax.swing.text.TabStop[] escaladas = new javax.swing.text.TabStop[tabs.getTabCount()];
            for (int i = 0; i < escaladas.length; i++) {
                javax.swing.text.TabStop t = tabs.getTab(i);
                escaladas[i] = new javax.swing.text.TabStop(t.getPosition() * z, t.getAlignment(), t.getLeader());
            }
            return new javax.swing.text.TabSet(escaladas);
        }

        boolean terminaConSalto() {
            return SaltoDePagina.terminaConSalto(getDocument(), getElement());
        }

        /**
         * Calcula qué líneas hay que bajar si el párrafo empieza en {@code inicio}.
         *
         * @param notas notas al pie de cada hoja, que se van agregando; null si el documento no tiene
         * @return el alto total del párrafo, incluidos los saltos de página
         */
        int paginar(int inicio, Paginacion paginacion, NotasPorHoja notas) {
            int n = getViewCount();
            int[] nuevos = new int[n];
            int y = inicio + getTopInset();
            int bajado = 0;
            javax.swing.text.StyledDocument doc = (javax.swing.text.StyledDocument) getDocument();
            boolean conNotas = notas != null && word.documento.NotasAlPie.hay(doc, getStartOffset(), getEndOffset());
            for (int i = 0; i < n; i++) {
                int alto = altoDeLinea(i);
                if (paginacion != null) {
                    // Las notas cuyas llamadas están en esta línea van al pie de la misma hoja.
                    java.util.List<word.documento.NotasAlPie.Nota> deLaLinea = conNotas
                            ? word.documento.NotasAlPie.notasEntre(doc, getView(i).getStartOffset(),
                                    getView(i).getEndOffset())
                            : java.util.List.of();
                    int ubicado = notas != null ? notas.ubicar(paginacion, y, alto, deLaLinea)
                            : paginacion.ubicar(y, alto);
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

        @Override
        public void paint(Graphics g, Shape lugar) {
            dibujarCaja(g, lugar);
            super.paint(g, lugar);
            dibujarNumero(g, lugar);
            if (word.documento.TablaDeContenido.nivel(getAttributes()) > 0) {
                dibujarPuntosGuia(g, lugar);
            }
            if (terminaConSalto() && !(getContainer() instanceof JComponent c
                    && Boolean.TRUE.equals(c.getClientProperty(SIN_MARCAS)))) {
                dibujarMarcaDeSalto(g, lugar);
            }
        }

        /**
         * Puntos entre el título y el número de página de una entrada de la
         * tabla de contenido (Swing no dibuja el relleno de las tabulaciones).
         */
        private void dibujarPuntosGuia(Graphics g, Shape lugar) {
            try {
                int inicio = getStartOffset();
                String texto = getDocument().getText(inicio, getEndOffset() - inicio);
                int tab = texto.indexOf('\t');
                if (tab < 0) {
                    return;
                }
                Rectangle antes = modelToView(inicio + tab, lugar, Position.Bias.Forward).getBounds();
                Rectangle despues = modelToView(inicio + tab + 1, lugar, Position.Bias.Forward).getBounds();
                if (antes.y != despues.y) {
                    return; // el número quedó en otra línea
                }
                float z = zoom == null ? 1f : (float) zoom.getAsDouble();
                int paso = Math.max(3, Math.round(4 * z));
                int punto = Math.max(1, Math.round(1.5f * z));
                int y = antes.y + antes.height * 3 / 4 - punto;
                g.setColor(Color.DARK_GRAY);
                for (int x = antes.x + paso; x + punto < despues.x - paso / 2; x += paso) {
                    g.fillRect(x, y, punto, punto);
                }
            } catch (BadLocationException e) {
                // no se dibujan los puntos
            }
        }

        /** Línea punteada con el texto "Salto de página" donde está el salto, como en Word. */
        private void dibujarMarcaDeSalto(Graphics g, Shape lugar) {
            Rectangle area = lugar.getBounds();
            Rectangle salto;
            try {
                salto = modelToView(getEndOffset() - 2, lugar, Position.Bias.Forward).getBounds();
            } catch (BadLocationException e) {
                return;
            }
            int desde = salto.x;
            int hasta = area.x + area.width - getRightInset();
            int y = salto.y + salto.height / 2;
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(COLOR_MARCA);
                g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(8, Math.round(salto.height * 0.5f))));
                FontMetrics fm = g2.getFontMetrics();
                String texto = "Salto de página";
                int anchoTexto = fm.stringWidth(texto) + 12;
                boolean cabeTexto = hasta - desde > anchoTexto + 20;
                int xTexto = desde + (hasta - desde - anchoTexto) / 2;
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f,
                        new float[] {3f, 3f}, 0f));
                if (cabeTexto) {
                    g2.drawLine(desde, y, xTexto, y);
                    g2.drawLine(xTexto + anchoTexto, y, hasta, y);
                    g2.drawString(texto, xTexto + 6, y + (fm.getAscent() - fm.getDescent()) / 2);
                } else {
                    g2.drawLine(desde, y, hasta, y);
                }
            } finally {
                g2.dispose();
            }
        }
    }
}
