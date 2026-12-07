package word.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import javax.swing.Icon;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import word.documento.Imagenes;

/**
 * Cambiar el tamaño de las imágenes con el mouse, como en Word: un clic sobre
 * la imagen la selecciona (con un marco y un cuadrito en la esquina) y
 * arrastrando ese cuadrito se agranda o se achica, sin deformarla.
 * <p>
 * El cambio es una edición más: se deshace con Ctrl+Z. La imagen original se
 * conserva, así que agrandarla de nuevo no la deja borrosa.
 */
final class AjusteDeImagenes extends MouseAdapter implements Highlighter.HighlightPainter {

    private static final int ASA = 9;
    private static final int ANCHO_MINIMO = 16;
    private static final Color AZUL = new Color(0x2B, 0x6C, 0xD6);

    private final JTextPane editor;
    private final DoubleSupplier escala;
    private final Consumer<Runnable> comoUnaEdicion;
    /** Posición de la imagen seleccionada, o -1. */
    private int seleccionada = -1;
    private Object marca;
    /** Mientras se arrastra: el tamaño nuevo que se muestra, y desde dónde empezó. */
    private Rectangle arrastre;
    private Rectangle inicial;
    private Point desde;
    private Cursor cursorAnterior;
    /** El clic que seleccionó la imagen: al soltarlo, el cursor de texto no debe moverse. */
    private boolean soltarPropio;

    private AjusteDeImagenes(JTextPane editor, DoubleSupplier escala, Consumer<Runnable> comoUnaEdicion) {
        this.editor = editor;
        this.escala = escala;
        this.comoUnaEdicion = comoUnaEdicion;
    }

    /**
     * @param escala         escala con que se dibuja el documento (zoom)
     * @param comoUnaEdicion ejecuta un cambio como una sola edición para deshacer
     */
    static void instalar(JTextPane editor, DoubleSupplier escala, Consumer<Runnable> comoUnaEdicion) {
        AjusteDeImagenes ajuste = new AjusteDeImagenes(editor, escala, comoUnaEdicion);
        // Este oyente tiene que actuar antes que el del cursor, para que un clic
        // sobre la imagen la seleccione en vez de solo mover el cursor.
        MouseListener[] previos = editor.getMouseListeners();
        MouseMotionListener[] previosMovimiento = editor.getMouseMotionListeners();
        for (MouseListener l : previos) {
            editor.removeMouseListener(l);
        }
        for (MouseMotionListener l : previosMovimiento) {
            editor.removeMouseMotionListener(l);
        }
        editor.addMouseListener(ajuste);
        editor.addMouseMotionListener(ajuste);
        for (MouseListener l : previos) {
            editor.addMouseListener(l);
        }
        for (MouseMotionListener l : previosMovimiento) {
            editor.addMouseMotionListener(l);
        }
        editor.addCaretListener(e -> ajuste.revisarSeleccion());
        editor.addPropertyChangeListener("highlighter", e -> {
            ajuste.marca = null; // las marcas estaban en el resaltador anterior
            ajuste.seleccionada = -1;
            // Al cambiar el tema se reemplaza todo (cursor incluido): se revisa cuando termine.
            SwingUtilities.invokeLater(ajuste::revisarSeleccion);
        });
    }

    private StyledDocument documento() {
        return editor.getStyledDocument();
    }

    private Icon imagenEn(int posicion) {
        if (posicion < 0 || posicion >= documento().getLength()) {
            return null;
        }
        return StyleConstants.getIcon(documento().getCharacterElement(posicion).getAttributes());
    }

    /** Dónde se ve la imagen que está en {@code posicion}. */
    private Rectangle lugarDe(int posicion) {
        Icon icono = imagenEn(posicion);
        if (icono == null) {
            return null;
        }
        try {
            Rectangle r = editor.modelToView2D(posicion).getBounds();
            double z = escala.getAsDouble();
            int ancho = (int) Math.round(icono.getIconWidth() * z);
            int alto = (int) Math.round(icono.getIconHeight() * z);
            // La imagen se apoya sobre la base de la línea.
            return new Rectangle(r.x, r.y + r.height - alto, ancho, alto);
        } catch (BadLocationException e) {
            return null;
        }
    }

    private static Rectangle asa(Rectangle imagen) {
        return new Rectangle(imagen.x + imagen.width - ASA / 2 - 1, imagen.y + imagen.height - ASA / 2 - 1, ASA, ASA);
    }

    /** La imagen bajo el mouse, o -1. */
    private int imagenBajo(Point punto) {
        int pos = editor.viewToModel2D(punto);
        for (int candidata : new int[] {pos, pos - 1}) {
            Rectangle lugar = lugarDe(candidata);
            if (lugar != null && lugar.contains(punto)) {
                return candidata;
            }
        }
        return -1;
    }

    /** Muestra el marco solo cuando lo seleccionado es exactamente una imagen. */
    private void revisarSeleccion() {
        if (editor.getCaret() == null) {
            return;
        }
        int inicio = editor.getSelectionStart();
        boolean unaImagen = editor.getSelectionEnd() - inicio == 1 && imagenEn(inicio) != null;
        int nueva = unaImagen ? inicio : -1;
        if (nueva == seleccionada && (marca != null) == unaImagen) {
            return;
        }
        Highlighter resaltador = editor.getHighlighter();
        if (marca != null && resaltador != null) {
            resaltador.removeHighlight(marca);
            marca = null;
        }
        seleccionada = nueva;
        if (unaImagen && resaltador != null) {
            try {
                marca = resaltador.addHighlight(inicio, inicio + 1, this);
            } catch (BadLocationException e) {
                seleccionada = -1;
            }
        }
        editor.repaint();
    }

    // ----------------------------------------------------------------- mouse

    @Override
    public void mousePressed(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e) || !editor.isEditable()) {
            return;
        }
        Rectangle lugar = seleccionada >= 0 ? lugarDe(seleccionada) : null;
        if (lugar != null && asa(lugar).contains(e.getPoint())) {
            desde = e.getPoint();
            inicial = lugar;
            arrastre = new Rectangle(lugar);
            e.consume(); // que el cursor no se mueva ni seleccione texto
            return;
        }
        int imagen = imagenBajo(e.getPoint());
        if (imagen >= 0) {
            editor.requestFocusInWindow();
            editor.select(imagen, imagen + 1);
            soltarPropio = true;
            e.consume();
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (arrastre == null) {
            return;
        }
        // Se toma el mayor de los dos movimientos para mantener la proporción.
        double proporcion = inicial.height / (double) inicial.width;
        int porAncho = inicial.width + (e.getX() - desde.x);
        int porAlto = (int) Math.round((inicial.height + (e.getY() - desde.y)) / proporcion);
        int ancho = Math.max(ANCHO_MINIMO, Math.max(porAncho, porAlto));
        Rectangle anterior = new Rectangle(arrastre);
        arrastre.setSize(ancho, (int) Math.round(ancho * proporcion));
        arrastre.y = inicial.y + inicial.height - arrastre.height;
        editor.repaint(anterior.union(arrastre).union(inicial));
        e.consume();
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (soltarPropio) {
            // DefaultCaret mueve el cursor al soltar cuando el clic fue consumido: se evita.
            soltarPropio = false;
            e.consume();
            return;
        }
        if (arrastre == null) {
            return;
        }
        Rectangle nuevo = arrastre;
        arrastre = null;
        e.consume();
        int posicion = seleccionada;
        Icon icono = imagenEn(posicion);
        if (icono == null || nuevo.width == inicial.width) {
            editor.repaint();
            return;
        }
        double z = escala.getAsDouble();
        int ancho = (int) Math.round(nuevo.width / z);
        int alto = (int) Math.round(nuevo.height / z);
        comoUnaEdicion.accept(() -> documento().setCharacterAttributes(posicion, 1,
                Imagenes.comoAtributos(Imagenes.conTamanio(icono, ancho, alto)), false));
        editor.select(posicion, posicion + 1);
        editor.repaint();
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        Rectangle lugar = seleccionada >= 0 ? lugarDe(seleccionada) : null;
        boolean sobreAsa = lugar != null && asa(lugar).contains(e.getPoint());
        if (sobreAsa && cursorAnterior == null) {
            cursorAnterior = editor.getCursor();
            editor.setCursor(Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR));
        } else if (!sobreAsa && cursorAnterior != null) {
            editor.setCursor(cursorAnterior);
            cursorAnterior = null;
        }
    }

    // --------------------------------------------------------------- dibujo

    /** Marco alrededor de la imagen seleccionada, con el cuadrito para agrandarla. */
    @Override
    public void paint(Graphics g, int p0, int p1, Shape limites, JTextComponent c) {
        Rectangle lugar = lugarDe(p0);
        if (lugar == null) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setColor(AZUL);
            g2.drawRect(lugar.x, lugar.y, lugar.width - 1, lugar.height - 1);
            Rectangle asa = asa(lugar);
            g2.setColor(Color.WHITE);
            g2.fill(asa);
            g2.setColor(AZUL);
            g2.draw(asa);
            if (arrastre != null) {
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f,
                        new float[] {4f, 3f}, 0f));
                g2.drawRect(arrastre.x, arrastre.y, arrastre.width - 1, arrastre.height - 1);
            }
        } finally {
            g2.dispose();
        }
    }
}
