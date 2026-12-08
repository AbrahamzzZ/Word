package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.StyledDocument;

/**
 * Vista previa de impresión: muestra las hojas tal como saldrán de la
 * impresora (con encabezado y pie, sin las marcas de pantalla) y permite
 * imprimir o exportar a PDF desde ahí.
 * <p>
 * Es modal: mientras está abierta el documento no cambia.
 */
final class VistaPrevia extends JDialog {

    private static final int SEPARACION = 20;
    private static final String PAGINA_COMPLETA = "Página completa";
    private static final String ANCHO_DE_PAGINA = "Ancho de página";
    private static final String[] ZOOMS = {PAGINA_COMPLETA, ANCHO_DE_PAGINA, "50%", "75%", "100%", "150%", "200%"};

    private final Impresion.Hojas hojas;
    private final Lienzo lienzo = new Lienzo();
    private final JScrollPane scroll = new JScrollPane(lienzo);
    private final JLabel pagina = new JLabel("", SwingConstants.CENTER);
    private final JComboBox<String> zoom = new JComboBox<>(ZOOMS);
    private final JButton anterior = new JButton("< Anterior");
    private final JButton siguiente = new JButton("Siguiente >");
    private float escala = 1f;
    private boolean cambiandoZoom;
    /** Lo que se hace al cerrar con "Imprimir" o "Exportar a PDF" (null si se cerró sin más). */
    private Runnable despues;

    /**
     * Muestra la vista previa y, si se eligió, imprime o exporta al cerrarla.
     *
     * @param imprimir    abre el diálogo de impresión
     * @param exportarPdf exporta a PDF
     */
    static void mostrar(Window padre, StyledDocument doc, Font fuente, String nombre,
                        Runnable imprimir, Runnable exportarPdf) {
        VistaPrevia vista = new VistaPrevia(padre, doc, fuente, nombre, imprimir, exportarPdf);
        vista.setVisible(true); // modal: vuelve al cerrar
        if (vista.despues != null) {
            vista.despues.run();
        }
    }

    private VistaPrevia(Window padre, StyledDocument doc, Font fuente, String nombre,
                        Runnable imprimir, Runnable exportarPdf) {
        super(padre, "Vista previa - " + nombre, ModalityType.APPLICATION_MODAL);
        hojas = new Impresion.Hojas(doc, fuente);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                hojas.close();
            }
        });
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JButton botonImprimir = new JButton("Imprimir...");
        botonImprimir.setToolTipText("Abre el diálogo de impresión (Ctrl+P)");
        botonImprimir.addActionListener(e -> cerrarY(imprimir));
        JButton botonPdf = new JButton("Exportar a PDF...");
        botonPdf.addActionListener(e -> cerrarY(exportarPdf));
        JButton cerrar = new JButton("Cerrar");
        cerrar.setToolTipText("Vuelve al documento (Esc)");
        cerrar.addActionListener(e -> dispose());
        anterior.setToolTipText("Hoja anterior (Re Pág)");
        siguiente.setToolTipText("Hoja siguiente (Av Pág)");
        anterior.addActionListener(e -> irA(paginaActual() - 1));
        siguiente.addActionListener(e -> irA(paginaActual() + 1));
        zoom.setToolTipText("Tamaño de las hojas (Ctrl + rueda del mouse)");
        zoom.setEditable(false);
        zoom.addActionListener(e -> aplicarZoom());
        pagina.setPreferredSize(new Dimension(120, pagina.getPreferredSize().height));

        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        izquierda.add(botonImprimir);
        izquierda.add(botonPdf);
        JPanel centro = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        centro.add(anterior);
        centro.add(pagina);
        centro.add(siguiente);
        centro.add(new JLabel("   Zoom:"));
        centro.add(zoom);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        derecha.add(cerrar);
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBorder(BorderFactory.createCompoundBorder(Tema.borde(0, 0, 1, 0),
                BorderFactory.createEmptyBorder(6, 6, 6, 6)));
        barra.add(izquierda, BorderLayout.WEST);
        barra.add(centro, BorderLayout.CENTER);
        barra.add(derecha, BorderLayout.EAST);

        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(new Color(0x8C8C8C));
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getViewport().addChangeListener(e -> actualizarPagina());
        scroll.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                aplicarZoom(); // "Página completa" y "Ancho de página" dependen del tamaño de la ventana
            }
        });
        lienzo.addMouseWheelListener(e -> {
            if (e.isControlDown()) {
                cambiarZoom(e.getWheelRotation() < 0 ? 1.1f : 1 / 1.1f);
            } else {
                scroll.dispatchEvent(SwingUtilities.convertMouseEvent(lienzo, e, scroll));
            }
        });

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(barra, BorderLayout.NORTH);
        getContentPane().add(scroll, BorderLayout.CENTER);

        atajo(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), this::dispose);
        atajo(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0), () -> irA(paginaActual() - 1));
        atajo(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0), () -> irA(paginaActual() + 1));
        atajo(KeyStroke.getKeyStroke(KeyEvent.VK_HOME, 0), () -> irA(0));
        atajo(KeyStroke.getKeyStroke(KeyEvent.VK_END, 0), () -> irA(hojas.total() - 1));
        atajo(Acciones.ctrl(KeyEvent.VK_P), () -> cerrarY(imprimir));

        Rectangle pantalla = padre != null ? padre.getBounds()
                : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.max(640, pantalla.width * 9 / 10), Math.max(520, pantalla.height * 9 / 10));
        setLocationRelativeTo(padre);
        zoom.setSelectedItem(PAGINA_COMPLETA);
        aplicarZoom();
    }

    private void atajo(KeyStroke tecla, Runnable accion) {
        Object nombre = tecla.toString();
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(tecla, nombre);
        getRootPane().getActionMap().put(nombre, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                accion.run();
            }
        });
    }

    private void cerrarY(Runnable accion) {
        despues = accion;
        dispose();
    }

    // ------------------------------------------------------------------ zoom

    private void aplicarZoom() {
        String elegido = (String) zoom.getSelectedItem();
        if (cambiandoZoom || elegido == null) {
            return; // zoom libre con Ctrl + rueda: se mantiene
        }
        Dimension vista = scroll.getViewport().getExtentSize();
        if (vista.width <= 0 || vista.height <= 0) {
            vista = new Dimension(getWidth() - 40, getHeight() - 120);
        }
        int pagina = paginaActual();
        if (PAGINA_COMPLETA.equals(elegido)) {
            escala = Math.min((vista.width - 2f * SEPARACION) / hojas.ancho(),
                    (vista.height - 2f * SEPARACION) / hojas.alto());
        } else if (ANCHO_DE_PAGINA.equals(elegido)) {
            escala = (vista.width - 2f * SEPARACION) / hojas.ancho();
        } else if (elegido != null) {
            escala = Integer.parseInt(elegido.replace("%", "")) / 100f;
        }
        escala = Math.max(0.1f, Math.min(4f, escala));
        lienzo.revalidate();
        lienzo.repaint();
        SwingUtilities.invokeLater(() -> irA(pagina));
    }

    private void cambiarZoom(float factor) {
        escala = Math.max(0.1f, Math.min(4f, escala * factor));
        cambiandoZoom = true;
        try {
            zoom.setSelectedIndex(-1); // un zoom libre: ninguno de la lista
        } finally {
            cambiandoZoom = false;
        }
        pagina.setToolTipText("Zoom " + Math.round(escala * 100) + "%");
        int actual = paginaActual();
        lienzo.revalidate();
        lienzo.repaint();
        SwingUtilities.invokeLater(() -> irA(actual));
    }

    // ------------------------------------------------------------ navegación

    private int altoHoja() {
        return Math.round(hojas.alto() * escala);
    }

    private int anchoHoja() {
        return Math.round(hojas.ancho() * escala);
    }

    /** Lugar de la hoja {@code i} en el lienzo. */
    private Rectangle lugarDeHoja(int i) {
        int x = Math.max(SEPARACION, (lienzo.getWidth() - anchoHoja()) / 2);
        return new Rectangle(x, SEPARACION + i * (altoHoja() + SEPARACION), anchoHoja(), altoHoja());
    }

    /** La hoja que ocupa el centro de la vista. */
    int paginaActual() {
        Rectangle visible = scroll.getViewport().getViewRect();
        int centro = visible.y + visible.height / 2;
        int i = (centro - SEPARACION / 2) / Math.max(1, altoHoja() + SEPARACION);
        return Math.max(0, Math.min(hojas.total() - 1, i));
    }

    void irA(int indice) {
        int i = Math.max(0, Math.min(hojas.total() - 1, indice));
        Rectangle hoja = lugarDeHoja(i);
        Rectangle visible = scroll.getViewport().getViewRect();
        int y = hoja.y - SEPARACION;
        if (hoja.height + 2 * SEPARACION < visible.height) {
            y = hoja.y - (visible.height - hoja.height) / 2; // centrada
        }
        int maximo = Math.max(0, lienzo.getPreferredSize().height - visible.height);
        scroll.getViewport().setViewPosition(new java.awt.Point(visible.x, Math.max(0, Math.min(maximo, y))));
        actualizarPagina();
    }

    private void actualizarPagina() {
        int actual = paginaActual();
        pagina.setText("Hoja " + (actual + 1) + " de " + hojas.total());
        anterior.setEnabled(actual > 0);
        siguiente.setEnabled(actual < hojas.total() - 1);
    }

    /** Las hojas una debajo de otra; solo se dibujan las que se ven. */
    private final class Lienzo extends JComponent implements Scrollable {

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(anchoHoja() + 2 * SEPARACION, SEPARACION + hojas.total() * (altoHoja() + SEPARACION));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Rectangle zona = g.getClipBounds();
            for (int i = 0; i < hojas.total(); i++) {
                Rectangle hoja = lugarDeHoja(i);
                if (zona != null && !zona.intersects(new Rectangle(hoja.x, hoja.y, hoja.width + 4, hoja.height + 4))) {
                    continue;
                }
                g.setColor(new Color(0, 0, 0, 60));
                g.fillRect(hoja.x + 3, hoja.y + 3, hoja.width, hoja.height); // sombra
                g.setColor(Color.WHITE);
                g.fillRect(hoja.x, hoja.y, hoja.width, hoja.height);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                            RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                            RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                    g2.clipRect(hoja.x, hoja.y, hoja.width, hoja.height);
                    g2.translate(hoja.x, hoja.y);
                    g2.scale(escala, escala);
                    hojas.dibujar(g2, i);
                } finally {
                    g2.dispose();
                }
            }
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientacion, int direccion) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientacion, int direccion) {
            return Math.max(24, altoHoja() + SEPARACION);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            // Si las hojas entran a lo ancho, el lienzo ocupa todo el ancho (y quedan centradas).
            return getParent() != null && getParent().getWidth() > getPreferredSize().width;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }
}
