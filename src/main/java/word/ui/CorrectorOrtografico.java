package word.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextPane;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Document;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.LayeredHighlighter;
import javax.swing.text.Position;
import javax.swing.text.View;
import word.documento.Diccionario;
import word.documento.EdicionTexto;
import word.documento.RevisionOrtografica;

/**
 * Subraya en rojo ondulado las palabras mal escritas de un editor, como Word.
 * <p>
 * La revisión se hace en segundo plano poco después de que el usuario deja
 * de escribir. Con clic derecho sobre una palabra marcada se ven las
 * sugerencias y las opciones "Omitir todo" y "Agregar al diccionario".
 * El clic derecho en cualquier otro lugar muestra cortar, copiar y pegar.
 */
final class CorrectorOrtografico {

    private static final int MAXIMO_SUGERENCIAS = 6;
    private static final Highlighter.HighlightPainter ONDULADO = new SubrayadoOndulado(new Color(0xE0, 0x20, 0x20));

    private final JTextPane editor;
    private final Consumer<Runnable> comoUnaEdicion;
    /** Palabras que el usuario pidió omitir en este documento. */
    private final Set<String> omitidas = new HashSet<>();
    private final List<Object> marcas = new ArrayList<>();
    private List<RevisionOrtografica.Error> errores = List.of();
    private final Timer temporizador = new Timer(400, e -> revisar());
    private boolean activo;
    /** Aumenta con cada cambio: si cambió durante la revisión, el resultado ya no sirve. */
    private int version;

    private final DocumentListener alCambiar = new DocumentListener() {
        @Override
        public void insertUpdate(DocumentEvent e) {
            cambio();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            cambio();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
        }
    };

    CorrectorOrtografico(JTextPane editor, Consumer<Runnable> comoUnaEdicion) {
        this.editor = editor;
        this.comoUnaEdicion = comoUnaEdicion;
        temporizador.setRepeats(false);
        editor.getDocument().addDocumentListener(alCambiar);
        editor.addPropertyChangeListener("document", e -> {
            if (e.getOldValue() instanceof Document viejo) {
                viejo.removeDocumentListener(alCambiar);
            }
            if (e.getNewValue() instanceof Document nuevo) {
                nuevo.addDocumentListener(alCambiar);
            }
            cambio();
        });
        // Al cambiar de tema, Swing le pone al editor un resaltador nuevo y
        // las marcas anteriores se pierden: hay que volver a ponerlas.
        editor.addPropertyChangeListener("highlighter", e -> {
            marcas.clear();
            if (e.getNewValue() != null) { // al desinstalar el tema viejo queda null un instante
                mostrar(errores);
            }
        });
        // Al salir de una palabra (flechas o clic) se revisa la que se estaba escribiendo.
        editor.addCaretListener(e -> {
            if (activo && !temporizador.isRunning()) {
                temporizador.restart();
            }
        });
        editor.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                menuContextual(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                menuContextual(e);
            }
        });
    }

    void setActivo(boolean valor) {
        activo = valor;
        if (activo) {
            cambio();
        } else {
            temporizador.stop();
            limpiarMarcas();
            errores = List.of();
        }
    }

    private void cambio() {
        version++;
        if (activo) {
            temporizador.restart();
        }
    }

    // --------------------------------------------------------------- revisar

    private void revisar() {
        if (!activo) {
            return;
        }
        var futuro = Ortografia.diccionario();
        if (!futuro.isDone()) {
            futuro.thenRun(() -> javax.swing.SwingUtilities.invokeLater(this::revisar));
            return;
        }
        Diccionario diccionario = futuro.getNow(null);
        if (diccionario == null) {
            return; // no se pudo cargar
        }
        String texto = EdicionTexto.textoCompleto(editor.getStyledDocument());
        int cursor = editor.getSelectionStart() == editor.getSelectionEnd() ? editor.getCaretPosition() : -1;
        int versionRevisada = version;
        Set<String> omitir = Set.copyOf(omitidas);
        new SwingWorker<List<RevisionOrtografica.Error>, Void>() {
            @Override
            protected List<RevisionOrtografica.Error> doInBackground() {
                return RevisionOrtografica.revisar(texto,
                        p -> omitir.contains(p) || diccionario.esCorrecta(p), cursor);
            }

            @Override
            protected void done() {
                if (versionRevisada != version || !activo) {
                    return; // el texto cambió mientras tanto; ya hay otra revisión programada
                }
                try {
                    mostrar(get());
                } catch (Exception e) {
                    System.err.println("Error al revisar la ortografía: " + e);
                }
            }
        }.execute();
    }

    private void mostrar(List<RevisionOrtografica.Error> nuevos) {
        limpiarMarcas();
        errores = nuevos;
        Highlighter resaltador = editor.getHighlighter();
        for (RevisionOrtografica.Error error : errores) {
            try {
                marcas.add(resaltador.addHighlight(error.inicio(), error.fin(), ONDULADO));
            } catch (BadLocationException e) {
                // El texto cambió; la próxima revisión lo corrige.
            }
        }
    }

    private void limpiarMarcas() {
        Highlighter resaltador = editor.getHighlighter();
        marcas.forEach(resaltador::removeHighlight);
        marcas.clear();
    }

    /** Selecciona el siguiente error después del cursor y muestra sus sugerencias (F7). */
    void irAlSiguienteError() {
        if (!activo || errores.isEmpty()) {
            editor.getToolkit().beep();
            return;
        }
        int desde = editor.getSelectionEnd();
        RevisionOrtografica.Error error = errores.stream()
                .filter(e -> e.inicio() >= desde).findFirst().orElse(errores.get(0));
        editor.select(error.inicio(), error.fin());
        try {
            Rectangle zona = editor.modelToView2D(error.inicio()).getBounds();
            editor.scrollRectToVisible(zona);
            mostrarMenu(error, zona.x, zona.y + zona.height);
        } catch (BadLocationException e) {
            // el documento cambió justo ahora
        }
    }

    // ---------------------------------------------------------- menú

    private void menuContextual(MouseEvent e) {
        if (!e.isPopupTrigger() || e.isConsumed()) { // consumido: el menú de una tabla
            return;
        }
        int pos = editor.viewToModel2D(e.getPoint());
        RevisionOrtografica.Error error = errores.stream()
                .filter(x -> pos >= x.inicio() && pos < x.fin()).findFirst().orElse(null);
        if (error == null) {
            JPopupMenu menu = new JPopupMenu();
            agregarEdicion(menu);
            menu.show(editor, e.getX(), e.getY());
            return;
        }
        mostrarMenu(error, e.getX(), e.getY());
    }

    private void mostrarMenu(RevisionOrtografica.Error error, int x, int y) {
        // Si el texto cambió desde la revisión, la palabra ya no está en ese lugar.
        if (!error.palabra().equals(textoEn(error))) {
            return;
        }
        Diccionario diccionario = Ortografia.diccionario().getNow(null);
        JPopupMenu menu = new JPopupMenu();
        List<String> sugerencias = diccionario == null ? List.of()
                : diccionario.sugerencias(error.palabra(), MAXIMO_SUGERENCIAS);
        if (sugerencias.isEmpty()) {
            JMenuItem nada = new JMenuItem("(Sin sugerencias)");
            nada.setEnabled(false);
            menu.add(nada);
        }
        for (String sugerencia : sugerencias) {
            JMenuItem item = new JMenuItem(sugerencia);
            item.setFont(item.getFont().deriveFont(Font.BOLD));
            item.addActionListener(ev -> reemplazar(error, sugerencia));
            menu.add(item);
        }
        menu.addSeparator();
        JMenuItem omitir = new JMenuItem("Omitir todo");
        omitir.setToolTipText("No marcar esta palabra en este documento");
        omitir.addActionListener(ev -> {
            omitidas.add(error.palabra());
            cambio();
        });
        menu.add(omitir);
        JMenuItem agregar = new JMenuItem("Agregar al diccionario");
        agregar.setToolTipText("No volver a marcar esta palabra en ningún documento");
        agregar.setEnabled(diccionario != null);
        agregar.addActionListener(ev -> {
            Ortografia.agregarPalabra(diccionario, error.palabra());
            cambio();
        });
        menu.add(agregar);
        menu.addSeparator();
        agregarEdicion(menu);
        menu.show(editor, x, y);
    }

    private void agregarEdicion(JPopupMenu menu) {
        boolean haySeleccion = editor.getSelectionStart() != editor.getSelectionEnd();
        JMenuItem cortar = new JMenuItem(new DefaultEditorKit.CutAction());
        cortar.setText("Cortar");
        cortar.setEnabled(haySeleccion && editor.isEditable());
        JMenuItem copiar = new JMenuItem(new DefaultEditorKit.CopyAction());
        copiar.setText("Copiar");
        copiar.setEnabled(haySeleccion);
        JMenuItem pegar = new JMenuItem(new DefaultEditorKit.PasteAction());
        pegar.setText("Pegar");
        pegar.setEnabled(editor.isEditable());
        menu.add(cortar);
        menu.add(copiar);
        menu.add(pegar);
    }

    private String textoEn(RevisionOrtografica.Error error) {
        try {
            return editor.getDocument().getText(error.inicio(), error.fin() - error.inicio());
        } catch (BadLocationException e) {
            return null;
        }
    }

    private void reemplazar(RevisionOrtografica.Error error, String sugerencia) {
        if (!error.palabra().equals(textoEn(error))) {
            return;
        }
        comoUnaEdicion.accept(() -> EdicionTexto.reemplazarEn(editor.getStyledDocument(),
                error.inicio(), error.fin() - error.inicio(), sugerencia));
        editor.setCaretPosition(error.inicio() + sugerencia.length());
        editor.requestFocusInWindow();
    }

    /** Dibuja una línea ondulada debajo del texto, en cada renglón que ocupa la palabra. */
    private static final class SubrayadoOndulado extends LayeredHighlighter.LayerPainter {
        private final Color color;

        SubrayadoOndulado(Color color) {
            this.color = color;
        }

        @Override
        public void paint(Graphics g, int inicio, int fin, Shape limites, JTextComponent c) {
            // No se usa: DefaultHighlighter llama a paintLayer para los pintores "en capas".
        }

        @Override
        public Shape paintLayer(Graphics g, int inicio, int fin, Shape limites, JTextComponent c, View vista) {
            Rectangle zona;
            try {
                Shape forma = vista.modelToView(inicio, Position.Bias.Forward, fin, Position.Bias.Backward, limites);
                zona = forma instanceof Rectangle r ? r : forma.getBounds();
            } catch (BadLocationException e) {
                return null;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.setStroke(new BasicStroke(1f));
                int y = zona.y + zona.height - 2;
                Path2D onda = new Path2D.Float();
                onda.moveTo(zona.x, y);
                for (int x = zona.x; x < zona.x + zona.width; x += 4) {
                    onda.quadTo(x + 1, y - 2, x + 2, y);
                    onda.quadTo(x + 3, y + 2, x + 4, y);
                }
                g2.draw(onda);
            } finally {
                g2.dispose();
            }
            return zona;
        }
    }
}
