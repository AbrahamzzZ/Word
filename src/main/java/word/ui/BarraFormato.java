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
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JTextPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.AttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledEditorKit;
import word.documento.BordesParrafo;
import word.documento.EdicionTexto;
import word.documento.Espaciado;
import word.documento.Estilo;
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
    private final Map<Estilo, JToggleButton> botonesEstilo = new java.util.EnumMap<>(Estilo.class);
    private final JToggleButton botonNegrita;
    private final JToggleButton botonCursiva;
    private final JToggleButton botonSubrayado;
    private final JToggleButton botonTachado;
    private final JToggleButton botonSubindice;
    private final JToggleButton botonSuperindice;
    private final JToggleButton botonBrocha;
    /** Formato tomado con la brocha, que se aplica al próximo texto que se seleccione. */
    private word.documento.CopiaDeFormato copiaPendiente;
    /** Formato tomado con Ctrl+Shift+C, para pegarlo con Ctrl+Shift+V. */
    private word.documento.CopiaDeFormato formatoGuardado;
    private java.awt.Cursor cursorBrocha;
    private final java.awt.event.MouseAdapter alSoltarConBrocha = new java.awt.event.MouseAdapter() {
        @Override
        public void mouseReleased(java.awt.event.MouseEvent e) {
            SwingUtilities.invokeLater(() -> pegarFormatoConBrocha());
        }
    };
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
        putClientProperty(TablasEnEditor.CONSERVA_CELDA, true); // elegir una letra no cierra la celda que se escribe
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
        botonTachado = alternadorDeLetra("Tachado: traza una línea sobre el texto", Iconos.tachado(),
                StyleConstants.StrikeThrough, null);
        botonSubindice = alternadorDeLetra("Subíndice: letras pequeñas abajo (H₂O)", Iconos.indice(false),
                StyleConstants.Subscript, StyleConstants.Superscript);
        botonSuperindice = alternadorDeLetra("Superíndice: letras pequeñas arriba (x²)", Iconos.indice(true),
                StyleConstants.Superscript, StyleConstants.Subscript);
        botonBrocha = new JToggleButton(Iconos.brocha());
        botonBrocha.setToolTipText("<html>Copiar formato: toma el formato del texto donde está el cursor<br>"
                + "y lo aplica al próximo texto que selecciones con el mouse.<br>"
                + "Con el teclado: Ctrl+Shift+C para copiarlo y Ctrl+Shift+V para aplicarlo.</html>");
        estiloBoton(botonBrocha);
        botonBrocha.addActionListener(e -> {
            if (botonBrocha.isSelected()) {
                empezarCopiaConBrocha();
            } else {
                terminarCopiaConBrocha();
            }
        });
        atajos.put(Acciones.ctrlShift(KeyEvent.VK_C), Acciones.crear("copiar-formato", null, null, null,
                e -> formatoGuardado = tomarFormato()));
        atajos.put(Acciones.ctrlShift(KeyEvent.VK_V), Acciones.crear("pegar-formato", null, null, null,
                e -> pegarFormato(formatoGuardado)));
        javax.swing.Icon iconoResaltador = Iconos.resaltador();
        colorResaltado = new BotonColor("Color de resaltado del texto", Color.YELLOW, COLORES_RESALTADO,
                c -> Iconos.conBarraDeColor(iconoResaltador, c), this::alternarResaltado);
        BotonColor colorTexto = new BotonColor("Color de fuente", new Color(0xC0, 0x00, 0x00), COLORES_TEXTO,
                Iconos::letraConColor, this::aplicarColorTexto);

        add(grupo("Fuente",
                fila(comboFuente, comboTamanio, botonMayusculas(), botonBrocha),
                fila(botonNegrita, botonCursiva, botonSubrayado, botonTachado, botonSubindice, botonSuperindice,
                        separadorVertical(), colorResaltado, colorTexto)));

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
                        boton("Aumentar sangría", Iconos.sangria(true), e -> cambiarSangria(Listas.SANGRIA)),
                        separadorVertical(),
                        botonInterlineado(),
                        botonBordes()),
                fila(alineaciones)));

        // --- Estilos
        ButtonGroup grupoEstilos = new ButtonGroup();
        JToggleButton[] estilos = new JToggleButton[Estilo.values().length];
        int ancho = 0;
        for (Estilo estilo : Estilo.values()) {
            JToggleButton boton = botonEstilo(estilo);
            grupoEstilos.add(boton);
            botonesEstilo.put(estilo, boton);
            estilos[estilo.ordinal()] = boton;
            ancho = Math.max(ancho, boton.getPreferredSize().width);
        }
        for (JToggleButton boton : estilos) {
            boton.setPreferredSize(new Dimension(ancho, boton.getPreferredSize().height));
        }
        JPanel cuadro = new JPanel(new GridLayout(2, 1, 0, 2));
        cuadro.setOpaque(false);
        cuadro.add(fila(estilos[0], estilos[1]));
        cuadro.add(fila(estilos[2], estilos[3]));
        JPanel conExtras = new JPanel(new BorderLayout(4, 0));
        conExtras.setOpaque(false);
        conExtras.add(cuadro, BorderLayout.CENTER);
        conExtras.add(extrasEstilos, BorderLayout.EAST);
        extrasEstilos.setOpaque(false);
        add(grupo("Estilos", conExtras));
    }

    /** Botones del grupo "Estilos" que pone la ventana (numerar títulos, modificar estilos). */
    private final JPanel extrasEstilos = new JPanel(new GridLayout(0, 1, 0, 2));

    /** Agrega un botón chico a la derecha de los estilos. */
    void agregarAEstilos(AbstractButton boton) {
        estiloBoton(boton);
        boton.setHorizontalAlignment(SwingConstants.LEFT);
        extrasEstilos.add(boton);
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
            terminarCopiaConBrocha();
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
    JPanel agregarGrupo(String titulo, Action... acciones) {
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
        JPanel grupo = grupo(titulo, botones);
        add(grupo);
        return grupo;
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
        JPopupMenu menu = Tema.seguir(new JPopupMenu());
        menu.add(Acciones.crear("minúsculas", null, null,
                "Pasa a minúsculas la selección (o todo el texto)", e -> transformar(Transformacion.MINUSCULAS)));
        menu.add(Acciones.crear("MAYÚSCULAS", null, null,
                "Pasa a MAYÚSCULAS la selección (o todo el texto)", e -> transformar(Transformacion.MAYUSCULAS)));
        menu.add(Acciones.crear("Mayúscula En Cada Palabra", null, null,
                "Pone en mayúscula la primera letra de cada palabra", e -> transformar(Transformacion.TITULO)));
        JButton boton = new JButton("Aa", Iconos.flechaAbajo());
        boton.setHorizontalTextPosition(SwingConstants.LEFT);
        boton.setIconTextGap(3);
        boton.setToolTipText("Cambiar mayúsculas y minúsculas");
        estiloBoton(boton);
        boton.addActionListener(e -> menu.show(boton, 0, boton.getHeight()));
        return boton;
    }

    /** Botón de la galería de estilos: el nombre escrito con el aspecto del estilo. */
    private JToggleButton botonEstilo(Estilo estilo) {
        JToggleButton boton = new JToggleButton(estilo.nombre()) {
            @Override
            public Color getForeground() {
                if (!estilo.esTitulo()) {
                    return super.getForeground();
                }
                // En modo oscuro el azul del título se aclara para que se lea.
                return Tema.esOscuro() ? new Color(0x8A, 0xB4, 0xF8) : estilo.color();
            }
        };
        Font base = UIManager.getFont("Button.font");
        float tamanio = switch (estilo) {
            case TITULO_1 -> 14f;
            case TITULO_2 -> 13f;
            default -> 12f;
        };
        boton.setFont(new Font(base == null ? Font.SANS_SERIF : base.getFamily(),
                estilo.negrita() ? Font.BOLD : Font.PLAIN, Math.round(tamanio)));
        boton.setToolTipText(estilo.esTitulo()
                ? "Estilo " + estilo.nombre() + ": convierte el párrafo en un título de nivel " + estilo.nivel()
                : "Estilo Normal: texto común, sin formato de título");
        boton.addActionListener(e -> aplicarEstilo(estilo));
        estiloBoton(boton);
        return boton;
    }

    /** Botón con el menú de interlineado y espacio antes/después del párrafo. */
    private JButton botonInterlineado() {
        JPopupMenu menu = Tema.seguir(new JPopupMenu());
        ButtonGroup grupo = new ButtonGroup();
        Map<Float, JRadioButtonMenuItem> opciones = new LinkedHashMap<>();
        for (float multiplo : Espaciado.INTERLINEADOS) {
            JRadioButtonMenuItem opcion = new JRadioButtonMenuItem(formatoMultiplo(multiplo));
            opcion.addActionListener(e -> enParrafos((doc, inicio, fin) ->
                    Espaciado.setInterlineado(doc, inicio, fin, multiplo)));
            grupo.add(opcion);
            menu.add(opcion);
            opciones.put(multiplo, opcion);
        }
        menu.addSeparator();
        JMenuItem espacioAntes = new JMenuItem();
        JMenuItem espacioDespues = new JMenuItem();
        espacioAntes.addActionListener(e -> {
            boolean tiene = StyleConstants.getSpaceAbove(parrafoActual()) > 0;
            enParrafos((doc, inicio, fin) ->
                    Espaciado.setEspacio(doc, inicio, fin, true, tiene ? 0 : Espaciado.ESPACIO_ANTES));
        });
        espacioDespues.addActionListener(e -> {
            boolean tiene = StyleConstants.getSpaceBelow(parrafoActual()) > 0;
            enParrafos((doc, inicio, fin) ->
                    Espaciado.setEspacio(doc, inicio, fin, false, tiene ? 0 : Espaciado.ESPACIO_DESPUES));
        });
        menu.add(espacioAntes);
        menu.add(espacioDespues);
        // Al abrir el menú se marca el interlineado actual y se ofrece agregar o quitar cada espacio.
        menu.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                AttributeSet parrafo = parrafoActual();
                float actual = Espaciado.interlineado(parrafo);
                grupo.clearSelection();
                opciones.forEach((multiplo, opcion) -> opcion.setSelected(Math.abs(multiplo - actual) < 0.01f));
                espacioAntes.setText(StyleConstants.getSpaceAbove(parrafo) > 0
                        ? "Quitar espacio antes del párrafo" : "Agregar espacio antes del párrafo");
                espacioDespues.setText(StyleConstants.getSpaceBelow(parrafo) > 0
                        ? "Quitar espacio después del párrafo" : "Agregar espacio después del párrafo");
            }

            @Override
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
            }
        });
        JButton boton = new JButton(Iconos.interlineado());
        boton.setToolTipText("Interlineado y espacio entre párrafos");
        estiloBoton(boton);
        boton.addActionListener(e -> menu.show(boton, 0, boton.getHeight()));
        return boton;
    }

    /** Botón con el menú de bordes y sombreado del párrafo, y la línea horizontal. */
    private JButton botonBordes() {
        JPopupMenu menu = Tema.seguir(new JPopupMenu());
        ButtonGroup grupo = new ButtonGroup();
        Map<BordesParrafo.Borde, JRadioButtonMenuItem> opciones = new LinkedHashMap<>();
        String[] nombres = {"Sin borde", "Cuadro alrededor del párrafo", "Línea debajo del párrafo"};
        for (BordesParrafo.Borde borde : BordesParrafo.Borde.values()) {
            JRadioButtonMenuItem opcion = new JRadioButtonMenuItem(nombres[borde.ordinal()]);
            opcion.addActionListener(e -> enParrafos((doc, inicio, fin) ->
                    BordesParrafo.ponerBorde(doc, inicio, fin, borde)));
            grupo.add(opcion);
            menu.add(opcion);
            opciones.put(borde, opcion);
        }
        menu.addSeparator();
        javax.swing.JMenu sombreado = new javax.swing.JMenu("Sombreado");
        Object[][] colores = {
                {"Gris claro", new Color(0xEDEDED)}, {"Azul claro", new Color(0xDDEBF7)},
                {"Verde claro", new Color(0xE2EFDA)}, {"Amarillo claro", new Color(0xFFF2CC)},
                {"Naranja claro", new Color(0xFCE4D6)}};
        for (Object[] c : colores) {
            JMenuItem item = new JMenuItem((String) c[0], Iconos.color((Color) c[1], 14));
            item.addActionListener(e -> enParrafos((doc, inicio, fin) ->
                    BordesParrafo.sombrear(doc, inicio, fin, (Color) c[1])));
            sombreado.add(item);
        }
        JMenuItem otro = new JMenuItem("Más colores...");
        otro.addActionListener(e -> {
            Color elegido = javax.swing.JColorChooser.showDialog(this, "Sombreado del párrafo", Color.WHITE);
            if (elegido != null) {
                enParrafos((doc, inicio, fin) -> BordesParrafo.sombrear(doc, inicio, fin, elegido));
            }
        });
        sombreado.add(otro);
        JMenuItem sinColor = new JMenuItem("Sin sombreado");
        sinColor.addActionListener(e -> enParrafos((doc, inicio, fin) -> BordesParrafo.sombrear(doc, inicio, fin, null)));
        sombreado.add(sinColor);
        menu.add(sombreado);
        menu.addSeparator();
        JMenuItem linea = new JMenuItem("Insertar línea horizontal");
        linea.addActionListener(e -> insertarLineaHorizontal());
        menu.add(linea);
        menu.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                grupo.clearSelection();
                opciones.get(BordesParrafo.borde(parrafoActual())).setSelected(true);
            }

            @Override
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
            }
        });
        JButton boton = new JButton(Iconos.bordesParrafo());
        boton.setToolTipText("Bordes, sombreado y línea horizontal");
        estiloBoton(boton);
        boton.addActionListener(e -> menu.show(boton, 0, boton.getHeight()));
        return boton;
    }

    private void insertarLineaHorizontal() {
        if (editor == null || !editor.isEditable()) {
            return;
        }
        int[] cursor = {-1};
        comoUnaEdicion.accept(() -> {
            try {
                editor.replaceSelection("");
                cursor[0] = BordesParrafo.insertarLinea(editor.getStyledDocument(), editor.getCaretPosition());
            } catch (javax.swing.text.BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
        });
        editor.setCaretPosition(Math.min(cursor[0], editor.getDocument().getLength()));
        editor.requestFocusInWindow();
    }

    /** 1 → "1,0"; 1.15 → "1,15"; 2.5 → "2,5". */
    private static String formatoMultiplo(float multiplo) {
        String texto = String.format(java.util.Locale.ROOT, "%.2f", multiplo).replaceAll("0$", "");
        return texto.replace('.', ',');
    }

    /**
     * Botón que activa o desactiva un formato de letra (tachado, subíndice...).
     *
     * @param excluye formato que se apaga al encender este (subíndice y superíndice no van juntos)
     */
    private JToggleButton alternadorDeLetra(String ayuda, javax.swing.Icon icono, Object clave, Object excluye) {
        JToggleButton boton = new JToggleButton(icono);
        boton.setToolTipText(ayuda);
        estiloBoton(boton);
        boton.addActionListener(e -> {
            if (sincronizando || editor == null) {
                return;
            }
            boolean activar = !Boolean.TRUE.equals(editor.getInputAttributes().getAttribute(clave));
            javax.swing.text.SimpleAttributeSet formato = new javax.swing.text.SimpleAttributeSet();
            formato.addAttribute(clave, activar);
            if (activar && excluye != null) {
                formato.addAttribute(excluye, false);
            }
            aplicar(new AccionDeLetra(formato), "");
        });
        return boton;
    }

    /** Aplica un formato de letra a la selección o, si no hay, a lo que se escriba (como la negrita). */
    private static final class AccionDeLetra extends StyledEditorKit.StyledTextAction {
        private final AttributeSet formato;

        AccionDeLetra(AttributeSet formato) {
            super("formato-de-letra");
            this.formato = formato;
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            javax.swing.JEditorPane destino = getEditor(e);
            if (destino != null) {
                setCharacterAttributes(destino, formato, false);
            }
        }
    }

    // -------------------------------------------------------- copiar formato

    /** Formato del texto seleccionado, o del carácter antes del cursor. */
    private word.documento.CopiaDeFormato tomarFormato() {
        int inicio = editor.getSelectionStart();
        int pos = inicio < editor.getSelectionEnd() ? inicio : Math.max(0, inicio - 1);
        return word.documento.CopiaDeFormato.tomar(editor.getStyledDocument(), pos);
    }

    private void empezarCopiaConBrocha() {
        if (editor == null) {
            botonBrocha.setSelected(false);
            return;
        }
        copiaPendiente = tomarFormato();
        editor.setCursor(cursorBrocha());
        editor.removeMouseListener(alSoltarConBrocha);
        editor.addMouseListener(alSoltarConBrocha);
        editor.requestFocusInWindow();
    }

    private void terminarCopiaConBrocha() {
        copiaPendiente = null;
        botonBrocha.setSelected(false);
        if (editor != null) {
            editor.removeMouseListener(alSoltarConBrocha);
            editor.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.TEXT_CURSOR));
        }
    }

    /** Al soltar el mouse con la brocha activa: aplica el formato a lo seleccionado (o a la palabra del clic). */
    private void pegarFormatoConBrocha() {
        if (copiaPendiente == null) {
            return;
        }
        word.documento.CopiaDeFormato copia = copiaPendiente;
        terminarCopiaConBrocha();
        pegarFormato(copia);
    }

    /** Aplica un formato copiado a la selección o, si no hay, a la palabra donde está el cursor. */
    private void pegarFormato(word.documento.CopiaDeFormato copia) {
        if (copia == null || editor == null) {
            return;
        }
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        if (inicio == fin) {
            try {
                inicio = javax.swing.text.Utilities.getWordStart(editor, inicio);
                fin = javax.swing.text.Utilities.getWordEnd(editor, inicio);
            } catch (javax.swing.text.BadLocationException e) {
                return;
            }
        }
        int desde = inicio;
        int hasta = fin;
        if (hasta > desde) {
            comoUnaEdicion.accept(() -> copia.aplicar(editor.getStyledDocument(), desde, hasta));
        }
        editor.requestFocusInWindow();
        sincronizarLuego();
    }

    /** Cursor con la brocha, para que se note que el próximo clic aplica el formato. */
    private java.awt.Cursor cursorBrocha() {
        if (cursorBrocha == null) {
            java.awt.image.BufferedImage imagen = new java.awt.image.BufferedImage(32, 32,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = imagen.createGraphics();
            // Un borde blanco para que se vea sobre el texto negro.
            g.setColor(Color.WHITE);
            g.fillRect(3, 0, 13, 17);
            new javax.swing.JLabel(Iconos.brocha()).getIcon().paintIcon(null, g, 0, 0);
            g.setColor(Color.BLACK);
            g.drawLine(0, 20, 0, 31); // la "I" del cursor de texto
            g.dispose();
            try {
                cursorBrocha = java.awt.Toolkit.getDefaultToolkit().createCustomCursor(imagen,
                        new java.awt.Point(0, 26), "brocha");
            } catch (RuntimeException e) {
                cursorBrocha = java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR);
            }
        }
        return cursorBrocha;
    }

    // -------------------------------------------------------------- acciones

    /** Una operación sobre los párrafos que toca el rango [inicio, fin]. */
    private interface OperacionParrafos {
        void aplicar(javax.swing.text.StyledDocument doc, int inicio, int fin);
    }

    /** Aplica una operación a los párrafos de la selección (o al del cursor), como una sola edición. */
    private void enParrafos(OperacionParrafos operacion) {
        if (editor == null) {
            return;
        }
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        comoUnaEdicion.accept(() -> operacion.aplicar(editor.getStyledDocument(), inicio, fin));
        editor.requestFocusInWindow();
        sincronizarLuego();
    }

    /** Atributos del párrafo donde está el cursor (o donde empieza la selección). */
    private AttributeSet parrafoActual() {
        return editor.getStyledDocument().getParagraphElement(editor.getSelectionStart()).getAttributes();
    }

    private void aplicarEstilo(Estilo estilo) {
        if (sincronizando || editor == null) {
            return;
        }
        enParrafos(estilo::aplicar);
        // Lo que se escriba a continuación también lleva el estilo.
        editor.getInputAttributes().addAttributes(estilo.formatoDeLetra(editor.getDocument()));
    }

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
        AttributeSet parrafo = parrafoActual(); // el del cursor, aunque esté al comienzo del párrafo
        // Los atributos de entrada son los que usará el próximo texto escrito y
        // los que consultan las acciones de negrita/cursiva/subrayado.
        AttributeSet entrada = editor.getInputAttributes();
        sincronizando = true;
        try {
            botonNegrita.setSelected(StyleConstants.isBold(entrada));
            botonCursiva.setSelected(StyleConstants.isItalic(entrada));
            botonSubrayado.setSelected(StyleConstants.isUnderline(entrada));
            botonTachado.setSelected(StyleConstants.isStrikeThrough(entrada));
            botonSubindice.setSelected(StyleConstants.isSubscript(entrada));
            botonSuperindice.setSelected(StyleConstants.isSuperscript(entrada));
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
            botonesEstilo.get(Estilo.de(parrafo)).setSelected(true);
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
