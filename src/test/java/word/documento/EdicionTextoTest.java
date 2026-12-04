package word.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.List;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.junit.jupiter.api.Test;

class EdicionTextoTest {

    private static StyledDocument documento(String texto) throws BadLocationException {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, texto, null);
        return doc;
    }

    private static void negrita(StyledDocument doc, int inicio, int longitud) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setBold(a, true);
        doc.setCharacterAttributes(inicio, longitud, a, false);
    }

    private static boolean esNegrita(StyledDocument doc, int pos) {
        return StyleConstants.isBold(doc.getCharacterElement(pos).getAttributes());
    }

    @Test
    void buscarDevuelveTodasLasPosiciones() throws Exception {
        StyledDocument doc = documento("ana y anana");
        assertEquals(List.of(0, 6, 8), EdicionTexto.buscar(doc, "an"));
        assertEquals(List.of(), EdicionTexto.buscar(doc, "xyz"));
        assertEquals(List.of(), EdicionTexto.buscar(doc, ""));
    }

    @Test
    void buscarSinDistinguirMayusculas() throws Exception {
        StyledDocument doc = documento("Hola hola HOLA");
        assertEquals(List.of(5), EdicionTexto.buscar(doc, "hola", true));
        assertEquals(List.of(0, 5, 10), EdicionTexto.buscar(doc, "hola", false));
    }

    @Test
    void reemplazarSinDistinguirMayusculas() throws Exception {
        StyledDocument doc = documento("Gato gato GATO");
        assertEquals(3, EdicionTexto.reemplazar(doc, "gato", "perro", false));
        assertEquals("perro perro perro", EdicionTexto.textoCompleto(doc));
    }

    @Test
    void reemplazarEnUnaPosicion() throws Exception {
        StyledDocument doc = documento("uno dos uno");
        negrita(doc, 8, 3);
        EdicionTexto.reemplazarEn(doc, 8, 3, "tres");
        assertEquals("uno dos tres", EdicionTexto.textoCompleto(doc));
        assertTrue(esNegrita(doc, 8));
    }

    @Test
    void detectaImagenes() throws Exception {
        StyledDocument doc = documento("texto");
        assertFalse(EdicionTexto.contieneImagenes(doc));
        doc.insertString(2, " ", Imagenes.comoAtributos(
                new javax.swing.ImageIcon(new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_RGB))));
        assertTrue(EdicionTexto.contieneImagenes(doc));
    }

    @Test
    void reemplazarConservaElFormato() throws Exception {
        StyledDocument doc = documento("hola mundo, hola");
        negrita(doc, 0, 4);

        int cantidad = EdicionTexto.reemplazar(doc, "hola", "adiós");

        assertEquals(2, cantidad);
        assertEquals("adiós mundo, adiós", EdicionTexto.textoCompleto(doc));
        assertTrue(esNegrita(doc, 0));
        assertTrue(esNegrita(doc, 4));
        assertFalse(esNegrita(doc, 13));
    }

    @Test
    void transformarConservaFormatoYSaltosDeLinea() throws Exception {
        StyledDocument doc = documento("hola MUNDO\nsegunda  línea");
        negrita(doc, 5, 5);

        EdicionTexto.transformar(doc, 0, 0, Transformacion.TITULO);

        assertEquals("Hola Mundo\nSegunda  Línea", EdicionTexto.textoCompleto(doc));
        assertTrue(esNegrita(doc, 5));
        assertTrue(esNegrita(doc, 9));
        assertFalse(esNegrita(doc, 0));
        assertEquals(2, doc.getDefaultRootElement().getElementCount());
    }

    @Test
    void transformarSoloAfectaLaSeleccion() throws Exception {
        StyledDocument doc = documento("uno dos tres");
        EdicionTexto.transformar(doc, 4, 7, Transformacion.MAYUSCULAS);
        assertEquals("uno DOS tres", EdicionTexto.textoCompleto(doc));
    }

    @Test
    void tituloTieneEnCuentaElCaracterAnterior() {
        assertEquals("Hola Mundo", Transformacion.TITULO.aplicar("hOLA mUNDO"));
        assertEquals("ola", Transformacion.TITULO.aplicar("OLA", 'h'));
    }

    @Test
    void contarPalabras() {
        assertEquals(0, EdicionTexto.contarPalabras(""));
        assertEquals(0, EdicionTexto.contarPalabras("  \n\t "));
        assertEquals(1, EdicionTexto.contarPalabras("hola"));
        assertEquals(4, EdicionTexto.contarPalabras("  hola,  mundo\nde   Java  "));
    }

    @Test
    void resaltadoSeActivaYSeDesactiva() throws Exception {
        StyledDocument doc = documento("texto importante");
        negrita(doc, 6, 10);

        EdicionTexto.alternarResaltado(doc, 6, 16, Color.YELLOW);
        AttributeSet a = doc.getCharacterElement(8).getAttributes();
        assertEquals(Color.YELLOW, StyleConstants.getBackground(a));

        EdicionTexto.alternarResaltado(doc, 6, 16, Color.YELLOW);
        a = doc.getCharacterElement(8).getAttributes();
        assertFalse(a.isDefined(StyleConstants.Background));
        assertTrue(StyleConstants.isBold(a), "quitar el resaltado no debe quitar la negrita");
    }
}
