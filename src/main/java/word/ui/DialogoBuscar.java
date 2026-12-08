package word.ui;

import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Document;
import javax.swing.text.Highlighter;
import javax.swing.text.StyledDocument;
import word.documento.EdicionTexto;

/**
 * Ventana de "Buscar y reemplazar" que se puede dejar abierta mientras se edita.
 * <p>
 * Resalta todas las coincidencias en amarillo y la actual en naranja (el
 * resaltado de la selección no se ve cuando el foco está en este diálogo).
 */
final class DialogoBuscar extends JDialog {

    private static final Highlighter.HighlightPainter PINTOR_TODAS =
            new DefaultHighlighter.DefaultHighlightPainter(new Color(255, 236, 140));
    private static final Highlighter.HighlightPainter PINTOR_ACTUAL =
            new DefaultHighlighter.DefaultHighlightPainter(new Color(255, 150, 50));

    private JTextPane editor;
    /** Ejecuta una operación de forma que "Deshacer" la revierta en un solo paso. */
    private final Consumer<Runnable> comoUnaEdicion;

    private final JTextField campoBuscar = new JTextField(24);
    private final JTextField campoReemplazo = new JTextField(24);
    private final JCheckBox distinguirMayusculas = new JCheckBox("Coincidir mayúsculas y minúsculas");
    private final JCheckBox palabraCompleta = new JCheckBox("Solo palabras completas");
    private final JLabel resultado = new JLabel(" ");

    private final List<Object> marcas = new ArrayList<>();
    private Object marcaActual;
    private List<Integer> coincidencias = List.of();
    private int actual = -1;

    /** Vuelve a buscar poco después de que cambie el documento, mientras el diálogo esté abierto. */
    private final Timer rebuscar = new Timer(250, e -> {
        if (isVisible()) {
            buscarTodas();
        }
    });
    private final DocumentListener alCambiarDocumento = new DocumentListener() {
        @Override
        public void insertUpdate(DocumentEvent e) {
            rebuscar.restart();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            rebuscar.restart();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
        }
    };

    /** El editor cambia de documento al abrir un archivo o al hacer zoom: hay que seguir al nuevo. */
    private final java.beans.PropertyChangeListener alCambiarDeDocumento = e -> {
        if (e.getOldValue() instanceof Document viejo) {
            viejo.removeDocumentListener(alCambiarDocumento);
        }
        if (e.getNewValue() instanceof Document nuevo) {
            nuevo.addDocumentListener(alCambiarDocumento);
        }
        rebuscar.restart();
    };

    DialogoBuscar(JFrame duenio, JTextPane editor, Consumer<Runnable> comoUnaEdicion) {
        super(duenio, "Buscar y reemplazar", false);
        this.comoUnaEdicion = comoUnaEdicion;
        rebuscar.setRepeats(false);

        JButton siguiente = new JButton("Siguiente");
        JButton anterior = new JButton("Anterior");
        JButton reemplazar = new JButton("Reemplazar");
        JButton reemplazarTodo = new JButton("Reemplazar todo");
        JButton cerrar = new JButton("Cerrar");
        siguiente.addActionListener(e -> siguiente());
        anterior.addActionListener(e -> anterior());
        reemplazar.addActionListener(e -> reemplazar());
        reemplazarTodo.addActionListener(e -> reemplazarTodo());
        cerrar.addActionListener(e -> setVisible(false));

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        agregar(panel, new JLabel("Buscar:"), 0, 0);
        agregar(panel, campoBuscar, 1, 0);
        agregar(panel, siguiente, 2, 0);
        agregar(panel, new JLabel("Reemplazar con:"), 0, 1);
        agregar(panel, campoReemplazo, 1, 1);
        agregar(panel, anterior, 2, 1);
        agregar(panel, distinguirMayusculas, 1, 2);
        agregar(panel, reemplazar, 2, 2);
        agregar(panel, palabraCompleta, 1, 3);
        resultado.setForeground(UIManager.getColor("Label.disabledForeground"));
        agregar(panel, resultado, 1, 4);
        agregar(panel, reemplazarTodo, 2, 3);
        agregar(panel, cerrar, 2, 4);
        setContentPane(panel);

        campoBuscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                buscarTodas();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                buscarTodas();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        distinguirMayusculas.addActionListener(e -> buscarTodas());
        palabraCompleta.addActionListener(e -> buscarTodas());
        palabraCompleta.setToolTipText("Por ejemplo, \"sol\" no encuentra \"soldado\"");
        getRootPane().setDefaultButton(siguiente);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setVisible(false);
            }
        });

        setEditor(editor);
        pack();
        setResizable(false);
    }

    /** Al cambiar de tema, Swing reemplaza el resaltador del editor y se pierden las marcas. */
    private final java.beans.PropertyChangeListener alCambiarResaltador = e -> {
        marcas.clear();
        marcaActual = null;
        if (isVisible() && e.getNewValue() != null) {
            buscarTodas();
        }
    };

    /** Pasa a buscar en otro editor (al cambiar de pestaña). */
    void setEditor(JTextPane nuevo) {
        if (nuevo == editor) {
            return;
        }
        if (editor != null) {
            limpiarMarcas();
            editor.getDocument().removeDocumentListener(alCambiarDocumento);
            editor.removePropertyChangeListener("document", alCambiarDeDocumento);
            editor.removePropertyChangeListener("highlighter", alCambiarResaltador);
        }
        editor = nuevo;
        editor.getDocument().addDocumentListener(alCambiarDocumento);
        editor.addPropertyChangeListener("document", alCambiarDeDocumento);
        editor.addPropertyChangeListener("highlighter", alCambiarResaltador);
        coincidencias = List.of();
        if (isVisible()) {
            buscarTodas();
        }
    }

    private static void agregar(JPanel panel, JComponent componente, int x, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.insets = new Insets(3, 4, 3, 4);
        c.anchor = GridBagConstraints.WEST;
        c.fill = componente instanceof JButton || componente instanceof JTextField
                ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        panel.add(componente, c);
    }

    /** Abre el diálogo, usando el texto seleccionado (si es corto) como búsqueda. */
    void mostrar(boolean enfocarReemplazo) {
        String seleccion = editor.getSelectedText();
        if (seleccion != null && !seleccion.isEmpty() && seleccion.length() < 100 && !seleccion.contains("\n")) {
            campoBuscar.setText(seleccion);
        }
        if (!isVisible()) {
            // Arriba a la derecha de la ventana, para no tapar el texto.
            Point origen = getOwner().getLocationOnScreen();
            setLocation(origen.x + getOwner().getWidth() - getWidth() - 40, origen.y + 120);
        }
        setVisible(true);
        JTextField campo = enfocarReemplazo ? campoReemplazo : campoBuscar;
        campo.requestFocusInWindow();
        campo.selectAll();
        buscarTodas();
    }

    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        if (!visible) {
            limpiarMarcas();
            editor.requestFocusInWindow();
        }
    }

    private StyledDocument documento() {
        return editor.getStyledDocument();
    }

    private void buscarTodas() {
        limpiarMarcas();
        coincidencias = EdicionTexto.buscar(documento(), campoBuscar.getText(), distinguirMayusculas.isSelected(),
                palabraCompleta.isSelected());
        Highlighter resaltador = editor.getHighlighter();
        int largo = campoBuscar.getText().length();
        try {
            for (int pos : coincidencias) {
                marcas.add(resaltador.addHighlight(pos, pos + largo, PINTOR_TODAS));
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        actual = -1;
        if (campoBuscar.getText().isEmpty()) {
            resultado.setText(" ");
        } else if (coincidencias.isEmpty()) {
            resultado.setText("No se encontró.");
        } else {
            resultado.setText(coincidencias.size() + (coincidencias.size() == 1 ? " coincidencia" : " coincidencias"));
        }
    }

    private void siguiente() {
        if (sinCoincidencias()) {
            return;
        }
        int desde = editor.getSelectionStart() + (editor.getSelectionStart() != editor.getSelectionEnd() ? 1 : 0);
        for (int i = 0; i < coincidencias.size(); i++) {
            if (coincidencias.get(i) >= desde) {
                seleccionar(i, false);
                return;
            }
        }
        seleccionar(0, true);
    }

    private void anterior() {
        if (sinCoincidencias()) {
            return;
        }
        int hasta = editor.getSelectionStart();
        for (int i = coincidencias.size() - 1; i >= 0; i--) {
            if (coincidencias.get(i) < hasta) {
                seleccionar(i, false);
                return;
            }
        }
        seleccionar(coincidencias.size() - 1, true);
    }

    private boolean sinCoincidencias() {
        if (coincidencias.isEmpty()) {
            getToolkit().beep();
            return true;
        }
        return false;
    }

    private void seleccionar(int indice, boolean dioLaVuelta) {
        actual = indice;
        int pos = coincidencias.get(indice);
        int fin = pos + campoBuscar.getText().length();
        editor.select(pos, fin);
        Highlighter resaltador = editor.getHighlighter();
        if (marcaActual != null) {
            resaltador.removeHighlight(marcaActual);
        }
        try {
            marcaActual = resaltador.addHighlight(pos, fin, PINTOR_ACTUAL);
            Rectangle zona = editor.modelToView2D(pos).getBounds();
            zona.grow(0, 60);
            editor.scrollRectToVisible(zona);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        resultado.setText((indice + 1) + " de " + coincidencias.size()
                + (dioLaVuelta ? " (se volvió a empezar)" : ""));
    }

    /** Reemplaza la coincidencia seleccionada y pasa a la siguiente. */
    private void reemplazar() {
        int largo = campoBuscar.getText().length();
        boolean haySeleccionada = actual >= 0 && actual < coincidencias.size()
                && editor.getSelectionStart() == coincidencias.get(actual)
                && editor.getSelectionEnd() == coincidencias.get(actual) + largo;
        if (!haySeleccionada) {
            siguiente();
            return;
        }
        int pos = coincidencias.get(actual);
        String reemplazo = campoReemplazo.getText();
        comoUnaEdicion.accept(() -> EdicionTexto.reemplazarEn(documento(), pos, largo, reemplazo));
        editor.setCaretPosition(pos + reemplazo.length());
        rebuscar.stop();
        buscarTodas();
        if (!coincidencias.isEmpty()) {
            siguiente();
        }
    }

    private void reemplazarTodo() {
        String buscado = campoBuscar.getText();
        if (buscado.isEmpty()) {
            return;
        }
        int[] cantidad = new int[1];
        comoUnaEdicion.accept(() -> cantidad[0] = EdicionTexto.reemplazar(
                documento(), buscado, campoReemplazo.getText(), distinguirMayusculas.isSelected(),
                palabraCompleta.isSelected()));
        rebuscar.stop();
        buscarTodas();
        resultado.setText(cantidad[0] == 0 ? "No se encontró."
                : "Se hicieron " + cantidad[0] + (cantidad[0] == 1 ? " reemplazo." : " reemplazos."));
    }

    private void limpiarMarcas() {
        Highlighter resaltador = editor.getHighlighter();
        marcas.forEach(resaltador::removeHighlight);
        marcas.clear();
        if (marcaActual != null) {
            resaltador.removeHighlight(marcaActual);
            marcaActual = null;
        }
        actual = -1;
    }
}
