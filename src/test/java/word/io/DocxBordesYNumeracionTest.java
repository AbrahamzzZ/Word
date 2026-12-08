package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.StyledDocument;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import word.documento.BordesParrafo;
import word.documento.EncabezadoPie;
import word.documento.Estilo;
import word.documento.NumeracionTitulos;

/** Bordes, sombreado y títulos numerados en .docx. */
class DocxBordesYNumeracionTest {

    private static byte[] escribir(StyledDocument doc) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        FormatoDocx.escribir(doc, salida);
        return salida.toByteArray();
    }

    @Test
    void bordesYSombreadoSeConservan() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Caja\nSubrayado\nNada", null);
        BordesParrafo.ponerBorde(doc, 0, 1, BordesParrafo.Borde.CUADRO);
        BordesParrafo.sombrear(doc, 0, 1, new Color(0xFF, 0xF2, 0xCC));
        BordesParrafo.ponerBorde(doc, 6, 6, BordesParrafo.Borde.ABAJO);

        StyledDocument leido = FormatoDocx.leer(new ByteArrayInputStream(escribir(doc)));
        assertEquals(BordesParrafo.Borde.CUADRO, BordesParrafo.borde(leido.getParagraphElement(0).getAttributes()));
        assertEquals(new Color(0xFF, 0xF2, 0xCC), BordesParrafo.sombra(leido.getParagraphElement(0).getAttributes()));
        assertEquals(BordesParrafo.Borde.ABAJO, BordesParrafo.borde(leido.getParagraphElement(6).getAttributes()));
        assertEquals(BordesParrafo.Borde.NINGUNO, BordesParrafo.borde(leido.getParagraphElement(16).getAttributes()));
    }

    @Test
    void losTitulosNumeradosSeGuardanComoListaDeWord() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Uno\nDos\nTexto", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        Estilo.TITULO_2.aplicar(doc, 4, 4);
        NumeracionTitulos.setActiva(doc, true);
        byte[] bytes = escribir(doc);

        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            assertNotNull(docx.getParagraphs().get(0).getNumID());
            assertEquals(1, docx.getParagraphs().get(1).getNumIlvl().intValue());
            assertNull(docx.getParagraphs().get(2).getNumID());
        }
        assertTrue(NumeracionTitulos.activa(FormatoDocx.leer(new ByteArrayInputStream(bytes))));

        NumeracionTitulos.setActiva(doc, false);
        assertFalse(NumeracionTitulos.activa(FormatoDocx.leer(new ByteArrayInputStream(escribir(doc)))));
    }

    @Test
    void encabezadoDistintoEnLaPrimeraHojaYEnLasPares() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Texto", null);
        EncabezadoPie original = new EncabezadoPie("Manual", "Empresa", EncabezadoPie.Numeracion.PAGINA,
                new EncabezadoPie.Textos("", "Portada"), new EncabezadoPie.Textos("Capítulo", ""));
        original.aplicarA(doc);
        byte[] bytes = escribir(doc);
        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            assertTrue(docx.getDocument().getBody().getSectPr().isSetTitlePg());
        }
        assertEquals(original, EncabezadoPie.de(FormatoDocx.leer(new ByteArrayInputStream(bytes))));

        // Sin variantes, el .docx no las inventa.
        EncabezadoPie simple = new EncabezadoPie("Manual", "", EncabezadoPie.Numeracion.NUMERO);
        simple.aplicarA(doc);
        assertEquals(simple, EncabezadoPie.de(FormatoDocx.leer(new ByteArrayInputStream(escribir(doc)))));
    }

    @Test
    void textosDeCadaHoja() {
        EncabezadoPie e = new EncabezadoPie("Común", "Pie", EncabezadoPie.Numeracion.NUMERO,
                new EncabezadoPie.Textos("Portada", ""), new EncabezadoPie.Textos("Par", "Pie par"));
        assertEquals("Portada", e.textos(1).encabezado());
        assertEquals("", e.numero(1, 5));
        assertEquals("Par", e.textos(2).encabezado());
        assertEquals("2", e.numero(2, 5));
        assertEquals("Común", e.textos(3).encabezado());
        assertEquals("Pie", e.textos(3).pie());
    }
}
