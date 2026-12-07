package word.documento;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import org.junit.jupiter.api.Test;

class PrioridadMediaTest {

    private static String texto(DefaultStyledDocument doc) throws Exception {
        return doc.getText(0, doc.getLength());
    }

    // ---------------------------------------------------------- diseño

    @Test
    void reconoceLosTamaniosEnCualquierOrientacion() {
        DisenoPagina carta = DisenoPagina.PREDETERMINADO;
        assertEquals(DisenoPagina.Tamanio.CARTA, carta.tamanio());
        assertFalse(carta.horizontal());
        DisenoPagina oficioHorizontal = carta.con(DisenoPagina.Tamanio.OFICIO, true);
        assertTrue(oficioHorizontal.horizontal());
        assertEquals(DisenoPagina.Tamanio.OFICIO, oficioHorizontal.tamanio());
        assertEquals(936f, oficioHorizontal.ancho(), 0.01f);
        assertNull(new DisenoPagina(500, 500, 10, 10, 10, 10).tamanio());
    }

    @Test
    void losMargenesSiempreDejanLugarParaElTexto() {
        DisenoPagina d = new DisenoPagina(612, 792, 400, 400, 400, 400);
        assertEquals(DisenoPagina.TEXTO_MINIMO, d.anchoTexto(), 0.01f);
        assertEquals(DisenoPagina.TEXTO_MINIMO, d.alto() - d.arriba() - d.abajo(), 0.01f);
    }

    @Test
    void elDisenoPredeterminadoNoSeGuarda() {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        DisenoPagina.PREDETERMINADO.con(DisenoPagina.Tamanio.A4, false).aplicarA(doc);
        assertEquals(DisenoPagina.Tamanio.A4, DisenoPagina.de(doc).tamanio());
        DisenoPagina.PREDETERMINADO.aplicarA(doc);
        assertNull(doc.getProperty(DisenoPagina.PROPIEDAD));
    }

    // ---------------------------------------------------------- vínculos

    @Test
    void vinculosAplicarBuscarYQuitar() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "uno dos tres", null);
        Vinculos.aplicar(doc, 4, 7, "https://a.com");
        assertEquals("https://a.com", Vinculos.en(doc, 5));
        assertArrayEquals(new int[] {4, 7}, Vinculos.rango(doc, 5));
        assertNull(Vinculos.rango(doc, 1));
        assertTrue(StyleConstants.isUnderline(doc.getCharacterElement(5).getAttributes()));

        Vinculos.quitar(doc, 4, 7);
        assertNull(Vinculos.en(doc, 5));
        assertFalse(StyleConstants.isUnderline(doc.getCharacterElement(5).getAttributes()));
        assertFalse(Vinculos.contiene(doc));
    }

    @Test
    void completaLasDirecciones() {
        assertEquals("https://www.ejemplo.com", Vinculos.normalizar(" www.ejemplo.com "));
        assertEquals("mailto:ana@correo.com", Vinculos.normalizar("ana@correo.com"));
        assertEquals("http://x.org", Vinculos.normalizar("http://x.org"));
        assertEquals("#Capítulo 1", Vinculos.normalizar("#Capítulo 1"));
    }

    // ---------------------------------------------------- copiar formato

    @Test
    void copiarFormatoPasaLetraYParrafo() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Origen\nDestino", null);
        SimpleAttributeSet letra = new SimpleAttributeSet();
        StyleConstants.setBold(letra, true);
        StyleConstants.setForeground(letra, Color.RED);
        StyleConstants.setFontSize(letra, 20);
        doc.setCharacterAttributes(0, 6, letra, false);
        SimpleAttributeSet centrado = new SimpleAttributeSet();
        StyleConstants.setAlignment(centrado, StyleConstants.ALIGN_CENTER);
        doc.setParagraphAttributes(0, 0, centrado, false);
        // El destino tenía cursiva: después de copiar ya no (el origen no la tiene).
        SimpleAttributeSet cursiva = new SimpleAttributeSet();
        StyleConstants.setItalic(cursiva, true);
        doc.setCharacterAttributes(7, 7, cursiva, false);

        CopiaDeFormato.tomar(doc, 2).aplicar(doc, 7, 14);

        AttributeSet destino = doc.getCharacterElement(9).getAttributes();
        assertTrue(StyleConstants.isBold(destino));
        assertFalse(StyleConstants.isItalic(destino));
        assertEquals(Color.RED, StyleConstants.getForeground(destino));
        assertEquals(20, StyleConstants.getFontSize(destino));
        assertEquals(StyleConstants.ALIGN_CENTER, StyleConstants.getAlignment(doc.getParagraphElement(9).getAttributes()));
        assertEquals("Origen\nDestino", texto(doc));
    }

    @Test
    void copiarFormatoNoCopiaVinculos() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "enlace texto", null);
        Vinculos.aplicar(doc, 0, 6, "https://a.com");
        CopiaDeFormato.tomar(doc, 1).aplicar(doc, 7, 12);
        assertNull(Vinculos.en(doc, 8));
    }

    // ------------------------------------------------ tabla de contenido

    @Test
    void creaYActualizaLaTablaDeContenido() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Intro\nTexto\nDetalle\nFin", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        Estilo.TITULO_2.aplicar(doc, 12, 12);

        int inicio = TablaDeContenido.actualizar(doc, 0, pos -> 1, 500f);
        assertEquals(0, inicio);
        assertEquals("Tabla de contenido\nIntro\t1\nDetalle\t1\nIntro\nTexto\nDetalle\nFin", texto(doc));
        assertEquals("#Intro", Vinculos.en(doc, texto(doc).indexOf("Intro")));
        assertEquals(1, TablaDeContenido.nivel(doc.getParagraphElement(20).getAttributes()));

        // Se agrega un título y se actualiza: la tabla se reemplaza, no se duplica.
        doc.insertString(doc.getLength(), "\nApéndice", null);
        Estilo.TITULO_1.aplicar(doc, doc.getLength() - 1, doc.getLength() - 1);
        TablaDeContenido.actualizar(doc, doc.getLength(), pos -> 7, 500f);
        assertEquals("Tabla de contenido\nIntro\t7\nDetalle\t7\nApéndice\t7\nIntro\nTexto\nDetalle\nFin\nApéndice",
                texto(doc));
        assertEquals(Estilo.TITULO_1, Estilo.de(doc.getParagraphElement(texto(doc).lastIndexOf("Intro")).getAttributes()));
        assertEquals(-1, TablaDeContenido.nivel(doc.getParagraphElement(texto(doc).lastIndexOf("Intro")).getAttributes()));
    }

    @Test
    void laTablaEnMedioDeUnParrafoLoCorta() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Título\nabcdef", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        TablaDeContenido.actualizar(doc, 10, pos -> 2, 500f);
        assertEquals("Título\nabc\nTabla de contenido\nTítulo\t2\ndef", texto(doc));
        assertEquals(0, TablaDeContenido.buscarTitulo(doc, "#Título"));
        assertEquals(-1, TablaDeContenido.buscarTitulo(doc, "#No existe"));
    }

    @Test
    void laTablaUsaLaLetraDelDocumento() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        // El editor pone su letra en el estilo base del documento.
        StyleConstants.setFontFamily(doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE), "Calibri");
        doc.insertString(0, "Intro\nTexto", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        TablaDeContenido.actualizar(doc, 0, pos -> 1, 500f);
        for (int pos : new int[] {0, texto(doc).indexOf("Intro\t")}) {
            assertEquals("Calibri", StyleConstants.getFontFamily(doc.getCharacterElement(pos).getAttributes()));
        }
    }
}
