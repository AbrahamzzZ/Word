package word.ui;

import java.awt.BorderLayout;
import java.awt.Font;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.UndoableEditListener;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.StyledDocument;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;

/**
 * Una pestaña: el documento con su hoja, su historial para deshacer, el
 * archivo del que viene, si tiene cambios sin guardar y su zoom.
 * <p>
 * Avisa a la ventana con {@code alCambiar} cada vez que cambia algo que
 * la ventana muestra (título, deshacer, barras).
 */
final class PanelDocumento extends JPanel {

    static final int ZOOM_MINIMO = 50;
    static final int ZOOM_MAXIMO = 300;
    static final int PASO_ZOOM = 10;
    /** Letra base del documento (y de las celdas de las tablas). */
    static final Font FUENTE = new Font(word.documento.Tablas.FUENTE, Font.PLAIN, word.documento.Tablas.TAMANIO);

    /** Identifica la copia de seguridad de este documento. */
    final String id = UUID.randomUUID().toString();

    private final JTextPane editor = new JTextPane();
    private final EditorKitConZoom kitConZoom = new EditorKitConZoom();
    private final UndoManager historial = new UndoManager();
    private final PanelHoja panelHoja = new PanelHoja(editor, this::aplicarEscala);
    private final CorrectorOrtografico corrector;
    private final TablasEnEditor tablas;
    private final JScrollPane scroll;
    private final Regla regla;
    private final Consumer<PanelDocumento> alCambiar;

    private Path archivo;
    /** Para distinguir las hojas nuevas: "Sin título", "Sin título 2"... */
    private final int numero;
    private boolean modificado;
    /** Hay cambios que todavía no se copiaron a la carpeta de recuperación. */
    private boolean sinRespaldo;
    private int zoom = 100;
    /** Si no es null, las ediciones se acumulan aquí para deshacerlas de una vez. */
    private CompoundEdit edicionAgrupada;

    private final DocumentListener oyenteCambios = new DocumentListener() {
        @Override
        public void insertUpdate(DocumentEvent e) {
            alCambiar.accept(PanelDocumento.this);
            renumerarTitulos();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            alCambiar.accept(PanelDocumento.this);
            renumerarTitulos();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            alCambiar.accept(PanelDocumento.this);
            renumerarTitulos();
        }
    };

    /**
     * Registra cada edición del usuario para poder deshacerla, y marca el
     * documento como modificado. Se usa este evento (y no el DocumentListener)
     * porque Swing también avisa cambios internos de estilos que no son
     * ediciones del usuario.
     */
    private final UndoableEditListener oyenteDeshacer = e -> {
        if (edicionAgrupada != null) {
            edicionAgrupada.addEdit(e.getEdit());
        } else {
            historial.addEdit(e.getEdit());
        }
        marcarModificado(true);
    };

    PanelDocumento(int numero, Consumer<PanelDocumento> alCambiar) {
        super(new BorderLayout());
        this.numero = numero;
        this.alCambiar = alCambiar;

        editor.setEditorKit(kitConZoom);
        editor.setFont(FUENTE);
        corrector = new CorrectorOrtografico(editor, this::ejecutarComoUnaEdicion);
        AjusteDeImagenes.instalar(editor, kitConZoom::getZoom, this::ejecutarComoUnaEdicion);
        VinculosEnEditor.instalar(editor);
        AutocorreccionEnEditor.instalar(editor, this::ejecutarComoUnaEdicion);
        tablas = TablasEnEditor.instalar(editor, kitConZoom::getZoom, this::ejecutarComoUnaEdicion,
                this::abrirEdicionAgrupada, this::cerrarEdicionAgrupada);

        scroll = new JScrollPane(panelHoja);
        regla = new Regla(editor, kitConZoom::getZoom, this::ejecutarComoUnaEdicion);
        scroll.setColumnHeaderView(regla);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        editor.addMouseWheelListener(e -> {
            if (e.isControlDown()) {
                cambiarZoom(zoom - e.getWheelRotation() * PASO_ZOOM);
            } else {
                scroll.dispatchEvent(SwingUtilities.convertMouseEvent(editor, e, scroll));
            }
        });
        add(scroll, BorderLayout.CENTER);

        setDocumento(editor.getStyledDocument(), null);
    }

    JTextPane editor() {
        return editor;
    }

    StyledDocument documento() {
        return editor.getStyledDocument();
    }

    TablasEnEditor tablas() {
        return tablas;
    }

    /** Muestra u oculta la regla sobre la hoja. */
    void setReglaVisible(boolean visible) {
        scroll.setColumnHeaderView(visible ? regla : null);
        scroll.revalidate();
    }

    CorrectorOrtografico corrector() {
        return corrector;
    }

    Path archivo() {
        return archivo;
    }

    /** Nombre para el título de la pestaña y de la ventana. */
    String nombre() {
        if (archivo != null) {
            return archivo.getFileName().toString();
        }
        return numero <= 1 ? "Sin título" : "Sin título " + numero;
    }

    boolean modificado() {
        return modificado;
    }

    int zoom() {
        return zoom;
    }

    /** Una hoja nueva sin tocar: se puede reemplazar al abrir un archivo. */
    boolean estaSinUsar() {
        return archivo == null && !modificado && documento().getLength() == 0;
    }

    // ------------------------------------------------------------- documento

    void setDocumento(StyledDocument doc, Path archivoNuevo) {
        StyledDocument anterior = editor.getStyledDocument();
        anterior.removeDocumentListener(oyenteCambios);
        anterior.removeUndoableEditListener(oyenteDeshacer);

        if (doc instanceof javax.swing.text.AbstractDocument abstracto) {
            abstracto.setDocumentFilter(new word.documento.Tablas.Proteccion()); // el texto no se mezcla con las tablas
        }
        editor.setStyledDocument(doc);
        doc.addDocumentListener(oyenteCambios);
        doc.addUndoableEditListener(oyenteDeshacer);
        editor.setCaretPosition(0);
        panelHoja.actualizar(); // el documento nuevo puede tener otro tamaño de hoja

        archivo = archivoNuevo;
        historial.discardAllEdits();
        marcarModificado(false);
    }

    /** El documento se guardó en {@code destino}. */
    void guardadoComo(Path destino) {
        archivo = destino;
        marcarModificado(false);
    }

    /** El archivo se renombró en el disco. */
    void renombrado(Path destino) {
        archivo = destino;
        alCambiar.accept(this);
    }

    void marcarModificado(boolean valor) {
        modificado = valor;
        sinRespaldo = valor;
        alCambiar.accept(this);
    }

    /** @return {@code true} si hay cambios que copiar a la carpeta de recuperación (y los da por copiados) */
    boolean tomarCambiosSinRespaldo() {
        boolean habia = sinRespaldo;
        sinRespaldo = false;
        return habia;
    }

    // --------------------------------------------------------------- deshacer

    boolean puedeDeshacer() {
        return historial.canUndo();
    }

    boolean puedeRehacer() {
        return historial.canRedo();
    }

    void deshacer() {
        tablas.cerrar(true); // lo escrito en la celda pasa a ser una edición más
        if (historial.canUndo()) {
            historial.undo();
            marcarModificado(true);
        }
    }

    void rehacer() {
        tablas.cerrar(true);
        if (historial.canRedo()) {
            historial.redo();
            marcarModificado(true);
        }
    }

    /** Ejecuta {@code operacion} de forma que "Deshacer" la revierta en un solo paso. */
    void ejecutarComoUnaEdicion(Runnable operacion) {
        if (edicionAgrupada != null) {
            // Ya hay un grupo abierto (se está escribiendo una celda): va dentro de ese.
            try {
                operacion.run();
            } finally {
                alCambiar.accept(this);
            }
            return;
        }
        CompoundEdit grupo = new CompoundEdit();
        edicionAgrupada = grupo;
        try {
            operacion.run();
        } finally {
            edicionAgrupada = null;
            grupo.end();
            if (grupo.isSignificant()) {
                historial.addEdit(grupo);
            }
            alCambiar.accept(this);
        }
    }

    /** Desde ahora, las ediciones se juntan en una sola hasta {@link #cerrarEdicionAgrupada}. */
    private void abrirEdicionAgrupada() {
        if (edicionAgrupada == null) {
            edicionAgrupada = new CompoundEdit();
        }
    }

    private void cerrarEdicionAgrupada() {
        CompoundEdit grupo = edicionAgrupada;
        edicionAgrupada = null;
        if (grupo != null) {
            grupo.end();
            if (grupo.isSignificant()) {
                historial.addEdit(grupo);
            }
            alCambiar.accept(this);
        }
    }

    // ------------------------------------------------------------------ zoom

    void cambiarZoom(int porcentaje) {
        int nuevo = Math.max(ZOOM_MINIMO, Math.min(ZOOM_MAXIMO, porcentaje));
        if (nuevo == zoom) {
            return;
        }
        zoom = nuevo;
        panelHoja.setZoom(zoom / 100f);
        alCambiar.accept(this);
    }


    /** Cambia el tamaño de hoja, la orientación o los márgenes del documento. */
    void setDisenoPagina(word.documento.DisenoPagina nuevo) {
        if (nuevo.equals(word.documento.DisenoPagina.de(documento()))) {
            return;
        }
        nuevo.aplicarA(documento());
        marcarModificado(true);
        panelHoja.actualizar();
    }
    /** Cambia el encabezado y pie de página del documento y lo da por modificado. */
    void setEncabezadoPie(word.documento.EncabezadoPie nuevo) {
        if (nuevo.equals(word.documento.EncabezadoPie.de(documento()))) {
            return;
        }
        nuevo.aplicarA(documento());
        marcarModificado(true);
        panelHoja.repaint();
    }

    /** Activa o apaga la numeración de los títulos (1, 1.1, 1.1.1). */
    void setTitulosNumerados(boolean activa) {
        if (activa == word.documento.NumeracionTitulos.activa(documento())) {
            return;
        }
        word.documento.NumeracionTitulos.setActiva(documento(), activa);
        marcarModificado(true);
        recrearVistas(); // los títulos reservan lugar para el número
        alCambiar.accept(this);
    }

    /**
     * Un cambio en un título puede cambiar el número de los que siguen, y
     * uno en el texto puede llevar notas al pie a otra hoja.
     */
    private void renumerarTitulos() {
        StyledDocument doc = documento();
        if (word.documento.NumeracionTitulos.activa(doc)
                || word.documento.NotasAlPie.hay(doc, 0, doc.getLength())) {
            editor.repaint();
        }
    }

    /** La hoja pide dibujar el texto con otra escala (por el zoom o el ancho de la ventana). */
    private void aplicarEscala(float escala) {
        kitConZoom.setZoom(escala);
        recrearVistas();
    }

    /**
     * Fuerza al editor a volver a medir y dibujar todo el texto. Swing no tiene
     * un método público para esto, así que se reasigna el mismo documento.
     */
    private void recrearVistas() {
        int punto = editor.getCaret().getDot();
        int marca = editor.getCaret().getMark();
        StyledDocument doc = editor.getStyledDocument();
        editor.setStyledDocument(new DefaultStyledDocument());
        editor.setStyledDocument(doc);
        editor.getCaret().setDot(marca);
        editor.getCaret().moveDot(punto);
    }
}
