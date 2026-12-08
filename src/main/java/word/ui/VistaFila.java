package word.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.JTextComponent;
import javax.swing.text.Position;
import javax.swing.text.StyledDocument;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;
import word.documento.Tablas;
import word.documento.Tablas.Celda;
import word.documento.Tablas.Combinacion;
import word.documento.Tablas.Fila;

/**
 * Dibuja una fila de tabla ({@link Tablas}): el fondo y los bordes de cada
 * celda, y su texto con formato.
 * <p>
 * El texto de cada celda se mide y se dibuja con las mismas vistas que el
 * resto del documento, siempre a tamaño real (zoom 1) y después escalado: así
 * la fila mide lo mismo con cualquier zoom, en pantalla y al imprimir.
 */
final class VistaFila extends View {

    /** Propiedad del editor con las celdas elegidas ({@link Seleccion}), que se pintan en azul. */
    static final String SELECCION = "word.seleccionCeldas";
    private static final Color BORDE = Color.BLACK;
    private static final Color CUADRICULA = new Color(0xC0, 0xC4, 0xCC);
    private static final Color AZUL_SELECCION = new Color(0x2B, 0x6C, 0xD6, 60);
    /** Las vistas de las celdas se arman con el kit sin zoom, y se dibujan escaladas. */
    private static final ViewFactory FABRICA = new EditorKitConZoom().getViewFactory();
    private static final JPanel CONTENEDOR = new JPanel();

    /** Celdas elegidas de una tabla (para combinar, sombrear o borrar varias a la vez). */
    record Seleccion(long tabla, Tablas.Rango rango) {
    }

    private final DoubleSupplier zoom;
    /** Vistas del texto de cada celda (las celdas no cambian: si la fila cambia, son otras). */
    private final Map<StyledDocument, Raiz> vistas = new IdentityHashMap<>();
    /** Alto de la fila a tamaño real, y la fila con que se midió. */
    private float alto = -1;
    private Fila medida;

    VistaFila(Element elemento, DoubleSupplier zoom) {
        super(elemento);
        this.zoom = zoom;
    }

    private Fila fila() {
        return Tablas.fila(getElement().getAttributes());
    }

    private float z() {
        return (float) zoom.getAsDouble();
    }

    // ------------------------------------------------------------ medidas

    @Override
    public float getPreferredSpan(int eje) {
        Fila fila = fila();
        if (fila == null) {
            return 0;
        }
        return (eje == View.X_AXIS ? fila.ancho() : alto(fila)) * z();
    }

    @Override
    public float getMinimumSpan(int eje) {
        return getPreferredSpan(eje);
    }

    @Override
    public float getMaximumSpan(int eje) {
        return getPreferredSpan(eje);
    }

    /** Alto de la fila a tamaño real: el de la celda con más texto. */
    private float alto(Fila fila) {
        if (fila == medida && alto >= 0) {
            return alto;
        }
        // Se olvidan las vistas de celdas que ya no son de esta fila.
        vistas.keySet().removeIf(contenido -> fila.celdas().stream().noneMatch(c -> c.contenido() == contenido));
        float maximo = 0;
        for (int i = 0; i < fila.celdas().size(); i++) {
            Celda celda = fila.celdas().get(i);
            if (celda.vertical() == Combinacion.CONTINUA) {
                continue;
            }
            float h = altoContenido(celda.contenido(), anchoTexto(fila, i));
            maximo = Math.max(maximo, h);
        }
        if (maximo == 0) {
            maximo = altoContenido(Celda.vacia().contenido(), 100);
        }
        medida = fila;
        alto = maximo + 2 * Tablas.RELLENO_VERTICAL;
        return alto;
    }

    private static float anchoTexto(Fila fila, int indice) {
        return Math.max(4, fila.anchoDe(indice) - 2 * Tablas.RELLENO_HORIZONTAL);
    }

    private float altoContenido(StyledDocument contenido, float ancho) {
        Raiz raiz = vistaDe(contenido);
        raiz.setSize(ancho, 100_000);
        return raiz.getPreferredSpan(View.Y_AXIS);
    }

    private Raiz vistaDe(StyledDocument contenido) {
        return vistas.computeIfAbsent(contenido, Raiz::new);
    }

    @Override
    public void changedUpdate(DocumentEvent e, Shape a, ViewFactory f) {
        alto = -1;
        preferenceChanged(null, true, true);
    }

    // ------------------------------------------------------------- dibujo

    /** Dónde está cada celda de la fila, ya escalada, dentro del lugar de la fila. */
    static Rectangle[] celdas(Fila fila, Rectangle lugar, float z) {
        Rectangle[] celdas = new Rectangle[fila.celdas().size()];
        for (int i = 0; i < celdas.length; i++) {
            int columna = fila.columnaDe(i);
            int x0 = lugar.x + Math.round(fila.x(columna) * z);
            int x1 = lugar.x + Math.round(fila.x(columna + fila.celdas().get(i).columnas()) * z);
            celdas[i] = new Rectangle(x0, lugar.y, x1 - x0, lugar.height);
        }
        return celdas;
    }

    @Override
    public void paint(Graphics g, Shape a) {
        Fila fila = fila();
        if (fila == null) {
            return;
        }
        Rectangle lugar = a.getBounds();
        lugar.width = Math.round(fila.ancho() * z());
        float z = z();
        Rectangle[] celdas = celdas(fila, lugar, z);
        Container contenedor = getContainer();
        boolean imprimiendo = contenedor instanceof JComponent c
                && Boolean.TRUE.equals(c.getClientProperty(VistasPaginadas.SIN_MARCAS));
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Fondo de las celdas sombreadas.
            for (int i = 0; i < celdas.length; i++) {
                Color fondo = fila.celdas().get(i).fondo();
                if (fondo != null) {
                    g2.setColor(fondo);
                    g2.fillRect(celdas[i].x, celdas[i].y, celdas[i].width, celdas[i].height);
                }
            }
            // Fila seleccionada como texto en el editor.
            if (!imprimiendo && contenedor instanceof JTextComponent editor
                    && editor.getSelectionStart() <= getStartOffset() && editor.getSelectionEnd() >= getEndOffset()
                    && editor.getSelectionStart() < editor.getSelectionEnd()) {
                g2.setColor(new Color(editor.getSelectionColor().getRed(), editor.getSelectionColor().getGreen(),
                        editor.getSelectionColor().getBlue(), 150));
                g2.fillRect(lugar.x, lugar.y, lugar.width, lugar.height);
            }
            // Texto de cada celda.
            for (int i = 0; i < celdas.length; i++) {
                Celda celda = fila.celdas().get(i);
                if (celda.vertical() != Combinacion.CONTINUA) {
                    dibujarTexto(g2, celda, celdas[i], anchoTexto(fila, i), z);
                }
            }
            // Celdas elegidas.
            if (!imprimiendo && contenedor instanceof JComponent c && c.getClientProperty(SELECCION) instanceof Seleccion s
                    && s.tabla() == fila.tabla()) {
                int numero = numeroDeFila();
                g2.setColor(AZUL_SELECCION);
                for (int i = 0; i < celdas.length; i++) {
                    if (s.rango().contiene(numero, fila.columnaDe(i))) {
                        g2.fillRect(celdas[i].x, celdas[i].y, celdas[i].width, celdas[i].height);
                    }
                }
            }
            dibujarBordes(g2, fila, celdas, z, imprimiendo);
        } finally {
            g2.dispose();
        }
    }

    private void dibujarTexto(Graphics2D g, Celda celda, Rectangle lugar, float ancho, float z) {
        Raiz raiz = vistaDe(celda.contenido());
        float altoTexto = lugar.height / z - 2 * Tablas.RELLENO_VERTICAL;
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.translate(lugar.x + Tablas.RELLENO_HORIZONTAL * z, lugar.y + Tablas.RELLENO_VERTICAL * z);
            g2.scale(z, z);
            Rectangle area = new Rectangle(0, 0, (int) Math.ceil(ancho), (int) Math.ceil(altoTexto));
            g2.clipRect(-1, -1, area.width + 2, area.height + 2);
            raiz.setSize(area.width, area.height);
            raiz.paint(g2, area);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Bordes: cada celda dibuja su línea de arriba (salvo que continúe a la de
     * arriba) y la de abajo (salvo que siga en la fila de abajo), y los
     * costados. Sin bordes, en pantalla se ve una cuadrícula suave que no se imprime.
     */
    private void dibujarBordes(Graphics2D g, Fila fila, Rectangle[] celdas, float z, boolean imprimiendo) {
        if (!fila.bordes() && imprimiendo) {
            return;
        }
        if (fila.bordes()) {
            g.setColor(BORDE);
            g.setStroke(new BasicStroke(Math.max(1f, Math.round(z))));
        } else {
            g.setColor(CUADRICULA);
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[] {2f, 2f}, 0f));
        }
        Fila siguiente = Tablas.siguiente((StyledDocument) getDocument(), getStartOffset());
        for (int i = 0; i < celdas.length; i++) {
            Rectangle c = celdas[i];
            Celda celda = fila.celdas().get(i);
            int abajo = c.y + c.height;
            if (celda.vertical() != Combinacion.CONTINUA) {
                g.drawLine(c.x, c.y, c.x + c.width, c.y);
            }
            if (!continuaAbajo(siguiente, fila.columnaDe(i))) {
                g.drawLine(c.x, abajo, c.x + c.width, abajo);
            }
            g.drawLine(c.x, c.y, c.x, abajo);
            if (i == celdas.length - 1) {
                g.drawLine(c.x + c.width, c.y, c.x + c.width, abajo);
            }
        }
    }

    private static boolean continuaAbajo(Fila siguiente, int columna) {
        if (siguiente == null) {
            return false;
        }
        int i = siguiente.celdaEn(columna);
        return i >= 0 && siguiente.columnaDe(i) == columna
                && siguiente.celdas().get(i).vertical() == Combinacion.CONTINUA;
    }

    /** Número (desde 0) de esta fila dentro de su tabla. */
    private int numeroDeFila() {
        List<Integer> filas = Tablas.filasDeTabla((StyledDocument) getDocument(), getStartOffset());
        return Math.max(0, filas.indexOf(getStartOffset()));
    }

    // ------------------------------------------------- posición del cursor

    @Override
    public Shape modelToView(int pos, Shape a, Position.Bias b) throws BadLocationException {
        Rectangle lugar = a.getBounds();
        int x = pos <= getStartOffset() ? lugar.x : lugar.x + Math.round(getPreferredSpan(View.X_AXIS));
        return new Rectangle(x, lugar.y, 1, lugar.height);
    }

    @Override
    public int viewToModel(float x, float y, Shape a, Position.Bias[] sesgo) {
        sesgo[0] = Position.Bias.Forward;
        Rectangle lugar = a.getBounds();
        return x < lugar.x + getPreferredSpan(View.X_AXIS) / 2 ? getStartOffset() : getEndOffset();
    }

    // ---------------------------------------------- texto de una celda

    /**
     * Raíz de las vistas del texto de una celda. Hace de "editor" para esas
     * vistas: les da la fábrica de vistas y un componente para medir las
     * letras. Las celdas no cambian, así que no hace falta escuchar al documento.
     */
    private static final class Raiz extends View {
        private final View hijo;

        Raiz(StyledDocument contenido) {
            super(contenido.getDefaultRootElement());
            hijo = FABRICA.create(contenido.getDefaultRootElement());
            hijo.setParent(this);
        }

        @Override
        public ViewFactory getViewFactory() {
            return FABRICA;
        }

        @Override
        public Container getContainer() {
            return CONTENEDOR;
        }

        @Override
        public void preferenceChanged(View hijoCambiado, boolean ancho, boolean alto) {
            // nada: se mide cuando hace falta
        }

        @Override
        public float getPreferredSpan(int eje) {
            return hijo.getPreferredSpan(eje);
        }

        @Override
        public void setSize(float ancho, float alto) {
            hijo.setSize(ancho, alto);
        }

        @Override
        public void paint(Graphics g, Shape a) {
            hijo.paint(g, a);
        }

        @Override
        public int getViewCount() {
            return 1;
        }

        @Override
        public View getView(int n) {
            return hijo;
        }

        @Override
        public Shape modelToView(int pos, Shape a, Position.Bias b) throws BadLocationException {
            return hijo.modelToView(pos, a, b);
        }

        @Override
        public int viewToModel(float x, float y, Shape a, Position.Bias[] sesgo) {
            return hijo.viewToModel(x, y, a, sesgo);
        }
    }

    /**
     * El salto de línea de una fila no ocupa lugar (si no, quedaría un
     * espacio entre las filas). Solo sirve para poner el cursor después de la tabla.
     */
    static final class SaltoDeFila extends View {

        SaltoDeFila(Element elemento) {
            super(elemento);
        }

        @Override
        public float getPreferredSpan(int eje) {
            return 0;
        }

        @Override
        public void paint(Graphics g, Shape a) {
            // nada
        }

        @Override
        public Shape modelToView(int pos, Shape a, Position.Bias b) {
            Rectangle lugar = a.getBounds();
            return new Rectangle(lugar.x, lugar.y - 8, 1, 16);
        }

        @Override
        public int viewToModel(float x, float y, Shape a, Position.Bias[] sesgo) {
            sesgo[0] = Position.Bias.Forward;
            return getStartOffset();
        }
    }
}
