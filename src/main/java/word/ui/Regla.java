package word.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import javax.swing.JComponent;
import javax.swing.JTextPane;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.TabSet;
import javax.swing.text.TabStop;
import word.documento.Tablas;

/**
 * Regla horizontal sobre la hoja, en centímetros, como la de Word. Muestra
 * los márgenes y, para el párrafo del cursor, sus sangrías y tabulaciones:
 * <ul>
 * <li>triángulo de arriba: sangría de primera línea;</li>
 * <li>triángulo de abajo: sangría francesa (las demás líneas); el cuadrito
 * debajo mueve las dos juntas;</li>
 * <li>triángulo de la derecha: sangría derecha;</li>
 * <li>clic en la regla: agrega una tabulación; arrastrarla fuera la quita.</li>
 * </ul>
 * Los cambios van a todos los párrafos elegidos y se deshacen de una vez.
 */
final class Regla extends JComponent {

    static final int ALTO = 24;
    /** Píxeles por centímetro con zoom 100%. */
    private static final float PIXELES_POR_CM = 96f / 2.54f;
    /** Las marcas se mueven de a un cuarto de centímetro (como Word sin Alt). */
    private static final float PASO = PIXELES_POR_CM / 4f;
    private static final int TOLERANCIA = 5;

    private enum Marca { PRIMERA, COLGANTE, IZQUIERDA, DERECHA, TABULACION }

    private final JTextPane editor;
    private final DoubleSupplier zoom;
    private final Consumer<Runnable> comoUnaEdicion;

    // Lo que se está arrastrando
    private Marca arrastrada;
    private int tabulacion = -1;
    private int xArrastre;
    private boolean fuera;

    Regla(JTextPane editor, DoubleSupplier zoom, Consumer<Runnable> comoUnaEdicion) {
        this.editor = editor;
        this.zoom = zoom;
        this.comoUnaEdicion = comoUnaEdicion;
        setOpaque(true);
        setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
        setToolTipText(""); // activa getToolTipText(MouseEvent)

        editor.addCaretListener(e -> repaint());
        editor.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                repaint();
            }

            @Override
            public void componentMoved(ComponentEvent e) {
                repaint();
            }
        });
        editor.addPropertyChangeListener("border", e -> repaint()); // cambió el zoom o los márgenes
        DocumentListener cambios = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                repaint();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                repaint();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                repaint();
            }
        };
        editor.getDocument().addDocumentListener(cambios);
        editor.addPropertyChangeListener("document", e -> {
            if (e.getOldValue() instanceof javax.swing.text.Document viejo) {
                viejo.removeDocumentListener(cambios);
            }
            if (e.getNewValue() instanceof javax.swing.text.Document nuevo) {
                nuevo.addDocumentListener(cambios);
            }
            repaint();
        });

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                presionar(e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                arrastrar(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                soltar(e);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(super.getPreferredSize().width, ALTO);
    }

    // ------------------------------------------------------------- geometría

    private float z() {
        return (float) zoom.getAsDouble();
    }

    /** Borde izquierdo del texto (el margen izquierdo de la hoja). */
    private int textoIzquierda() {
        Insets i = editor.getInsets();
        return editor.getX() + i.left;
    }

    private int textoDerecha() {
        Insets i = editor.getInsets();
        return editor.getX() + editor.getWidth() - i.right;
    }

    /** El párrafo del cursor, o null si es una fila de tabla (no tiene sangrías propias). */
    private Element parrafo() {
        StyledDocument doc = editor.getStyledDocument();
        Element p = doc.getParagraphElement(editor.getCaretPosition());
        return Tablas.posicionDeFila(doc, p) >= 0 ? null : p;
    }

    /** Posiciones en pantalla de las marcas del párrafo: primera, izquierda, derecha. */
    private int[] posiciones(AttributeSet a) {
        float z = z();
        int izquierda = textoIzquierda() + Math.round(StyleConstants.getLeftIndent(a) * z);
        int primera = izquierda + Math.round(StyleConstants.getFirstLineIndent(a) * z);
        int derecha = textoDerecha() - Math.round(StyleConstants.getRightIndent(a) * z);
        return new int[] {primera, izquierda, derecha};
    }

    private static TabStop[] tabulaciones(AttributeSet a) {
        TabSet tabs = StyleConstants.getTabSet(a);
        TabStop[] lista = new TabStop[tabs == null ? 0 : tabs.getTabCount()];
        for (int i = 0; i < lista.length; i++) {
            lista[i] = tabs.getTab(i);
        }
        return lista;
    }

    private int xDeTabulacion(AttributeSet a, TabStop t) {
        return posiciones(a)[1] + Math.round(t.getPosition() * z());
    }

    /** Ajusta una posición de pantalla al cuarto de centímetro más cercano (contado desde el margen). */
    private int ajustar(int x) {
        float paso = PASO * z();
        int base = textoIzquierda();
        return base + Math.round(Math.round((x - base) / paso) * paso);
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Tema.fondoEscritorio());
            g2.fillRect(0, 0, getWidth(), getHeight());
            int hojaX = editor.getX();
            int hojaFin = hojaX + editor.getWidth();
            int izquierda = textoIzquierda();
            int derecha = textoDerecha();
            int arriba = 3;
            int abajo = ALTO - 3;
            g2.setColor(new Color(0xD4D4D4)); // márgenes
            g2.fillRect(hojaX, arriba, hojaFin - hojaX, abajo - arriba);
            g2.setColor(Color.WHITE);
            g2.fillRect(izquierda, arriba, derecha - izquierda, abajo - arriba);
            g2.setColor(new Color(0xA0A0A0));
            g2.drawRect(hojaX, arriba, hojaFin - hojaX - 1, abajo - arriba);

            // Marcas cada cuarto de centímetro, con el número en cada centímetro.
            float cm = PIXELES_POR_CM * z();
            FontMetrics fm = g2.getFontMetrics(getFont());
            g2.setFont(getFont());
            g2.setColor(new Color(0x505050));
            int medio = (arriba + abajo) / 2;
            int desde = (int) Math.floor((hojaX - izquierda) / cm * 4);
            int hasta = (int) Math.ceil((hojaFin - izquierda) / cm * 4);
            for (int k = desde; k <= hasta; k++) {
                int x = izquierda + Math.round(k * cm / 4);
                if (x < hojaX || x > hojaFin || k == 0) {
                    continue;
                }
                if (k % 4 == 0) {
                    if (cm >= 18) {
                        String n = String.valueOf(Math.abs(k / 4));
                        g2.drawString(n, x - fm.stringWidth(n) / 2, medio + fm.getAscent() / 2 - 1);
                    } else {
                        g2.drawLine(x, medio - 3, x, medio + 3);
                    }
                } else if (k % 2 == 0) {
                    g2.drawLine(x, medio - 2, x, medio + 2);
                } else if (cm >= 24) {
                    g2.drawLine(x, medio, x, medio);
                }
            }

            Element p = parrafo();
            if (p != null && editor.isEditable()) {
                dibujarMarcas(g2, p.getAttributes(), arriba, abajo);
            }
        } finally {
            g2.dispose();
        }
    }

    private void dibujarMarcas(Graphics2D g, AttributeSet a, int arriba, int abajo) {
        int[] x = posiciones(a);
        int primera = arrastrada == Marca.PRIMERA ? xArrastre : x[0];
        int izquierda = x[1];
        int colgante = x[1];
        if (arrastrada == Marca.COLGANTE) {
            colgante = xArrastre;
            izquierda = xArrastre;
        } else if (arrastrada == Marca.IZQUIERDA) {
            primera = x[0] + (xArrastre - x[1]);
            colgante = xArrastre;
            izquierda = xArrastre;
        }
        int derecha = arrastrada == Marca.DERECHA ? xArrastre : x[2];

        TabStop[] tabs = tabulaciones(a);
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(0x303030));
        for (int i = 0; i < tabs.length; i++) {
            if (arrastrada == Marca.TABULACION && i == tabulacion) {
                continue;
            }
            dibujarTabulacion(g, x[1] + Math.round(tabs[i].getPosition() * z()), abajo, tabs[i].getAlignment());
        }
        if (arrastrada == Marca.TABULACION && !fuera) {
            dibujarTabulacion(g, xArrastre, abajo, tabs.length > tabulacion && tabulacion >= 0
                    ? tabs[tabulacion].getAlignment() : TabStop.ALIGN_LEFT);
        }
        g.setStroke(new BasicStroke(1f));

        triangulo(g, primera, arriba, true);
        triangulo(g, colgante, abajo - 5, false);
        // cuadrito: mueve las dos sangrías juntas
        g.setColor(new Color(0xE8E8E8));
        g.fillRect(izquierda - 4, abajo - 5, 8, 5);
        g.setColor(new Color(0x606060));
        g.drawRect(izquierda - 4, abajo - 5, 8, 5);
        triangulo(g, derecha, abajo - 5, false);

        if (arrastrada != null && !fuera) {
            // línea guía sobre la hoja
            g.setColor(new Color(0x2B579A));
            g.drawLine(xArrastre, 0, xArrastre, getHeight());
        }
    }

    private static void dibujarTabulacion(Graphics2D g, int x, int abajo, int alineacion) {
        int y = abajo - 3;
        switch (alineacion) {
            case TabStop.ALIGN_RIGHT -> {
                g.drawLine(x, y - 6, x, y);
                g.drawLine(x - 5, y, x, y);
            }
            case TabStop.ALIGN_CENTER -> {
                g.drawLine(x, y - 6, x, y);
                g.drawLine(x - 4, y, x + 4, y);
            }
            default -> {
                g.drawLine(x, y - 6, x, y);
                g.drawLine(x, y, x + 5, y);
            }
        }
    }

    /** Triángulo de sangría: con la punta hacia abajo (arriba de la regla) o hacia arriba. */
    private static void triangulo(Graphics2D g, int x, int y, boolean haciaAbajo) {
        Polygon t = haciaAbajo
                ? new Polygon(new int[] {x - 5, x + 5, x}, new int[] {y, y, y + 6}, 3)
                : new Polygon(new int[] {x - 5, x + 5, x}, new int[] {y, y, y - 6}, 3);
        g.setColor(new Color(0xE8E8E8));
        g.fillPolygon(t);
        g.setColor(new Color(0x606060));
        g.drawPolygon(t);
    }

    // ------------------------------------------------------------------ mouse

    /** La marca bajo el mouse (y en {@code indice[0]} la tabulación), o null. */
    private Marca marcaEn(int x, int y, int[] indice) {
        Element p = parrafo();
        if (p == null || !editor.isEditable()) {
            return null;
        }
        AttributeSet a = p.getAttributes();
        TabStop[] tabs = tabulaciones(a);
        for (int i = 0; i < tabs.length; i++) {
            if (Math.abs(x - xDeTabulacion(a, tabs[i])) <= TOLERANCIA && y >= ALTO / 2) {
                indice[0] = i;
                return Marca.TABULACION;
            }
        }
        int[] pos = posiciones(a);
        if (Math.abs(x - pos[0]) <= TOLERANCIA && y < ALTO / 2) {
            return Marca.PRIMERA;
        }
        if (Math.abs(x - pos[1]) <= TOLERANCIA && y >= ALTO - 8) {
            return Marca.IZQUIERDA;
        }
        if (Math.abs(x - pos[1]) <= TOLERANCIA && y >= ALTO / 2) {
            return Marca.COLGANTE;
        }
        if (Math.abs(x - pos[2]) <= TOLERANCIA && y >= ALTO / 2) {
            return Marca.DERECHA;
        }
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Marca m = marcaEn(e.getX(), e.getY(), new int[1]);
        if (m == null) {
            return parrafo() != null && e.getX() > textoIzquierda() && e.getX() < textoDerecha()
                    ? "Clic para poner una tabulación" : null;
        }
        return switch (m) {
            case PRIMERA -> "Sangría de primera línea";
            case COLGANTE -> "Sangría francesa";
            case IZQUIERDA -> "Sangría izquierda";
            case DERECHA -> "Sangría derecha";
            case TABULACION -> "Tabulación (arrástrala fuera de la regla para quitarla)";
        };
    }

    private void presionar(MouseEvent e) {
        if (!javax.swing.SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        int[] indice = {-1};
        Marca m = marcaEn(e.getX(), e.getY(), indice);
        if (m == null && parrafo() != null && editor.isEditable()
                && e.getX() > textoIzquierda() && e.getX() < textoDerecha()) {
            // Clic en la regla: tabulación nueva en ese lugar.
            m = Marca.TABULACION;
            indice[0] = -1;
        }
        if (m == null) {
            return;
        }
        arrastrada = m;
        tabulacion = indice[0];
        fuera = false;
        xArrastre = ajustar(e.getX());
        repaint();
    }

    private void arrastrar(MouseEvent e) {
        if (arrastrada == null) {
            return;
        }
        xArrastre = ajustar(Math.max(editor.getX(), Math.min(editor.getX() + editor.getWidth(), e.getX())));
        fuera = arrastrada == Marca.TABULACION && (e.getY() > ALTO + 12 || e.getY() < -12);
        repaint();
    }

    private void soltar(MouseEvent e) {
        if (arrastrada == null) {
            return;
        }
        Marca m = arrastrada;
        int x = xArrastre;
        int indice = tabulacion;
        boolean quitar = fuera;
        arrastrada = null;
        tabulacion = -1;
        Element p = parrafo();
        if (p != null) {
            aplicar(p.getAttributes(), m, x, indice, quitar);
        }
        repaint();
        editor.requestFocusInWindow();
    }

    /** Pasa el cambio de la marca a todos los párrafos elegidos. */
    private void aplicar(AttributeSet a, Marca m, int x, int indice, boolean quitar) {
        float z = z();
        float izquierda = StyleConstants.getLeftIndent(a);
        float primera = StyleConstants.getFirstLineIndent(a);
        float derecha = StyleConstants.getRightIndent(a);
        float anchoTexto = (textoDerecha() - textoIzquierda()) / z;
        float enPuntos = (x - textoIzquierda()) / z; // desde el margen izquierdo, sin zoom
        SimpleAttributeSet cambio = new SimpleAttributeSet();
        switch (m) {
            case PRIMERA -> StyleConstants.setFirstLineIndent(cambio, Math.max(0, enPuntos) - izquierda);
            case COLGANTE -> {
                // La primera línea se queda donde estaba; las demás se mueven.
                float nueva = Math.max(0, Math.min(enPuntos, anchoTexto - derecha - PASO));
                StyleConstants.setLeftIndent(cambio, nueva);
                StyleConstants.setFirstLineIndent(cambio, Math.max(-nueva, izquierda + primera - nueva));
            }
            case IZQUIERDA -> {
                float nueva = Math.max(Math.max(0, -primera), Math.min(enPuntos, anchoTexto - derecha - PASO));
                StyleConstants.setLeftIndent(cambio, nueva);
            }
            case DERECHA -> StyleConstants.setRightIndent(cambio,
                    Math.max(0, Math.min(anchoTexto - enPuntos, anchoTexto - izquierda - PASO)));
            case TABULACION -> {
                List<TabStop> tabs = new ArrayList<>(List.of(tabulaciones(a)));
                TabStop anterior = indice >= 0 && indice < tabs.size() ? tabs.remove(indice) : null;
                if (!quitar) {
                    float posicion = enPuntos - izquierda; // Swing mide las tabulaciones desde la sangría
                    if (posicion > 0) {
                        tabs.removeIf(t -> Math.abs(t.getPosition() - posicion) < 1);
                        tabs.add(new TabStop(posicion, anterior == null ? TabStop.ALIGN_LEFT : anterior.getAlignment(),
                                anterior == null ? TabStop.LEAD_NONE : anterior.getLeader()));
                    }
                }
                tabs.sort((t1, t2) -> Float.compare(t1.getPosition(), t2.getPosition()));
                StyleConstants.setTabSet(cambio, new TabSet(tabs.toArray(new TabStop[0])));
            }
            default -> {
                return;
            }
        }
        StyledDocument doc = editor.getStyledDocument();
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        comoUnaEdicion.accept(() -> {
            Element raiz = doc.getDefaultRootElement();
            for (int i = raiz.getElementIndex(inicio); i <= raiz.getElementIndex(fin); i++) {
                Element parrafo = raiz.getElement(i);
                if (Tablas.posicionDeFila(doc, parrafo) < 0) {
                    doc.setParagraphAttributes(parrafo.getStartOffset(), 0, cambio, false);
                }
            }
        });
    }
}
