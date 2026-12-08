package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import word.documento.Estilo;
import word.documento.EstilosPropios;
import word.documento.EstilosPropios.Formato;

/** Estilos cambiados y estilos nuevos: en el documento y en .docx. */
class DocxEstilosPropiosTest {

    private static final Formato CITA = new Formato("Georgia", 13, false, true, new Color(0x55, 0x55, 0x55), 6, 12);

    private static DefaultStyledDocument documento() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Título\nUna cita famosa\nTexto normal", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        Estilo.NORMAL.aplicar(doc, 7, doc.getLength());
        return doc;
    }

    private static AttributeSet letra(StyledDocument doc, int pos) {
        return doc.getCharacterElement(pos).getAttributes();
    }

    @Test
    void cambiarUnEstiloActualizaSusParrafosPeroRespetaLoHechoAMano() throws Exception {
        DefaultStyledDocument doc = documento();
        // Una palabra del texto normal en rojo, a mano.
        SimpleAttributeSet rojo = new SimpleAttributeSet();
        StyleConstants.setForeground(rojo, Color.RED);
        doc.setCharacterAttributes(23, 5, rojo, false);

        Formato normal = new Formato(null, 16, false, false, new Color(0x20, 0x20, 0x20), 0, 8);
        EstilosPropios.definir(doc, "Normal", normal);
        assertEquals(16, StyleConstants.getFontSize(letra(doc, 23)));
        assertEquals(Color.RED, StyleConstants.getForeground(letra(doc, 23)), "lo pintado a mano se queda");
        assertEquals(new Color(0x20, 0x20, 0x20), StyleConstants.getForeground(letra(doc, 30)));
        assertEquals(8f, StyleConstants.getSpaceBelow(doc.getParagraphElement(23).getAttributes()));
        assertEquals(24, StyleConstants.getFontSize(letra(doc, 0)), "el título no cambia");

        // Aplicar el estilo después usa el formato nuevo.
        Estilo.NORMAL.aplicar(doc, 0, 0);
        assertEquals(16, StyleConstants.getFontSize(letra(doc, 0)));

        // Volver al formato de siempre lo quita de la lista.
        EstilosPropios.definir(doc, "Normal", Formato.de(Estilo.NORMAL));
        assertTrue(EstilosPropios.todos(doc).isEmpty());
    }

    @Test
    void estilosNuevos() throws Exception {
        DefaultStyledDocument doc = documento();
        EstilosPropios.definir(doc, "Cita", CITA);
        EstilosPropios.aplicar(doc, "Cita", 8, 8);
        AttributeSet parrafo = doc.getParagraphElement(8).getAttributes();
        assertEquals("Cita", EstilosPropios.nombreDe(parrafo));
        assertEquals(Estilo.NORMAL, Estilo.de(parrafo), "un estilo nuevo no es un título");
        assertEquals("Georgia", StyleConstants.getFontFamily(letra(doc, 8)));
        assertTrue(StyleConstants.isItalic(letra(doc, 8)));

        EstilosPropios.borrar(doc, "Cita");
        assertNull(EstilosPropios.formato(doc, "Cita"));
        assertEquals("Normal", EstilosPropios.nombreDe(doc.getParagraphElement(8).getAttributes()));
        assertTrue(StyleConstants.isItalic(letra(doc, 8)), "el texto queda como estaba");
    }

    @Test
    void seGuardanEnElDocx() throws Exception {
        DefaultStyledDocument doc = documento();
        Formato titulo = new Formato("Arial", 28, true, false, new Color(0x80, 0, 0), 20, 10);
        EstilosPropios.definir(doc, "Título 1", titulo);
        EstilosPropios.definir(doc, "Cita importante", CITA);
        EstilosPropios.aplicar(doc, "Cita importante", 8, 8);

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        FormatoDocx.escribir(doc, salida);
        byte[] bytes = salida.toByteArray();
        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            assertEquals("PropioCitaImportante", docx.getParagraphs().get(1).getStyleID());
            assertEquals("Cita importante", docx.getStyles().getStyle("PropioCitaImportante").getName());
        }
        StyledDocument leido = FormatoDocx.leer(new ByteArrayInputStream(bytes));
        assertEquals(titulo, EstilosPropios.formato(leido, Estilo.TITULO_1));
        assertEquals(CITA, EstilosPropios.formato(leido, "Cita importante"));
        assertEquals("Cita importante", EstilosPropios.nombreDe(leido.getParagraphElement(8).getAttributes()));
        assertFalse(EstilosPropios.nuevos(leido).isEmpty());
    }
}
