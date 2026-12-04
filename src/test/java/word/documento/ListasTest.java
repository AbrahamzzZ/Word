package word.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.junit.jupiter.api.Test;

class ListasTest {

    private static StyledDocument documento(String texto) throws BadLocationException {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, texto, null);
        return doc;
    }

    private static float sangria(StyledDocument doc, int pos) {
        return StyleConstants.getLeftIndent(doc.getParagraphElement(pos).getAttributes());
    }

    @Test
    void convierteLosParrafosSeleccionadosEnLista() throws Exception {
        StyledDocument doc = documento("uno\ndos\ntres");
        Listas.alternar(doc, 0, doc.getLength(), Listas.Tipo.NUMERADA);
        assertEquals("1. uno\n2. dos\n3. tres", EdicionTexto.textoCompleto(doc));
        assertEquals(Listas.SANGRIA, sangria(doc, 0));
        assertEquals(Listas.SANGRIA, sangria(doc, doc.getLength()));
    }

    @Test
    void alternarDosVecesQuitaLaLista() throws Exception {
        StyledDocument doc = documento("uno\ndos");
        Listas.alternar(doc, 0, doc.getLength(), Listas.Tipo.VINETAS);
        assertEquals("• uno\n• dos", EdicionTexto.textoCompleto(doc));
        Listas.alternar(doc, 0, doc.getLength(), Listas.Tipo.VINETAS);
        assertEquals("uno\ndos", EdicionTexto.textoCompleto(doc));
        assertEquals(0f, sangria(doc, 0));
    }

    @Test
    void cambiarDeTipoReemplazaElMarcador() throws Exception {
        StyledDocument doc = documento("• uno\n• dos");
        Listas.alternar(doc, 0, doc.getLength(), Listas.Tipo.NUMERADA);
        assertEquals("1. uno\n2. dos", EdicionTexto.textoCompleto(doc));
    }

    @Test
    void sinSeleccionAfectaSoloElParrafoDelCursor() throws Exception {
        StyledDocument doc = documento("uno\ndos\ntres");
        Listas.alternar(doc, 5, 5, Listas.Tipo.VINETAS);
        assertEquals("uno\n• dos\ntres", EdicionTexto.textoCompleto(doc));
    }

    @Test
    void enterContinuaLaNumeracion() throws Exception {
        StyledDocument doc = documento("1. uno");
        int cursor = Listas.continuar(doc, doc.getLength());
        assertEquals("1. uno\n2. ", EdicionTexto.textoCompleto(doc));
        assertEquals(doc.getLength(), cursor);
    }

    @Test
    void enterEnItemVacioTerminaLaLista() throws Exception {
        StyledDocument doc = documento("• uno\n• ");
        Listas.cambiarSangria(doc, 0, doc.getLength(), Listas.SANGRIA);
        int cursor = Listas.continuar(doc, doc.getLength());
        assertEquals("• uno\n", EdicionTexto.textoCompleto(doc));
        assertEquals(doc.getLength(), cursor);
        assertEquals(0f, sangria(doc, doc.getLength()));
    }

    @Test
    void enterFueraDeUnaListaNoHaceNada() throws Exception {
        StyledDocument doc = documento("texto normal");
        assertEquals(-1, Listas.continuar(doc, 5));
        assertEquals("texto normal", EdicionTexto.textoCompleto(doc));
    }

    @Test
    void sangriaNoBajaDeCero() throws Exception {
        StyledDocument doc = documento("uno");
        Listas.cambiarSangria(doc, 0, 0, Listas.SANGRIA);
        Listas.cambiarSangria(doc, 0, 0, Listas.SANGRIA);
        assertEquals(2 * Listas.SANGRIA, sangria(doc, 0));
        Listas.cambiarSangria(doc, 0, 0, -5 * Listas.SANGRIA);
        assertEquals(0f, sangria(doc, 0));
    }
}
