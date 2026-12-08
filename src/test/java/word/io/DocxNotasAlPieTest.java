package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyledDocument;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import word.documento.NotasAlPie;

/** Notas al pie: numeración automática y .docx. */
class DocxNotasAlPieTest {

    private static DefaultStyledDocument documento() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Primera frase.\nSegunda frase.", null);
        NotasAlPie.insertar(doc, 13, "Fuente: censo 2020.", SimpleAttributeSet.EMPTY);   // "frase*."
        NotasAlPie.insertar(doc, 8, "Antes de la otra.", SimpleAttributeSet.EMPTY);      // "Primera *frase"
        return doc;
    }

    @Test
    void seNumeranPorOrden() throws Exception {
        DefaultStyledDocument doc = documento();
        List<NotasAlPie.Nota> notas = NotasAlPie.notas(doc);
        assertEquals(2, notas.size());
        assertEquals("Antes de la otra.", notas.get(0).texto());
        assertEquals(1, notas.get(0).numero());
        assertEquals(2, NotasAlPie.numero(doc, notas.get(1).posicion()));
        assertEquals(List.of(notas.get(1)), NotasAlPie.notasEntre(doc, 10, 20));

        // Al borrar la primera, la otra pasa a ser la 1.
        doc.remove(notas.get(0).posicion(), 1);
        assertEquals(1, NotasAlPie.notas(doc).get(0).numero());
        assertEquals("Fuente: censo 2020.", NotasAlPie.notas(doc).get(0).texto());

        NotasAlPie.cambiarTexto(doc, NotasAlPie.notas(doc).get(0).posicion(), "  Otro texto ");
        assertEquals("Otro texto", NotasAlPie.notas(doc).get(0).texto());
        assertNull(NotasAlPie.textoEn(doc, 0));
    }

    @Test
    void seGuardanComoNotasDeWord() throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        FormatoDocx.escribir(documento(), salida);
        byte[] bytes = salida.toByteArray();
        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            assertEquals(2, docx.getFootnotes().stream().filter(n -> n.getId().signum() > 0).count());
            assertTrue(docx.getParagraphs().get(0).getCTP().xmlText().contains("footnoteReference"));
        }
        StyledDocument leido = FormatoDocx.leer(new ByteArrayInputStream(bytes));
        List<NotasAlPie.Nota> notas = NotasAlPie.notas(leido);
        assertEquals(2, notas.size());
        assertEquals("Antes de la otra.", notas.get(0).texto());
        assertEquals("Fuente: censo 2020.", notas.get(1).texto());
        assertEquals("Primera *frase*.", leido.getText(0, 16));
    }
}
