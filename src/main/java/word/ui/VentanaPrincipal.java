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
    private final PanelNavegacion panelNavegacion = new PanelNavegacion(() -> mostrarNavegacion(false));
    private JCheckBoxMenuItem verNavegacion;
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
        ImageIcon logo = Iconos.cargar("Word.png");
        if (logo != null) {
            setIconImage(logo.getImage());
        }
        recuperacion = iniciarRecuperacion();

        barraFormato = new BarraFormato(op -> actual().ejecutarComoUnaEdicion(op));
        barraEstado = new BarraEstado(z -> actual().cambiarZoom(z),
                PanelDocumento.ZOOM_MINIMO, PanelDocumento.ZOOM_MAXIMO, PanelDocumento.PASO_ZOOM);

        setJMenuBar(crearMenu());
        Acciones.quitarIconos(getJMenuBar()); // los íconos se usan en la cinta, no en los menús
        barraFormato.agregarGrupo("Insertar", accionImagen, accionVinculo, accionSaltoDePagina, accionTablaDeContenido);
        barraFormato.agregarGrupo("Página", accionDisenoPagina, accionEncabezadoPie);
        barraFormato.agregarGrupo("Edición", accionBuscar, accionReemplazar);

        pestanas.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        pestanas.putClientProperty("JTabbedPane.tabHeight", 30); // FlatLaf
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
        // Tamaño inicial proporcional a la pantalla, con un mínimo usable.
        Rectangle pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(560, 460));
        setSize(Math.max(560, Math.min(1280, pantalla.width * 4 / 5)),
                Math.max(460, Math.min(900, pantalla.height * 6 / 7)));
        setLocationRelativeTo(null);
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
        JMenu ver = new JMenu("Ver");
        ver.add(acercar);
        ver.add(alejar);
        ver.add(zoomNormal);
        ver.addSeparator();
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
        barraFormato.setEditor(panel.editor());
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
    private void imprimir(boolean comoPdf) {
        PanelDocumento panel = actual();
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

        int respuesta = JOptionPane.showConfirmDialog(this, formulario, "Encabezado y pie de página",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta == JOptionPane.OK_OPTION) {
            panel.setEncabezadoPie(new EncabezadoPie(encabezado.getText(), pie.getText(),
                    (EncabezadoPie.Numeracion) numeracion.getSelectedItem()));
        }
        panel.editor().requestFocusInWindow();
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

    /**
     * Enter dentro de una lista crea el siguiente ítem (o termina la lista si
     * el ítem está vacío); fuera de una lista hace un salto de línea normal.
     */
    private void saltoDeLinea(PanelDocumento panel, ActionEvent e) {
        JTextPane editor = panel.editor();
        if (!editor.isEditable()) {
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
        editor.getInputAttributes().addAttributes(Estilo.NORMAL.formatoDeLetra());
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
