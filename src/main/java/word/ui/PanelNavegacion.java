package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Document;
import javax.swing.text.StyledDocument;
import word.documento.TablaDeContenido;
import word.documento.TablaDeContenido.Entrada;

/**
 * Panel lateral con los títulos del documento (Título 1, 2 y 3), como el
 * panel de navegación de Word: un clic lleva a esa sección, y el título de
 * la sección donde está el cursor queda marcado.
 */
final class PanelNavegacion extends JPanel {

    private final DefaultListModel<Entrada> modelo = new DefaultListModel<>();
    private final JList<Entrada> lista = new JList<>(modelo);
    private final JScrollPane desplazamiento = new JScrollPane(lista);
    private final JLabel sinTitulos = Tema.etiquetaSecundaria(
            "<html><div style='width:160px'>Este documento no tiene títulos.<br><br>"
                    + "Usa los estilos Título 1, Título 2 y Título 3 (grupo Estilos) "
                    + "para que aparezcan aquí.</div></html>", SwingConstants.LEFT);
    /** Los cambios del texto se juntan y la lista se actualiza un momento después. */
    private final Timer actualizacion = new Timer(400, e -> actualizar());
    private final DocumentListener alEditar = new DocumentListener() {
        @Override
        public void insertUpdate(DocumentEvent e) {
            actualizacion.restart();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            actualizacion.restart();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            actualizacion.restart(); // un párrafo pasó a ser título (o dejó de serlo)
        }
    };
    private final CaretListener alMoverCursor = e -> marcarSeccionActual();
    /** El editor cambia de documento al abrir un archivo (y un momento al cambiar el zoom). */
    private final PropertyChangeListener alCambiarDocumento = e -> {
        if (e.getOldValue() instanceof Document anterior) {
            anterior.removeDocumentListener(alEditar);
        }
        if (e.getNewValue() instanceof Document nuevo) {
            nuevo.addDocumentListener(alEditar);
        }
        actualizacion.restart();
    };
    private JTextPane editor;
    /** Evita que marcar la sección actual mueva el cursor. */
    private boolean marcando;

    /** @param alCerrar se llama con la cruz del panel */
    PanelNavegacion(Runnable alCerrar) {
        super(new BorderLayout());
        actualizacion.setRepeats(false);
        setPreferredSize(new Dimension(250, 100));
        setBorder(Tema.borde(0, 0, 0, 1));

        JLabel titulo = new JLabel("Navegación");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 14f));
        JButton cerrar = new JButton(Iconos.cerrar());
        cerrar.setToolTipText("Cerrar el panel de navegación (Ver > Panel de navegación)");
        cerrar.putClientProperty("JButton.buttonType", "toolBarButton");
        cerrar.setFocusable(false);
        cerrar.addActionListener(e -> alCerrar.run());
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 6));
        cabecera.add(titulo, BorderLayout.CENTER);
        cabecera.add(cerrar, BorderLayout.EAST);
        add(cabecera, BorderLayout.NORTH);

        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setCellRenderer(new Renderizador());
        lista.setFixedCellHeight(-1);
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                int indice = lista.locationToIndex(e.getPoint());
                if (indice >= 0 && lista.getCellBounds(indice, indice).contains(e.getPoint())) {
                    irA(modelo.get(indice));
                }
            }
        });
        lista.setToolTipText("Clic en un título para ir a esa sección");
        desplazamiento.setBorder(BorderFactory.createEmptyBorder());
        sinTitulos.setVerticalAlignment(SwingConstants.TOP);
        sinTitulos.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        add(desplazamiento, BorderLayout.CENTER);
    }

    @Override
    public Color getBackground() {
        return Tema.fondoBarras();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (lista != null) {
            SwingUtilities.updateComponentTreeUI(sinTitulos); // puede no estar en pantalla
        }
    }

    /** Sigue al editor de la pestaña elegida. */
    void setEditor(JTextPane nuevo) {
        if (editor != null) {
            editor.removeCaretListener(alMoverCursor);
            editor.removePropertyChangeListener("document", alCambiarDocumento);
            editor.getDocument().removeDocumentListener(alEditar);
        }
        editor = nuevo;
        editor.addCaretListener(alMoverCursor);
        editor.addPropertyChangeListener("document", alCambiarDocumento);
        editor.getDocument().addDocumentListener(alEditar);
        actualizar();
    }

    /** Vuelve a leer los títulos del documento. */
    void actualizar() {
        actualizacion.stop();
        if (editor == null || !(editor.getDocument() instanceof StyledDocument doc)) {
            return;
        }
        List<Entrada> titulos = TablaDeContenido.titulos(doc);
        boolean iguales = titulos.size() == modelo.size();
        for (int i = 0; iguales && i < titulos.size(); i++) {
            iguales = titulos.get(i).equals(modelo.get(i));
        }
        if (!iguales) {
            modelo.clear();
            modelo.addAll(titulos);
        }
        Component centro = titulos.isEmpty() ? sinTitulos : desplazamiento;
        if (centro.getParent() != this) {
            remove(titulos.isEmpty() ? desplazamiento : sinTitulos);
            add(centro, BorderLayout.CENTER);
            revalidate();
            repaint();
        }
        marcarSeccionActual();
    }

    /** Marca el título de la sección donde está el cursor (el último título antes de él). */
    private void marcarSeccionActual() {
        if (editor == null) {
            return;
        }
        int cursor = editor.getCaretPosition();
        int actual = -1;
        for (int i = 0; i < modelo.size() && modelo.get(i).posicion() <= cursor; i++) {
            actual = i;
        }
        marcando = true;
        try {
            if (actual < 0) {
                lista.clearSelection();
            } else if (lista.getSelectedIndex() != actual) {
                lista.setSelectedIndex(actual);
                lista.ensureIndexIsVisible(actual);
            }
        } finally {
            marcando = false;
        }
    }

    /** Lleva el cursor al título y lo muestra arriba de la ventana. */
    private void irA(Entrada titulo) {
        if (editor != null && !marcando) {
            VinculosEnEditor.mostrarArriba(editor, titulo.posicion());
        }
    }

    /** Cada título con sangría según su nivel; los de nivel 1 en negrita. */
    private static final class Renderizador extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> lista, Object valor, int indice,
                                                      boolean seleccionado, boolean conFoco) {
            super.getListCellRendererComponent(lista, valor, indice, seleccionado, false);
            if (valor instanceof Entrada titulo) {
                setText(titulo.texto());
                setToolTipText(titulo.texto());
                setFont(getFont().deriveFont(titulo.nivel() == 1 ? Font.BOLD : Font.PLAIN));
                setBorder(BorderFactory.createEmptyBorder(4, 12 + (titulo.nivel() - 1) * 16, 4, 8));
            }
            return this;
        }
    }
}
