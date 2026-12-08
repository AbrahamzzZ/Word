package word.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JTextPane;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.StyledDocument;
import word.documento.DisenoPagina;
import word.documento.EncabezadoPie;

/**
 * Impresión del documento y exportación a PDF.
 * <p>
 * Se imprimen exactamente las mismas hojas que se ven en pantalla al 100%:
 * el texto se reparte con las mismas medidas ({@link PanelHoja.Medidas}),
 * con los mismos márgenes y el mismo encabezado y pie. No se imprimen las
 * marcas de pantalla (cursor, selección, errores de ortografía, "Salto de
 * página").
 * <p>
 * El PDF se genera con una impresora PDF del sistema ("Microsoft Print to PDF"
 * en Windows), así que no hace falta ninguna librería extra.
 */
final class Impresion {

    private Impresion() {
    }

    /**
     * Muestra el diálogo de impresión e imprime.
     *
     * @param fuente fuente del texto que no tiene una propia (la del editor)
     * @param nombre nombre del trabajo en la cola de impresión
     */
    static void imprimir(StyledDocument doc, Font fuente, String nombre) throws PrinterException {
        try (Hojas hojas = new Hojas(doc, fuente)) {
            PrinterJob trabajo = trabajo(hojas, nombre);
            if (trabajo.printDialog()) {
                trabajo.print();
            }
        }
    }

    /**
     * Imprime en la impresora PDF del sistema, que pide dónde guardar el archivo.
     * Si no hay ninguna, avisa y abre el diálogo de impresión normal.
     */
    static void exportarPdf(StyledDocument doc, Font fuente, String nombre, Component padre) throws PrinterException {
        Optional<PrintService> impresoraPdf = buscarImpresoraPdf();
        if (impresoraPdf.isEmpty()) {
            JOptionPane.showMessageDialog(padre,
                    "No se encontró una impresora PDF en este equipo.\n"
                            + "En Windows se llama \"Microsoft Print to PDF\" y se puede activar en\n"
                            + "Configuración > Bluetooth y dispositivos > Impresoras y escáneres.\n\n"
                            + "Se abrirá el diálogo de impresión por si tienes otra.",
                    "Exportar a PDF", JOptionPane.INFORMATION_MESSAGE);
            imprimir(doc, fuente, nombre);
            return;
        }
        try (Hojas hojas = new Hojas(doc, fuente)) {
            PrinterJob trabajo = trabajo(hojas, nombre);
            trabajo.setPrintService(impresoraPdf.get());
            trabajo.print();
        }
    }

    /** Cuántas hojas tendría el documento impreso (para pruebas y para la vista previa). */
    static int contarHojas(StyledDocument doc, Font fuente) {
        try (Hojas hojas = new Hojas(doc, fuente)) {
            return hojas.total;
        }
    }

    /** Dibuja una hoja (desde 0) a escala de pantalla, como se imprimiría. Para pruebas. */
    static void dibujarHoja(StyledDocument doc, Font fuente, int indice, Graphics2D g) {
        try (Hojas hojas = new Hojas(doc, fuente)) {
            hojas.dibujar(g, indice);
        }
    }

    private static PrinterJob trabajo(Hojas hojas, String nombre) {
        PrinterJob trabajo = PrinterJob.getPrinterJob();
        trabajo.setJobName(nombre);
        // El papel se describe siempre en vertical; si la hoja es horizontal, Java la gira.
        DisenoPagina diseno = hojas.diseno;
        double corto = Math.min(diseno.ancho(), diseno.alto());
        double largo = Math.max(diseno.ancho(), diseno.alto());
        Paper papel = new Paper();
        papel.setSize(corto, largo);
        // Toda la hoja: los márgenes ya están dentro de lo que se dibuja.
        papel.setImageableArea(0, 0, corto, largo);
        PageFormat formato = trabajo.defaultPage();
        formato.setOrientation(diseno.horizontal() ? PageFormat.LANDSCAPE : PageFormat.PORTRAIT);
        formato.setPaper(papel);
        trabajo.setPrintable(hojas, formato);
        return trabajo;
    }

    private static Optional<PrintService> buscarImpresoraPdf() {
        return Arrays.stream(PrintServiceLookup.lookupPrintServices(null, null))
                .filter(s -> s.getName().toLowerCase(Locale.ROOT).contains("pdf"))
                .findFirst();
    }

    /**
     * Las hojas del documento, acomodadas en un editor aparte (sin mostrar)
     * con las medidas de la pantalla al 100%. Comparte el documento con el
     * editor de la ventana, por eso hay que cerrarlo al terminar.
     */
    static final class Hojas implements Printable, AutoCloseable {
        private final JTextPane editor = new JTextPane();
        private final DisenoPagina diseno;
        private final PanelHoja.Medidas medidas;
        private final Paginacion paginacion;
        private final EncabezadoPie encabezadoPie;
        private final int total;

        Hojas(StyledDocument doc, Font fuente) {
            diseno = DisenoPagina.de(doc);
            medidas = PanelHoja.Medidas.de(diseno, 1f);
            paginacion = medidas.paginacion();
            PanelHoja.Medidas m = medidas;
            editor.setEditorKit(new EditorKitConZoom());
            editor.putClientProperty(Paginacion.CLAVE, paginacion);
            editor.putClientProperty(VistasPaginadas.SIN_MARCAS, Boolean.TRUE);
            editor.setFont(fuente);
            editor.setOpaque(false);
            editor.setForeground(Color.BLACK);
            editor.setBorder(BorderFactory.createEmptyBorder(m.arriba(), m.izquierda(), m.abajo(), m.derecha()));
            editor.setStyledDocument(doc);
            editor.setSize(m.ancho(), Short.MAX_VALUE);
            int alto = editor.getPreferredSize().height;
            editor.setSize(m.ancho(), alto);
            encabezadoPie = EncabezadoPie.de(doc);
            total = paginacion.paginasPara(alto - m.arriba() - m.abajo());
        }

        @Override
        public int print(Graphics g, PageFormat formato, int indice) {
            if (indice >= total) {
                return NO_SUCH_PAGE;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.scale(72.0 / 96, 72.0 / 96); // de píxeles de pantalla a puntos de impresora
                dibujar(g2, indice);
            } finally {
                g2.dispose();
            }
            return PAGE_EXISTS;
        }

        /** Dibuja la hoja {@code indice} en {@code g}, con la esquina de la hoja en (0, 0). */
        void dibujar(Graphics2D g, int indice) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.clipRect(0, 0, medidas.ancho(), medidas.alto());
                PanelHoja.dibujarEncabezadoYPie(g2, encabezadoPie, medidas, 1f, 0, 0,
                        indice + 1, total);
                // En el editor las hojas están una debajo de otra; se sube hasta la que toca.
                g2.translate(0, -indice * paginacion.paso());
                editor.print(g2);
            } finally {
                g2.dispose();
            }
        }

        /** Cuántas hojas hay. */
        int total() {
            return total;
        }

        /** Ancho de una hoja, en píxeles de pantalla al 100%. */
        int ancho() {
            return medidas.ancho();
        }

        int alto() {
            return medidas.alto();
        }

        @Override
        public void close() {
            editor.setStyledDocument(new DefaultStyledDocument()); // suelta el documento compartido
        }
    }
}
