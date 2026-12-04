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

/**
 * Muestra el documento como hojas blancas centradas sobre un fondo gris, como Word.
 * <p>
 * Cada hoja tiene las proporciones de una carta (8,5 x 11 pulgadas) escalada
 * por el zoom. Si la ventana no alcanza, la hoja entera se achica (con su
 * texto), de modo que nunca aparece una barra de desplazamiento horizontal y
 * el documento tiene las mismas páginas con cualquier tamaño de ventana. El editor es transparente:
 * las hojas se dibujan aquí detrás, en los lugares donde {@link VistasPaginadas}
 * acomoda el texto de cada página.
 */
final class PanelHoja extends JPanel implements Scrollable {

    /** Ancho de una hoja carta a 96 píxeles por pulgada. */
    private static final int ANCHO_HOJA = 816;
    /** Proporción alto/ancho de una hoja carta (11 / 8,5). */
    private static final float PROPORCION_HOJA = 11f / 8.5f;
    private static final int ANCHO_MINIMO = 240;
    private static final int SEPARACION = 24;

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
    private boolean ajustarAlAncho = true;
    /** Al cambiar el tamaño de la ventana se espera a que termine para reacomodar el texto. */
    private final javax.swing.Timer ajusteDiferido = new javax.swing.Timer(200, e -> aplicarEscala(escalaDeseada()));
    private int margenAplicado = -1;
    private Paginacion paginacion;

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

    /** Con {@code false} se usa exactamente el zoom aunque la hoja no entre (para imprimir). */
    void setAjustarAlAncho(boolean valor) {
        ajustarAlAncho = valor;
        aplicarEscala(escalaDeseada());
    }

    private float escalaDeseada() {
        int disponible = anchoDisponible() - 2 * SEPARACION;
        if (!ajustarAlAncho || disponible <= 0) {
            return zoom;
        }
        return Math.min(zoom, Math.max(ANCHO_MINIMO, disponible) / (float) ANCHO_HOJA);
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

    private int anchoHoja() {
        return Math.round(ANCHO_HOJA * escala);
    }

    private int altoPagina(int anchoHoja) {
        return Math.round(anchoHoja * PROPORCION_HOJA);
    }

    /**
     * Ajusta márgenes (1 pulgada) y medidas de las páginas a la escala actual.
     */
    private void ajustarPaginas(int anchoHoja) {
        int margen = Math.round(anchoHoja * 96f / ANCHO_HOJA);
        if (margen != margenAplicado) {
            margenAplicado = margen;
            editor.setBorder(BorderFactory.createEmptyBorder(margen, margen, margen, margen));
        }
        Paginacion nueva = new Paginacion(altoPagina(anchoHoja) - 2 * margen, 2 * margen + SEPARACION);
        if (!nueva.equals(paginacion)) {
            paginacion = nueva;
            editor.putClientProperty(Paginacion.CLAVE, nueva);
            // Las vistas tienen que volver a repartir el texto con las nuevas medidas.
            View raiz = editor.getUI().getRootView(editor);
            if (raiz.getViewCount() > 0) {
                raiz.getView(0).preferenceChanged(null, true, true);
            }
        }
    }

    /** Alto de todas las páginas juntas (con la separación entre ellas). */
    private int altoHoja(int anchoHoja) {
        ajustarPaginas(anchoHoja);
        editor.setSize(anchoHoja, Short.MAX_VALUE);
        int altoTexto = editor.getPreferredSize().height;
        return Math.max(altoTexto, altoPagina(anchoHoja));
    }

    @Override
    public void doLayout() {
        if (Math.abs(escalaDeseada() - escala) >= 0.002f) {
            ajusteDiferido.restart();
        }
        int ancho = anchoHoja();
        int alto = altoHoja(ancho);
        int x = Math.max(SEPARACION, (getWidth() - ancho) / 2);
        editor.setBounds(x, SEPARACION, ancho, alto);
    }

    @Override
    public Dimension getPreferredSize() {
        int ancho = anchoHoja();
        return new Dimension(ancho + 2 * SEPARACION, altoHoja(ancho) + 2 * SEPARACION);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        // Una hoja blanca con sombra suave por cada página, solo las que se ven.
        Rectangle area = editor.getBounds();
        int alto = altoPagina(area.width);
        int paso = alto + SEPARACION;
        Rectangle visible = g.getClipBounds() == null ? new Rectangle(0, 0, getWidth(), getHeight()) : g.getClipBounds();
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            for (int y = area.y; y < area.y + area.height; y += paso) {
                if (y > visible.y + visible.height || y + alto + 4 < visible.y) {
                    continue;
                }
                for (int i = 1; i <= 4; i++) {
                    g2.setColor(new Color(0, 0, 0, 22 - i * 4));
                    g2.drawRect(area.x - i, y - i + 1, area.width + 2 * i - 1, alto + 2 * i - 1);
                }
                g2.setColor(Color.WHITE);
                g2.fillRect(area.x, y, area.width, alto);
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
