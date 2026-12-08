package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.StyledDocument;
import word.documento.Estilo;
import word.documento.EstilosPropios;
import word.documento.EstilosPropios.Formato;

/**
 * "Modificar estilos": cambia cómo se ven Normal y los títulos, y crea o
 * borra estilos nuevos. Los cambios se aplican al aceptar, en una sola
 * edición, a todos los párrafos que usan cada estilo.
 */
final class DialogoEstilos extends JDialog {

    private static final String LETRA_DEL_TEXTO = "(la del texto)";

    private final StyledDocument doc;
    private final int cursor;
    /** Formato de cada estilo mientras se edita (los de siempre y los nuevos). */
    private final Map<String, Formato> formatos = new LinkedHashMap<>();
    private final Set<String> borrados = new LinkedHashSet<>();
    private final DefaultListModel<String> nombres = new DefaultListModel<>();
    private final JList<String> lista = new JList<>(nombres);

    private final JComboBox<String> fuente;
    private final JSpinner tamanio = new JSpinner(new SpinnerNumberModel(14, 6, 96, 1));
    private final JCheckBox negrita = new JCheckBox("Negrita");
    private final JCheckBox cursiva = new JCheckBox("Cursiva");
    private final JButton color = new JButton(" ");
    private final JSpinner antes = new JSpinner(new SpinnerNumberModel(0, 0, 96, 1));
    private final JSpinner despues = new JSpinner(new SpinnerNumberModel(0, 0, 96, 1));
    private final JLabel muestra = new JLabel("AaBbCc  Así se verá el texto");
    private final JButton borrar = new JButton("Borrar estilo");
    private boolean cargando;
    /** Estilo elegido al cerrar con "Aplicar al párrafo", o null. */
    private String aplicarAlCerrar;
    private boolean aceptado;

    DialogoEstilos(JFrame duenio, StyledDocument doc, int cursor, String elegido) {
        super(duenio, "Estilos", true);
        this.doc = doc;
        this.cursor = cursor;
        for (Estilo e : Estilo.values()) {
            formatos.put(e.nombre(), EstilosPropios.formato(doc, e));
        }
        formatos.putAll(EstilosPropios.nuevos(doc));
        formatos.keySet().forEach(nombres::addElement);

        String[] familias = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        String[] opciones = new String[familias.length + 1];
        opciones[0] = LETRA_DEL_TEXTO;
        System.arraycopy(familias, 0, opciones, 1, familias.length);
        fuente = new JComboBox<>(opciones);
        fuente.setMaximumRowCount(16);

        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setVisibleRowCount(10);
        lista.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostrarElegido();
            }
        });

        JButton nuevo = new JButton("Nuevo...");
        nuevo.setToolTipText("Crea un estilo con el formato del párrafo donde está el cursor");
        nuevo.addActionListener(e -> crearEstilo());
        borrar.addActionListener(e -> borrarEstilo());
        JPanel botonesLista = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        botonesLista.add(nuevo);
        botonesLista.add(borrar);
        JPanel izquierda = new JPanel(new BorderLayout(0, 6));
        izquierda.add(new JScrollPane(lista), BorderLayout.CENTER);
        izquierda.add(botonesLista, BorderLayout.SOUTH);
        izquierda.setPreferredSize(new Dimension(200, 260));

        color.setPreferredSize(new Dimension(60, 22));
        color.addActionListener(e -> {
            Color nuevoColor = JColorChooser.showDialog(this, "Color del texto", color.getBackground());
            if (nuevoColor != null) {
                color.setBackground(nuevoColor);
                guardarElegido();
            }
        });
        Runnable alCambiar = this::guardarElegido;
        fuente.addActionListener(e -> alCambiar.run());
        tamanio.addChangeListener(e -> alCambiar.run());
        negrita.addActionListener(e -> alCambiar.run());
        cursiva.addActionListener(e -> alCambiar.run());
        antes.addChangeListener(e -> alCambiar.run());
        despues.addChangeListener(e -> alCambiar.run());

        JPanel formulario = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 4, 3, 4);
        c.anchor = GridBagConstraints.WEST;
        fila(formulario, c, 0, "Letra:", fuente);
        fila(formulario, c, 1, "Tamaño:", tamanio);
        JPanel estilo = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        estilo.add(negrita);
        estilo.add(cursiva);
        fila(formulario, c, 2, "", estilo);
        fila(formulario, c, 3, "Color:", color);
        fila(formulario, c, 4, "Espacio antes:", antes);
        fila(formulario, c, 5, "Espacio después:", despues);
        muestra.setBorder(BorderFactory.createCompoundBorder(Tema.borde(1, 1, 1, 1),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        muestra.setOpaque(true);
        muestra.setBackground(Color.WHITE);
        muestra.setPreferredSize(new Dimension(320, 70));
        c.gridx = 0;
        c.gridy = 6;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        formulario.add(muestra, c);

        JButton aplicar = new JButton("Aplicar al párrafo");
        aplicar.setToolTipText("Guarda los cambios y pone el estilo elegido en el párrafo del cursor");
        aplicar.addActionListener(e -> {
            aplicarAlCerrar = lista.getSelectedValue();
            aceptado = true;
            setVisible(false);
        });
        JButton aceptar = new JButton("Aceptar");
        aceptar.addActionListener(e -> {
            aceptado = true;
            setVisible(false);
        });
        JButton cancelar = new JButton("Cancelar");
        cancelar.addActionListener(e -> setVisible(false));
        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        abajo.add(aplicar);
        abajo.add(aceptar);
        abajo.add(cancelar);

        JPanel contenido = new JPanel(new BorderLayout(12, 10));
        contenido.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        contenido.add(izquierda, BorderLayout.WEST);
        contenido.add(formulario, BorderLayout.CENTER);
        contenido.add(abajo, BorderLayout.SOUTH);
        setContentPane(contenido);
        getRootPane().setDefaultButton(aceptar);
        lista.setSelectedValue(elegido != null && formatos.containsKey(elegido) ? elegido : Estilo.NORMAL.nombre(),
                true);
        pack();
        setLocationRelativeTo(duenio);
    }

    private static void fila(JPanel panel, GridBagConstraints c, int y, String etiqueta, java.awt.Component campo) {
        c.gridx = 0;
        c.gridy = y;
        c.gridwidth = 1;
        c.fill = GridBagConstraints.NONE;
        panel.add(new JLabel(etiqueta), c);
        c.gridx = 1;
        panel.add(campo, c);
    }

    private void mostrarElegido() {
        String nombre = lista.getSelectedValue();
        if (nombre == null) {
            return;
        }
        Formato f = formatos.get(nombre);
        cargando = true;
        try {
            fuente.setSelectedItem(f.fuente() == null ? LETRA_DEL_TEXTO : f.fuente());
            tamanio.setValue(f.tamanio());
            negrita.setSelected(f.negrita());
            cursiva.setSelected(f.cursiva());
            color.setBackground(f.color());
            antes.setValue(Math.round(f.antes()));
            despues.setValue(Math.round(f.despues()));
            borrar.setEnabled(EstilosPropios.deSiempre(nombre) == null);
        } finally {
            cargando = false;
        }
        actualizarMuestra(f);
    }

    private void guardarElegido() {
        String nombre = lista.getSelectedValue();
        if (cargando || nombre == null) {
            return;
        }
        Object letra = fuente.getSelectedItem();
        Formato f = new Formato(LETRA_DEL_TEXTO.equals(letra) ? null : (String) letra,
                ((Number) tamanio.getValue()).intValue(), negrita.isSelected(), cursiva.isSelected(),
                color.getBackground(), ((Number) antes.getValue()).floatValue(),
                ((Number) despues.getValue()).floatValue());
        formatos.put(nombre, f);
        actualizarMuestra(f);
    }

    private void actualizarMuestra(Formato f) {
        String familia = f.fuente() != null ? f.fuente() : Font.SANS_SERIF;
        int tipo = (f.negrita() ? Font.BOLD : 0) | (f.cursiva() ? Font.ITALIC : 0);
        muestra.setFont(new Font(familia, tipo, Math.min(40, f.tamanio())));
        muestra.setForeground(f.color());
    }

    private void crearEstilo() {
        String nombre = JOptionPane.showInputDialog(this,
                "Nombre del estilo nuevo (toma el formato del párrafo donde está el cursor):", "Nuevo estilo",
                JOptionPane.PLAIN_MESSAGE);
        if (nombre == null || nombre.isBlank()) {
            return;
        }
        nombre = nombre.strip();
        if (formatos.containsKey(nombre) || EstilosPropios.deSiempre(nombre) != null) {
            JOptionPane.showMessageDialog(this, "Ya hay un estilo con ese nombre.", "Nuevo estilo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        borrados.remove(nombre);
        formatos.put(nombre, Formato.delTexto(doc, cursor));
        nombres.addElement(nombre);
        lista.setSelectedValue(nombre, true);
    }

    private void borrarEstilo() {
        String nombre = lista.getSelectedValue();
        if (nombre == null || EstilosPropios.deSiempre(nombre) != null) {
            return;
        }
        formatos.remove(nombre);
        borrados.add(nombre);
        nombres.removeElement(nombre);
        lista.setSelectedIndex(0);
    }

    /**
     * Muestra el diálogo y, si se acepta, aplica los cambios al documento.
     *
     * @param comoUnaEdicion para que "Deshacer" revierta el cambio de los párrafos en un paso
     * @param aplicar        recibe el estilo elegido con "Aplicar al párrafo"
     */
    void mostrar(Consumer<Runnable> comoUnaEdicion, Consumer<String> aplicar) {
        setVisible(true);
        if (!aceptado) {
            return;
        }
        comoUnaEdicion.accept(() -> {
            borrados.forEach(nombre -> EstilosPropios.borrar(doc, nombre));
            formatos.forEach((nombre, formato) -> EstilosPropios.definir(doc, nombre, formato));
        });
        if (aplicarAlCerrar != null) {
            aplicar.accept(aplicarAlCerrar);
        }
    }
}
