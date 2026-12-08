package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import word.documento.Tablas;
import word.documento.Tablas.Celda;
import word.documento.Tablas.Combinacion;
import word.documento.Tablas.Fila;
import word.documento.Tablas.Rango;

/** Tablas en .docx (y convertidas a texto en .txt y .rtf). */
class DocxTablasTest {

    @TempDir
    Path carpeta;

    /** "Antes", una tabla de 3 x 3 (con celdas combinadas, sombra y una celda en negrita) y "Después". */
    private static DefaultStyledDocument documento() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Antes\nDespués", null);
        List<Fila> nuevas = Tablas.nueva(3, 3, 450);
        List<Fila> filas = new ArrayList<>();
        String[] letras = {"a", "b", "c", "d", "e", "f", "g", "h", "i"};
        for (int f = 0; f < 3; f++) {
            List<Celda> celdas = new ArrayList<>();
            for (int c = 0; c < 3; c++) {
                celdas.add(Celda.conTexto(letras[f * 3 + c]));
            }
            filas.add(nuevas.get(f).conCeldas(celdas));
        }
        int pos = Tablas.insertar(doc, 6, filas);
        Tablas.cambiarAnchos(doc, pos, new float[] {100, 150, 200});
        Tablas.combinar(doc, pos, new Rango(0, 0, 0, 1));     // "a\nb" a lo ancho
        Tablas.combinar(doc, pos, new Rango(1, 2, 2, 2));     // "f\ni" hacia abajo
        Tablas.sombrear(doc, pos, new Rango(2, 2, 0, 0), new Color(0xFFF2CC));
        // "e" en negrita
        DefaultStyledDocument negrita = Tablas.contenidoNuevo();
        SimpleAttributeSet formato = new SimpleAttributeSet();
        StyleConstants.setBold(formato, true);
        negrita.insertString(0, "e", formato);
        Tablas.reemplazarCelda(doc, pos + 2, 1, negrita);
        return doc;
    }

    private static StyledDocument idaYVuelta(StyledDocument doc) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        FormatoDocx.escribir(doc, salida);
        return FormatoDocx.leer(new ByteArrayInputStream(salida.toByteArray()));
    }

    private static List<Fila> filasDe(StyledDocument doc) {
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            int pos = Tablas.posicionDeFila(doc, raiz.getElement(i));
            if (pos >= 0) {
                return Tablas.filas(doc, Tablas.filasDeTabla(doc, pos));
            }
        }
        return List.of();
    }

    @Test
    void laTablaSeConservaAlGuardarComoDocx() throws Exception {
        StyledDocument leido = idaYVuelta(documento());
        String texto = leido.getText(0, leido.getLength());
        assertTrue(texto.startsWith("Antes\n"), texto);
        assertTrue(texto.endsWith("\nDespués"), texto);

        List<Fila> filas = filasDe(leido);
        assertEquals(3, filas.size());
        Fila primera = filas.get(0);
        assertEquals(3, primera.columnas());
        assertEquals(100f, primera.anchos()[0], 0.5f);
        assertEquals(200f, primera.anchos()[2], 0.5f);
        assertTrue(primera.bordes());

        assertEquals(2, primera.celdas().size());
        assertEquals(2, primera.celdas().get(0).columnas());
        assertEquals("a\nb", primera.celdas().get(0).texto());

        Fila segunda = filas.get(1);
        assertEquals("e", segunda.celdas().get(1).texto());
        assertTrue(StyleConstants.isBold(segunda.celdas().get(1).contenido().getCharacterElement(0).getAttributes()));
        assertEquals(Combinacion.INICIO, segunda.celdas().get(2).vertical());
        assertEquals("f\ni", segunda.celdas().get(2).texto());

        Fila tercera = filas.get(2);
        assertEquals(Combinacion.CONTINUA, tercera.celdas().get(2).vertical());
        assertEquals(new Color(0xFFF2CC), tercera.celdas().get(0).fondo());
        assertEquals("g", tercera.celdas().get(0).texto());
    }

    @Test
    void unaTablaSinBordesSigueSinBordes() throws Exception {
        DefaultStyledDocument doc = documento();
        Tablas.ponerBordes(doc, 6, false);
        assertFalse(filasDe(idaYVuelta(doc)).get(0).bordes());
    }

    @Test
    void elArchivoTieneUnaTablaDeWordDeVerdad() throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        FormatoDocx.escribir(documento(), salida);
        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(salida.toByteArray()))) {
            assertEquals(1, docx.getTables().size());
            XWPFTable tabla = docx.getTables().get(0);
            assertEquals(3, tabla.getRows().size());
            assertEquals("e", tabla.getRow(1).getCell(1).getText());
            assertEquals("FFF2CC", tabla.getRow(2).getCell(0).getColor());
            assertEquals(2, docx.getParagraphs().size()); // "Antes" y "Después"
        }
    }

    @Test
    void enTxtYRtfLaTablaQuedaComoTexto() throws Exception {
        Path txt = carpeta.resolve("tabla.txt");
        ServicioArchivos.guardar(documento(), txt);
        String texto = Files.readString(txt).replace("\r\n", "\n");
        assertTrue(texto.contains("Antes\na b\tc\n"), texto); // "a" y "b" combinadas en una celda
        assertTrue(texto.contains("g\th\t"), texto);

        Path rtf = carpeta.resolve("tabla.rtf");
        ServicioArchivos.guardar(documento(), rtf);
        StyledDocument leido = ServicioArchivos.abrir(rtf);
        assertFalse(Tablas.contiene(leido));
        assertTrue(leido.getText(0, leido.getLength()).contains("d\te"));
    }

    /** Un manual real con muchas tablas: se leen todas y vuelven a guardarse iguales. */
    @Test
    void leeLasTablasDeUnDocumentoReal() throws Exception {
        Path manual = Path.of("C:/Users/afarfan/Documents/repo/Moodle-Backend/docs/Manual_Tecnico.docx");
        assumeTrue(Files.exists(manual));
        int tablasEnWord;
        try (InputStream entrada = Files.newInputStream(manual); XWPFDocument docx = new XWPFDocument(entrada)) {
            tablasEnWord = docx.getTables().size();
        }
        StyledDocument doc;
        try (InputStream entrada = Files.newInputStream(manual)) {
            doc = FormatoDocx.leer(entrada);
        }
        assertEquals(tablasEnWord, contarTablas(doc));
        assertEquals(tablasEnWord, contarTablas(idaYVuelta(doc)));
    }

    private static int contarTablas(StyledDocument doc) {
        int tablas = 0;
        long anterior = 0;
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            int pos = Tablas.posicionDeFila(doc, raiz.getElement(i));
            long id = pos >= 0 ? Tablas.filaEn(doc, pos).tabla() : 0;
            if (id != 0 && id != anterior) {
                tablas++;
            }
            anterior = id;
        }
        return tablas;
    }
}
