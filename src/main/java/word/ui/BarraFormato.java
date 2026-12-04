package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.AttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledEditorKit;
import word.documento.EdicionTexto;
import word.documento.Listas;
import word.documento.Transformacion;

/**
 * Cinta de opciones al estilo de Word: grupos "Fuente" y "Párrafo" (y los
 * que agregue la ventana), cada uno en dos filas con su nombre debajo.
 * <p>
 * Es responsive: si la ventana se angosta, los grupos que no caben pasan a
 * una fila nueva en lugar de quedar ocultos.
 * <p>
 * Los cambios se aplican a la selección o, si no hay, al texto que se escriba a continuación.
 */
final class BarraFormato extends JPanel {

    private static final String[] FUENTES = {
        "Calibri", "Arial", "Verdana", "Consolas", "Century Gothic", "Times New Roman", "Tahoma", "Georgia"
    };
    private static final Integer[] TAMANIOS = {8, 9, 10, 11, 12, 14, 16, 18, 20, 22, 24, 26, 28, 36, 48, 72, 100};

    private static final Map<String, Color> COLORES_TEXTO = new LinkedHashMap<>();
    static {
        COLORES_TEXTO.put("Negro", Color.BLACK);
        COLORES_TEXTO.put("Gris oscuro", new Color(0x40, 0x40, 0x40));
        COLORES_TEXTO.put("Gris", new Color(0x80, 0x80, 0x80));
        COLORES_TEXTO.put("Blanco", Color.WHITE);
        COLORES_TEXTO.put("Rojo oscuro", new Color(0xC0, 0x00, 0x00));
        COLORES_TEXTO.put("Rojo", new Color(0xFF, 0x00, 0x00));
        COLORES_TEXTO.put("Naranja", new Color(0xFF, 0xC0, 0x00));
        COLORES_TEXTO.put("Amarillo", new Color(0xFF, 0xFF, 0x00));
        COLORES_TEXTO.put("Verde", new Color(0x00, 0xB0, 0x50));
        COLORES_TEXTO.put("Celeste", new Color(0x00, 0xB0, 0xF0));
        COLORES_TEXTO.put("Azul", new Color(0x00, 0x70, 0xC0));
        COLORES_TEXTO.put("Morado", new Color(0x70, 0x30, 0xA0));
    }

    private static final Map<String, Color> COLORES_RESALTADO = new LinkedHashMap<>();
    static {
        COLORES_RESALTADO.put("Amarillo", Color.YELLOW);
        COLORES_RESALTADO.put("Verde brillante", new Color(0x00, 0xFF, 0x00));
        COLORES_RESALTADO.put("Turquesa", new Color(0x00, 0xFF, 0xFF));
        COLORES_RESALTADO.put("Rosa", new Color(0xFF, 0x00, 0xFF));
        COLORES_RESALTADO.put("Gris claro", new Color(0xD9, 0xD9, 0xD9));
        COLORES_RESALTADO.put("Naranja claro", new Color(0xFF, 0xD9, 0x66));
    }

    private static final Map<Integer, String> ALINEACIONES = new LinkedHashMap<>();
    static {
        ALINEACIONES.put(StyleConstants.ALIGN_LEFT, "Alinear a la izquierda");
        ALINEACIONES.put(StyleConstants.ALIGN_CENTER, "Centrar");
        ALINEACIONES.put(StyleConstants.ALIGN_RIGHT, "Alinear a la derecha");
        ALINEACIONES.put(StyleConstants.ALIGN_JUSTIFIED, "Justificar");
    }

    private final Map<KeyStroke, Action> atajos = new LinkedHashMap<>();
    private final javax.swing.event.CaretListener alMoverCursor = e -> sincronizarLuego();
    private JTextPane editor;
    private final Consumer<Runnable> comoUnaEdicion;
    private final JComboBox<String> comboFuente = new JComboBox<>(FUENTES);
    private final JComboBox<Integer> comboTamanio = new JComboBox<>(TAMANIOS);
    private final Map<Integer, JToggleButton> botonesAlineacion = new LinkedHashMap<>();
    private final JToggleButton botonNegrita;
    private final JToggleButton botonCursiva;
    private final JToggleButton botonSubrayado;
    private final BotonColor colorResaltado;
    /** Evita que al sincronizar los controles con el cursor se vuelva a aplicar el formato. */
    private boolean sincronizando;
    private boolean sincronizacionPendiente;

    /**
     * @param comoUnaEdicion ejecuta una operación de forma que "Deshacer" la
     *                       revierta en un solo paso
     */
    BarraFormato(Consumer<Runnable> comoUnaEdicion) {
        super(new WrapLayout(FlowLayout.LEFT, 0, 2));
        this.comoUnaEdicion = comoUnaEdicion;
        setBorder(BorderFactory.createCompoundBorder(
                Tema.borde(0, 0, 1, 0),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));

        // --- Fuente
        comboFuente.setToolTipText("Fuente");
        comboFuente.setRenderer(new RenderizadorFuente());
        comboFuente.setPreferredSize(new Dimension(150, comboFuente.getPreferredSize().height));
        comboFuente.addActionListener(e -> {
            String fuente = (String) comboFuente.getSelectedItem();
            aplicar(new StyledEditorKit.FontFamilyAction("fuente", fuente), fuente);
        });
        comboTamanio.setToolTipText("Tamaño de fuente");
        comboTamanio.setPreferredSize(new Dimension(62, comboTamanio.getPreferredSize().height));
        comboTamanio.addActionListener(e -> {
            Integer tamanio = (Integer) comboTamanio.getSelectedItem();
            aplicar(new StyledEditorKit.FontSizeAction("tamanio", tamanio), String.valueOf(tamanio));
        });
        comboFuente.setFocusable(false);
        comboTamanio.setFocusable(false);

        botonNegrita = alternador(new StyledEditorKit.BoldAction(), "Negrita", "Negrita.png",
                "Negrita (Ctrl+B)", Acciones.ctrl(KeyEvent.VK_B));
        botonCursiva = alternador(new StyledEditorKit.ItalicAction(), "Cursiva", "Italica.png",
                "Cursiva (Ctrl+I)", Acciones.ctrl(KeyEvent.VK_I));
        botonSubrayado = alternador(new StyledEditorKit.UnderlineAction(), "Subrayado", "Subrayado.png",
                "Subrayado (Ctrl+U)", Acciones.ctrl(KeyEvent.VK_U));
        javax.swing.Icon iconoResaltador = Iconos.adaptable("Resalto.png");
        colorResaltado = new BotonColor("Color de resaltado del texto", Color.YELLOW, COLORES_RESALTADO,
                c -> Iconos.conBarraDeColor(iconoResaltador, c), this::alternarResaltado);
        BotonColor colorTexto = new BotonColor("Color de fuente", new Color(0xC0, 0x00, 0x00), COLORES_TEXTO,
                Iconos::letraConColor, this::aplicarColorTexto);

        add(grupo("Fuente",
                fila(comboFuente, comboTamanio, botonMayusculas()),
                fila(botonNegrita, botonCursiva, botonSubrayado, separadorVertical(), colorResaltado, colorTexto)));

        // --- Párrafo
        ButtonGroup grupoAlineacion = new ButtonGroup();
        JComponent[] alineaciones = new JComponent[ALINEACIONES.size()];
        int i = 0;
        for (Map.Entry<Integer, String> a : ALINEACIONES.entrySet()) {
            int valor = a.getKey();
            JToggleButton boton = new JToggleButton(Iconos.alineacion(valor));
            boton.setToolTipText(a.getValue());
            boton.addActionListener(e -> aplicar(new StyledEditorKit.AlignmentAction(a.getValue(), valor),
                    String.valueOf(valor)));
            estiloBoton(boton);
            grupoAlineacion.add(boton);
            botonesAlineacion.put(valor, boton);
            alineaciones[i++] = boton;
        }
        add(grupo("Párrafo",
                fila(
                        boton("Viñetas", Iconos.vinetas(), e -> alternarLista(Listas.Tipo.VINETAS)),
                        boton("Numeración", Iconos.numeracion(), e -> alternarLista(Listas.Tipo.NUMERADA)),
                        separadorVertical(),
                        boton("Disminuir sangría", Iconos.sangria(false), e -> cambiarSangria(-Listas.SANGRIA)),
                        boton("Aumentar sangría", Iconos.sangria(true), e -> cambiarSangria(Listas.SANGRIA))),
                fila(alineaciones)));

    }

    @Override
    public Color getBackground() {
        return Tema.fondoBarras();
    }

    /**
     * Cambia el editor sobre el que trabaja la cinta (al cambiar de pestaña).
     * También le instala los atajos de negrita, cursiva y subrayado.
     */
    void setEditor(JTextPane nuevo) {
        if (editor != null) {
            editor.removeCaretListener(alMoverCursor);
        }
        editor = nuevo;
        editor.addCaretListener(alMoverCursor);
        atajos.forEach((atajo, accion) -> {
            Object nombre = accion.getValue(Action.NAME);
            editor.getInputMap().put(atajo, nombre);
            editor.getActionMap().put(nombre, accion);
        });
        sincronizarLuego();
    }

    /**
     * Agrega un grupo de botones grandes (ícono arriba y texto abajo), para
     * acciones que vienen de la ventana, como "Imagen" o "Buscar".
     */
    void agregarGrupo(String titulo, Action... acciones) {
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        botones.setOpaque(false);
        for (Action accion : acciones) {
            JButton boton = new JButton(accion);
            boton.setText(boton.getText().replace("...", ""));
            boton.setVerticalTextPosition(SwingConstants.BOTTOM);
            boton.setHorizontalTextPosition(SwingConstants.CENTER);
            estiloBoton(boton);
            boton.setPreferredSize(new Dimension(Math.max(64, boton.getPreferredSize().width), 56));
            botones.add(boton);
        }
        add(grupo(titulo, botones));
    }

    // ---------------------------------------------------------- construcción

    /** Un grupo de la cinta: su contenido arriba y el nombre en gris abajo, con una línea a la derecha. */
    private static JPanel grupo(String titulo, JComponent... filas) {
        JPanel contenido = new JPanel(new GridLayout(filas.length, 1, 0, 2));
        contenido.setOpaque(false);
        for (JComponent f : filas) {
            contenido.add(f);
        }
        JLabel etiqueta = Tema.etiquetaSecundaria(titulo, SwingConstants.CENTER);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.PLAIN, 11f));

        JPanel grupo = new JPanel(new BorderLayout(0, 2));
        grupo.setOpaque(false);
        grupo.setBorder(BorderFactory.createCompoundBorder(
                Tema.borde(0, 0, 0, 1),
                BorderFactory.createEmptyBorder(2, 8, 0, 8)));
        grupo.add(contenido, BorderLayout.CENTER);
        grupo.add(etiqueta, BorderLayout.SOUTH);
        return grupo;
    }

    private static JPanel fila(Component... componentes) {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        fila.setOpaque(false);
        for (Component c : componentes) {
            fila.add(c);
        }
        return fila;
    }

    private static JComponent separadorVertical() {
        return Tema.separadorVertical(20);
    }

    /** Botones planos que se marcan al pasar el mouse y no le quitan el foco al editor. */
    private static void estiloBoton(AbstractButton boton) {
        boton.setFocusable(false);
        boton.putClientProperty("JButton.buttonType", "toolBarButton"); // FlatLaf
        if (!UIManager.getLookAndFeel().getClass().getName().contains("FlatLaf")) {
            boton.setMargin(new java.awt.Insets(3, 4, 3, 4));
        }
    }

    private JButton boton(String ayuda, javax.swing.Icon icono, java.awt.event.ActionListener accion) {
        JButton boton = new JButton(icono);
        boton.setToolTipText(ayuda);
        boton.addActionListener(accion);
        estiloBoton(boton);
        return boton;
    }

    /**
     * Botón que queda presionado mientras el texto del cursor tiene ese
     * estilo; también registra su atajo de teclado en el editor.
     */
    private JToggleButton alternador(Action estilo, String nombre, String icono, String ayuda, KeyStroke atajo) {
        Action accion = Acciones.crear(nombre, icono, null, ayuda, e -> aplicar(estilo, ""));
        JToggleButton boton = new JToggleButton(accion);
        boton.setHideActionText(true);
        estiloBoton(boton);
        atajos.put(atajo, accion);
        return boton;
    }

    /** Botón "Aa" con un menú para pasar el texto a minúsculas, MAYÚSCULAS o Tipo Título. */
    private JButton botonMayusculas() {
        JPopupMenu menu = new JPopupMenu();
        menu.add(Acciones.crear("minúsculas", "minusculas.png", null,
                "Pasa a minúsculas la selección (o todo el texto)", e -> transformar(Transformacion.MINUSCULAS)));
        menu.add(Acciones.crear("MAYÚSCULAS", "mayusculas.png", null,
                "Pasa a MAYÚSCULAS la selección (o todo el texto)", e -> transformar(Transformacion.MAYUSCULAS)));
        menu.add(Acciones.crear("Mayúscula En Cada Palabra", "mayusculaPrimeraLetra.png", null,
                "Pone en mayúscula la primera letra de cada palabra", e -> transformar(Transformacion.TITULO)));
        JButton boton = new JButton("Aa", Iconos.flechaAbajo());
        boton.setHorizontalTextPosition(SwingConstants.LEFT);
        boton.setIconTextGap(3);
        boton.setToolTipText("Cambiar mayúsculas y minúsculas");
        estiloBoton(boton);
        boton.addActionListener(e -> menu.show(boton, 0, boton.getHeight()));
        return boton;
    }

    // -------------------------------------------------------------- acciones

    /**
     * Ejecuta una acción de {@link StyledEditorKit} sobre el editor.
     * <p>
     * Ojo: cuando el evento viene del propio editor, esas acciones toman el
     * valor a aplicar (fuente, tamaño, alineación, color) del texto del evento
     * e ignoran el valor con el que se crearon. Por eso hay que pasarlo en
     * {@code valor}; con un texto vacío, la fuente quedaba en blanco.
     */
    private void aplicar(Action accion, String valor) {
        if (sincronizando || editor == null) {
            return;
        }
        accion.actionPerformed(new ActionEvent(editor, ActionEvent.ACTION_PERFORMED, valor));
        editor.requestFocusInWindow();
        sincronizarLuego();
    }

    private void aplicarColorTexto(Color color) {
        aplicar(new StyledEditorKit.ForegroundAction("color", color),
                String.format("#%06X", color.getRGB() & 0xFFFFFF));
    }

    private void alternarResaltado(Color color) {
        EdicionTexto.alternarResaltado(editor.getStyledDocument(),
                editor.getSelectionStart(), editor.getSelectionEnd(), color);
        editor.requestFocusInWindow();
    }

    private void transformar(Transformacion transformacion) {
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        comoUnaEdicion.accept(() -> EdicionTexto.transformar(editor.getStyledDocument(), inicio, fin, transformacion));
        editor.select(inicio, fin);
        editor.requestFocusInWindow();
    }

    private void alternarLista(Listas.Tipo tipo) {
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        comoUnaEdicion.accept(() -> Listas.alternar(editor.getStyledDocument(), inicio, fin, tipo));
        editor.requestFocusInWindow();
    }

    private void cambiarSangria(float delta) {
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        comoUnaEdicion.accept(() -> Listas.cambiarSangria(editor.getStyledDocument(), inicio, fin, delta));
        editor.requestFocusInWindow();
    }

    // ---------------------------------------------------------- sincronizar

    /**
     * Pide actualizar los controles con el formato del cursor. Se hace al final
     * de la cola de eventos para que el editor ya haya actualizado su estado y
     * para agrupar varios cambios seguidos en una sola actualización.
     */
    void sincronizarLuego() {
        if (sincronizacionPendiente) {
            return;
        }
        sincronizacionPendiente = true;
        SwingUtilities.invokeLater(() -> {
            sincronizacionPendiente = false;
            sincronizar();
        });
    }

    /** Muestra en los controles la fuente, tamaño, estilos y alineación del texto donde está el cursor. */
    private void sincronizar() {
        if (editor == null) {
            return;
        }
        int pos = Math.max(0, editor.getSelectionStart() - (editor.getSelectionStart() == editor.getSelectionEnd() ? 1 : 0));
        AttributeSet caracter = editor.getStyledDocument().getCharacterElement(pos).getAttributes();
        AttributeSet parrafo = editor.getStyledDocument().getParagraphElement(pos).getAttributes();
        // Los atributos de entrada son los que usará el próximo texto escrito y
        // los que consultan las acciones de negrita/cursiva/subrayado.
        AttributeSet entrada = editor.getInputAttributes();
        sincronizando = true;
        try {
            botonNegrita.setSelected(StyleConstants.isBold(entrada));
            botonCursiva.setSelected(StyleConstants.isItalic(entrada));
            botonSubrayado.setSelected(StyleConstants.isUnderline(entrada));
            // Si se eligió fuente o tamaño sin selección, todavía no hay texto con
            // ese formato: se muestra el que se usará al escribir.
            comboFuente.setSelectedItem(entrada.isDefined(StyleConstants.FontFamily)
                    ? StyleConstants.getFontFamily(entrada) : StyleConstants.getFontFamily(caracter));
            comboTamanio.setSelectedItem(entrada.isDefined(StyleConstants.FontSize)
                    ? StyleConstants.getFontSize(entrada) : StyleConstants.getFontSize(caracter));
            JToggleButton alineacion = botonesAlineacion.get(StyleConstants.getAlignment(parrafo));
            if (alineacion != null) {
                alineacion.setSelected(true);
            }
        } finally {
            sincronizando = false;
        }
    }

    /** Muestra cada nombre de fuente escrito con esa misma fuente. */
    private static final class RenderizadorFuente extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> lista, Object valor, int indice,
                                                      boolean seleccionado, boolean conFoco) {
            Component c = super.getListCellRendererComponent(lista, valor, indice, seleccionado, conFoco);
            if (indice >= 0 && valor instanceof String nombre) {
                c.setFont(new Font(nombre, Font.PLAIN, 14));
            }
            return c;
        }
    }
}
