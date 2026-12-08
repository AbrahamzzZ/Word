package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.JTextPane;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.StyledDocument;
import word.documento.EdicionTexto;

/**
 * Barra inferior con la página actual, el número de palabras y caracteres, la posición del cursor y el zoom.
 * <p>
 * Las actualizaciones se agrupan con un temporizador para no recontar el
 * documento entero en cada tecla.
 */
final class BarraEstado extends JPanel {

    /** Por debajo de este ancho se oculta la posición del cursor para que no se encime con el zoom. */
    private static final int ANCHO_COMPACTO = 640;

    private final JLabel pagina = Tema.etiquetaSecundaria("", SwingConstants.LEFT);
    private final JLabel conteo = Tema.etiquetaSecundaria("", SwingConstants.LEFT);
    private final JLabel posicion = Tema.etiquetaSecundaria("", SwingConstants.LEFT);
    private final JLabel zoom = Tema.etiquetaSecundaria("100%", SwingConstants.RIGHT);
    private final javax.swing.event.CaretListener alMoverCursor = e -> programarActualizacion();
    private final JSlider deslizadorZoom;
    private final Timer temporizador = new Timer(150, e -> actualizar());
    private boolean ajustandoZoom;
    private JTextPane editor;

    /**
     * @param cambiarZoom se llama con el porcentaje elegido con los controles de zoom
     * @param zoomMinimo  porcentaje mínimo permitido
     * @param zoomMaximo  porcentaje máximo permitido
     */
    BarraEstado(IntConsumer cambiarZoom, int zoomMinimo, int zoomMaximo, int paso) {
        super(new BorderLayout());
        setBorder(BorderFactory.createCompoundBorder(
                Tema.borde(1, 0, 0, 0),
                BorderFactory.createEmptyBorder(3, 10, 3, 6)));

        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 0));
        izquierda.setOpaque(false);
        for (JLabel etiqueta : new JLabel[] {pagina, conteo, posicion, zoom}) {
            etiqueta.setFont(etiqueta.getFont().deriveFont(12f));
        }
        izquierda.add(pagina);
        izquierda.add(conteo);
        izquierda.add(posicion);
        add(izquierda, BorderLayout.CENTER);

        deslizadorZoom = new JSlider(zoomMinimo, zoomMaximo, 100);
        deslizadorZoom.setOpaque(false);
        deslizadorZoom.setFocusable(false);
        deslizadorZoom.setPreferredSize(new Dimension(120, deslizadorZoom.getPreferredSize().height));
        deslizadorZoom.setToolTipText("Zoom (también con Ctrl + rueda del mouse)");
        deslizadorZoom.addChangeListener(e -> {
            if (!ajustandoZoom) {
                // Se redondea al paso para que el zoom no quede en valores como 137%.
                cambiarZoom.accept(Math.round(deslizadorZoom.getValue() / (float) paso) * paso);
            }
        });
        zoom.setPreferredSize(new Dimension(42, zoom.getPreferredSize().height));

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        derecha.setOpaque(false);
        derecha.add(botonZoom("−", "Alejar", () -> cambiarZoom.accept(deslizadorZoom.getValue() - paso)));
        derecha.add(deslizadorZoom);
        derecha.add(botonZoom("+", "Acercar", () -> cambiarZoom.accept(deslizadorZoom.getValue() + paso)));
        derecha.add(zoom);
        add(derecha, BorderLayout.EAST);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                posicion.setVisible(getWidth() >= ANCHO_COMPACTO);
            }
        });

        temporizador.setRepeats(false);
    }

    @Override
    public Color getBackground() {
        return Tema.fondoBarras();
    }

    /** Cambia el editor del que se muestran los datos (al cambiar de pestaña). */
    void setEditor(JTextPane nuevo) {
        if (editor != null) {
            editor.removeCaretListener(alMoverCursor);
        }
        editor = nuevo;
        editor.addCaretListener(alMoverCursor);
        actualizar();
    }

    private static JButton botonZoom(String texto, String ayuda, Runnable accion) {
        JButton boton = new JButton(texto) {
            @Override
            public Color getForeground() {
                return Tema.textoSecundario();
            }
        };
        boton.setToolTipText(ayuda);
        boton.setFocusable(false);
        boton.setBorderPainted(false);
        boton.setContentAreaFilled(false);
        boton.setMargin(new Insets(0, 4, 0, 4));
        boton.setFont(boton.getFont().deriveFont(Font.BOLD, 14f));
        boton.addActionListener(e -> accion.run());
        return boton;
    }

    /** Pide recalcular la barra en cuanto el usuario deje de escribir un instante. */
    void programarActualizacion() {
        temporizador.restart();
    }

    void setZoom(int porcentaje) {
        zoom.setText(porcentaje + "%");
        ajustandoZoom = true;
        try {
            deslizadorZoom.setValue(porcentaje);
        } finally {
            ajustandoZoom = false;
        }
    }

    private void actualizar() {
        if (editor == null) {
            return;
        }
        StyledDocument doc = editor.getStyledDocument();
        String texto = word.documento.Tablas.textoPlano(doc); // con el texto de las celdas
        String resumen = describir(texto);

        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        if (inicio != fin) {
            try {
                resumen = "Selección: " + describir(doc.getText(inicio, fin - inicio)) + "  (de " + resumen + ")";
            } catch (BadLocationException e) {
                // La selección quedó desfasada; se muestra solo el total.
            }
        }
        conteo.setText(resumen);

        int cursor = editor.getCaretPosition();
        Element raiz = doc.getDefaultRootElement();
        int linea = raiz.getElementIndex(cursor);
        int columna = cursor - raiz.getElement(linea).getStartOffset();
        posicion.setText("Línea " + (linea + 1) + ", columna " + (columna + 1));

        int y = 0;
        try {
            java.awt.geom.Rectangle2D lugar = editor.modelToView2D(cursor);
            y = lugar == null ? 0 : (int) lugar.getY();
        } catch (BadLocationException e) {
            // se queda en la primera página
        }
        int[] paginas = Paginacion.paginaYTotal(editor, y);
        pagina.setText("Página " + paginas[0] + " de " + paginas[1]);
    }

    private static String describir(String texto) {
        int palabras = EdicionTexto.contarPalabras(texto);
        // Los saltos de línea y de página no cuentan como caracteres.
        int caracteres = texto.length() - (int) texto.chars().filter(c -> c == '\n' || c == '\f').count();
        return palabras + (palabras == 1 ? " palabra, " : " palabras, ")
                + caracteres + (caracteres == 1 ? " carácter" : " caracteres");
    }
}
