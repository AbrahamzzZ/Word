package word.io;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.StyledDocument;
import javax.swing.text.rtf.RTFEditorKit;

/**
 * Abre y guarda documentos en disco. Elige el formato según la extensión
 * del archivo (ver {@link Formato}).
 */
public final class ServicioArchivos {

    /** Codificación usada por los .txt de Windows que no están en UTF-8. */
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private ServicioArchivos() {
    }

    public static StyledDocument abrir(Path archivo) throws IOException {
        Formato formato = Formato.de(archivo);
        try (InputStream entrada = Files.newInputStream(archivo)) {
            return switch (formato) {
                case RTF -> leerRtf(entrada);
                case DOCX -> FormatoDocx.leer(entrada);
                case TXT -> leerTxt(archivo);
            };
        }
    }

    public static void guardar(StyledDocument doc, Path archivo) throws IOException {
        Formato formato = Formato.de(archivo);
        // Se escribe primero en un temporal: si algo falla, el archivo original queda intacto.
        Path temporal = Files.createTempFile(archivo.toAbsolutePath().getParent(), ".word-", ".tmp");
        try {
            try (OutputStream salida = Files.newOutputStream(temporal)) {
                switch (formato) {
                    case RTF -> escribirRtf(doc, salida);
                    case DOCX -> FormatoDocx.escribir(doc, salida);
                    case TXT -> salida.write(textoDe(doc).getBytes(StandardCharsets.UTF_8));
                }
            }
            Files.move(temporal, archivo, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private static StyledDocument leerRtf(InputStream entrada) throws IOException {
        RTFEditorKit kit = new RTFEditorKit();
        StyledDocument doc = (StyledDocument) kit.createDefaultDocument();
        try {
            kit.read(entrada, doc, 0);
        } catch (BadLocationException e) {
            throw new IOException("El archivo RTF está dañado", e);
        }
        return doc;
    }

    private static void escribirRtf(StyledDocument doc, OutputStream salida) throws IOException {
        try {
            StyledDocument sinTablas = word.documento.Tablas.contiene(doc) ? word.documento.Tablas.conTablasComoTexto(doc) : doc;
            new RTFEditorKit().write(salida, sinTablas, 0, sinTablas.getLength());
        } catch (BadLocationException e) {
            throw new IOException(e);
        }
    }

    private static StyledDocument leerTxt(Path archivo) throws IOException {
        String texto;
        try {
            texto = Files.readString(archivo, StandardCharsets.UTF_8);
        } catch (CharacterCodingException e) {
            texto = Files.readString(archivo, WINDOWS_1252);
        }
        texto = texto.replace("\r\n", "\n").replace('\r', '\n');
        DefaultStyledDocument doc = new DefaultStyledDocument();
        try {
            doc.insertString(0, texto, null);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        return doc;
    }

    private static String textoDe(StyledDocument doc) {
        // Las tablas se escriben como texto: las celdas separadas por tabulaciones.
        return word.documento.Tablas.textoPlano(doc).replace("\n", System.lineSeparator());
    }
}
