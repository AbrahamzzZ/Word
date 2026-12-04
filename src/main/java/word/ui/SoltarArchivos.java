package word.ui;

import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.TransferHandler;

/**
 * Permite abrir archivos soltándolos sobre el editor (cada uno en su pestaña).
 * <p>
 * Envuelve al {@link TransferHandler} original del editor: los archivos
 * soltados se abren, y todo lo demás (copiar, cortar, pegar, soltar texto)
 * se le delega sin cambios.
 */
final class SoltarArchivos extends TransferHandler {

    private final TransferHandler original;
    private final Consumer<Path> alSoltar;

    /** @param alSoltar recibe cada archivo soltado; se llama después de terminar el arrastre */
    SoltarArchivos(TransferHandler original, Consumer<Path> alSoltar) {
        this.original = original;
        this.alSoltar = alSoltar;
    }

    private static boolean sonArchivosSoltados(TransferSupport soporte) {
        return soporte.isDrop() && soporte.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
    }

    @Override
    public boolean canImport(TransferSupport soporte) {
        if (sonArchivosSoltados(soporte)) {
            if ((soporte.getSourceDropActions() & COPY) != 0) {
                soporte.setDropAction(COPY);
            }
            return true;
        }
        return original.canImport(soporte);
    }

    @Override
    public boolean importData(TransferSupport soporte) {
        if (!sonArchivosSoltados(soporte)) {
            return original.importData(soporte);
        }
        try {
            @SuppressWarnings("unchecked")
            List<File> archivos = (List<File>) soporte.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
            if (archivos.isEmpty()) {
                return false;
            }
            List<Path> rutas = archivos.stream().map(File::toPath).toList();
            // Se abre después de terminar el arrastre: mostrar diálogos durante
            // el "drop" puede dejar bloqueado al Explorador de Windows.
            javax.swing.SwingUtilities.invokeLater(() -> rutas.forEach(alSoltar));
            return true;
        } catch (UnsupportedFlavorException | IOException e) {
            return false;
        }
    }

    @Override
    public int getSourceActions(JComponent componente) {
        return original.getSourceActions(componente);
    }

    @Override
    public void exportToClipboard(JComponent componente, Clipboard portapapeles, int accion) {
        original.exportToClipboard(componente, portapapeles, accion);
    }
}
