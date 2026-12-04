package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.ImageIcon;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import word.documento.EdicionTexto;
import word.documento.Imagenes;

class ServicioArchivosTest {

    @TempDir
    Path carpeta;

    private static StyledDocument documentoConFormato() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Título\nTexto en negrita y rojo", null);
        SimpleAttributeSet formato = new SimpleAttributeSet();
        StyleConstants.setBold(formato, true);
        StyleConstants.setForeground(formato, Color.RED);
        doc.setCharacterAttributes(7, 5, formato, false);
        SimpleAttributeSet centrado = new SimpleAttributeSet();
        StyleConstants.setAlignment(centrado, StyleConstants.ALIGN_CENTER);
        doc.setParagraphAttributes(0, 1, centrado, false);
        return doc;
    }

    @ParameterizedTest
    @EnumSource(Formato.class)
    void guardarYAbrirConservaElTexto(Formato formato) throws Exception {
        Path archivo = carpeta.resolve("prueba." + formato.extension());
        ServicioArchivos.guardar(documentoConFormato(), archivo);

        StyledDocument leido = ServicioArchivos.abrir(archivo);
        String texto = leido.getText(0, leido.getLength()).stripTrailing();
        assertEquals("Título\nTexto en negrita y rojo", texto);
    }

    @ParameterizedTest
    @EnumSource(value = Formato.class, names = {"RTF", "DOCX"})
    void guardarYAbrirConservaElFormato(Formato formato) throws Exception {
        Path archivo = carpeta.resolve("prueba." + formato.extension());
        ServicioArchivos.guardar(documentoConFormato(), archivo);

        StyledDocument leido = ServicioArchivos.abrir(archivo);
        AttributeSet negrita = leido.getCharacterElement(8).getAttributes();
        assertTrue(StyleConstants.isBold(negrita));
        assertEquals(Color.RED, StyleConstants.getForeground(negrita));
        assertEquals(StyleConstants.ALIGN_CENTER,
                StyleConstants.getAlignment(leido.getParagraphElement(0).getAttributes()));
    }

    @Test
    void docxConservaImagenesYSangria() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "• ítem", null);
        doc.insertString(doc.getLength(), " ", Imagenes.comoAtributos(
                new ImageIcon(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB))));
        SimpleAttributeSet sangria = new SimpleAttributeSet();
        StyleConstants.setLeftIndent(sangria, 24f);
        doc.setParagraphAttributes(0, 1, sangria, false);

        Path archivo = carpeta.resolve("con-imagen.docx");
        ServicioArchivos.guardar(doc, archivo);
        StyledDocument leido = ServicioArchivos.abrir(archivo);

        assertTrue(EdicionTexto.contieneImagenes(leido));
        assertEquals(24f, StyleConstants.getLeftIndent(leido.getParagraphElement(0).getAttributes()));
        assertTrue(leido.getText(0, leido.getLength()).startsWith("• ítem"));
    }

    @Test
    void abreTxtEnWindows1252() throws Exception {
        Path archivo = carpeta.resolve("antiguo.txt");
        Files.write(archivo, "año\r\nñandú".getBytes("windows-1252"));
        StyledDocument leido = ServicioArchivos.abrir(archivo);
        assertEquals("año\nñandú", leido.getText(0, leido.getLength()));
    }

    @Test
    void guardaTxtEnUtf8() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "canción", null);
        Path archivo = carpeta.resolve("nuevo.txt");
        ServicioArchivos.guardar(doc, archivo);
        assertEquals("canción", Files.readString(archivo, StandardCharsets.UTF_8));
    }

    @Test
    void formatoSegunExtension() {
        assertEquals(Formato.DOCX, Formato.de(Path.of("a/INFORME.DOCX")));
        assertEquals(Formato.RTF, Formato.de(Path.of("nota.rtf")));
        assertEquals(Formato.TXT, Formato.de(Path.of("codigo.java")));
        assertEquals(Path.of("nota.rtf"), Formato.RTF.conExtension(Path.of("nota")));
        assertEquals(Path.of("nota.rtf"), Formato.RTF.conExtension(Path.of("nota.rtf")));
    }
}
