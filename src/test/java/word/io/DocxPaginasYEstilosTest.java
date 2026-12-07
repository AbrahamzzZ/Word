package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.apache.poi.xwpf.usermodel.BreakType;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import word.documento.EncabezadoPie;
import word.documento.Espaciado;
import word.documento.Estilo;
import word.documento.SaltoDePagina;

/** Saltos de página, títulos, espaciado y encabezado/pie al guardar y abrir .docx. */
class DocxPaginasYEstilosTest {

    @TempDir
    Path carpeta;

    private StyledDocument guardarYAbrir(StyledDocument doc, String nombre) throws Exception {
        Path archivo = carpeta.resolve(nombre);
        ServicioArchivos.guardar(doc, archivo);
        return ServicioArchivos.abrir(archivo);
    }

    private static String texto(StyledDocument doc) throws Exception {
        return doc.getText(0, doc.getLength());
    }

    private static AttributeSet parrafoCon(StyledDocument doc, String fragmento) throws Exception {
        return doc.getParagraphElement(texto(doc).indexOf(fragmento)).getAttributes();
    }

    @Test
    void conservaLosSaltosDePagina() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno dos", null);
        SaltoDePagina.insertar(doc, 3); // en medio del párrafo: lo corta

        assertEquals("uno\n\f\n dos", texto(doc));
        StyledDocument leido = guardarYAbrir(doc, "saltos.docx");
        assertEquals("uno\n\f\n dos", texto(leido));
    }

    @Test
    void elSaltoSeGuardaComoSaltoDeWord() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\f\ndos", null);
        Path archivo = carpeta.resolve("word.docx");
        ServicioArchivos.guardar(doc, archivo);

        try (InputStream entrada = Files.newInputStream(archivo); XWPFDocument docx = new XWPFDocument(entrada)) {
            XWPFParagraph primero = docx.getParagraphs().get(0);
            assertEquals("uno", primero.getRuns().get(0).text());
            assertEquals(BreakType.PAGE.getValue(),
                    primero.getRuns().get(1).getCTR().getBrArray(0).getType().intValue());
            assertEquals(12240, ((java.math.BigInteger) docx.getDocument().getBody().getSectPr().getPgSz().getW())
                    .intValue(), "hoja carta");
        }
    }

    @Test
    void leeTextoDespuesDeUnSaltoEnElMismoParrafo() throws Exception {
        // Word suele poner el salto al comienzo del párrafo siguiente.
        Path archivo = carpeta.resolve("de-word.docx");
        try (XWPFDocument docx = new XWPFDocument()) {
            docx.createParagraph().createRun().setText("Antes");
            XWPFParagraph p = docx.createParagraph();
            p.createRun().addBreak(BreakType.PAGE);
            p.createRun().setText("Después");
            try (var salida = Files.newOutputStream(archivo)) {
                docx.write(salida);
            }
        }
        assertEquals("Antes\n\f\nDespués", texto(ServicioArchivos.abrir(archivo)));
    }

    @Test
    void conservaLosTitulos() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Capítulo\nTexto\nSección", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        Estilo.TITULO_2.aplicar(doc, 16, 16);

        StyledDocument leido = guardarYAbrir(doc, "titulos.docx");

        assertEquals(Estilo.TITULO_1, Estilo.de(parrafoCon(leido, "Capítulo")));
        assertEquals(Estilo.NORMAL, Estilo.de(parrafoCon(leido, "Texto")));
        assertEquals(Estilo.TITULO_2, Estilo.de(parrafoCon(leido, "Sección")));
        AttributeSet letra = leido.getCharacterElement(1).getAttributes();
        assertTrue(StyleConstants.isBold(letra));
        assertEquals(24, StyleConstants.getFontSize(letra));
        assertEquals(Estilo.TITULO_1.color(), StyleConstants.getForeground(letra));
        assertEquals(18f, StyleConstants.getSpaceAbove(parrafoCon(leido, "Capítulo")), 0.01f);
    }

    @Test
    void conservaElInterlineadoYElEspacioEntreParrafos() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Primero\nSegundo", null);
        Espaciado.setInterlineado(doc, 0, 0, 1.5f);
        Espaciado.setEspacio(doc, 0, 0, true, Espaciado.ESPACIO_ANTES);
        Espaciado.setEspacio(doc, 0, 0, false, Espaciado.ESPACIO_DESPUES);

        StyledDocument leido = guardarYAbrir(doc, "espaciado.docx");

        AttributeSet primero = parrafoCon(leido, "Primero");
        assertEquals(1.5f, Espaciado.interlineado(primero), 0.01f);
        assertEquals(12f, StyleConstants.getSpaceAbove(primero), 0.01f);
        assertEquals(8f, StyleConstants.getSpaceBelow(primero), 0.01f);
        assertEquals(1f, Espaciado.interlineado(parrafoCon(leido, "Segundo")), 0.01f);
    }

    @Test
    void conservaElEncabezadoYElPie() throws Exception {
        for (EncabezadoPie.Numeracion numeracion : EncabezadoPie.Numeracion.values()) {
            for (String pie : new String[] {"", "Confidencial"}) {
                DefaultStyledDocument doc = new DefaultStyledDocument();
                doc.insertString(0, "Texto", null);
                EncabezadoPie original = new EncabezadoPie("Manual técnico", pie, numeracion);
                original.aplicarA(doc);

                StyledDocument leido = guardarYAbrir(doc, "encabezado-" + numeracion + pie + ".docx");

                assertEquals(original, EncabezadoPie.de(leido), numeracion + " / '" + pie + "'");
                assertEquals("Texto", texto(leido));
            }
        }
    }

    @Test
    void sinEncabezadoNoSeAgregaNada() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Texto", null);
        assertEquals(EncabezadoPie.NINGUNO, EncabezadoPie.de(guardarYAbrir(doc, "simple.docx")));
    }

    @Test
    void txtConservaLosSaltosDePagina() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\n\f\ndos", null);
        StyledDocument leido = guardarYAbrir(doc, "saltos.txt");
        assertEquals("uno\n\f\ndos", texto(leido).stripTrailing());
        Element salto = leido.getDefaultRootElement().getElement(1);
        assertTrue(SaltoDePagina.terminaConSalto(leido, salto));
    }
}
