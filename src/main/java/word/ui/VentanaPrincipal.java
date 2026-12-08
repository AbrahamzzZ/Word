package word.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.print.PrinterException;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.Action;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import java.awt.Color;
import java.awt.Component;
import javax.swing.JTabbedPane;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import word.documento.DisenoPagina;
import word.documento.EdicionTexto;
import word.documento.EncabezadoPie;
import word.documento.Estilo;
import word.documento.Imagenes;
import word.documento.Listas;
import word.documento.SaltoDePagina;
import word.documento.TablaDeContenido;
import word.documento.Vinculos;
import word.io.ArchivosRecientes;
import word.io.Formato;
import word.io.Recuperacion;
import word.io.ServicioArchivos;

/**
 * Ventana del programa: menús, cinta de opciones, barra de estado y una
 * pestaña ({@link PanelDocumento}) por cada documento abierto.
 * <p>
 * Los menús y la cinta siempre actúan sobre la pestaña elegida. Cada
 * minuto se hace una copia de seguridad de los documentos con cambios sin
 * guardar, para poder recuperarlos si el programa se cierra mal.
 */
public final class VentanaPrincipal extends JFrame {

    private static final String NOMBRE_APP = "Word";
    /** Cada cuánto se copian los cambios sin guardar a la carpeta de recuperación. */
    private static final int AUTOGUARDADO_MS = 60_000;
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final JTabbedPane pestanas = new JTabbedPane();
    private final JFileChooser selectorArchivos = Tema.seguir(new JFileChooser());
    private final ArchivosRecientes recientes = ArchivosRecientes.delUsuario();
    private final BarraFormato barraFormato;
    private final BarraEstado barraEstado;
    private final Timer autoguardado = new Timer(AUTOGUARDADO_MS, e -> respaldar());
    /** Puede ser null si no se pudo crear la carpeta de recuperación. */
    private final Recuperacion recuperacion;
    /** Se crean la primera vez que se usan. */
    private DialogoBuscar dialogoBuscar;
    private JFileChooser selectorImagenes;

    private Action accionDeshacer;
    private Action accionRehacer;
    /** Compartidas entre el menú y la cinta de opciones. */
    private Action accionBuscar;
    private Action accionReemplazar;
    private Action accionImagen;
    private Action accionSaltoDePagina;
    private Action accionEncabezadoPie;
    private Action accionVinculo;
    private Action accionTablaDeContenido;
    private Action accionDisenoPagina;
    private Action accionTabla;
    private Action accionSimbolo;
    private Action accionFecha;
    private Action accionNota;
    private DialogoSimbolo dialogoSimbolo;
    /** Grupo "Tabla" de la cinta: solo se ve cuando se trabaja en una tabla. */
    private JPanel grupoTabla;
    /** Grupo "Imagen" de la cinta: solo se ve con una imagen elegida. */
    private JPanel grupoImagen;
    private final PanelNavegacion panelNavegacion = new PanelNavegacion(() -> mostrarNavegacion(false));
    private JCheckBoxMenuItem verNavegacion;
    private JCheckBoxMenuItem verRegla;
    private final javax.swing.JToggleButton numerarTitulos = new javax.swing.JToggleButton("1.1 Numerar títulos");
    private static final java.util.prefs.Preferences PREFERENCIAS =
            java.util.prefs.Preferences.userNodeForPackage(VentanaPrincipal.class);
    private JCheckBoxMenuItem revisarOrtografia;
    /** Cuántas hojas nuevas se crearon, para numerarlas. */
    private int hojasNuevas;

    /** Abre la ventana del programa y ofrece recuperar lo que no se guardó la última vez. */
    public static void abrir() {
        VentanaPrincipal ventana = new VentanaPrincipal();
        ventana.setVisible(true);
        SwingUtilities.invokeLater(ventana::ofrecerRecuperacion);
    }

    private VentanaPrincipal() {
        setIconImages(Iconos.logosDeVentana()); // los diálogos de la ventana lo heredan
        recuperacion = iniciarRecuperacion();

        barraFormato = new BarraFormato(op -> actual().ejecutarComoUnaEdicion(op));
        barraEstado = new BarraEstado(z -> actual().cambiarZoom(z),
                PanelDocumento.ZOOM_MINIMO, PanelDocumento.ZOOM_MAXIMO, PanelDocumento.PASO_ZOOM);

        setJMenuBar(crearMenu());
        Acciones.quitarIconos(getJMenuBar()); // los íconos se usan en la cinta, no en los menús
        barraFormato.agregarGrupo("Insertar", accionTabla, accionImagen, accionVinculo, accionSaltoDePagina,
                accionTablaDeContenido, accionNota, accionSimbolo, accionFecha);
        barraFormato.agregarGrupo("Página", accionDisenoPagina, accionEncabezadoPie);
        barraFormato.agregarGrupo("Edición", accionBuscar, accionReemplazar);
        grupoTabla = barraFormato.agregarGrupo("Tabla", crearAccionesDeTabla());
        grupoTabla.setVisible(false); // aparece cuando el cursor está en una tabla
        grupoImagen = barraFormato.agregarGrupo("Imagen", crearAccionesDeImagen());
        grupoImagen.setVisible(false); // aparece cuando hay una imagen elegida
        numerarTitulos.setToolTipText("Numera los títulos: 1, 1.1, 1.1.1 (también en la tabla de contenido)");
        numerarTitulos.addActionListener(e -> actual().setTitulosNumerados(numerarTitulos.isSelected()));
        barraFormato.agregarAEstilos(numerarTitulos);
        JButton masEstilos = new JButton("Más estilos...");
        masEstilos.setToolTipText("Estilos nuevos del documento, crear un estilo y modificar los estilos");
        masEstilos.addActionListener(e -> menuDeEstilos(masEstilos));
        barraFormato.agregarAEstilos(masEstilos);

        pestanas.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        pestanas.putClientProperty("JTabbedPane.tabHeight", 30);
        pestanas.addChangeListener(e -> pestanaElegida());
        // Clic con la rueda del mouse sobre una pestaña la cierra, como en los navegadores.
        pestanas.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int indice = pestanas.indexAtLocation(e.getX(), e.getY());
                if (indice >= 0 && SwingUtilities.isMiddleMouseButton(e)) {
                    cerrarPestana(panel(indice));
                }
            }
        });

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(barraFormato, BorderLayout.NORTH);
        JPanel centro = new JPanel(new BorderLayout());
        centro.add(pestanas, BorderLayout.CENTER);
        centro.add(panelNavegacion, BorderLayout.WEST);
        panelNavegacion.setVisible(verNavegacion.isSelected());
        getContentPane().add(centro, BorderLayout.CENTER);
        getContentPane().add(barraEstado, BorderLayout.SOUTH);

        nuevaPestana();
        Ortografia.diccionario(); // empieza a cargarlo en segundo plano

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cerrar();
            }
        });
        // Abre maximizada, como Word. Este tamaño (proporcional a la pantalla) es el que
        // toma la ventana si el usuario la restaura con el botón del medio.
        Rectangle pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(560, 460));
        setSize(Math.max(560, Math.min(1280, pantalla.width * 4 / 5)),
                Math.max(460, Math.min(900, pantalla.height * 6 / 7)));
        setLocationRelativeTo(null);
        setExtendedState(MAXIMIZED_BOTH);
        autoguardado.start();
    }

    // ------------------------------------------------------------------ menú

    private JMenuBar crearMenu() {
        JMenuBar barra = new JMenuBar();

        JMenu archivo = new JMenu("Archivo");
        archivo.add(Acciones.crear("Nuevo", null, Acciones.ctrl(KeyEvent.VK_N),
                "Abre una hoja nueva en otra pestaña", e -> nuevaPestana()));
        archivo.add(Acciones.crear("Abrir...", null, Acciones.ctrl(KeyEvent.VK_O),
                "Abre uno o varios archivos .rtf, .docx o .txt", e -> abrir(null)));
        archivo.add(crearMenuRecientes());
        archivo.add(Acciones.crear("Guardar", null, Acciones.ctrl(KeyEvent.VK_S),
                "Guarda los cambios en el archivo actual", e -> guardar(actual())));
        archivo.add(Acciones.crear("Guardar como...", null, Acciones.ctrlShift(KeyEvent.VK_S),
                "Guarda el documento con otro nombre o formato", e -> guardarComo(actual(), null)));
        archivo.add(Acciones.crear("Cerrar pestaña", null, Acciones.ctrl(KeyEvent.VK_W),
                "Cierra el documento actual (también con clic de la rueda sobre la pestaña)",
                e -> cerrarPestana(actual())));
        archivo.addSeparator();
        archivo.add(Acciones.crear("Configurar página...", null, null,
                "Tamaño de la hoja, orientación y márgenes", e -> configurarPagina()));
        archivo.add(Acciones.crear("Vista previa de impresión", null, Acciones.ctrl(KeyEvent.VK_F2),
                "Muestra las hojas como saldrán impresas (Ctrl+F2)", e -> vistaPrevia()));
        archivo.add(Acciones.crear("Imprimir...", null, Acciones.ctrl(KeyEvent.VK_P),
                "Imprime el documento", e -> imprimir(false)));
        archivo.add(Acciones.crear("Exportar a PDF...", null, null,
                "Guarda el documento como PDF usando la impresora PDF del sistema", e -> imprimir(true)));
        archivo.addSeparator();
        archivo.add(Acciones.crear("Renombrar archivo...", null, null,
                "Cambia el nombre de un archivo del disco", e -> renombrarArchivo()));
        archivo.add(Acciones.crear("Limpiar hoja", null, null,
                "Borra todo el contenido (se puede deshacer)", e -> editor().setText("")));
        archivo.addSeparator();
        archivo.add(Acciones.crear("Salir", null, null, null, e -> cerrar()));
        barra.add(archivo);

        accionDeshacer = Acciones.crear("Deshacer", null, Acciones.ctrl(KeyEvent.VK_Z), null,
                e -> actual().deshacer());
        accionRehacer = Acciones.crear("Rehacer", null, Acciones.ctrl(KeyEvent.VK_Y), null,
                e -> actual().rehacer());
        JMenu edicion = new JMenu("Edición");
        edicion.add(accionDeshacer);
        edicion.add(accionRehacer);
        edicion.addSeparator();
        edicion.add(Acciones.configurar(new DefaultEditorKit.CutAction(), "Cortar", Acciones.ctrl(KeyEvent.VK_X), null));
        edicion.add(Acciones.configurar(new DefaultEditorKit.CopyAction(), "Copiar", Acciones.ctrl(KeyEvent.VK_C), null));
        edicion.add(Acciones.configurar(new DefaultEditorKit.PasteAction(), "Pegar", Acciones.ctrl(KeyEvent.VK_V), null));
        edicion.addSeparator();
        accionBuscar = Acciones.crear("Buscar...", "buscarPalabra.png", Acciones.ctrl(KeyEvent.VK_F),
                "Busca y resalta una palabra en el documento (Ctrl+F)", e -> mostrarBuscar(false));
        accionReemplazar = Acciones.crear("Reemplazar...", "reemplazarPalabra.png", Acciones.ctrl(KeyEvent.VK_H),
                "Reemplaza una palabra por otra conservando el formato (Ctrl+H)", e -> mostrarBuscar(true));
        edicion.add(accionBuscar);
        edicion.add(accionReemplazar);
        edicion.add(Acciones.crear("Ir a la página...", null, Acciones.ctrl(KeyEvent.VK_G),
                "Lleva el cursor al comienzo de una hoja (Ctrl+G)", e -> irALaPagina()));
        barra.add(edicion);

        accionImagen = Acciones.crear("Imagen...", null, null,
                "Inserta una imagen (se guarda solo en formato .docx)", e -> insertarImagen());
        accionImagen.putValue(Action.SMALL_ICON, Iconos.imagen()); // solo en la cinta, grupo "Insertar"
        accionSaltoDePagina = Acciones.crear("Salto de página", null, null,
                "Lo que sigue empieza en una hoja nueva (Ctrl+Enter)", e -> insertarSaltoDePagina(actual()));
        accionSaltoDePagina.putValue(Action.SMALL_ICON, Iconos.saltoDePagina());
        accionEncabezadoPie = Acciones.crear("Encabezado y pie", null, null,
                "Texto arriba y abajo de cada hoja, y número de página", e -> editarEncabezadoPie());
        accionEncabezadoPie.putValue(Action.SMALL_ICON, Iconos.encabezadoPie());
        accionVinculo = Acciones.crear("Vínculo", null, null,
                "Convierte el texto en un enlace a una página web o correo (Ctrl+K)", e -> editarVinculo());
        accionVinculo.putValue(Action.SMALL_ICON, Iconos.vinculo());
        accionTablaDeContenido = Acciones.crear("Tabla de contenido", null, null,
                "Lista de los títulos con su número de página (si ya hay una, la actualiza)",
                e -> insertarTablaDeContenido());
        accionTablaDeContenido.putValue(Action.SMALL_ICON, Iconos.tablaDeContenido());
        accionSimbolo = Acciones.crear("Símbolo", null, null, "Inserta símbolos como ©, →, α o ≤",
                e -> mostrarSimbolos());
        accionSimbolo.putValue(Action.SMALL_ICON, Iconos.simbolo());
        accionFecha = Acciones.crear("Fecha y hora", null, null, "Inserta la fecha o la hora de hoy en el formato que elijas",
                e -> insertarFechaYHora());
        accionFecha.putValue(Action.SMALL_ICON, Iconos.fecha());
        accionNota = Acciones.crear("Nota al pie", null, null,
                "Nota numerada abajo de la hoja (Ctrl+Alt+F). Doble clic en el número para cambiarla",
                e -> notaAlPie());
        accionNota.putValue(Action.SMALL_ICON, Iconos.notaAlPie());
        SelectorDeTabla selectorDeTabla = new SelectorDeTabla(this::insertarTabla);
        accionTabla = Acciones.crear("Tabla", null, null, "Inserta una tabla: elige las filas y columnas",
                e -> {
                    if (e.getSource() instanceof Component boton) {
                        selectorDeTabla.show(boton, 0, boton.getHeight());
                    }
                });
        accionTabla.putValue(Action.SMALL_ICON, Iconos.tabla());
        accionDisenoPagina = Acciones.crear("Tamaño y márgenes", null, null,
                "Tamaño de la hoja (carta, A4, oficio...), orientación y márgenes", e -> configurarPagina());
        accionDisenoPagina.putValue(Action.SMALL_ICON, Iconos.disenoPagina());

        JMenu revisar = new JMenu("Revisar");
        revisarOrtografia = new JCheckBoxMenuItem("Revisar ortografía mientras escribe", Ortografia.activada());
        revisarOrtografia.setToolTipText("Subraya en rojo las palabras mal escritas (clic derecho para corregir)");
        revisarOrtografia.addActionListener(e -> {
            Ortografia.setActivada(revisarOrtografia.isSelected());
            for (int i = 0; i < pestanas.getTabCount(); i++) {
                panel(i).corrector().setActivo(revisarOrtografia.isSelected());
            }
        });
        revisar.add(revisarOrtografia);
        JCheckBoxMenuItem autocorregir = new JCheckBoxMenuItem("Autocorrección al escribir",
                AutocorreccionEnEditor.activada());
        autocorregir.setToolTipText("Mayúscula al empezar una oración, comillas “tipográficas”, -- → —, "
                + "(c) → © y listas al escribir \"1. \" o \"- \" (Ctrl+Z deshace cada corrección)");
        autocorregir.addActionListener(e -> AutocorreccionEnEditor.setActivada(autocorregir.isSelected()));
        revisar.add(autocorregir);
        revisar.add(Acciones.crear("Siguiente error de ortografía", null, KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0),
                "Va a la siguiente palabra mal escrita y muestra sugerencias",
                e -> actual().corrector().irAlSiguienteError()));
        barra.add(revisar);

        Action acercar = Acciones.crear("Acercar", null, Acciones.ctrl(KeyEvent.VK_PLUS),
                "Agranda la vista (Ctrl + rueda del mouse)", e -> cambiarZoom(PanelDocumento.PASO_ZOOM));
        Action alejar = Acciones.crear("Alejar", null, Acciones.ctrl(KeyEvent.VK_MINUS),
                "Achica la vista (Ctrl + rueda del mouse)", e -> cambiarZoom(-PanelDocumento.PASO_ZOOM));
        Action zoomNormal = Acciones.crear("Zoom 100%", null, Acciones.ctrl(KeyEvent.VK_0),
                "Vuelve al tamaño normal", e -> actual().cambiarZoom(100));
        // Atajos alternativos: teclado numérico y la tecla "=" de los teclados en inglés.
        atajoExtra(Acciones.ctrl(KeyEvent.VK_ADD), acercar);
        atajoExtra(Acciones.ctrl(KeyEvent.VK_EQUALS), acercar);
        atajoExtra(Acciones.ctrl(KeyEvent.VK_SUBTRACT), alejar);
        atajoExtra(Acciones.ctrl(KeyEvent.VK_NUMPAD0), zoomNormal);
        verNavegacion = new JCheckBoxMenuItem("Panel de navegación", PREFERENCIAS.getBoolean("panelNavegacion", false));
        verNavegacion.setToolTipText("Lista de los títulos al costado, para ir a cada sección");
        verNavegacion.addActionListener(e -> mostrarNavegacion(verNavegacion.isSelected()));
        verRegla = new JCheckBoxMenuItem("Regla", PREFERENCIAS.getBoolean("regla", true));
        verRegla.setToolTipText("Regla en centímetros sobre la hoja, con las sangrías y tabulaciones del párrafo");
        verRegla.addActionListener(e -> {
            PREFERENCIAS.putBoolean("regla", verRegla.isSelected());
            for (int i = 0; i < pestanas.getTabCount(); i++) {
                panel(i).setReglaVisible(verRegla.isSelected());
            }
        });
        JMenu ver = new JMenu("Ver");
        ver.add(acercar);
        ver.add(alejar);
        ver.add(zoomNormal);
        ver.addSeparator();
        ver.add(verRegla);
        JCheckBoxMenuItem modoOscuro = new JCheckBoxMenuItem("Modo oscuro", Tema.esOscuro());
        modoOscuro.setToolTipText(Tema.disponible() ? "Interfaz oscura; la hoja sigue siendo blanca"
                : "Necesita la librería FlatLaf (ejecuta la app con Maven)");
        modoOscuro.setEnabled(Tema.disponible());
        modoOscuro.addActionListener(e -> Tema.cambiar(modoOscuro.isSelected()));
        ver.add(verNavegacion);
        ver.addSeparator();
        ver.add(modoOscuro);
        barra.add(ver);

        JMenu word = new JMenu("Word");
        word.add(Acciones.crear("Importar Word (.docx)...", null, null,
                "Abre un documento de Word", e -> abrir(Formato.DOCX)));
        word.add(Acciones.crear("Exportar a Word (.docx)...", null, null,
                "Guarda una copia del documento en formato Word", e -> exportar(Formato.DOCX)));
        barra.add(word);

        JMenu ayuda = new JMenu("Ayuda");
        ayuda.add(Acciones.crear("Acerca de...", null, null, null, e -> acercaDe()));
        barra.add(ayuda);

        return barra;
    }

    /** Atajo adicional que funciona en toda la ventana, sin aparecer en el menú. */
    private void atajoExtra(KeyStroke atajo, Action accion) {
        Object nombre = accion.getValue(Action.NAME);
        getRootPane().getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).put(atajo, nombre);
        getRootPane().getActionMap().put(nombre, accion);
    }

    /** Submenú con los últimos archivos; se rearma cada vez que se abre. */
    private JMenu crearMenuRecientes() {
        JMenu menu = new JMenu("Abrir reciente");
        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                menu.removeAll();
                List<Path> archivos = recientes.listar();
                if (archivos.isEmpty()) {
                    JMenuItem vacio = new JMenuItem("(No hay archivos recientes)");
                    vacio.setEnabled(false);
                    menu.add(vacio);
                    return;
                }
                for (int i = 0; i < archivos.size(); i++) {
                    Path archivo = archivos.get(i);
                    JMenuItem item = new JMenuItem((i + 1) + "  " + archivo.getFileName());
                    item.setToolTipText(archivo.toString());
                    item.addActionListener(ev -> abrirArchivo(archivo));
                    menu.add(item);
                }
                menu.addSeparator();
                JMenuItem borrar = new JMenuItem("Borrar lista");
                borrar.addActionListener(ev -> recientes.borrarTodo());
                menu.add(borrar);
            }

            @Override
            public void menuDeselected(MenuEvent e) {
            }

            @Override
            public void menuCanceled(MenuEvent e) {
            }
        });
        return menu;
    }

    // -------------------------------------------------------------- pestañas

    private PanelDocumento actual() {
        return (PanelDocumento) pestanas.getSelectedComponent();
    }

    private PanelDocumento panel(int indice) {
        return (PanelDocumento) pestanas.getComponentAt(indice);
    }

    private JTextPane editor() {
        return actual().editor();
    }

    private PanelDocumento nuevaPestana() {
        PanelDocumento panel = new PanelDocumento(++hojasNuevas, this::documentoCambiado);
        JTextPane editor = panel.editor();
        // Ctrl+H borra un carácter por defecto en Swing; se libera para "Reemplazar".
        editor.getInputMap().put(Acciones.ctrl(KeyEvent.VK_H), "none");
        editor.setTransferHandler(new SoltarArchivos(editor.getTransferHandler(), this::abrirArchivo));
        editor.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "salto-con-listas");
        editor.getActionMap().put("salto-con-listas", Acciones.crear("salto-con-listas", null, null, null,
                e -> saltoDeLinea(panel, e)));
        editor.getInputMap().put(Acciones.ctrl(KeyEvent.VK_K), "vinculo");
        editor.getActionMap().put("vinculo", Acciones.crear("vinculo", null, null, null, e -> editarVinculo()));
        editor.getInputMap().put(Acciones.ctrl(KeyEvent.VK_ENTER), "salto-de-pagina");
        editor.getActionMap().put("salto-de-pagina", Acciones.crear("salto-de-pagina", null, null, null,
                e -> insertarSaltoDePagina(panel)));
        // Retroceso al comienzo de una hoja forzada borra el salto entero, no solo un carácter.
        Action borrarAnterior = editor.getActionMap().get(DefaultEditorKit.deletePrevCharAction);
        editor.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "borrar-con-saltos");
        editor.getActionMap().put("borrar-con-saltos", Acciones.crear("borrar-con-saltos", null, null, null,
                e -> borrarAnterior(panel, borrarAnterior, e)));
        panel.corrector().setActivo(revisarOrtografia.isSelected());
        panel.setReglaVisible(verRegla.isSelected());
        // Mientras se escribe en una celda, la cinta da formato a esa celda.
        editor.addPropertyChangeListener(TablasEnEditor.CELDA_ACTIVA, ev -> {
            if (panel == actual()) {
                barraFormato.setEditor(editorDeFormato(panel));
                actualizarGrupoTabla();
            }
        });
        editor.addPropertyChangeListener(VistaFila.SELECCION, ev -> actualizarGrupoTabla());
        editor.addCaretListener(ev -> actualizarGrupoTabla());
        editor.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_F, java.awt.event.InputEvent.CTRL_DOWN_MASK
                | java.awt.event.InputEvent.ALT_DOWN_MASK), "nota-al-pie");
        editor.getActionMap().put("nota-al-pie", Acciones.crear("nota-al-pie", null, null, null, e -> notaAlPie()));
        editor.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int nota = e.getClickCount() == 2 ? VinculosEnEditor.notaEn(editor, e.getPoint()) : -1;
                if (nota >= 0) {
                    SwingUtilities.invokeLater(() -> editarNota(panel, nota));
                }
            }
        });
        panel.tablas().setMenu(() -> menuDeTabla(panel));

        pestanas.addTab(panel.nombre(), panel);
        int indice = pestanas.getTabCount() - 1;
        pestanas.setTabComponentAt(indice, new TituloPestana(panel));
        pestanas.setSelectedIndex(indice);
        editor.requestFocusInWindow();
        return panel;
    }

    /** Muestra en la ventana el estado de la pestaña elegida. */
    private void pestanaElegida() {
        PanelDocumento panel = actual();
        if (panel == null) {
            return;
        }
        barraFormato.setEditor(editorDeFormato(panel));
        actualizarGrupoTabla();
        panelNavegacion.setEditor(panel.editor());
        barraEstado.setEditor(panel.editor());
        if (dialogoBuscar != null) {
            dialogoBuscar.setEditor(panel.editor());
        }
        documentoCambiado(panel);
        SwingUtilities.invokeLater(() -> panel.editor().requestFocusInWindow());
    }

    /** Un documento cambió (texto, formato, archivo, zoom o estado de guardado). */
    private void documentoCambiado(PanelDocumento panel) {
        int indice = pestanas.indexOfComponent(panel);
        if (indice < 0) {
            return; // todavía no está en una pestaña
        }
        if (pestanas.getTabComponentAt(indice) instanceof TituloPestana titulo) {
            titulo.actualizar();
        }
        pestanas.setToolTipTextAt(indice, panel.archivo() == null ? "Documento sin guardar" : panel.archivo().toString());
        if (panel != actual()) {
            return;
        }
        setTitle((panel.modificado() ? "*" : "") + panel.nombre() + " - " + NOMBRE_APP);
        accionDeshacer.setEnabled(panel.puedeDeshacer());
        accionRehacer.setEnabled(panel.puedeRehacer());
        barraEstado.setZoom(panel.zoom());
        barraEstado.programarActualizacion();
        barraFormato.sincronizarLuego();
        numerarTitulos.setSelected(word.documento.NumeracionTitulos.activa(panel.documento()));
    }

    /**
     * Cierra una pestaña, preguntando antes si hay cambios sin guardar. Si
     * era la última, deja una hoja en blanco.
     *
     * @return {@code false} si el usuario canceló
     */
    private boolean cerrarPestana(PanelDocumento panel) {
        pestanas.setSelectedComponent(panel);
        if (!confirmarDescartarCambios(panel)) {
            return false;
        }
        descartarRespaldo(panel);
        if (pestanas.getTabCount() == 1) {
            nuevaPestana();
        }
        pestanas.remove(panel);
        return true;
    }

    // --------------------------------------------------------------- archivos

    /** @param formato formato a preseleccionar en el diálogo, o {@code null} para mostrar todos */
    private void abrir(Formato formato) {
        configurarSelector("Abrir", formato, actual());
        selectorArchivos.setMultiSelectionEnabled(true);
        try {
            if (selectorArchivos.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            for (File archivo : selectorArchivos.getSelectedFiles()) {
                abrirArchivo(archivo.toPath());
            }
        } finally {
            selectorArchivos.setMultiSelectionEnabled(false);
        }
    }

    /**
     * Abre un archivo en una pestaña nueva (o en la hoja en blanco actual).
     * Si ya estaba abierto, solo cambia a su pestaña.
     */
    private void abrirArchivo(Path archivo) {
        Path ruta = archivo.toAbsolutePath().normalize();
        for (int i = 0; i < pestanas.getTabCount(); i++) {
            if (ruta.equals(panel(i).archivo())) {
                pestanas.setSelectedIndex(i);
                return;
            }
        }
        try {
            var doc = ServicioArchivos.abrir(ruta);
            PanelDocumento panel = actual().estaSinUsar() ? actual() : nuevaPestana();
            panel.setDocumento(doc, ruta);
            recientes.agregar(ruta);
        } catch (NoSuchFileException e) {
            recientes.quitar(ruta);
            mostrarError("El archivo " + ruta.getFileName() + " ya no existe", e);
        } catch (IOException | RuntimeException e) {
            mostrarError("No se pudo abrir " + ruta.getFileName(), e);
        }
    }

    /** @return {@code true} si el documento quedó guardado */
    private boolean guardar(PanelDocumento panel) {
        if (panel.archivo() == null) {
            return guardarComo(panel, null);
        }
        if (escribir(panel, panel.archivo())) {
            panel.guardadoComo(panel.archivo());
            descartarRespaldo(panel);
            recientes.agregar(panel.archivo());
            return true;
        }
        return false;
    }

    private boolean guardarComo(PanelDocumento panel, Formato formato) {
        Path destino = elegirDestino(panel, "Guardar como", formato);
        if (destino == null || !escribir(panel, destino)) {
            return false;
        }
        panel.guardadoComo(destino);
        descartarRespaldo(panel);
        recientes.agregar(destino);
        return true;
    }

    /** Guarda una copia sin cambiar el archivo del documento. */
    private void exportar(Formato formato) {
        PanelDocumento panel = actual();
        Path destino = elegirDestino(panel, "Exportar", formato);
        if (destino != null && escribir(panel, destino)) {
            JOptionPane.showMessageDialog(this, "Se exportó el documento a " + destino.getFileName() + ".",
                    "Exportar", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private boolean escribir(PanelDocumento panel, Path destino) {
        panel.tablas().guardarPendiente(); // lo último que se escribió en una celda
        List<String> perdidas = Formato.de(destino) == Formato.DOCX
                ? List.of() : new ArrayList<>(EdicionTexto.perdidasFueraDeDocx(panel.documento()));
        if (Formato.de(destino) == Formato.TXT) {
            perdidas.remove("los saltos de página"); // el .txt los guarda como un carácter de salto de página
        }
        if (!perdidas.isEmpty()) {
            int respuesta = JOptionPane.showConfirmDialog(this,
                    "Este documento tiene " + enumerar(perdidas) + ",\n"
                            + "que solo se guardan en formato Word (.docx).\n"
                            + "Si guardas como " + destino.getFileName() + " se perderán.\n\n¿Guardar de todos modos?",
                    "Guardar", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (respuesta != JOptionPane.YES_OPTION) {
                return false;
            }
        }
        try {
            ServicioArchivos.guardar(panel.documento(), destino);
            return true;
        } catch (IOException | RuntimeException e) {
            mostrarError("No se pudo guardar " + destino.getFileName(), e);
            return false;
        }
    }

    /** ["a", "b", "c"] → "a, b y c". */
    private static String enumerar(List<String> elementos) {
        if (elementos.size() == 1) {
            return elementos.get(0);
        }
        return String.join(", ", elementos.subList(0, elementos.size() - 1)) + " y " + elementos.get(elementos.size() - 1);
    }

    /** Pide al usuario un archivo de destino, añadiendo la extensión y confirmando si se sobrescribe. */
    private Path elegirDestino(PanelDocumento panel, String titulo, Formato formato) {
        if (formato == null) {
            // Si hay imágenes, saltos de página, etc. se sugiere .docx, el único formato que los guarda.
            formato = EdicionTexto.perdidasFueraDeDocx(panel.documento()).isEmpty() ? Formato.RTF : Formato.DOCX;
        }
        configurarSelector(titulo, formato, panel);
        if (selectorArchivos.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        Path destino = selectorArchivos.getSelectedFile().toPath().toAbsolutePath().normalize();
        if (selectorArchivos.getFileFilter() instanceof FiltroFormato filtro) {
            destino = filtro.formato.conExtension(destino);
        }
        if (Files.exists(destino)) {
            int respuesta = JOptionPane.showConfirmDialog(this,
                    destino.getFileName() + " ya existe. ¿Desea reemplazarlo?", titulo,
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (respuesta != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        if (!Formato.de(destino).conservaFormato()) {
            JOptionPane.showMessageDialog(this, "Los archivos .txt no guardan el formato (negrita, colores, etc.).",
                    titulo, JOptionPane.INFORMATION_MESSAGE);
        }
        return destino;
    }

    private void configurarSelector(String titulo, Formato preseleccionado, PanelDocumento panel) {
        selectorArchivos.setDialogTitle(titulo);
        selectorArchivos.resetChoosableFileFilters();
        selectorArchivos.setAcceptAllFileFilterUsed(preseleccionado == null);
        for (Formato f : Formato.values()) {
            FiltroFormato filtro = new FiltroFormato(f);
            selectorArchivos.addChoosableFileFilter(filtro);
            if (f == preseleccionado) {
                selectorArchivos.setFileFilter(filtro);
            }
        }
        if (preseleccionado == null) {
            selectorArchivos.setFileFilter(selectorArchivos.getAcceptAllFileFilter());
        }
        selectorArchivos.setSelectedFile(panel == null || panel.archivo() == null ? null : panel.archivo().toFile());
    }

    private void renombrarArchivo() {
        configurarSelector("Renombrar archivo", null, actual());
        if (selectorArchivos.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path origen = selectorArchivos.getSelectedFile().toPath().toAbsolutePath().normalize();
        String nuevoNombre = (String) JOptionPane.showInputDialog(this, "Nuevo nombre:", "Renombrar archivo",
                JOptionPane.QUESTION_MESSAGE, null, null, origen.getFileName().toString());
        if (nuevoNombre == null || nuevoNombre.isBlank()) {
            return;
        }
        try {
            Path destino = Files.move(origen, origen.resolveSibling(nuevoNombre.trim()));
            for (int i = 0; i < pestanas.getTabCount(); i++) {
                if (origen.equals(panel(i).archivo())) {
                    panel(i).renombrado(destino);
                }
            }
            JOptionPane.showMessageDialog(this, "Archivo renombrado a " + destino.getFileName() + ".");
        } catch (FileAlreadyExistsException e) {
            JOptionPane.showMessageDialog(this, "Ya existe un archivo llamado " + nuevoNombre + ".",
                    "Renombrar archivo", JOptionPane.WARNING_MESSAGE);
        } catch (IOException | RuntimeException e) {
            mostrarError("No se pudo renombrar el archivo", e);
        }
    }

    /**
     * Si el documento tiene cambios sin guardar, pregunta si guardarlos.
     *
     * @return {@code true} si se puede continuar (se guardó o se descartaron los cambios)
     */
    private boolean confirmarDescartarCambios(PanelDocumento panel) {
        if (!panel.modificado()) {
            return true;
        }
        int respuesta = JOptionPane.showConfirmDialog(this, "¿Desea guardar los cambios de " + panel.nombre() + "?",
                NOMBRE_APP, JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        return switch (respuesta) {
            case JOptionPane.YES_OPTION -> guardar(panel);
            case JOptionPane.NO_OPTION -> true;
            default -> false;
        };
    }

    /** Cierra el programa, preguntando por cada documento con cambios sin guardar. */
    private void cerrar() {
        for (int i = 0; i < pestanas.getTabCount(); i++) {
            PanelDocumento panel = panel(i);
            if (panel.modificado()) {
                pestanas.setSelectedIndex(i);
                if (!confirmarDescartarCambios(panel)) {
                    return;
                }
            }
        }
        autoguardado.stop();
        if (recuperacion != null) {
            try {
                recuperacion.close();
            } catch (IOException e) {
                System.err.println("No se pudo borrar la carpeta de recuperación: " + e.getMessage());
            }
        }
        dispose();
    }

    // ------------------------------------------------------------ recuperación

    private static Recuperacion iniciarRecuperacion() {
        try {
            return Recuperacion.iniciar(Recuperacion.carpetaDeDatos().resolve("recuperacion"));
        } catch (IOException | RuntimeException e) {
            System.err.println("Autoguardado desactivado: " + e.getMessage());
            return null;
        }
    }

    /** Copia a la carpeta de recuperación los documentos con cambios nuevos sin guardar. */
    private void respaldar() {
        if (recuperacion == null) {
            return;
        }
        for (int i = 0; i < pestanas.getTabCount(); i++) {
            PanelDocumento panel = panel(i);
            if (panel.modificado() && panel.tomarCambiosSinRespaldo()) {
                try {
                    recuperacion.guardar(panel.id, panel.documento(), panel.archivo(), panel.nombre());
                } catch (IOException | RuntimeException e) {
                    System.err.println("No se pudo hacer la copia de " + panel.nombre() + ": " + e.getMessage());
                }
            }
        }
    }

    private void descartarRespaldo(PanelDocumento panel) {
        if (recuperacion != null) {
            try {
                recuperacion.descartar(panel.id);
            } catch (IOException e) {
                System.err.println("No se pudo borrar la copia de " + panel.nombre() + ": " + e.getMessage());
            }
        }
    }

    /** Si la última vez el programa se cerró mal, ofrece abrir lo que no se había guardado. */
    private void ofrecerRecuperacion() {
        if (recuperacion == null) {
            return;
        }
        List<Recuperacion.Pendiente> pendientes;
        try {
            pendientes = recuperacion.pendientes();
        } catch (IOException e) {
            System.err.println("No se pudo revisar la carpeta de recuperación: " + e.getMessage());
            return;
        }
        if (pendientes.isEmpty()) {
            descartarCopiasAnteriores(); // carpetas vacías de sesiones que terminaron sin cambios
            return;
        }
        StringBuilder lista = new StringBuilder();
        for (Recuperacion.Pendiente p : pendientes) {
            lista.append("\n   • ").append(p.nombre()).append("  (").append(FORMATO_FECHA.format(p.fecha())).append(")");
        }
        String[] opciones = {"Recuperar", "Descartar", "Ahora no"};
        int opcion = JOptionPane.showOptionDialog(this,
                "La última vez el programa se cerró sin guardar "
                        + (pendientes.size() == 1 ? "este documento:" : "estos documentos:") + lista
                        + (pendientes.size() == 1 ? "\n\n¿Quieres recuperarlo?" : "\n\n¿Quieres recuperarlos?"),
                "Recuperar documentos", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, opciones, opciones[0]);
        if (opcion == 0) {
            List<String> fallidos = new ArrayList<>();
            for (Recuperacion.Pendiente p : pendientes) {
                try {
                    var doc = ServicioArchivos.abrir(p.copia());
                    PanelDocumento panel = actual().estaSinUsar() ? actual() : nuevaPestana();
                    panel.setDocumento(doc, p.original());
                    panel.marcarModificado(true);
                } catch (IOException | RuntimeException e) {
                    fallidos.add(p.nombre());
                }
            }
            respaldar(); // ahora sus copias son de esta sesión
            if (!fallidos.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No se pudieron recuperar: " + String.join(", ", fallidos),
                        "Recuperar documentos", JOptionPane.WARNING_MESSAGE);
                return; // se dejan sus copias por si se pueden abrir a mano
            }
        }
        if (opcion == 0 || opcion == 1) {
            descartarCopiasAnteriores();
        }
    }

    private void descartarCopiasAnteriores() {
        try {
            recuperacion.descartarPendientes();
        } catch (IOException e) {
            System.err.println("No se pudieron borrar las copias anteriores: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- edición

    private void cambiarZoom(int diferencia) {
        actual().cambiarZoom(actual().zoom() + diferencia);
    }

    /** Imprime (o exporta a PDF) las mismas hojas que se ven en pantalla, sin importar el zoom. */
    /** Pregunta un número de hoja y lleva el cursor a su comienzo. */
    private void irALaPagina() {
        JTextPane editor = editor();
        actual().tablas().cerrar(false);
        int[] actualYTotal = Paginacion.paginaYTotal(editor, caretY(editor));
        int total = Math.max(1, actualYTotal[1]);
        javax.swing.JSpinner numero = new javax.swing.JSpinner(
                new javax.swing.SpinnerNumberModel(Math.min(actualYTotal[0], total), 1, total, 1));
        JPanel campos = new JPanel(new BorderLayout(8, 0));
        campos.add(new javax.swing.JLabel("Número de página (1 a " + total + "):"), BorderLayout.WEST);
        campos.add(numero, BorderLayout.CENTER);
        SwingUtilities.invokeLater(() -> ((javax.swing.JSpinner.DefaultEditor) numero.getEditor()).getTextField()
                .selectAll());
        int respuesta = JOptionPane.showConfirmDialog(this, campos, "Ir a la página",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta == JOptionPane.OK_OPTION) {
            irALaPagina(editor, (Integer) numero.getValue());
        }
    }

    private static int caretY(JTextPane editor) {
        try {
            java.awt.geom.Rectangle2D lugar = editor.modelToView2D(editor.getCaretPosition());
            return lugar == null ? 0 : (int) lugar.getY();
        } catch (BadLocationException e) {
            return 0;
        }
    }

    /** Pone el cursor en la primera línea de la hoja {@code pagina} (desde 1) y la muestra arriba. */
    static void irALaPagina(JTextPane editor, int pagina) {
        if (!(editor.getClientProperty(Paginacion.CLAVE) instanceof Paginacion paginacion)) {
            return;
        }
        java.awt.Insets margenes = editor.getInsets();
        int y = margenes.top + (pagina - 1) * paginacion.paso();
        int posicion = editor.viewToModel2D(new java.awt.Point(margenes.left + 1, y + 2));
        editor.setCaretPosition(Math.max(0, Math.min(posicion, editor.getDocument().getLength())));
        // La hoja entera arriba de la vista (con su margen superior).
        java.awt.Rectangle visible = editor.getVisibleRect();
        editor.scrollRectToVisible(new java.awt.Rectangle(0, Math.max(0, y - margenes.top - 8), 1,
                Math.max(1, visible.height)));
        editor.requestFocusInWindow();
    }

    private void vistaPrevia() {
        PanelDocumento panel = actual();
        panel.tablas().cerrar(false); // lo escrito en una celda abierta también se ve
        try {
            VistaPrevia.mostrar(this, panel.documento(), panel.editor().getFont(), panel.nombre(),
                    () -> imprimir(false), () -> imprimir(true));
        } catch (RuntimeException e) {
            mostrarError("No se pudo mostrar la vista previa", e);
        }
    }

    private void imprimir(boolean comoPdf) {
        PanelDocumento panel = actual();
        panel.tablas().guardarPendiente();
        try {
            if (comoPdf) {
                Impresion.exportarPdf(panel.documento(), panel.editor().getFont(), panel.nombre(), this);
            } else {
                Impresion.imprimir(panel.documento(), panel.editor().getFont(), panel.nombre());
            }
        } catch (PrinterException | RuntimeException e) {
            mostrarError(comoPdf ? "No se pudo exportar a PDF" : "No se pudo imprimir", e);
        }
    }

    /** Ctrl+Enter: lo que sigue al cursor pasa a la hoja siguiente. */
    private void insertarSaltoDePagina(PanelDocumento panel) {
        JTextPane editor = panel.editor();
        if (!editor.isEditable()) {
            return;
        }
        int[] cursor = {-1};
        panel.ejecutarComoUnaEdicion(() -> {
            try {
                editor.replaceSelection("");
                cursor[0] = SaltoDePagina.insertar(editor.getStyledDocument(), editor.getCaretPosition());
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
        editor.setCaretPosition(Math.min(cursor[0], editor.getDocument().getLength()));
        editor.requestFocusInWindow();
    }

    /** Retroceso: si el cursor está justo después de un salto de página, lo borra; si no, borra como siempre. */
    private void borrarAnterior(PanelDocumento panel, Action borrarNormal, ActionEvent e) {
        JTextPane editor = panel.editor();
        if (editor.isEditable() && editor.getSelectionStart() == editor.getSelectionEnd()) {
            boolean[] borrado = {false};
            panel.ejecutarComoUnaEdicion(() -> {
                try {
                    borrado[0] = SaltoDePagina.borrarAnterior(editor.getDocument(), editor.getCaretPosition());
                } catch (BadLocationException ex) {
                    throw new IllegalStateException(ex);
                }
            });
            if (borrado[0]) {
                return;
            }
        }
        borrarNormal.actionPerformed(e);
    }

    /** Diálogo para escribir el encabezado y el pie, y elegir el número de página. */
    private void editarEncabezadoPie() {
        PanelDocumento panel = actual();
        EncabezadoPie actual = EncabezadoPie.de(panel.documento());
        javax.swing.JTextField encabezado = new javax.swing.JTextField(actual.encabezado(), 34);
        javax.swing.JTextField pie = new javax.swing.JTextField(actual.pie(), 34);
        javax.swing.JComboBox<EncabezadoPie.Numeracion> numeracion =
                new javax.swing.JComboBox<>(EncabezadoPie.Numeracion.values());
        numeracion.setSelectedItem(actual.numeracion());

        JPanel formulario = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        formulario.add(new JLabel("Encabezado (arriba de cada hoja):"));
        formulario.add(encabezado);
        formulario.add(new JLabel("Pie de página (abajo de cada hoja):"));
        formulario.add(pie);
        formulario.add(new JLabel("Número de página (en el pie):"));
        formulario.add(numeracion);
        JLabel nota = Tema.etiquetaSecundaria(
                "Si el pie tiene texto y número, el texto va a la izquierda y el número a la derecha.",
                JLabel.LEFT);
        formulario.add(nota);

        // Primera hoja (portada) y hojas pares con otros textos, como en Word.
        javax.swing.JCheckBox primeraDistinta = new javax.swing.JCheckBox(
                "Primera página diferente (sin número de página)", actual.primera() != null);
        javax.swing.JTextField encabezadoPrimera = new javax.swing.JTextField(
                actual.primera() == null ? "" : actual.primera().encabezado(), 34);
        javax.swing.JTextField piePrimera = new javax.swing.JTextField(
                actual.primera() == null ? "" : actual.primera().pie(), 34);
        javax.swing.JCheckBox paresDistintas = new javax.swing.JCheckBox(
                "Páginas pares diferentes (las impares usan los textos de arriba)", actual.pares() != null);
        javax.swing.JTextField encabezadoPares = new javax.swing.JTextField(
                actual.pares() == null ? "" : actual.pares().encabezado(), 34);
        javax.swing.JTextField piePares = new javax.swing.JTextField(
                actual.pares() == null ? "" : actual.pares().pie(), 34);
        formulario.add(new javax.swing.JSeparator());
        formulario.add(primeraDistinta);
        formulario.add(campoConEtiqueta("Encabezado:", encabezadoPrimera));
        formulario.add(campoConEtiqueta("Pie:", piePrimera));
        formulario.add(paresDistintas);
        formulario.add(campoConEtiqueta("Encabezado:", encabezadoPares));
        formulario.add(campoConEtiqueta("Pie:", piePares));
        Runnable habilitar = () -> {
            encabezadoPrimera.setEnabled(primeraDistinta.isSelected());
            piePrimera.setEnabled(primeraDistinta.isSelected());
            encabezadoPares.setEnabled(paresDistintas.isSelected());
            piePares.setEnabled(paresDistintas.isSelected());
        };
        primeraDistinta.addActionListener(e -> habilitar.run());
        paresDistintas.addActionListener(e -> habilitar.run());
        habilitar.run();

        int respuesta = JOptionPane.showConfirmDialog(this, formulario, "Encabezado y pie de página",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta == JOptionPane.OK_OPTION) {
            panel.setEncabezadoPie(new EncabezadoPie(encabezado.getText(), pie.getText(),
                    (EncabezadoPie.Numeracion) numeracion.getSelectedItem(),
                    primeraDistinta.isSelected()
                            ? new EncabezadoPie.Textos(encabezadoPrimera.getText(), piePrimera.getText()) : null,
                    paresDistintas.isSelected()
                            ? new EncabezadoPie.Textos(encabezadoPares.getText(), piePares.getText()) : null));
        }
        panel.editor().requestFocusInWindow();
    }

    /** Un campo de texto con su etiqueta a la izquierda, sangrado bajo una casilla. */
    private static JPanel campoConEtiqueta(String etiqueta, javax.swing.JTextField campo) {
        JPanel fila = new JPanel(new java.awt.BorderLayout(6, 0));
        fila.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 24, 0, 0));
        JLabel texto = new JLabel(etiqueta);
        texto.setPreferredSize(new java.awt.Dimension(76, texto.getPreferredSize().height));
        fila.add(texto, java.awt.BorderLayout.WEST);
        fila.add(campo, java.awt.BorderLayout.CENTER);
        return fila;
    }

    /** Muestra u oculta el panel de navegación y recuerda la elección. */
    private void mostrarNavegacion(boolean mostrar) {
        verNavegacion.setSelected(mostrar);
        PREFERENCIAS.putBoolean("panelNavegacion", mostrar);
        panelNavegacion.setVisible(mostrar);
        if (mostrar) {
            panelNavegacion.actualizar();
        }
        panelNavegacion.getParent().revalidate();
        panelNavegacion.getParent().repaint();
    }

    /**
     * Ctrl+K: convierte la selección en un vínculo, o cambia (o quita) el
     * vínculo donde está el cursor.
     */
    private void editarVinculo() {
        PanelDocumento panel = actual();
        JTextPane editor = panel.editor();
        if (!editor.isEditable()) {
            return;
        }
        javax.swing.text.StyledDocument doc = editor.getStyledDocument();
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        int[] existente = inicio < doc.getLength() ? Vinculos.rango(doc, inicio) : null;
        if (existente == null && inicio == fin && inicio > 0) {
            existente = Vinculos.rango(doc, inicio - 1); // cursor justo al final del vínculo
        }
        if (existente != null && existente[0] <= fin && existente[1] >= inicio) {
            inicio = Math.min(inicio, existente[0]);
            fin = Math.max(fin, existente[1]);
        } else {
            existente = null;
        }
        String textoActual;
        try {
            textoActual = doc.getText(inicio, fin - inicio);
        } catch (BadLocationException e) {
            return;
        }
        boolean conImagenes = textoActual.indexOf('\n') >= 0 || hayImagen(doc, inicio, fin);
        javax.swing.JTextField texto = new javax.swing.JTextField(textoActual, 34);
        texto.setEnabled(!conImagenes); // un texto con varios párrafos o imágenes no se reescribe
        javax.swing.JTextField direccion = new javax.swing.JTextField(
                existente != null ? Vinculos.en(doc, existente[0]) : "", 34);
        JPanel formulario = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        formulario.add(new JLabel("Texto que se muestra:"));
        formulario.add(texto);
        formulario.add(new JLabel("Dirección (página web o correo):"));
        formulario.add(direccion);
        formulario.add(Tema.etiquetaSecundaria("Por ejemplo: www.ejemplo.com o alguien@correo.com", JLabel.LEFT));
        direccion.addAncestorListener(new javax.swing.event.AncestorListener() {
            @Override
            public void ancestorAdded(javax.swing.event.AncestorEvent e) {
                direccion.requestFocusInWindow();
            }

            @Override
            public void ancestorRemoved(javax.swing.event.AncestorEvent e) {
            }

            @Override
            public void ancestorMoved(javax.swing.event.AncestorEvent e) {
            }
        });

        Object[] opciones = existente != null
                ? new Object[] {"Aceptar", "Quitar vínculo", "Cancelar"}
                : new Object[] {"Aceptar", "Cancelar"};
        int respuesta = JOptionPane.showOptionDialog(this, formulario,
                existente != null ? "Editar vínculo" : "Insertar vínculo",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
        int desde = inicio;
        int hasta = fin;
        if (existente != null && respuesta == 1) {
            panel.ejecutarComoUnaEdicion(() -> Vinculos.quitar(doc, desde, hasta));
        } else if (respuesta == 0) {
            String url = Vinculos.normalizar(direccion.getText());
            if (url.isEmpty()) {
                editor.requestFocusInWindow();
                return;
            }
            String mostrar = texto.getText().isEmpty() ? direccion.getText().strip() : texto.getText();
            boolean reescribir = !conImagenes && !mostrar.equals(textoActual);
            int[] finNuevo = {hasta};
            panel.ejecutarComoUnaEdicion(() -> {
                try {
                    int hastaReal = hasta;
                    if (reescribir) {
                        // El texto nuevo toma el formato del comienzo del texto anterior.
                        int muestra = desde < hasta ? desde : Math.max(0, desde - 1);
                        javax.swing.text.SimpleAttributeSet letra = new javax.swing.text.SimpleAttributeSet(
                                doc.getCharacterElement(muestra).getAttributes());
                        letra.removeAttribute(Vinculos.ATRIBUTO);
                        letra.removeAttribute(javax.swing.text.StyleConstants.Underline);
                        letra.removeAttribute(javax.swing.text.StyleConstants.Foreground);
                        letra.removeAttribute(javax.swing.text.AbstractDocument.ElementNameAttribute);
                        doc.remove(desde, hasta - desde);
                        doc.insertString(desde, mostrar, letra);
                        hastaReal = desde + mostrar.length();
                    }
                    Vinculos.aplicar(doc, desde, hastaReal, url);
                    finNuevo[0] = hastaReal;
                } catch (BadLocationException e) {
                    throw new IllegalStateException(e);
                }
            });
            editor.setCaretPosition(Math.min(finNuevo[0], doc.getLength()));
        }
        editor.requestFocusInWindow();
    }

    private static boolean hayImagen(javax.swing.text.StyledDocument doc, int inicio, int fin) {
        for (int i = inicio; i < fin; i++) {
            if (javax.swing.text.StyleConstants.getIcon(doc.getCharacterElement(i).getAttributes()) != null) {
                return true;
            }
        }
        return false;
    }

    /** Diálogo "Configurar página": tamaño de la hoja, orientación y márgenes. */
    private void configurarPagina() {
        PanelDocumento panel = actual();
        DisenoPagina actual = DisenoPagina.de(panel.documento());
        float corto = Math.min(actual.ancho(), actual.alto());
        float largo = Math.max(actual.ancho(), actual.alto());
        String personalizado = "Personalizado (" + cm(corto) + " × " + cm(largo) + " cm)";
        javax.swing.JComboBox<Object> tamanio = new javax.swing.JComboBox<>(DisenoPagina.Tamanio.values());
        if (actual.tamanio() == null) {
            tamanio.addItem(personalizado);
            tamanio.setSelectedItem(personalizado);
        } else {
            tamanio.setSelectedItem(actual.tamanio());
        }
        javax.swing.JRadioButton vertical = new javax.swing.JRadioButton("Vertical", !actual.horizontal());
        javax.swing.JRadioButton horizontal = new javax.swing.JRadioButton("Horizontal", actual.horizontal());
        javax.swing.ButtonGroup orientacion = new javax.swing.ButtonGroup();
        orientacion.add(vertical);
        orientacion.add(horizontal);

        javax.swing.JSpinner arriba = spinnerCm(actual.arriba());
        javax.swing.JSpinner abajo = spinnerCm(actual.abajo());
        javax.swing.JSpinner izquierda = spinnerCm(actual.izquierda());
        javax.swing.JSpinner derecha = spinnerCm(actual.derecha());
        String[] nombres = {"Elegir...", "Normal (2,54 cm)", "Estrecho (1,27 cm)", "Moderado (2,54 / 1,91 cm)",
            "Ancho (2,54 / 5,08 cm)"};
        double[][] valores = {null, {2.54, 2.54, 2.54, 2.54}, {1.27, 1.27, 1.27, 1.27},
            {2.54, 2.54, 1.91, 1.91}, {2.54, 2.54, 5.08, 5.08}};
        javax.swing.JComboBox<String> predefinidos = new javax.swing.JComboBox<>(nombres);
        predefinidos.addActionListener(e -> {
            double[] v = valores[predefinidos.getSelectedIndex()];
            if (v != null) {
                arriba.setValue(v[0]);
                abajo.setValue(v[1]);
                izquierda.setValue(v[2]);
                derecha.setValue(v[3]);
            }
        });

        JPanel formulario = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.insets = new java.awt.Insets(3, 0, 3, 8);
        c.gridy = 0;
        c.gridwidth = 4;
        formulario.add(new JLabel("Tamaño de la hoja:"), c);
        c.gridy++;
        formulario.add(tamanio, c);
        c.gridy++;
        JPanel radios = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        radios.add(new JLabel("Orientación:  "));
        radios.add(vertical);
        radios.add(horizontal);
        formulario.add(radios, c);
        c.gridy++;
        c.insets = new java.awt.Insets(12, 0, 3, 8);
        formulario.add(new JLabel("Márgenes (cm):"), c);
        c.insets = new java.awt.Insets(3, 0, 3, 8);
        c.gridwidth = 1;
        Object[][] filas = {{"Superior", arriba, "Inferior", abajo}, {"Izquierdo", izquierda, "Derecho", derecha}};
        for (Object[] fila : filas) {
            c.gridy++;
            for (int i = 0; i < fila.length; i++) {
                c.gridx = i;
                formulario.add(fila[i] instanceof String s ? new JLabel(s + ":") : (java.awt.Component) fila[i], c);
            }
        }
        c.gridx = 0;
        c.gridy++;
        c.gridwidth = 4;
        JPanel filaPredefinidos = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filaPredefinidos.add(new JLabel("Predefinidos:  "));
        filaPredefinidos.add(predefinidos);
        formulario.add(filaPredefinidos, c);

        int respuesta = JOptionPane.showConfirmDialog(this, formulario, "Configurar página",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta == JOptionPane.OK_OPTION) {
            float ancho = corto;
            float alto = largo;
            if (tamanio.getSelectedItem() instanceof DisenoPagina.Tamanio t) {
                ancho = t.ancho();
                alto = t.alto();
            }
            if (horizontal.isSelected()) {
                float aux = ancho;
                ancho = alto;
                alto = aux;
            }
            DisenoPagina nuevo = new DisenoPagina(ancho, alto, puntos(arriba), puntos(abajo),
                    puntos(izquierda), puntos(derecha));
            if (!nuevo.equals(actual)) {
                panel.setDisenoPagina(nuevo);
            }
        }
        panel.editor().requestFocusInWindow();
    }

    private static javax.swing.JSpinner spinnerCm(float puntos) {
        double cm = Math.round(puntos / DisenoPagina.CM * 100) / 100.0;
        javax.swing.JSpinner spinner = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(cm, 0.0, 10.0, 0.1));
        spinner.setEditor(new javax.swing.JSpinner.NumberEditor(spinner, "0.00"));
        return spinner;
    }

    private static float puntos(javax.swing.JSpinner spinner) {
        return ((Number) spinner.getValue()).floatValue() * DisenoPagina.CM;
    }

    private static String cm(float puntos) {
        return String.format("%.1f", puntos / DisenoPagina.CM);
    }

    /**
     * Inserta la tabla de contenido donde está el cursor (o actualiza la que
     * ya hay) con el número de página de cada título.
     */
    private void insertarTablaDeContenido() {
        PanelDocumento panel = actual();
        JTextPane editor = panel.editor();
        javax.swing.text.StyledDocument doc = editor.getStyledDocument();
        if (!editor.isEditable()) {
            return;
        }
        if (TablaDeContenido.titulos(doc).isEmpty()) {
            JOptionPane.showMessageDialog(this, "El documento no tiene títulos.\n"
                    + "Usa los estilos Título 1, Título 2 y Título 3 (grupo Estilos) y vuelve a intentarlo.",
                    "Tabla de contenido", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        float anchoTexto = DisenoPagina.de(doc).anchoTexto() * PanelHoja.PIXELES_POR_PUNTO;
        int posicion = editor.getSelectionStart();
        int[] inicio = {-1};
        panel.ejecutarComoUnaEdicion(() -> {
            try {
                // Primero se pone la tabla (que corre el texto) y después se miden las páginas de nuevo.
                TablaDeContenido.actualizar(doc, posicion, p -> paginaDe(editor, p), anchoTexto);
                inicio[0] = TablaDeContenido.actualizar(doc, posicion, p -> paginaDe(editor, p), anchoTexto);
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
        if (inicio[0] >= 0) {
            VinculosEnEditor.mostrarArriba(editor, inicio[0]);
        }
    }

    /**
     * Página (desde 1) en la que queda una posición del documento. Se mide con
     * las vistas acomodadas al texto actual, aunque el editor todavía no haya
     * cambiado de alto en pantalla.
     */
    static int paginaDe(JTextPane editor, int posicion) {
        if (!(editor.getClientProperty(Paginacion.CLAVE) instanceof Paginacion paginacion)) {
            return 1;
        }
        javax.swing.text.View raiz = editor.getUI().getRootView(editor);
        java.awt.Insets margenes = editor.getInsets();
        float ancho = Math.max(1, editor.getWidth() - margenes.left - margenes.right);
        float alto = -1;
        for (int i = 0; i < 4; i++) {
            float preferido = raiz.getPreferredSpan(javax.swing.text.View.Y_AXIS);
            if (preferido == alto) {
                break;
            }
            alto = preferido;
            raiz.setSize(ancho, alto);
        }
        try {
            java.awt.Shape lugar = raiz.modelToView(posicion,
                    new Rectangle(margenes.left, margenes.top, (int) ancho, (int) Math.ceil(alto)),
                    javax.swing.text.Position.Bias.Forward);
            return paginacion.paginaEn(lugar.getBounds().y - margenes.top) + 1;
        } catch (BadLocationException e) {
            return 1;
        }
    }

    private void mostrarBuscar(boolean enfocarReemplazo) {
        if (dialogoBuscar == null) {
            dialogoBuscar = new DialogoBuscar(this, editor(), op -> actual().ejecutarComoUnaEdicion(op));
        }
        dialogoBuscar.mostrar(enfocarReemplazo);
    }

    // ------------------------------------------------------ símbolos y fecha

    /** Escribe {@code texto} donde está el cursor (en la celda que se escribe, si hay una). */
    private void insertarTexto(String texto) {
        PanelDocumento panel = actual();
        JTextPane destino = editorDeFormato(panel);
        if (!destino.isEditable()) {
            return;
        }
        panel.ejecutarComoUnaEdicion(() -> destino.replaceSelection(texto));
        destino.requestFocusInWindow();
    }

    // ---------------------------------------------------------- estilos propios

    /** Menú del botón "Más estilos": los estilos nuevos del documento y las opciones para crearlos y cambiarlos. */
    private void menuDeEstilos(java.awt.Component boton) {
        PanelDocumento panel = actual();
        javax.swing.text.StyledDocument doc = panel.documento();
        JPopupMenu menu = new JPopupMenu();
        java.util.Map<String, word.documento.EstilosPropios.Formato> nuevos = word.documento.EstilosPropios.nuevos(doc);
        if (nuevos.isEmpty()) {
            JMenuItem vacio = new JMenuItem("No hay estilos nuevos en este documento");
            vacio.setEnabled(false);
            menu.add(vacio);
        }
        nuevos.forEach((nombre, formato) -> {
            JMenuItem item = new JMenuItem(nombre);
            int tipo = (formato.negrita() ? java.awt.Font.BOLD : 0) | (formato.cursiva() ? java.awt.Font.ITALIC : 0);
            item.setFont(new java.awt.Font(formato.fuente() != null ? formato.fuente() : item.getFont().getFamily(),
                    tipo, Math.min(20, Math.max(12, formato.tamanio()))));
            if (!Tema.esOscuro()) {
                item.setForeground(formato.color());
            }
            item.addActionListener(e -> aplicarEstilo(nombre));
            menu.add(item);
        });
        menu.addSeparator();
        JMenuItem crear = new JMenuItem("Crear estilo con este formato...");
        crear.setToolTipText("Guarda la letra, el color y el espacio del párrafo del cursor como un estilo nuevo");
        crear.addActionListener(e -> crearEstiloDesdeCursor());
        menu.add(crear);
        JMenuItem modificar = new JMenuItem("Modificar estilos...");
        modificar.setToolTipText("Cambia cómo se ven Normal, los títulos y los estilos nuevos");
        modificar.addActionListener(e -> modificarEstilos());
        menu.add(modificar);
        menu.show(boton, 0, boton.getHeight());
    }

    /** Pone el estilo {@code nombre} en los párrafos elegidos. */
    private void aplicarEstilo(String nombre) {
        PanelDocumento panel = actual();
        JTextPane editor = panel.editor();
        int inicio = editor.getSelectionStart();
        int fin = editor.getSelectionEnd();
        panel.ejecutarComoUnaEdicion(() -> word.documento.EstilosPropios.aplicar(panel.documento(), nombre, inicio, fin));
        word.documento.EstilosPropios.Formato formato =
                word.documento.EstilosPropios.formato(panel.documento(), nombre);
        if (formato != null && inicio == fin) {
            editor.getInputAttributes().addAttributes(formato.letra());
        }
        barraFormato.sincronizarLuego();
        editor.requestFocusInWindow();
    }

    private void crearEstiloDesdeCursor() {
        PanelDocumento panel = actual();
        javax.swing.text.StyledDocument doc = panel.documento();
        String nombre = JOptionPane.showInputDialog(this,
                "Nombre del estilo nuevo (toma el formato del párrafo donde está el cursor):", "Nuevo estilo",
                JOptionPane.PLAIN_MESSAGE);
        if (nombre == null || nombre.isBlank()) {
            return;
        }
        String limpio = nombre.strip();
        if (word.documento.EstilosPropios.formato(doc, limpio) != null) {
            JOptionPane.showMessageDialog(this, "Ya hay un estilo llamado \"" + limpio + "\".", "Nuevo estilo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        int cursor = panel.editor().getCaretPosition();
        word.documento.EstilosPropios.definir(doc, limpio,
                word.documento.EstilosPropios.Formato.delTexto(doc, cursor));
        aplicarEstilo(limpio);
    }

    private void modificarEstilos() {
        PanelDocumento panel = actual();
        javax.swing.text.StyledDocument doc = panel.documento();
        int cursor = panel.editor().getCaretPosition();
        String actual = word.documento.EstilosPropios.nombreDe(doc.getParagraphElement(cursor).getAttributes());
        new DialogoEstilos(this, doc, cursor, actual).mostrar(panel::ejecutarComoUnaEdicion, this::aplicarEstilo);
        barraFormato.sincronizarLuego();
        panel.editor().repaint();
    }

    // ----------------------------------------------------------- notas al pie

    /**
     * Inserta una nota al pie después del cursor (o de lo elegido); si el
     * cursor está junto a una llamada, cambia esa nota.
     */
    private void notaAlPie() {
        PanelDocumento panel = actual();
        JTextPane editor = panel.editor();
        javax.swing.text.StyledDocument doc = panel.documento();
        int cursor = editor.getSelectionEnd();
        if (editorDeFormato(panel) != editor
                || word.documento.Tablas.posicionDeFila(doc, doc.getParagraphElement(cursor)) >= 0) {
            JOptionPane.showMessageDialog(this, "Las notas al pie no se pueden poner dentro de una tabla.",
                    "Nota al pie", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (editor.getSelectionStart() == cursor) {
            if (word.documento.NotasAlPie.textoEn(doc, cursor - 1) != null) {
                editarNota(panel, cursor - 1);
                return;
            }
            if (word.documento.NotasAlPie.textoEn(doc, cursor) != null) {
                editarNota(panel, cursor);
                return;
            }
        }
        editarNota(panel, -1);
    }

    /** Escribe o cambia el texto de una nota; {@code posicion} es su llamada, o -1 para una nota nueva. */
    private void editarNota(PanelDocumento panel, int posicion) {
        JTextPane editor = panel.editor();
        javax.swing.text.StyledDocument doc = panel.documento();
        boolean nueva = posicion < 0;
        int donde = nueva ? editor.getSelectionEnd() : posicion;
        int numero = word.documento.NotasAlPie.numero(doc, donde);
        javax.swing.JTextArea texto = new javax.swing.JTextArea(
                nueva ? "" : word.documento.NotasAlPie.textoEn(doc, posicion), 5, 40);
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        JPanel formulario = new JPanel(new java.awt.BorderLayout(0, 6));
        formulario.add(new JLabel("Texto de la nota " + numero + " (aparece abajo de la hoja):"),
                java.awt.BorderLayout.NORTH);
        formulario.add(new javax.swing.JScrollPane(texto), java.awt.BorderLayout.CENTER);
        SwingUtilities.invokeLater(texto::requestFocusInWindow);
        Object[] botones = nueva ? new Object[] {"Aceptar", "Cancelar"}
                : new Object[] {"Aceptar", "Borrar la nota", "Cancelar"};
        int eleccion = JOptionPane.showOptionDialog(this, formulario,
                nueva ? "Nueva nota al pie" : "Nota al pie " + numero, JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, botones, botones[0]);
        boolean borrar = !nueva && eleccion == 1;
        boolean aceptar = eleccion == 0 && !texto.getText().isBlank();
        if (!aceptar && !borrar) {
            editor.requestFocusInWindow();
            return;
        }
        panel.ejecutarComoUnaEdicion(() -> {
            try {
                if (borrar) {
                    doc.remove(posicion, 1);
                    editor.setCaretPosition(posicion);
                } else if (nueva) {
                    javax.swing.text.SimpleAttributeSet letra = new javax.swing.text.SimpleAttributeSet(
                            doc.getCharacterElement(Math.max(0, donde - 1)).getAttributes());
                    letra.removeAttribute(word.documento.Vinculos.ATRIBUTO);
                    letra.removeAttribute(word.documento.Tablas.ATRIBUTO);
                    letra.removeAttribute(javax.swing.text.StyleConstants.IconAttribute);
                    letra.removeAttribute(javax.swing.text.StyleConstants.ComponentAttribute);
                    letra.removeAttribute(javax.swing.text.AbstractDocument.ElementNameAttribute);
                    word.documento.NotasAlPie.insertar(doc, donde, texto.getText(), letra);
                    editor.setCaretPosition(donde + 1);
                } else {
                    word.documento.NotasAlPie.cambiarTexto(doc, posicion, texto.getText());
                }
            } catch (javax.swing.text.BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
        editor.requestFocusInWindow();
    }

    private void mostrarSimbolos() {
        if (dialogoSimbolo == null) {
            dialogoSimbolo = new DialogoSimbolo(this, this::insertarTexto);
        }
        dialogoSimbolo.setVisible(true);
    }

    /** Formatos de fecha y hora que ofrece "Fecha y hora", en español. */
    static List<String> formatosDeFecha(java.time.LocalDateTime ahora) {
        java.util.Locale es = java.util.Locale.forLanguageTag("es");
        String[] patrones = {"d/M/yyyy", "dd/MM/yyyy", "EEEE, d 'de' MMMM 'de' yyyy", "d 'de' MMMM 'de' yyyy",
                "d-MMM-yyyy", "yyyy-MM-dd", "MMMM 'de' yyyy", "d/M/yyyy HH:mm", "HH:mm", "HH:mm:ss", "h:mm a"};
        List<String> formatos = new ArrayList<>();
        for (String patron : patrones) {
            String texto = java.time.format.DateTimeFormatter.ofPattern(patron, es).format(ahora);
            // "lunes, 7 de diciembre" → "Lunes, 7 de diciembre", como lo pone Word al comienzo.
            if (patron.startsWith("EEEE") || patron.startsWith("MMMM")) {
                texto = Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
            }
            if (!formatos.contains(texto)) {
                formatos.add(texto);
            }
        }
        return formatos;
    }

    private void insertarFechaYHora() {
        javax.swing.JList<String> lista = new javax.swing.JList<>(
                formatosDeFecha(java.time.LocalDateTime.now()).toArray(new String[0]));
        lista.setSelectedIndex(0);
        lista.setVisibleRowCount(11);
        lista.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(lista);
        scroll.setPreferredSize(new Dimension(300, 230));
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(new JLabel("Formatos disponibles:"), BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        JOptionPane opciones = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        javax.swing.JDialog dialogo = opciones.createDialog(this, "Fecha y hora");
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    opciones.setValue(JOptionPane.OK_OPTION);
                }
            }
        });
        dialogo.setVisible(true);
        dialogo.dispose();
        if (Integer.valueOf(JOptionPane.OK_OPTION).equals(opciones.getValue()) && lista.getSelectedValue() != null) {
            insertarTexto(lista.getSelectedValue());
        }
    }

    // ---------------------------------------------------------------- tablas

    /** Ancho del texto de la hoja, en píxeles (el ancho de una tabla nueva). */
    private float anchoTextoEnPixeles() {
        return DisenoPagina.de(actual().documento()).anchoTexto() * PanelHoja.PIXELES_POR_PUNTO;
    }

    private void insertarTabla(int filas, int columnas) {
        PanelDocumento panel = actual();
        if (panel.editor().isEditable()) {
            panel.tablas().insertarTabla(filas, columnas, anchoTextoEnPixeles());
        }
    }

    /** El editor al que la cinta da formato: la celda que se escribe, o el documento. */
    private static JTextPane editorDeFormato(PanelDocumento panel) {
        JTextPane campo = panel.tablas().campoActivo();
        return campo != null ? campo : panel.editor();
    }

    /**
     * Muestra los grupos de la cinta que dependen de dónde se está: "Tabla"
     * mientras se trabaja en una tabla e "Imagen" con una imagen elegida.
     */
    private void actualizarGrupoTabla() {
        PanelDocumento panel = actual();
        boolean enTabla = panel != null && panel.tablas().enTabla();
        boolean conImagen = panel != null && imagenElegida(panel.editor()) >= 0;
        boolean cambio = false;
        if (grupoTabla != null && grupoTabla.isVisible() != enTabla) {
            grupoTabla.setVisible(enTabla);
            cambio = true;
        }
        if (grupoImagen != null && grupoImagen.isVisible() != conImagen) {
            grupoImagen.setVisible(conImagen);
            cambio = true;
        }
        if (cambio) {
            barraFormato.revalidate();
            barraFormato.repaint();
        }
    }

    // --------------------------------------------------------------- imágenes

    /** La posición de la imagen elegida (la selección es justo una imagen), o -1. */
    private static int imagenElegida(JTextPane editor) {
        int inicio = editor.getSelectionStart();
        if (editor.getSelectionEnd() - inicio != 1) {
            return -1;
        }
        javax.swing.text.AttributeSet a = editor.getStyledDocument().getCharacterElement(inicio).getAttributes();
        return javax.swing.text.StyleConstants.getIcon(a) != null ? inicio : -1;
    }

    private Action[] crearAccionesDeImagen() {
        Action izquierda = Acciones.crear("Izquierda", null, null, "La imagen pegada al margen izquierdo",
                e -> alinearImagen(javax.swing.text.StyleConstants.ALIGN_LEFT));
        izquierda.putValue(Action.SMALL_ICON, Iconos.alineacion(javax.swing.text.StyleConstants.ALIGN_LEFT));
        Action centro = Acciones.crear("Centro", null, null, "La imagen centrada en la hoja",
                e -> alinearImagen(javax.swing.text.StyleConstants.ALIGN_CENTER));
        centro.putValue(Action.SMALL_ICON, Iconos.alineacion(javax.swing.text.StyleConstants.ALIGN_CENTER));
        Action derecha = Acciones.crear("Derecha", null, null, "La imagen pegada al margen derecho",
                e -> alinearImagen(javax.swing.text.StyleConstants.ALIGN_RIGHT));
        derecha.putValue(Action.SMALL_ICON, Iconos.alineacion(javax.swing.text.StyleConstants.ALIGN_RIGHT));
        Action pie = Acciones.crear("Pie de foto", null, null,
                "Agrega debajo de la imagen un texto \"Figura N.\" para describirla", e -> agregarPieDeFoto());
        pie.putValue(Action.SMALL_ICON, Iconos.pieDeFoto());
        return new Action[] {izquierda, centro, derecha, pie};
    }

    /** La imagen va en su propio párrafo: se alinea el párrafo. */
    private void alinearImagen(int alineacion) {
        PanelDocumento panel = actual();
        int imagen = imagenElegida(panel.editor());
        if (imagen < 0) {
            return;
        }
        javax.swing.text.SimpleAttributeSet formato = new javax.swing.text.SimpleAttributeSet();
        javax.swing.text.StyleConstants.setAlignment(formato, alineacion);
        panel.ejecutarComoUnaEdicion(() -> panel.documento().setParagraphAttributes(imagen, 1, formato, false));
        barraFormato.sincronizarLuego();
    }

    /**
     * Agrega un párrafo "Figura N. " debajo de la imagen (en cursiva, más
     * chico y alineado como ella) y deja el cursor ahí para escribir la descripción.
     */
    private void agregarPieDeFoto() {
        PanelDocumento panel = actual();
        JTextPane editor = panel.editor();
        int imagen = imagenElegida(editor);
        if (imagen < 0 || !editor.isEditable()) {
            return;
        }
        javax.swing.text.StyledDocument doc = panel.documento();
        javax.swing.text.Element parrafo = doc.getParagraphElement(imagen);
        String texto = "Figura " + (contarPiesDeFoto(doc, parrafo.getStartOffset()) + 1) + ". ";
        int[] fin = {-1};
        panel.ejecutarComoUnaEdicion(() -> {
            try {
                int salto = parrafo.getEndOffset() - 1;
                javax.swing.text.SimpleAttributeSet letra = new javax.swing.text.SimpleAttributeSet();
                javax.swing.text.StyleConstants.setItalic(letra, true);
                javax.swing.text.StyleConstants.setFontSize(letra, 12);
                javax.swing.text.StyleConstants.setForeground(letra, new Color(0x44546A));
                doc.insertString(salto, "\n" + texto, letra);
                javax.swing.text.SimpleAttributeSet formato = new javax.swing.text.SimpleAttributeSet();
                javax.swing.text.StyleConstants.setAlignment(formato,
                        javax.swing.text.StyleConstants.getAlignment(parrafo.getAttributes()));
                javax.swing.text.StyleConstants.setSpaceAbove(formato, 2f);
                javax.swing.text.StyleConstants.setSpaceBelow(formato, 10f);
                doc.setParagraphAttributes(salto + 1, 1, formato, false);
                fin[0] = salto + 1 + texto.length();
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
        if (fin[0] >= 0) {
            editor.setCaretPosition(fin[0]);
            // Lo que se escriba sigue en cursiva, como el resto del pie.
            editor.getInputAttributes().addAttributes(doc.getCharacterElement(fin[0] - 1).getAttributes());
            editor.requestFocusInWindow();
        }
    }

    /** Cuántos párrafos "Figura N." hay antes de {@code hasta}, para numerar el siguiente. */
    private static int contarPiesDeFoto(javax.swing.text.StyledDocument doc, int hasta) {
        int cuenta = 0;
        javax.swing.text.Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount() && raiz.getElement(i).getStartOffset() < hasta; i++) {
            javax.swing.text.Element p = raiz.getElement(i);
            try {
                String inicio = doc.getText(p.getStartOffset(), Math.min(12, p.getEndOffset() - p.getStartOffset()));
                if (inicio.matches("(?s)Figura [0-9]+\\..*")) {
                    cuenta++;
                }
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
        }
        return cuenta;
    }

    /** Botones del grupo "Tabla": los que tienen opciones muestran un menú debajo. */
    private Action[] crearAccionesDeTabla() {
        Action insertar = accionConMenu("Insertar", Iconos.tablaInsertar(),
                "Agrega filas o columnas junto a la celda actual", this::menuInsertarEnTabla);
        Action eliminar = accionConMenu("Eliminar", Iconos.tablaEliminar(),
                "Elimina filas, columnas o la tabla entera", this::menuEliminarDeTabla);
        Action combinar = Acciones.crear("Combinar", null, null,
                "Une las celdas elegidas en una (arrastra o usa Mayús+clic para elegirlas)",
                e -> actual().tablas().combinar());
        combinar.putValue(Action.SMALL_ICON, Iconos.combinarCeldas());
        Action dividir = Acciones.crear("Dividir", null, null, "Separa una celda combinada",
                e -> actual().tablas().dividir());
        dividir.putValue(Action.SMALL_ICON, Iconos.dividirCelda());
        Action sombreado = accionConMenu("Sombreado", Iconos.sombreado(),
                "Color de fondo de las celdas elegidas", this::menuSombreado);
        Action bordes = Acciones.crear("Bordes", null, null, "Muestra u oculta las líneas de la tabla",
                e -> actual().tablas().alternarBordes());
        bordes.putValue(Action.SMALL_ICON, Iconos.bordes());
        Action distribuir = Acciones.crear("Distribuir", null, null,
                "Todas las columnas del mismo ancho, ocupando el ancho de la hoja",
                e -> actual().tablas().distribuirColumnas(anchoTextoEnPixeles()));
        distribuir.putValue(Action.SMALL_ICON, Iconos.distribuirColumnas());
        return new Action[] {insertar, eliminar, combinar, dividir, sombreado, bordes, distribuir};
    }

    /** Un botón de la cinta que abre un menú debajo de sí. */
    private static Action accionConMenu(String nombre, javax.swing.Icon icono, String ayuda,
                                        java.util.function.Supplier<JPopupMenu> menu) {
        Action accion = Acciones.crear(nombre, null, null, ayuda, e -> {
            if (e.getSource() instanceof Component boton) {
                menu.get().show(boton, 0, boton.getHeight());
            }
        });
        accion.putValue(Action.SMALL_ICON, icono);
        return accion;
    }

    private JPopupMenu menuInsertarEnTabla() {
        JPopupMenu menu = new JPopupMenu();
        agregarOpcionesInsertar(menu, actual());
        return menu;
    }

    private JPopupMenu menuEliminarDeTabla() {
        JPopupMenu menu = new JPopupMenu();
        agregarOpcionesEliminar(menu, actual());
        return menu;
    }

    private JPopupMenu menuSombreado() {
        JPopupMenu menu = new JPopupMenu();
        agregarColoresDeSombreado(menu, actual());
        return menu;
    }

    private static void agregarOpcionesInsertar(java.awt.Container menu, PanelDocumento panel) {
        TablasEnEditor tablas = panel.tablas();
        menu.add(opcion("Insertar fila arriba", () -> tablas.insertarFila(false)));
        menu.add(opcion("Insertar fila abajo", () -> tablas.insertarFila(true)));
        menu.add(opcion("Insertar columna a la izquierda", () -> tablas.insertarColumna(false)));
        menu.add(opcion("Insertar columna a la derecha", () -> tablas.insertarColumna(true)));
    }

    private static void agregarOpcionesEliminar(java.awt.Container menu, PanelDocumento panel) {
        TablasEnEditor tablas = panel.tablas();
        menu.add(opcion("Eliminar filas", tablas::eliminarFilas));
        menu.add(opcion("Eliminar columnas", tablas::eliminarColumnas));
        menu.add(opcion("Eliminar tabla", tablas::eliminarTabla));
    }

    private void agregarColoresDeSombreado(java.awt.Container menu, PanelDocumento panel) {
        Object[][] colores = {
                {"Gris claro", new Color(0xE7E6E6)}, {"Azul claro", new Color(0xDDEBF7)},
                {"Verde claro", new Color(0xE2EFDA)}, {"Amarillo claro", new Color(0xFFF2CC)},
                {"Naranja claro", new Color(0xFCE4D6)}, {"Azul", new Color(0x9BC2E6)}};
        for (Object[] c : colores) {
            JMenuItem item = opcion((String) c[0], () -> panel.tablas().sombrear((Color) c[1]));
            item.setIcon(Iconos.color((Color) c[1], 14));
            menu.add(item);
        }
        menu.add(opcion("Más colores...", () -> {
            Color elegido = javax.swing.JColorChooser.showDialog(this, "Sombreado", Color.WHITE);
            if (elegido != null) {
                panel.tablas().sombrear(elegido);
            }
        }));
        menu.add(opcion("Sin color", () -> panel.tablas().sombrear(null)));
    }

    private static JMenuItem opcion(String texto, Runnable accion) {
        JMenuItem item = new JMenuItem(texto);
        item.addActionListener(e -> accion.run());
        return item;
    }

    /** Menú del clic derecho sobre una tabla. */
    private JPopupMenu menuDeTabla(PanelDocumento panel) {
        TablasEnEditor tablas = panel.tablas();
        JPopupMenu menu = new JPopupMenu();
        JMenu insertar = new JMenu("Insertar");
        agregarOpcionesInsertar(insertar, panel);
        menu.add(insertar);
        JMenu eliminar = new JMenu("Eliminar");
        agregarOpcionesEliminar(eliminar, panel);
        menu.add(eliminar);
        menu.addSeparator();
        JMenuItem combinar = opcion("Combinar celdas", tablas::combinar);
        word.documento.Tablas.Rango rango = tablas.rangoActual();
        combinar.setEnabled(rango != null && rango.variasCeldas());
        menu.add(combinar);
        menu.add(opcion("Dividir celda", tablas::dividir));
        menu.addSeparator();
        JMenu sombreado = new JMenu("Sombreado");
        agregarColoresDeSombreado(sombreado, panel);
        menu.add(sombreado);
        JCheckBoxMenuItem bordes = new JCheckBoxMenuItem("Bordes", tablas.tieneBordes());
        bordes.addActionListener(e -> tablas.alternarBordes());
        menu.add(bordes);
        menu.add(opcion("Distribuir columnas", () -> tablas.distribuirColumnas(anchoTextoEnPixeles())));
        return menu;
    }

    /**
     * Enter dentro de una lista crea el siguiente ítem (o termina la lista si
     * el ítem está vacío); fuera de una lista hace un salto de línea normal.
     */
    private void saltoDeLinea(PanelDocumento panel, ActionEvent e) {
        JTextPane editor = panel.editor();
        if (!editor.isEditable() || panel.tablas().enterSobreFila()) {
            return;
        }
        if (editor.getSelectionStart() == editor.getSelectionEnd()) {
            int[] nuevaPosicion = {-1};
            panel.ejecutarComoUnaEdicion(() -> nuevaPosicion[0] =
                    Listas.continuar(editor.getStyledDocument(), editor.getCaretPosition()));
            if (nuevaPosicion[0] >= 0) {
                editor.setCaretPosition(nuevaPosicion[0]);
                return;
            }
        }
        // Enter al final de un título: el párrafo nuevo es texto Normal, como en Word.
        javax.swing.text.StyledDocument doc = editor.getStyledDocument();
        javax.swing.text.Element parrafo = doc.getParagraphElement(editor.getSelectionEnd());
        boolean despuesDeTitulo = Estilo.de(parrafo.getAttributes()).esTitulo()
                && editor.getSelectionEnd() == parrafo.getEndOffset() - 1;
        if (!despuesDeTitulo) {
            editor.getActionMap().get(DefaultEditorKit.insertBreakAction).actionPerformed(e);
            return;
        }
        panel.ejecutarComoUnaEdicion(() -> {
            editor.getActionMap().get(DefaultEditorKit.insertBreakAction).actionPerformed(e);
            int cursor = editor.getCaretPosition();
            Estilo.NORMAL.aplicar(doc, cursor, cursor);
        });
        editor.getInputAttributes().addAttributes(Estilo.NORMAL.formatoDeLetra(doc));
        barraFormato.sincronizarLuego();
    }

    private void insertarImagen() {
        if (selectorImagenes == null) {
            selectorImagenes = Tema.seguir(new JFileChooser());
            selectorImagenes.setDialogTitle("Insertar imagen");
            selectorImagenes.setFileFilter(new FileNameExtensionFilter(
                    "Imágenes (*.png, *.jpg, *.gif, *.bmp)", "png", "jpg", "jpeg", "gif", "bmp"));
        }
        if (selectorImagenes.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path archivo = selectorImagenes.getSelectedFile().toPath();
        try {
            ImageIcon imagen = Imagenes.cargar(archivo);
            if (imagen == null) {
                JOptionPane.showMessageDialog(this, archivo.getFileName() + " no es una imagen válida.",
                        "Insertar imagen", JOptionPane.WARNING_MESSAGE);
                return;
            }
            editor().insertIcon(imagen);
            editor().requestFocusInWindow();
        } catch (IOException e) {
            mostrarError("No se pudo leer " + archivo.getFileName(), e);
        }
    }

    // ------------------------------------------------------------------ otros

    private void acercaDe() {
        String[] opciones = {"Información del programa", "Autores", "Cerrar"};
        int opcion = JOptionPane.showOptionDialog(this, "¿Qué información desea ver?", "Acerca de " + NOMBRE_APP,
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
        if (opcion == 0) {
            JOptionPane.showMessageDialog(this, """
                    Procesador de textos básico hecho en Java Swing.

                    Permite escribir texto con formato (fuente, tamaño, negrita, cursiva,
                    subrayado, color, resaltado y alineación), listas, imágenes, buscar y
                    reemplazar, revisar la ortografía, trabajar con varios documentos en
                    pestañas, y abrir y guardar archivos .rtf, .docx (Word) y .txt.
                    Guarda copias de seguridad para recuperar el trabajo si se cierra mal.

                    Diccionario de español: proyecto RLA-ES (licencia GPL/LGPL/MPL).""",
                    "Información del programa", JOptionPane.INFORMATION_MESSAGE);
        } else if (opcion == 1) {
            JOptionPane.showMessageDialog(this, """
                    Creado por: Abraham Andres Farfan Sanchez
                    Curso: Software 3-2
                    Materia: Estructura de datos

                    Creado por: Jordan Alexis Contreras Suarez
                    Curso: Software 3-2
                    Materia: Estructura de datos""", "Autores", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void mostrarError(String mensaje, Exception e) {
        e.printStackTrace();
        String detalle = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        JOptionPane.showMessageDialog(this, mensaje + ".\n" + detalle, "Error", JOptionPane.ERROR_MESSAGE);
    }

    /** Título de una pestaña: nombre del documento (con * si tiene cambios) y botón para cerrarla. */
    private final class TituloPestana extends JPanel {
        private final PanelDocumento panel;
        private final JLabel nombre = new JLabel();

        TituloPestana(PanelDocumento panel) {
            super(new FlowLayout(FlowLayout.LEFT, 4, 0));
            this.panel = panel;
            setOpaque(false);
            JButton cerrar = new JButton(Iconos.cerrar());
            cerrar.setToolTipText("Cerrar (Ctrl+W)");
            cerrar.setFocusable(false);
            cerrar.setBorderPainted(false);
            cerrar.setContentAreaFilled(false);
            cerrar.setRolloverEnabled(true);
            cerrar.setMargin(new java.awt.Insets(0, 0, 0, 0));
            cerrar.putClientProperty("JButton.buttonType", "toolBarButton"); // FlatLaf
            cerrar.addActionListener(e -> cerrarPestana(panel));
            add(nombre);
            add(cerrar);
            actualizar();
        }

        void actualizar() {
            nombre.setText((panel.modificado() ? "*" : "") + panel.nombre());
        }
    }

    /** Filtro del selector de archivos asociado a un {@link Formato}. */
    private static final class FiltroFormato extends javax.swing.filechooser.FileFilter {
        private final Formato formato;
        private final FileNameExtensionFilter delegado;

        FiltroFormato(Formato formato) {
            this.formato = formato;
            this.delegado = new FileNameExtensionFilter(formato.descripcion(), formato.extension());
        }

        @Override
        public boolean accept(java.io.File f) {
            return delegado.accept(f);
        }

        @Override
        public String getDescription() {
            return delegado.getDescription();
        }
    }
}
