package word.ui;

import java.awt.Component;
import java.awt.print.PrinterException;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.swing.JOptionPane;
import javax.swing.JTextPane;

/**
 * Impresión del documento y exportación a PDF.
 * <p>
 * El PDF se genera con una impresora PDF del sistema ("Microsoft Print to PDF"
 * en Windows), así que no hace falta ninguna librería extra.
 */
final class Impresion {

    private static final MessageFormat PIE_DE_PAGINA = new MessageFormat("Página {0}");

    private Impresion() {
    }

    /** Muestra el diálogo de impresión e imprime. */
    static void imprimir(JTextPane editor) throws PrinterException {
        editor.print(null, PIE_DE_PAGINA, true, null, null, true);
    }

    /**
     * Imprime en la impresora PDF del sistema, que pide dónde guardar el archivo.
     * Si no hay ninguna, avisa y abre el diálogo de impresión normal.
     */
    static void exportarPdf(JTextPane editor, Component padre) throws PrinterException {
        Optional<PrintService> impresoraPdf = buscarImpresoraPdf();
        if (impresoraPdf.isEmpty()) {
            JOptionPane.showMessageDialog(padre,
                    "No se encontró una impresora PDF en este equipo.\n"
                            + "En Windows se llama \"Microsoft Print to PDF\" y se puede activar en\n"
                            + "Configuración > Bluetooth y dispositivos > Impresoras y escáneres.\n\n"
                            + "Se abrirá el diálogo de impresión por si tienes otra.",
                    "Exportar a PDF", JOptionPane.INFORMATION_MESSAGE);
            imprimir(editor);
            return;
        }
        editor.print(null, PIE_DE_PAGINA, false, impresoraPdf.get(), null, true);
    }

    private static Optional<PrintService> buscarImpresoraPdf() {
        return Arrays.stream(PrintServiceLookup.lookupPrintServices(null, null))
                .filter(s -> s.getName().toLowerCase(Locale.ROOT).contains("pdf"))
                .findFirst();
    }
}
