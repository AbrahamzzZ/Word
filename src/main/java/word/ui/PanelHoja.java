package word.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.text.View;
import word.documento.DisenoPagina;
import word.documento.EncabezadoPie;

/**
 * Muestra el documento como hojas blancas centradas sobre un fondo gris, como Word.
 * <p>
 * Cada hoja tiene el tamaño, la orientación y los márgenes del documento
 * ({@link DisenoPagina}), escalados por el zoom. Si la ventana no alcanza, la
 * hoja entera se achica (con su texto), de modo que nunca aparece una barra
 * de desplazamiento horizontal y el documento tiene las mismas páginas con
 * cualquier tamaño de ventana. El editor es transparente: las hojas se
 * dibujan aquí detrás, en los lugares donde {@link VistasPaginadas} acomoda
 * el texto de cada página.
 */
final class PanelHoja extends JPanel implements Scrollable {

    /** Píxeles de pantalla por punto (96 píxeles por pulgada, 72 puntos por pulgada). */
    static final float PIXELES_POR_PUNTO = 96f / 72f;
    private static final int ANCHO_MINIMO = 240;
    /** Espacio gris entre hojas (y alrededor), en píxeles. */
    static final int SEPARACION = 24;

    /**
     * Medidas de una hoja en píxeles, ya escaladas.
     *
     * @param ancho, alto tamaño de la hoja entera
     * @param arriba, abajo, izquierda, derecha márgenes
     */
    record Medidas(int ancho, int alto, int arriba, int abajo, int izquierda, int derecha) {

        static Medidas de(DisenoPagina diseno, float escala) {
            float f = PIXELES_POR_PUNTO * escala;
            return new Medidas(Math.round(diseno.ancho() * f), Math.round(diseno.alto() * f),
                    Math.round(diseno.arriba() * f), Math.round(diseno.abajo() * f),
                    Math.round(diseno.izquierda() * f), Math.round(diseno.derecha() * f));
        }

        /** Cómo se reparte el texto: el área de texto de cada hoja, y del final de una al comienzo de otra. */
        Paginacion paginacion() {
            return new Paginacion(alto - arriba - abajo, abajo + SEPARACION + arriba);
        }

        /** Distancia entre el comienzo de una hoja y el de la siguiente. */
        int paso() {
            return alto + SEPARACION;
        }
    }

    private final JTextPane editor;
    /** Recibe la escala con la que hay que dibujar el texto. */
    private final java.util.function.Consumer<Float> alCambiarEscala;
    /** Zoom elegido por el usuario. */
    private float zoom = 1f;
    /**
     * Escala con la que se dibuja todo: el zoom, o menos si la hoja no entra
     * en la ventana. Así la hoja se achica entera (con su texto) y el
     * documento tiene siempre las mismas páginas, sin importar el ancho de la ventana.
     */
    private float escala = 1f;
    /** Al cambiar el tamaño de la ventana se espera a que termine para reacomodar el texto. */
    private final javax.swing.Timer ajusteDiferido = new javax.swing.Timer(200, e -> aplicarEscala(escalaDeseada()));
    private Medidas aplicadas;

    PanelHoja(JTextPane editor, java.util.function.Consumer<Float> alCambiarEscala) {
        super(null);
        this.editor = editor;
        this.alCambiarEscala = alCambiarEscala;
        ajusteDiferido.setRepeats(false);
        // La hoja es blanca también en modo oscuro; se fijan los colores del
        // texto para que el tema no ponga letras claras sobre ella.
        editor.setOpaque(false);
        editor.setBackground(Color.WHITE);
        editor.setForeground(Color.BLACK);
        editor.setCaretColor(Color.BLACK);
        editor.setSelectionColor(new Color(0xB4, 0xD5, 0xFE));
        editor.setSelectedTextColor(Color.BLACK);
        add(editor);
        // Un clic en el gris alrededor de la hoja devuelve el foco al texto.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                editor.requestFocusInWindow();
            }
        });
    }

    @Override
    public Color getBackground() {
        return Tema.fondoEscritorio();
    }

    void setZoom(float zoom) {
        this.zoom = zoom;
        aplicarEscala(escalaDeseada());
    }

    /** El documento o su diseño de página cambiaron: se vuelven a calcular la escala y las hojas. */
    void actualizar() {
        aplicarEscala(escalaDeseada());
        revalidate();
        repaint();
    }

    private DisenoPagina diseno() {
        return DisenoPagina.de(editor.getDocument());
    }

    private float escalaDeseada() {
        int disponible = anchoDisponible() - 2 * SEPARACION;
        if (disponible <= 0) {
            return zoom;
        }
        float anchoReal = diseno().ancho() * PIXELES_POR_PUNTO;
        return Math.min(zoom, Math.max(ANCHO_MINIMO, disponible) / anchoReal);
    }

    private void aplicarEscala(float nueva) {
        ajusteDiferido.stop();
        if (Math.abs(nueva - escala) < 0.002f) {
            return;
        }
        escala = nueva;
        alCambiarEscala.accept(escala);
        revalidate();
        repaint();
    }

    private int anchoDisponible() {
        return getParent() instanceof JViewport visor ? visor.getWidth() : getWidth();
    }

    private Medidas medidas() {
        return Medidas.de(diseno(), escala);
    }

    /** Ajusta márgenes y medidas de las páginas al diseño y la escala actuales. */
    private void ajustarPaginas(Medidas m) {
        if (m.equals(aplicadas)) {
            return;
        }
        aplicadas = m;
        editor.setBorder(BorderFactory.createEmptyBorder(m.arriba(), m.izquierda(), m.abajo(), m.derecha()));
        editor.putClientProperty(Paginacion.CLAVE, m.paginacion());
        // Las vistas tienen que volver a repartir el texto con las nuevas medidas.
        View raiz = editor.getUI().getRootView(editor);
        if (raiz.getViewCount() > 0) {
            raiz.getView(0).preferenceChanged(null, true, true);
        }
    }

    /** Alto de todas las páginas juntas (con la separación entre ellas). */
    private int altoHoja(Medidas m) {
        ajustarPaginas(m);
        editor.setSize(m.ancho(), Short.MAX_VALUE);
        int altoTexto = editor.getPreferredSize().height;
        return Math.max(altoTexto, m.alto());
    }

    @Override
    public void doLayout() {
        if (Math.abs(escalaDeseada() - escala) >= 0.002f) {
            ajusteDiferido.restart();
        }
        Medidas m = medidas();
        int alto = altoHoja(m);
        int x = Math.max(SEPARACION, (getWidth() - m.ancho()) / 2);
        editor.setBounds(x, SEPARACION, m.ancho(), alto);
    }

    @Override
    public Dimension getPreferredSize() {
        Medidas m = medidas();
        return new Dimension(m.ancho() + 2 * SEPARACION, altoHoja(m) + 2 * SEPARACION);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        // Una hoja blanca con sombra suave por cada página, solo las que se ven.
        Rectangle area = editor.getBounds();
        Medidas m = medidas();
        int alto = m.alto();
        int paso = m.paso();
        Rectangle visible = g.getClipBounds() == null ? new Rectangle(0, 0, getWidth(), getHeight()) : g.getClipBounds();
        EncabezadoPie encabezadoPie = EncabezadoPie.de(editor.getDocument());
        int total = (area.height + SEPARACION) / paso;
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            for (int y = area.y, pagina = 1; y < area.y + area.height; y += paso, pagina++) {
                if (y > visible.y + visible.height || y + alto + 4 < visible.y) {
                    continue;
                }
                for (int i = 1; i <= 4; i++) {
                    g2.setColor(new Color(0, 0, 0, 22 - i * 4));
                    g2.drawRect(area.x - i, y - i + 1, area.width + 2 * i - 1, alto + 2 * i - 1);
                }
                g2.setColor(Color.WHITE);
                g2.fillRect(area.x, y, area.width, alto);
                dibujarEncabezadoYPie(g2, encabezadoPie, m, escala, area.x, y, pagina, Math.max(total, pagina));
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * Dibuja el encabezado y el pie de una hoja, centrados en los márgenes de
     * arriba y de abajo. Si el pie tiene texto y número, el texto va a la
     * izquierda y el número a la derecha. La impresión usa este mismo método.
     *
     * @param x, y   esquina de la hoja
     * @param pagina número de esta hoja, desde 1
     */
    static void dibujarEncabezadoYPie(Graphics2D g, EncabezadoPie encabezadoPie, Medidas m, float escala,
                                      int x, int y, int pagina, int total) {
        if (encabezadoPie.vacio()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(new Color(0x59, 0x59, 0x59));
            g2.setFont(new java.awt.Font("Calibri", java.awt.Font.PLAIN, Math.max(1, Math.round(12 * escala))));
            java.awt.FontMetrics fm = g2.getFontMetrics();
            int izquierda = x + m.izquierda();
            int derecha = x + m.ancho() - m.derecha();
            int centrado = (fm.getAscent() - fm.getDescent()) / 2;
            int arriba = y + m.arriba() / 2 + centrado;
            int abajo = y + m.alto() - m.abajo() / 2 + centrado;

            EncabezadoPie.Textos textos = encabezadoPie.textos(pagina);
            String encabezado = textos.encabezado();
            if (!encabezado.isEmpty()) {
                g2.drawString(encabezado, (izquierda + derecha - fm.stringWidth(encabezado)) / 2, arriba);
            }
            String pie = textos.pie();
            String numero = encabezadoPie.numero(pagina, total);
            if (!pie.isEmpty() && !numero.isEmpty()) {
                g2.drawString(pie, izquierda, abajo);
                g2.drawString(numero, derecha - fm.stringWidth(numero), abajo);
            } else {
                String unico = pie.isEmpty() ? numero : pie;
                g2.drawString(unico, (izquierda + derecha - fm.stringWidth(unico)) / 2, abajo);
            }
        } finally {
            g2.dispose();
        }
    }

    // ------------------------------------------------------------ Scrollable

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientacion, int direccion) {
        return 20;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientacion, int direccion) {
        return orientacion == SwingConstants.VERTICAL ? visible.height - 40 : visible.width - 40;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        // Si el documento es corto, el fondo gris igual llena toda la ventana.
        return getParent() instanceof JViewport visor && visor.getHeight() > getPreferredSize().height;
    }
}
