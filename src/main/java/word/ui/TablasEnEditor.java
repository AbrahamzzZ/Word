package word.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Element;
import javax.swing.text.StyledDocument;
import javax.swing.undo.UndoManager;
import word.documento.Tablas;
import word.documento.Tablas.Celda;
import word.documento.Tablas.Combinacion;
import word.documento.Tablas.Fila;
import word.documento.Tablas.Rango;

/**
 * Las tablas con el mouse y el teclado, como en Word:
 * <ul>
 * <li>Un clic en una celda permite escribir en ella (con todo el formato de
 * la cinta). Tab y Mayús+Tab pasan a la celda siguiente o anterior; Tab en la
 * última celda agrega una fila. Las flechas salen de la celda por los bordes.</li>
 * <li>Arrastrando sobre varias celdas (o con Mayús+clic) se eligen, para
 * combinarlas, sombrearlas o borrar su contenido con Supr.</li>
 * <li>Arrastrando el borde entre dos columnas se cambia su ancho.</li>
 * </ul>
 * Lo que se escribe en una celda se guarda en el documento a medida que se
 * escribe; todo lo escrito en una celda se deshace de una vez.
 */
final class TablasEnEditor extends MouseAdapter {

    /** Propiedad del editor con el campo de la celda que se está escribiendo (o null). */
    static final String CELDA_ACTIVA = "word.celdaActiva";
    private static final String CLAVE = "word.tablasEnEditor";
    private static final int TOLERANCIA_BORDE = 3;

    /** Una celda: la posición de su fila en el documento y su número en la fila. */
    record Lugar(int fila, int celda) {
    }

    private final JTextPane editor;
    private final DoubleSupplier zoom;
    private final Consumer<Runnable> comoUnaEdicion;
    private final Runnable abrirGrupo;
    private final Runnable cerrarGrupo;
    private Supplier<JPopupMenu> menu;

    /** La celda que se está escribiendo. */
    private Edicion edicion;
    /** Arrastre de un borde de columna. */
    private int filaDelBorde = -1;
    private int borde;
    private float[] anchosIniciales;
    private int xInicial;
    private JComponent guia;
    /** Elegir celdas arrastrando: la celda donde empezó. */
    private Lugar ancla;
    private boolean eligiendo;
    private boolean soltarPropio;
    private Cursor cursorAnterior;
    /** El cursor se movió con el teclado (para entrar a las celdas con las flechas). */
    private boolean conTeclado;

    private TablasEnEditor(JTextPane editor, DoubleSupplier zoom, Consumer<Runnable> comoUnaEdicion,
                           Runnable abrirGrupo, Runnable cerrarGrupo) {
        this.editor = editor;
        this.zoom = zoom;
        this.comoUnaEdicion = comoUnaEdicion;
        this.abrirGrupo = abrirGrupo;
        this.cerrarGrupo = cerrarGrupo;
    }

    /**
     * @param comoUnaEdicion ejecuta un cambio como una sola edición para deshacer
     * @param abrirGrupo     desde aquí, las ediciones se juntan en una sola (mientras se escribe una celda)
     * @param cerrarGrupo    termina ese grupo
     */
    static TablasEnEditor instalar(JTextPane editor, DoubleSupplier zoom, Consumer<Runnable> comoUnaEdicion,
                                   Runnable abrirGrupo, Runnable cerrarGrupo) {
        TablasEnEditor tablas = new TablasEnEditor(editor, zoom, comoUnaEdicion, abrirGrupo, cerrarGrupo);
        // Tiene que actuar antes que el cursor de texto, como el ajuste de imágenes.
        MouseListener[] previos = editor.getMouseListeners();
        MouseMotionListener[] previosMovimiento = editor.getMouseMotionListeners();
        for (MouseListener l : previos) {
            editor.removeMouseListener(l);
        }
        for (MouseMotionListener l : previosMovimiento) {
            editor.removeMouseMotionListener(l);
        }
        editor.addMouseListener(tablas);
        editor.addMouseMotionListener(tablas);
        for (MouseListener l : previos) {
            editor.addMouseListener(l);
        }
        for (MouseMotionListener l : previosMovimiento) {
            editor.addMouseMotionListener(l);
        }
        editor.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                tablas.teclaEnElDocumento(e);
            }

            @Override
            public void keyTyped(KeyEvent e) {
                tablas.escrituraSobreFila(e);
            }
        });
        editor.addCaretListener(e -> tablas.cursorMovido());
        editor.addPropertyChangeListener("document", e -> {
            tablas.cerrar(false);
            tablas.limpiarSeleccion();
        });
        editor.putClientProperty(CLAVE, tablas);
        return tablas;
    }

    /** El manejo de tablas de un editor (o null si no tiene). */
    static TablasEnEditor de(JTextPane editor) {
        return editor.getClientProperty(CLAVE) instanceof TablasEnEditor t ? t : null;
    }

    /** Menú que aparece con clic derecho sobre una tabla. */
    void setMenu(Supplier<JPopupMenu> menu) {
        this.menu = menu;
    }

    private StyledDocument doc() {
        return editor.getStyledDocument();
    }

    private float z() {
        return (float) zoom.getAsDouble();
    }

    // ============================================================ dónde

    /** Dónde se ve la fila que está en {@code posicion}. */
    Rectangle lugarDeFila(int posicion) {
        Fila fila = Tablas.filaEn(doc(), posicion);
        if (fila == null) {
            return null;
        }
        try {
            Rectangle r = editor.modelToView2D(posicion).getBounds();
            return new Rectangle(r.x, r.y, Math.round(fila.ancho() * z()), r.height);
        } catch (BadLocationException e) {
            return null;
        }
    }

    /** Dónde se ve una celda. */
    Rectangle lugarDeCelda(Lugar lugar) {
        Rectangle fila = lugarDeFila(lugar.fila());
        if (fila == null) {
            return null;
        }
        Rectangle[] celdas = VistaFila.celdas(Tablas.filaEn(doc(), lugar.fila()), fila, z());
        return lugar.celda() < celdas.length ? celdas[lugar.celda()] : null;
    }

    /** La celda bajo un punto del editor, o null. */
    Lugar celdaEn(Point punto) {
        int pos = editor.viewToModel2D(punto);
        for (int candidata : new int[] {pos, pos - 1}) {
            Rectangle fila = lugarDeFila(candidata);
            if (fila != null && fila.contains(punto)) {
                Rectangle[] celdas = VistaFila.celdas(Tablas.filaEn(doc(), candidata), fila, z());
                for (int i = 0; i < celdas.length; i++) {
                    if (punto.x >= celdas[i].x && punto.x < celdas[i].x + celdas[i].width) {
                        return new Lugar(candidata, i);
                    }
                }
                return new Lugar(candidata, celdas.length - 1);
            }
        }
        return null;
    }

    /** El borde de columna (1..n) bajo el punto, o -1; deja en {@code fila[0]} la posición de la fila. */
    private int bordeEn(Point punto, int[] fila) {
        int pos = editor.viewToModel2D(punto);
        for (int candidata : new int[] {pos, pos - 1}) {
            Rectangle lugar = lugarDeFila(candidata);
            if (lugar == null || punto.y < lugar.y || punto.y > lugar.y + lugar.height) {
                continue;
            }
            Fila f = Tablas.filaEn(doc(), candidata);
            for (int k = 1; k <= f.columnas(); k++) {
                int x = lugar.x + Math.round(f.x(k) * z());
                if (Math.abs(punto.x - x) <= TOLERANCIA_BORDE) {
                    fila[0] = candidata;
                    return k;
                }
            }
        }
        return -1;
    }

    /** Número de la fila dentro de su tabla. */
    private int numeroDeFila(int posicionFila) {
        return Tablas.filasDeTabla(doc(), posicionFila).indexOf(posicionFila);
    }

    /** {@code true} si se está trabajando en una tabla (celda abierta, celdas elegidas o el cursor en una fila). */
    boolean enTabla() {
        return lugarActual() != null;
    }

    /** La celda donde se trabaja: la abierta, la primera de las elegidas, o la de la fila del cursor. */
    Lugar lugarActual() {
        if (edicion != null) {
            return new Lugar(edicion.fila, edicion.celda);
        }
        if (editor.getClientProperty(VistaFila.SELECCION) instanceof VistaFila.Seleccion s) {
            List<Integer> filas = filasDeLaTabla(s.tabla());
            if (filas != null && s.rango().filaDesde() < filas.size()) {
                int pos = filas.get(s.rango().filaDesde());
                int celda = Tablas.filaEn(doc(), pos).celdaEn(s.rango().columnaDesde());
                return new Lugar(pos, Math.max(0, celda));
            }
        }
        int fila = Tablas.filaDelParrafo(doc(), editor.getCaretPosition());
        return fila >= 0 ? new Lugar(fila, 0) : null;
    }

    /** Las celdas elegidas, o la celda actual. */
    Rango rangoActual() {
        if (edicion == null && editor.getClientProperty(VistaFila.SELECCION) instanceof VistaFila.Seleccion s) {
            return s.rango();
        }
        Lugar lugar = lugarActual();
        if (lugar == null) {
            return null;
        }
        Fila fila = Tablas.filaEn(doc(), lugar.fila());
        int columna = fila.columnaDe(lugar.celda());
        int numero = numeroDeFila(lugar.fila());
        return new Rango(numero, numero, columna, columna + fila.celdas().get(lugar.celda()).columnas() - 1);
    }

    private List<Integer> filasDeLaTabla(long tabla) {
        Element raiz = doc().getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            int pos = Tablas.posicionDeFila(doc(), raiz.getElement(i));
            if (pos >= 0 && Tablas.filaEn(doc(), pos).tabla() == tabla) {
                return Tablas.filasDeTabla(doc(), pos);
            }
        }
        return null;
    }

    // ============================================================ mouse

    @Override
    public void mousePressed(MouseEvent e) {
        if (!editor.isEditable()) {
            return;
        }
        Lugar lugar = celdaEn(e.getPoint());
        if (e.isPopupTrigger()) {
            mostrarMenu(e, lugar);
            return;
        }
        if (!SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        int[] filaDelBordeEncontrado = {-1};
        int k = bordeEn(e.getPoint(), filaDelBordeEncontrado);
        if (k > 0) {
            cerrar(false);
            empezarArrastreDeBorde(filaDelBordeEncontrado[0], k, e.getX());
            e.consume();
            soltarPropio = true;
            return;
        }
        if (lugar == null) {
            limpiarSeleccion();
            if (edicion != null) {
                cerrar(false);
            }
            return;
        }
        e.consume();
        soltarPropio = true;
        if (e.isShiftDown() && (edicion != null || ancla != null)) {
            Lugar desde = edicion != null ? new Lugar(edicion.fila, edicion.celda) : ancla;
            cerrar(false);
            editor.requestFocusInWindow();
            elegir(desde, lugar);
            return;
        }
        limpiarSeleccion();
        ancla = lugar;
        eligiendo = true;
        abrir(lugar, e.getPoint(), false);
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (filaDelBorde >= 0) {
            moverGuia(e.getX());
            e.consume();
            return;
        }
        if (!eligiendo || ancla == null) {
            return;
        }
        Lugar lugar = celdaEn(e.getPoint());
        if (lugar == null || Tablas.filaEn(doc(), lugar.fila()).tabla() != Tablas.filaEn(doc(), ancla.fila()).tabla()) {
            return;
        }
        if (!lugar.equals(ancla) || editor.getClientProperty(VistaFila.SELECCION) != null) {
            if (edicion != null) {
                cerrar(false);
                editor.requestFocusInWindow();
            }
            elegir(ancla, lugar);
        }
        e.consume();
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.isPopupTrigger()) {
            mostrarMenu(e, celdaEn(e.getPoint()));
            return;
        }
        if (filaDelBorde >= 0) {
            terminarArrastreDeBorde(e.getX());
            e.consume();
        }
        eligiendo = false;
        if (soltarPropio) {
            // El cursor de texto movería el cursor al soltar un clic que ya se usó.
            soltarPropio = false;
            e.consume();
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        boolean sobreBorde = editor.isEditable() && bordeEn(e.getPoint(), new int[1]) > 0;
        if (sobreBorde && cursorAnterior == null) {
            cursorAnterior = editor.getCursor();
            editor.setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
        } else if (!sobreBorde && cursorAnterior != null) {
            editor.setCursor(cursorAnterior);
            cursorAnterior = null;
        }
    }

    private void mostrarMenu(MouseEvent e, Lugar lugar) {
        if (lugar == null || menu == null) {
            return;
        }
        boolean dentroDeLoElegido = editor.getClientProperty(VistaFila.SELECCION) instanceof VistaFila.Seleccion s
                && s.rango().contiene(numeroDeFila(lugar.fila()),
                        Tablas.filaEn(doc(), lugar.fila()).columnaDe(lugar.celda()));
        if (!dentroDeLoElegido && (edicion == null || edicion.fila != lugar.fila() || edicion.celda != lugar.celda())) {
            limpiarSeleccion();
            abrir(lugar, e.getPoint(), false);
        }
        e.consume();
        JPopupMenu popup = menu.get();
        Point punto = SwingUtilities.convertPoint(editor, e.getPoint(), editor);
        popup.show(editor, punto.x, punto.y);
    }

    /** Elige las celdas entre dos celdas de la misma tabla (agrandando a las celdas combinadas). */
    private void elegir(Lugar desde, Lugar hasta) {
        Fila a = Tablas.filaEn(doc(), desde.fila());
        Fila b = Tablas.filaEn(doc(), hasta.fila());
        int ca = a.columnaDe(desde.celda());
        int cb = b.columnaDe(hasta.celda());
        int fa = numeroDeFila(desde.fila());
        int fb = numeroDeFila(hasta.fila());
        Rango rango = new Rango(fa, fb, Math.min(ca, cb), Math.max(ca + a.celdas().get(desde.celda()).columnas(),
                cb + b.celdas().get(hasta.celda()).columnas()) - 1);
        List<Integer> filas = Tablas.filasDeTabla(doc(), desde.fila());
        rango = Tablas.ajustar(Tablas.filas(doc(), filas), rango);
        // El cursor queda en la tabla (escondido): si después se va de ella, la selección se borra.
        if (Tablas.filaDelParrafo(doc(), editor.getCaretPosition()) < 0) {
            editor.setCaretPosition(desde.fila());
        }
        editor.getCaret().setVisible(false);
        editor.putClientProperty(VistaFila.SELECCION, new VistaFila.Seleccion(a.tabla(), rango));
        repintarTabla(desde.fila());
    }

    void limpiarSeleccion() {
        if (editor.getClientProperty(VistaFila.SELECCION) != null) {
            editor.putClientProperty(VistaFila.SELECCION, null);
            if (editor.hasFocus()) {
                editor.getCaret().setVisible(true);
            }
            editor.repaint();
        }
    }

    private void repintarTabla(int posicionFila) {
        List<Integer> filas = Tablas.filasDeTabla(doc(), posicionFila);
        if (filas.isEmpty()) {
            return;
        }
        Rectangle arriba = lugarDeFila(filas.get(0));
        Rectangle abajo = lugarDeFila(filas.get(filas.size() - 1));
        if (arriba != null && abajo != null) {
            editor.repaint(arriba.union(abajo));
        } else {
            editor.repaint();
        }
    }

    // ----------------------------------------------------- ancho de columnas

    private void empezarArrastreDeBorde(int fila, int k, int x) {
        filaDelBorde = fila;
        borde = k;
        anchosIniciales = Tablas.filaEn(doc(), fila).anchos();
        xInicial = x;
        List<Integer> filas = Tablas.filasDeTabla(doc(), fila);
        Rectangle arriba = lugarDeFila(filas.get(0));
        Rectangle abajo = lugarDeFila(filas.get(filas.size() - 1));
        guia = new JPanel();
        guia.setBackground(new Color(0x2B, 0x6C, 0xD6));
        int y0 = arriba.y;
        int y1 = abajo.y + abajo.height;
        int xBorde = arriba.x + Math.round(Tablas.filaEn(doc(), fila).x(k) * z());
        guia.setBounds(xBorde, y0, 1, y1 - y0);
        editor.add(guia);
        editor.repaint(guia.getBounds());
    }

    private float[] anchosArrastrados(int x) {
        float dx = (x - xInicial) / z();
        float[] anchos = anchosIniciales.clone();
        int izquierda = borde - 1;
        if (borde < anchos.length) {
            // Entre dos columnas: una crece y la otra se achica.
            float limite = anchos[izquierda] + anchos[borde] - Tablas.ANCHO_MINIMO;
            float nuevo = Math.max(Tablas.ANCHO_MINIMO, Math.min(limite, anchos[izquierda] + dx));
            anchos[borde] -= nuevo - anchos[izquierda];
            anchos[izquierda] = nuevo;
        } else {
            anchos[izquierda] = Math.max(Tablas.ANCHO_MINIMO, anchos[izquierda] + dx);
        }
        return anchos;
    }

    private void moverGuia(int x) {
        float[] anchos = anchosArrastrados(x);
        Rectangle fila = lugarDeFila(filaDelBorde);
        float suma = 0;
        for (int i = 0; i < borde; i++) {
            suma += anchos[i];
        }
        Rectangle antes = guia.getBounds();
        guia.setLocation(fila.x + Math.round(suma * z()), guia.getY());
        editor.repaint(antes.union(guia.getBounds()));
    }

    private void terminarArrastreDeBorde(int x) {
        float[] anchos = anchosArrastrados(x);
        int fila = filaDelBorde;
        filaDelBorde = -1;
        editor.remove(guia);
        editor.repaint(guia.getBounds());
        guia = null;
        if (x != xInicial) {
            comoUnaEdicion.accept(() -> Tablas.cambiarAnchos(doc(), fila, anchos));
        }
    }

    // ============================================================ teclado

    private void teclaEnElDocumento(KeyEvent e) {
        int codigo = e.getKeyCode();
        conTeclado = switch (codigo) {
            case KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT,
                 KeyEvent.VK_PAGE_UP, KeyEvent.VK_PAGE_DOWN -> !e.isShiftDown();
            default -> false;
        };
        if (conTeclado) {
            SwingUtilities.invokeLater(() -> conTeclado = false);
        }
        if (editor.getClientProperty(VistaFila.SELECCION) instanceof VistaFila.Seleccion s) {
            if (codigo == KeyEvent.VK_DELETE || codigo == KeyEvent.VK_BACK_SPACE) {
                Lugar lugar = lugarActual();
                if (lugar != null) {
                    comoUnaEdicion.accept(() -> Tablas.vaciar(doc(), lugar.fila(), s.rango()));
                }
                e.consume();
            } else if (codigo == KeyEvent.VK_ESCAPE) {
                limpiarSeleccion();
                e.consume();
            }
        }
    }

    /** Escribir con el cursor sobre una fila: el texto va a la celda (la primera o la última). */
    private void escrituraSobreFila(KeyEvent e) {
        char c = e.getKeyChar();
        if (edicion != null || c == KeyEvent.CHAR_UNDEFINED || Character.isISOControl(c)
                || (e.getModifiersEx() & (KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK)) != 0
                || editor.getSelectionStart() != editor.getSelectionEnd()) {
            return;
        }
        int pos = editor.getCaretPosition();
        int fila = Tablas.filaDelParrafo(doc(), pos);
        if (fila < 0) {
            return;
        }
        Fila f = Tablas.filaEn(doc(), fila);
        boolean alFinal = pos > fila;
        abrir(new Lugar(fila, alFinal ? f.celdas().size() - 1 : 0), null, alFinal);
        if (edicion != null) {
            edicion.campo.replaceSelection(String.valueOf(c));
        }
        e.consume();
    }

    /** Con las flechas, el cursor entra a la celda que está en su camino. */
    private void cursorMovido() {
        if (edicion == null && editor.getClientProperty(VistaFila.SELECCION) != null
                && Tablas.filaDelParrafo(doc(), editor.getCaretPosition()) < 0) {
            limpiarSeleccion(); // el cursor se fue de la tabla: ya no hay celdas elegidas
        }
        if (!conTeclado || edicion != null || editor.getSelectionStart() != editor.getSelectionEnd()) {
            return;
        }
        int pos = editor.getCaretPosition();
        int fila = Tablas.filaDelParrafo(doc(), pos);
        if (fila < 0) {
            return;
        }
        conTeclado = false;
        Fila f = Tablas.filaEn(doc(), fila);
        int celda = pos > fila ? f.celdas().size() - 1 : 0;
        Point magico = editor.getCaret().getMagicCaretPosition();
        Rectangle lugar = lugarDeFila(fila);
        if (magico != null && lugar != null) {
            Lugar bajo = celdaEn(new Point(Math.max(lugar.x + 1, Math.min(magico.x, lugar.x + lugar.width - 1)),
                    lugar.y + 1));
            if (bajo != null) {
                celda = bajo.celda();
            }
        }
        int elegida = celda;
        SwingUtilities.invokeLater(() -> {
            if (edicion == null && Tablas.filaEn(doc(), fila) != null) {
                abrir(new Lugar(fila, Math.min(elegida, Tablas.filaEn(doc(), fila).celdas().size() - 1)), null,
                        pos > fila);
            }
        });
    }

    /**
     * Enter con el cursor justo después de una fila que no es la última de su
     * tabla: agrega una fila debajo, como Word.
     *
     * @return {@code true} si se ocupó de la tecla
     */
    boolean enterSobreFila() {
        int pos = editor.getCaretPosition();
        int fila = Tablas.filaDelParrafo(doc(), pos);
        if (fila < 0 || editor.getSelectionStart() != editor.getSelectionEnd()) {
            return false;
        }
        if (pos == fila) {
            return false; // al comienzo: párrafo nuevo antes de la tabla o fila
        }
        insertarFila(new Lugar(fila, 0), true);
        return true;
    }

    // ===================================================== escribir celdas

    /** La celda abierta para escribir. */
    private final class Edicion {
        final int fila;
        final int celda;
        final JTextPane campo;
        final UndoManager deshacer = new UndoManager();
        boolean pendiente;

        Edicion(int fila, int celda, JTextPane campo) {
            this.fila = fila;
            this.celda = celda;
            this.campo = campo;
        }
    }

    /** El campo de la celda que se está escribiendo, o null. */
    JTextPane campoActivo() {
        return edicion == null ? null : edicion.campo;
    }

    /**
     * Abre una celda para escribir.
     *
     * @param clic    punto del editor donde se hizo clic (para poner ahí el cursor), o null
     * @param alFinal sin clic: el cursor al final del texto (si no, al comienzo)
     */
    void abrir(Lugar lugar, Point clic, boolean alFinal) {
        cerrar(false);
        Fila fila = Tablas.filaEn(doc(), lugar.fila());
        if (fila == null || lugar.celda() < 0 || lugar.celda() >= fila.celdas().size()) {
            return;
        }
        lugar = inicioDeCombinacion(lugar);
        fila = Tablas.filaEn(doc(), lugar.fila());
        Celda celda = fila.celdas().get(lugar.celda());

        JTextPane campo = new JTextPane();
        EditorKitConZoom kit = new EditorKitConZoom();
        kit.setZoom(z());
        campo.setEditorKit(kit);
        campo.setFont(PanelDocumento.FUENTE);
        campo.setStyledDocument(Tablas.copia(celda.contenido()));
        campo.setMargin(new Insets(0, 0, 0, 0));
        int rv = Math.round(Tablas.RELLENO_VERTICAL * z());
        int rh = Math.round(Tablas.RELLENO_HORIZONTAL * z()) - 1;
        campo.setBorder(BorderFactory.createEmptyBorder(rv, Math.max(0, rh), rv, Math.max(0, rh)));
        campo.setOpaque(true);
        campo.setBackground(celda.fondo() != null ? celda.fondo() : Color.WHITE);
        campo.setForeground(Color.BLACK);
        campo.setCaretColor(Color.BLACK);
        campo.setSelectionColor(editor.getSelectionColor());
        campo.setSelectedTextColor(Color.BLACK);
        campo.putClientProperty("JComponent.outline", null);

        Edicion nueva = new Edicion(lugar.fila(), lugar.celda(), campo);
        edicion = nueva;
        abrirGrupo.run();
        campo.getDocument().addUndoableEditListener(ev -> nueva.deshacer.addEdit(ev.getEdit()));
        campo.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent ev) {
                cambio(nueva);
            }

            @Override
            public void removeUpdate(DocumentEvent ev) {
                cambio(nueva);
            }

            @Override
            public void changedUpdate(DocumentEvent ev) {
                cambio(nueva);
            }
        });
        campo.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent ev) {
                if (ev.isTemporary()) {
                    return;
                }
                SwingUtilities.invokeLater(() -> {
                    java.awt.Component dueño = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager()
                            .getFocusOwner();
                    if (edicion == nueva && dueño != campo && dueño != null && !conservaLaCelda(dueño)) {
                        cerrar(false);
                    }
                });
            }
        });
        instalarTeclas(nueva);
        AutocorreccionEnEditor.instalar(campo, Runnable::run); // la celda tiene su propio deshacer

        editor.add(campo);
        ubicar();
        editor.putClientProperty(CELDA_ACTIVA, campo);
        campo.requestFocusInWindow();
        if (clic != null) {
            Point enCampo = SwingUtilities.convertPoint(editor, clic, campo);
            int pos = campo.viewToModel2D(enCampo);
            campo.setCaretPosition(Math.max(0, Math.min(pos, campo.getDocument().getLength())));
        } else {
            campo.setCaretPosition(alFinal ? campo.getDocument().getLength() : 0);
        }
        editor.repaint();
    }

    /** Los controles marcados con esta propiedad (la cinta) pueden tomar el foco sin cerrar la celda. */
    static final String CONSERVA_CELDA = "word.conservaCelda";

    private static boolean conservaLaCelda(java.awt.Component componente) {
        for (java.awt.Component c = componente; c != null; c = c.getParent()) {
            if (c instanceof JComponent j && j.getClientProperty(CONSERVA_CELDA) != null) {
                return true;
            }
        }
        return false;
    }

    /** Si la celda continúa a la de arriba (combinada hacia abajo), la que se abre es esa. */
    private Lugar inicioDeCombinacion(Lugar lugar) {
        Fila fila = Tablas.filaEn(doc(), lugar.fila());
        if (fila.celdas().get(lugar.celda()).vertical() != Combinacion.CONTINUA) {
            return lugar;
        }
        int columna = fila.columnaDe(lugar.celda());
        List<Integer> filas = Tablas.filasDeTabla(doc(), lugar.fila());
        for (int f = filas.indexOf(lugar.fila()) - 1; f >= 0; f--) {
            Fila arriba = Tablas.filaEn(doc(), filas.get(f));
            int i = arriba.celdaEn(columna);
            if (i >= 0 && arriba.celdas().get(i).vertical() == Combinacion.INICIO) {
                return new Lugar(filas.get(f), i);
            }
        }
        return lugar;
    }

    /** Pone el campo justo sobre la celda (crece si el texto ya no entra). */
    private void ubicar() {
        if (edicion == null) {
            return;
        }
        Rectangle celda = lugarDeCelda(new Lugar(edicion.fila, edicion.celda));
        if (celda == null) {
            cerrar(false);
            return;
        }
        JTextPane campo = edicion.campo;
        int ancho = Math.max(4, celda.width - 1);
        campo.setSize(ancho, Short.MAX_VALUE);
        int alto = Math.max(celda.height - 1, campo.getPreferredSize().height);
        Rectangle antes = campo.getBounds();
        campo.setBounds(celda.x + 1, celda.y + 1, ancho, alto);
        campo.revalidate();
        editor.repaint(antes.union(campo.getBounds()));
    }

    private void cambio(Edicion cambiada) {
        if (cambiada.pendiente) {
            return;
        }
        cambiada.pendiente = true;
        // Varios cambios seguidos (un pegado, un formato) se guardan juntos.
        SwingUtilities.invokeLater(() -> guardar(cambiada));
    }

    private void guardar(Edicion cambiada) {
        if (!cambiada.pendiente) {
            return;
        }
        cambiada.pendiente = false;
        if (Tablas.filaEn(doc(), cambiada.fila) == null) {
            return;
        }
        StyledDocument contenido = Tablas.copia(cambiada.campo.getStyledDocument());
        comoUnaEdicion.accept(() -> Tablas.reemplazarCelda(doc(), cambiada.fila, cambiada.celda, contenido));
        if (edicion == cambiada) {
            ubicar();
        }
    }

    /** Pasa ya al documento lo escrito en la celda abierta (antes de guardar el archivo). */
    void guardarPendiente() {
        if (edicion != null) {
            guardar(edicion);
        }
    }

    /** Cierra la celda abierta, guardando lo escrito. */
    void cerrar(boolean devolverFoco) {
        if (edicion == null) {
            return;
        }
        Edicion cerrada = edicion;
        guardar(cerrada);
        edicion = null;
        editor.remove(cerrada.campo);
        editor.repaint(cerrada.campo.getBounds());
        cerrarGrupo.run();
        editor.putClientProperty(CELDA_ACTIVA, null);
        if (devolverFoco) {
            if (Tablas.filaEn(doc(), cerrada.fila) != null) {
                editor.setCaretPosition(cerrada.fila + 1);
            }
            editor.requestFocusInWindow();
        }
    }

    private void instalarTeclas(Edicion e) {
        JTextPane campo = e.campo;
        InputMap teclas = campo.getInputMap(JComponent.WHEN_FOCUSED);
        atajo(campo, teclas, KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), "celda-siguiente", () -> pasar(e, 1));
        atajo(campo, teclas, KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.SHIFT_DOWN_MASK), "celda-anterior",
                () -> pasar(e, -1));
        atajo(campo, teclas, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir-de-celda", () -> cerrar(true));
        atajo(campo, teclas, Acciones.ctrl(KeyEvent.VK_Z), "deshacer-celda", () -> {
            if (e.deshacer.canUndo()) {
                e.deshacer.undo();
            }
        });
        atajo(campo, teclas, Acciones.ctrl(KeyEvent.VK_Y), "rehacer-celda", () -> {
            if (e.deshacer.canRedo()) {
                e.deshacer.redo();
            }
        });
        // Las flechas salen de la celda cuando llegan al borde del texto.
        envolver(campo, KeyEvent.VK_UP, DefaultEditorKit.upAction, () -> enPrimeraLinea(campo), () -> salirVertical(e, -1));
        envolver(campo, KeyEvent.VK_DOWN, DefaultEditorKit.downAction, () -> enUltimaLinea(campo), () -> salirVertical(e, 1));
        envolver(campo, KeyEvent.VK_LEFT, DefaultEditorKit.backwardAction,
                () -> campo.getCaretPosition() == 0 && campo.getSelectionStart() == campo.getSelectionEnd(),
                () -> pasar(e, -1));
        envolver(campo, KeyEvent.VK_RIGHT, DefaultEditorKit.forwardAction,
                () -> campo.getCaretPosition() == campo.getDocument().getLength()
                        && campo.getSelectionStart() == campo.getSelectionEnd(),
                () -> pasar(e, 1));
    }

    private static void atajo(JTextPane campo, InputMap teclas, KeyStroke tecla, String nombre, Runnable accion) {
        teclas.put(tecla, nombre);
        campo.getActionMap().put(nombre, new AbstractAction(nombre) {
            @Override
            public void actionPerformed(ActionEvent ev) {
                accion.run();
            }
        });
    }

    /** La tecla hace lo de siempre, salvo cuando se cumple la condición. */
    private static void envolver(JTextPane campo, int codigo, String nombreOriginal,
                                 Supplier<Boolean> condicion, Runnable enElBorde) {
        Action original = campo.getActionMap().get(nombreOriginal);
        String nombre = "tabla-" + nombreOriginal;
        campo.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(codigo, 0), nombre);
        campo.getActionMap().put(nombre, new AbstractAction(nombre) {
            @Override
            public void actionPerformed(ActionEvent ev) {
                if (condicion.get()) {
                    enElBorde.run();
                } else if (original != null) {
                    original.actionPerformed(ev);
                }
            }
        });
    }

    private static boolean enPrimeraLinea(JTextPane campo) {
        try {
            return campo.modelToView2D(campo.getCaretPosition()).getBounds().y
                    <= campo.modelToView2D(0).getBounds().y;
        } catch (BadLocationException ex) {
            return true;
        }
    }

    private static boolean enUltimaLinea(JTextPane campo) {
        try {
            return campo.modelToView2D(campo.getCaretPosition()).getBounds().y
                    >= campo.modelToView2D(campo.getDocument().getLength()).getBounds().y;
        } catch (BadLocationException ex) {
            return true;
        }
    }

    /** Tab / Mayús+Tab (y las flechas en los bordes): la celda siguiente o anterior. */
    private void pasar(Edicion e, int paso) {
        List<Integer> filas = Tablas.filasDeTabla(doc(), e.fila);
        int f = filas.indexOf(e.fila);
        int c = e.celda;
        while (true) {
            c += paso;
            Fila fila = Tablas.filaEn(doc(), filas.get(f));
            if (c >= fila.celdas().size()) {
                f++;
                c = -1;
                if (f >= filas.size()) {
                    if (paso > 0) {
                        // Tab en la última celda: fila nueva, como en Word.
                        insertarFila(new Lugar(e.fila, e.celda), true);
                    }
                    return;
                }
                continue;
            }
            if (c < 0) {
                f--;
                if (f < 0) {
                    return;
                }
                c = Tablas.filaEn(doc(), filas.get(f)).celdas().size();
                continue;
            }
            if (fila.celdas().get(c).vertical() == Combinacion.CONTINUA) {
                continue;
            }
            abrir(new Lugar(filas.get(f), c), null, paso < 0);
            if (paso > 0 && edicion != null) {
                edicion.campo.selectAll(); // como Word: Tab elige el texto de la celda
            }
            return;
        }
    }

    /** Flecha arriba en la primera línea / abajo en la última: la celda de arriba o de abajo (o sale de la tabla). */
    private void salirVertical(Edicion e, int paso) {
        List<Integer> filas = Tablas.filasDeTabla(doc(), e.fila);
        Fila actual = Tablas.filaEn(doc(), e.fila);
        int columna = actual.columnaDe(e.celda);
        int f = filas.indexOf(e.fila) + paso;
        while (f >= 0 && f < filas.size()) {
            Fila fila = Tablas.filaEn(doc(), filas.get(f));
            int i = fila.celdaEn(columna);
            if (i >= 0 && fila.celdas().get(i).vertical() != Combinacion.CONTINUA) {
                abrir(new Lugar(filas.get(f), i), null, paso < 0);
                return;
            }
            f += paso;
        }
        // Fuera de la tabla: al párrafo de arriba o de abajo.
        int destino = paso < 0 ? filas.get(0) - 1 : filas.get(filas.size() - 1) + 2;
        cerrar(false);
        editor.setCaretPosition(Math.max(0, Math.min(destino, doc().getLength())));
        editor.requestFocusInWindow();
    }

    // ===================================================== operaciones

    /** Ejecuta un cambio de la tabla con la celda cerrada, como una sola edición. */
    private void cambiar(TablasOperacion operacion) {
        cerrar(false);
        int[] resultado = {-1};
        comoUnaEdicion.accept(() -> {
            try {
                resultado[0] = operacion.hacer();
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
        });
        editor.requestFocusInWindow();
    }

    @FunctionalInterface
    private interface TablasOperacion {
        int hacer() throws BadLocationException;
    }

    /** Inserta una tabla donde está el cursor (después de la tabla si el cursor está en una) y abre su primera celda. */
    void insertarTabla(int filas, int columnas, float anchoTexto) {
        cerrar(false);
        limpiarSeleccion();
        int pos = editor.getSelectionStart();
        int fila = Tablas.filaDelParrafo(doc(), pos);
        if (fila >= 0) {
            List<Integer> tabla = Tablas.filasDeTabla(doc(), fila);
            pos = tabla.get(tabla.size() - 1) + 2; // el párrafo que sigue a la tabla
        }
        int destino = Math.min(pos, doc().getLength());
        int[] inicio = {-1};
        comoUnaEdicion.accept(() -> {
            try {
                if (editor.getSelectionStart() != editor.getSelectionEnd() && fila < 0) {
                    doc().remove(editor.getSelectionStart(), editor.getSelectionEnd() - editor.getSelectionStart());
                }
                inicio[0] = Tablas.insertar(doc(), Math.min(destino, doc().getLength()),
                        Tablas.nueva(filas, columnas, anchoTexto));
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
        });
        if (inicio[0] >= 0) {
            abrir(new Lugar(inicio[0], 0), null, false);
        }
    }

    void insertarFila(Lugar lugar, boolean abajo) {
        int[] nueva = {-1};
        int celda = lugar.celda();
        cerrar(false);
        limpiarSeleccion();
        comoUnaEdicion.accept(() -> {
            try {
                int fila = lugar.fila();
                if (abajo) {
                    // Debajo de las celdas unidas hacia abajo, no en medio.
                    List<Integer> filas = Tablas.filasDeTabla(doc(), fila);
                    int columna = Tablas.filaEn(doc(), fila).columnaDe(celda);
                    int f = filas.indexOf(fila);
                    while (f + 1 < filas.size()) {
                        Fila siguiente = Tablas.filaEn(doc(), filas.get(f + 1));
                        int i = siguiente.celdaEn(columna);
                        if (i < 0 || siguiente.celdas().get(i).vertical() != Combinacion.CONTINUA) {
                            break;
                        }
                        f++;
                    }
                    fila = filas.get(f);
                }
                nueva[0] = Tablas.insertarFila(doc(), fila, abajo);
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
        });
        if (nueva[0] >= 0) {
            abrir(new Lugar(nueva[0], 0), null, false);
        }
    }

    void insertarFila(boolean abajo) {
        Lugar lugar = lugarActual();
        if (lugar != null) {
            insertarFila(lugar, abajo);
        }
    }

    void insertarColumna(boolean derecha) {
        Lugar lugar = lugarActual();
        Rango rango = rangoActual();
        if (lugar == null) {
            return;
        }
        int columna = derecha ? rango.columnaHasta() : rango.columnaDesde();
        cambiar(() -> {
            Tablas.insertarColumna(doc(), lugar.fila(), columna, derecha);
            return 0;
        });
        limpiarSeleccion();
        Fila fila = Tablas.filaEn(doc(), lugar.fila());
        int i = fila.celdaEn(derecha ? columna + 1 : columna);
        if (i >= 0) {
            abrir(new Lugar(lugar.fila(), i), null, false);
        }
    }

    void eliminarFilas() {
        Lugar lugar = lugarActual();
        Rango rango = rangoActual();
        if (lugar == null) {
            return;
        }
        List<Integer> filas = Tablas.filasDeTabla(doc(), lugar.fila());
        List<Integer> borrar = filas.subList(rango.filaDesde(), Math.min(filas.size(), rango.filaHasta() + 1));
        int despues = borrar.get(0);
        limpiarSeleccion();
        cambiar(() -> {
            Tablas.eliminarFilas(doc(), List.copyOf(borrar));
            return 0;
        });
        if (Tablas.filaEn(doc(), Math.min(despues, doc().getLength() - 1)) != null) {
            abrir(new Lugar(despues, 0), null, false);
        } else {
            editor.setCaretPosition(Math.max(0, Math.min(despues, doc().getLength())));
        }
    }

    void eliminarColumnas() {
        Lugar lugar = lugarActual();
        Rango rango = rangoActual();
        if (lugar == null) {
            return;
        }
        limpiarSeleccion();
        cambiar(() -> {
            Tablas.eliminarColumnas(doc(), lugar.fila(), rango.columnaDesde(), rango.columnaHasta());
            return 0;
        });
    }

    void eliminarTabla() {
        Lugar lugar = lugarActual();
        if (lugar == null) {
            return;
        }
        limpiarSeleccion();
        int[] donde = {0};
        cambiar(() -> donde[0] = Tablas.eliminarTabla(doc(), lugar.fila()));
        editor.setCaretPosition(Math.max(0, Math.min(donde[0], doc().getLength())));
    }

    void combinar() {
        Lugar lugar = lugarActual();
        Rango rango = rangoActual();
        if (lugar == null || !rango.variasCeldas()) {
            return;
        }
        List<Integer> filas = Tablas.filasDeTabla(doc(), lugar.fila());
        limpiarSeleccion();
        Rango[] hecho = new Rango[1];
        cambiar(() -> {
            hecho[0] = Tablas.combinar(doc(), lugar.fila(), rango);
            return 0;
        });
        int fila = filas.get(hecho[0].filaDesde());
        int celda = Tablas.filaEn(doc(), fila).celdaEn(hecho[0].columnaDesde());
        abrir(new Lugar(fila, Math.max(0, celda)), null, true);
    }

    void dividir() {
        Lugar lugar = lugarActual();
        if (lugar == null) {
            return;
        }
        limpiarSeleccion();
        Lugar inicio = inicioDeCombinacion(lugar);
        cambiar(() -> {
            Tablas.dividir(doc(), inicio.fila(), inicio.celda());
            return 0;
        });
        abrir(inicio, null, true);
    }

    void sombrear(Color color) {
        Lugar lugar = lugarActual();
        Rango rango = rangoActual();
        if (lugar == null) {
            return;
        }
        boolean abierta = edicion != null;
        cambiar(() -> {
            Tablas.sombrear(doc(), lugar.fila(), rango, color);
            return 0;
        });
        if (abierta) {
            abrir(lugar, null, true);
        }
    }

    /** Muestra u oculta los bordes; devuelve si quedaron visibles. */
    boolean alternarBordes() {
        Lugar lugar = lugarActual();
        if (lugar == null) {
            return false;
        }
        boolean bordes = !Tablas.filaEn(doc(), lugar.fila()).bordes();
        boolean abierta = edicion != null;
        cambiar(() -> {
            Tablas.ponerBordes(doc(), lugar.fila(), bordes);
            return 0;
        });
        if (abierta) {
            abrir(lugar, null, true);
        }
        return bordes;
    }

    /** Si la tabla actual tiene bordes. */
    boolean tieneBordes() {
        Lugar lugar = lugarActual();
        return lugar != null && Tablas.filaEn(doc(), lugar.fila()).bordes();
    }

    void distribuirColumnas(float anchoTexto) {
        Lugar lugar = lugarActual();
        if (lugar == null) {
            return;
        }
        boolean abierta = edicion != null;
        cambiar(() -> {
            Tablas.distribuirColumnas(doc(), lugar.fila(), anchoTexto);
            return 0;
        });
        if (abierta) {
            abrir(lugar, null, true);
        }
    }
}
