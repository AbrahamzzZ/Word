package word.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.StyleConstants;
import org.junit.jupiter.api.Test;

class PaginasYEstilosTest {

    private static String texto(DefaultStyledDocument doc) throws Exception {
        return doc.getText(0, doc.getLength());
    }

    @Test
    void elSaltoAlComienzoDeUnParrafoNoLoCorta() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\ndos", null);
        int cursor = SaltoDePagina.insertar(doc, 4);
        assertEquals("uno\n\f\ndos", texto(doc));
        assertEquals(6, cursor, "el cursor queda al comienzo de la hoja nueva");
    }

    @Test
    void elParrafoDelSaltoNoHeredaFormato() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Título", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        SaltoDePagina.insertar(doc, doc.getLength());
        AttributeSet salto = doc.getParagraphElement(7).getAttributes();
        assertEquals(Estilo.NORMAL, Estilo.de(salto));
        assertEquals(Estilo.TITULO_1, Estilo.de(doc.getParagraphElement(0).getAttributes()));
    }

    @Test
    void retrocesoBorraElSaltoEntero() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\n\f\ndos", null);
        assertFalse(SaltoDePagina.borrarAnterior(doc, 7), "en medio del texto no hay salto que borrar");
        assertTrue(SaltoDePagina.borrarAnterior(doc, 6));
        assertEquals("uno\ndos", texto(doc));
        assertFalse(SaltoDePagina.contiene(doc));
    }

    @Test
    void reconoceLosParrafosQueTerminanEnSalto() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\nfin de hoja\f\ndos", null);
        var raiz = doc.getDefaultRootElement();
        assertFalse(SaltoDePagina.terminaConSalto(doc, raiz.getElement(0)));
        assertTrue(SaltoDePagina.terminaConSalto(doc, raiz.getElement(1)));
        assertFalse(SaltoDePagina.terminaConSalto(doc, raiz.getElement(2)));
    }

    @Test
    void normalQuitaElTituloPeroNoLaAlineacion() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Hola", null);
        javax.swing.text.SimpleAttributeSet centrado = new javax.swing.text.SimpleAttributeSet();
        StyleConstants.setAlignment(centrado, StyleConstants.ALIGN_CENTER);
        doc.setParagraphAttributes(0, 0, centrado, false);

        Estilo.TITULO_2.aplicar(doc, 0, 0);
        assertEquals(Estilo.TITULO_2, Estilo.de(doc.getParagraphElement(0).getAttributes()));
        assertEquals(18, StyleConstants.getFontSize(doc.getCharacterElement(0).getAttributes()));

        Estilo.NORMAL.aplicar(doc, 0, 0);
        AttributeSet parrafo = doc.getParagraphElement(0).getAttributes();
        assertEquals(Estilo.NORMAL, Estilo.de(parrafo));
        assertNull(parrafo.getAttribute(Estilo.ATRIBUTO));
        assertEquals(StyleConstants.ALIGN_CENTER, StyleConstants.getAlignment(parrafo));
        assertFalse(StyleConstants.isBold(doc.getCharacterElement(0).getAttributes()));
    }

    @Test
    void unEstiloSoloCambiaLosParrafosElegidos() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\ndos\ntres", null);
        Estilo.TITULO_1.aplicar(doc, 4, 6); // solo "dos"
        assertEquals(Estilo.NORMAL, Estilo.de(doc.getParagraphElement(0).getAttributes()));
        assertEquals(Estilo.TITULO_1, Estilo.de(doc.getParagraphElement(5).getAttributes()));
        assertEquals(Estilo.NORMAL, Estilo.de(doc.getParagraphElement(9).getAttributes()));
    }

    @Test
    void reconoceLosNombresDeTitulosDeWord() {
        assertEquals(Estilo.TITULO_1, Estilo.deNombreWord("heading 1"));
        assertEquals(Estilo.TITULO_2, Estilo.deNombreWord("Heading2"));
        assertEquals(Estilo.TITULO_3, Estilo.deNombreWord("Título 3"));
        assertEquals(Estilo.TITULO_1, Estilo.deNombreWord("Ttulo1")); // id de Word en español
        assertNull(Estilo.deNombreWord("Normal"));
        assertNull(Estilo.deNombreWord(null));
    }

    @Test
    void interlineadoComoMultiplo() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno\ndos", null);
        Espaciado.setInterlineado(doc, 0, 0, 2f);
        assertEquals(1f, StyleConstants.getLineSpacing(doc.getParagraphElement(0).getAttributes()), 0.001f);
        assertEquals(2f, Espaciado.interlineado(doc.getParagraphElement(0).getAttributes()), 0.001f);
        assertEquals(1f, Espaciado.interlineado(doc.getParagraphElement(5).getAttributes()), 0.001f);
        assertTrue(Espaciado.usaInterlineado(doc));
    }

    @Test
    void numeracionDePaginas() {
        assertEquals("", EncabezadoPie.Numeracion.NINGUNA.texto(2, 5));
        assertEquals("2", EncabezadoPie.Numeracion.NUMERO.texto(2, 5));
        assertEquals("Página 2", EncabezadoPie.Numeracion.PAGINA.texto(2, 5));
        assertEquals("Página 2 de 5", EncabezadoPie.Numeracion.PAGINA_DE_TOTAL.texto(2, 5));
    }

    @Test
    void encabezadoVacioNoSeGuardaEnElDocumento() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        new EncabezadoPie("Hola", "", EncabezadoPie.Numeracion.NINGUNA).aplicarA(doc);
        assertEquals("Hola", EncabezadoPie.de(doc).encabezado());
        new EncabezadoPie("  ", null, null).aplicarA(doc);
        assertNull(doc.getProperty(EncabezadoPie.PROPIEDAD));
        assertTrue(EncabezadoPie.de(doc).vacio());
    }

    @Test
    void avisaLoQueSePierdeFueraDeDocx() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno", null);
        assertEquals(List.of(), EdicionTexto.perdidasFueraDeDocx(doc));
        SaltoDePagina.insertar(doc, 3);
        new EncabezadoPie("", "", EncabezadoPie.Numeracion.NUMERO).aplicarA(doc);
        assertEquals(List.of("los saltos de página", "el encabezado y pie de página"),
                EdicionTexto.perdidasFueraDeDocx(doc));
    }
}
