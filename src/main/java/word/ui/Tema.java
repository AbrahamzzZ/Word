package word.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Window;
import java.util.Arrays;
import java.util.prefs.Preferences;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;
import javax.swing.plaf.FontUIResource;

/**
 * Tema visual claro u oscuro.
 * <p>
 * Usa FlatLaf (dependencia del pom); si no está, la app usa el tema del
 * sistema y el modo oscuro queda deshabilitado. Los colores propios de la
 * app (cinta, barra de estado, fondo de la hoja) se piden aquí cada vez que
 * se pintan, así que cambian solos al cambiar de tema.
 * <p>
 * La hoja sigue siendo blanca en modo oscuro, como en Word: el documento se
 * ve igual a como se imprime.
 */
public final class Tema {

    private static final String CLARO = "com.formdev.flatlaf.FlatLightLaf";
    private static final String OSCURO = "com.formdev.flatlaf.FlatDarkLaf";
    private static final String PREFERENCIA = "modoOscuro";
    private static final Preferences PREFERENCIAS = Preferences.userNodeForPackage(Tema.class);

    private static boolean oscuro;
    /**
     * Menús desplegables y diálogos que se crean una vez y se reutilizan: mientras
     * están cerrados no cuelgan de ninguna ventana, así que hay que avisarles
     * aparte cuando cambia el tema.
     */
    private static final java.util.Set<Component> SUELTOS =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private Tema() {
    }

    /** Aplica el tema guardado. Se llama una vez al arrancar, antes de crear ventanas. */
    public static void instalar() {
        UIManager.put("Component.arc", 6);
        UIManager.put("Button.arc", 6);
        UIManager.put("TextComponent.arc", 6);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("TitlePane.unifiedBackground", true);
        UIManager.put("TabbedPane.showTabSeparators", true);
        if (!usar(PREFERENCIAS.getBoolean(PREFERENCIA, false))) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
                // Si falla, Swing usa su apariencia por defecto.
            }
        }
        usarFuenteDeInterfaz("Segoe UI", 13);
        textosEnEspanol();
    }

    /**
     * Las versiones recientes de Java ya no traen los textos de Swing en
     * español (diálogos de archivos, botones Sí/No...): se ponen aquí.
     */
    private static void textosEnEspanol() {
        String[][] textos = {
            {"OptionPane.yesButtonText", "Sí"},
            {"OptionPane.noButtonText", "No"},
            {"OptionPane.cancelButtonText", "Cancelar"},
            {"OptionPane.okButtonText", "Aceptar"},
            {"OptionPane.inputDialogTitle", "Entrada"},
            {"OptionPane.messageDialogTitle", "Mensaje"},
            {"FileChooser.openButtonText", "Abrir"},
            {"FileChooser.saveButtonText", "Guardar"},
            {"FileChooser.cancelButtonText", "Cancelar"},
            {"FileChooser.openButtonToolTipText", "Abrir el archivo seleccionado"},
            {"FileChooser.saveButtonToolTipText", "Guardar con este nombre"},
            {"FileChooser.cancelButtonToolTipText", "Cerrar sin elegir"},
            {"FileChooser.openDialogTitleText", "Abrir"},
            {"FileChooser.saveDialogTitleText", "Guardar"},
            {"FileChooser.lookInLabelText", "Carpeta:"}, // igual en abrir y guardar: Swing no siempre actualiza esta etiqueta
            {"FileChooser.saveInLabelText", "Carpeta:"},
            {"FileChooser.fileNameLabelText", "Nombre de archivo:"},
            {"FileChooser.folderNameLabelText", "Nombre de carpeta:"},
            {"FileChooser.filesOfTypeLabelText", "Tipo de archivo:"},
            {"FileChooser.acceptAllFileFilterText", "Todos los archivos"},
            {"FileChooser.upFolderToolTipText", "Subir un nivel"},
            {"FileChooser.homeFolderToolTipText", "Inicio"},
            {"FileChooser.newFolderToolTipText", "Crear carpeta nueva"},
            {"FileChooser.listViewButtonToolTipText", "Lista"},
            {"FileChooser.detailsViewButtonToolTipText", "Detalles"},
            {"FileChooser.fileNameHeaderText", "Nombre"},
            {"FileChooser.fileSizeHeaderText", "Tamaño"},
            {"FileChooser.fileTypeHeaderText", "Tipo"},
            {"FileChooser.fileDateHeaderText", "Modificado"},
            {"FileChooser.newFolderErrorText", "No se pudo crear la carpeta"},
            {"FileChooser.directoryOpenButtonText", "Abrir"},
            {"ColorChooser.okText", "Aceptar"},
            {"ColorChooser.cancelText", "Cancelar"},
            {"ColorChooser.resetText", "Restablecer"},
            {"ColorChooser.previewText", "Vista previa"},
            {"ColorChooser.swatchesNameText", "Muestras"},
            {"ColorChooser.swatchesRecentText", "Recientes:"},
        };
        for (String[] t : textos) {
            UIManager.put(t[0], t[1]);
        }
    }

    /** {@code true} si FlatLaf está disponible (sin él no hay modo oscuro). */
    static boolean disponible() {
        try {
            Class.forName(OSCURO, false, Tema.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static boolean esOscuro() {
        return oscuro;
    }

    /** Cambia de tema, actualiza todas las ventanas abiertas y recuerda la elección. */
    static void cambiar(boolean modoOscuro) {
        if (modoOscuro == oscuro || !usar(modoOscuro)) {
            return;
        }
        PREFERENCIAS.putBoolean(PREFERENCIA, modoOscuro);
        for (Window ventana : Window.getWindows()) {
            SwingUtilities.updateComponentTreeUI(ventana);
        }
        for (Component suelto : java.util.List.copyOf(SUELTOS)) {
            SwingUtilities.updateComponentTreeUI(suelto);
        }
    }

    /**
     * Registra un componente que no siempre está dentro de una ventana (un menú
     * desplegable, un selector de archivos) para que también cambie de tema.
     */
    static <T extends Component> T seguir(T componente) {
        SUELTOS.add(componente);
        return componente;
    }

    private static boolean usar(boolean modoOscuro) {
        try {
            UIManager.setLookAndFeel(modoOscuro ? OSCURO : CLARO);
            oscuro = modoOscuro;
            return true;
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            return false;
        }
    }

    private static void usarFuenteDeInterfaz(String nombre, int tamanio) {
        boolean existe = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames()).contains(nombre);
        if (!existe) {
            return;
        }
        FontUIResource fuente = new FontUIResource(nombre, Font.PLAIN, tamanio);
        UIManager.getLookAndFeelDefaults().keySet().stream()
                .filter(clave -> clave.toString().endsWith(".font"))
                .toList()
                .forEach(clave -> UIManager.put(clave, fuente));
        UIManager.put("defaultFont", fuente); // FlatLaf
    }

    // -------------------------------------------------------------- colores

    /** Fondo de la cinta de opciones y de la barra de estado. */
    static Color fondoBarras() {
        return oscuro ? new Color(0x2B, 0x2D, 0x30) : new Color(0xF5, 0xF6, 0xF8);
    }

    /** Líneas que separan grupos y barras. */
    static Color linea() {
        return oscuro ? new Color(0x45, 0x48, 0x4D) : new Color(0xD8, 0xDB, 0xE0);
    }

    /** Texto poco destacado (nombres de grupo, barra de estado). */
    static Color textoSecundario() {
        return oscuro ? new Color(0xA8, 0xAB, 0xB2) : new Color(0x55, 0x5B, 0x66);
    }

    /** Fondo alrededor de la hoja. */
    static Color fondoEscritorio() {
        return oscuro ? new Color(0x1E, 0x1F, 0x22) : new Color(0xE6, 0xE8, 0xEC);
    }

    /** Íconos dibujados con código. */
    static Color iconos() {
        return oscuro ? new Color(0xD0, 0xD3, 0xD8) : new Color(0x3C, 0x3C, 0x3C);
    }

    // ------------------------------------------------ componentes con colores

    /** Panel con el fondo de las barras (cambia con el tema). */
    static JPanel panelDeBarra(java.awt.LayoutManager layout) {
        return new JPanel(layout) {
            @Override
            public Color getBackground() {
                return fondoBarras();
            }
        };
    }

    /** Etiqueta en color secundario (cambia con el tema). */
    static JLabel etiquetaSecundaria(String texto, int alineacion) {
        return new JLabel(texto, alineacion) {
            @Override
            public Color getForeground() {
                return textoSecundario();
            }
        };
    }

    /** Línea vertical de 1 píxel para separar botones. */
    static JPanel separadorVertical(int alto) {
        JPanel linea = new JPanel() {
            @Override
            public Color getBackground() {
                return linea();
            }
        };
        linea.setPreferredSize(new java.awt.Dimension(1, alto));
        return linea;
    }

    /** Borde de una línea en los lados indicados, con el color del tema. */
    static Border borde(int arriba, int izquierda, int abajo, int derecha) {
        return new Border() {
            @Override
            public void paintBorder(Component c, Graphics g, int x, int y, int ancho, int alto) {
                g.setColor(linea());
                if (arriba > 0) {
                    g.fillRect(x, y, ancho, arriba);
                }
                if (abajo > 0) {
                    g.fillRect(x, y + alto - abajo, ancho, abajo);
                }
                if (izquierda > 0) {
                    g.fillRect(x, y, izquierda, alto);
                }
                if (derecha > 0) {
                    g.fillRect(x + ancho - derecha, y, derecha, alto);
                }
            }

            @Override
            public Insets getBorderInsets(Component c) {
                return new Insets(arriba, izquierda, abajo, derecha);
            }

            @Override
            public boolean isBorderOpaque() {
                return true;
            }
        };
    }
}
