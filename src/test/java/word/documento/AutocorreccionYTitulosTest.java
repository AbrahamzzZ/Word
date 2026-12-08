package word.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import javax.swing.text.DefaultStyledDocument;
import org.junit.jupiter.api.Test;

/** Autocorrección, bordes de párrafo y títulos numerados. */
class AutocorreccionYTitulosTest {

    /** Aplica la corrección que se haría al escribir {@code tecla} después de {@code texto}. */
    private static String corregir(String texto, char tecla) {
        String escrito = texto + tecla;
        Autocorreccion.Cambio cambio = Autocorreccion.despuesDe(escrito, tecla);
        if (cambio == null) {
            return escrito;
        }
        return escrito.substring(0, cambio.inicio()) + cambio.texto()
                + escrito.substring(cambio.inicio() + cambio.largo());
    }

    @Test
    void comillasYGuiones() {
        assertEquals("dijo “", corregir("dijo ", '"'));
        assertEquals("dijo “hola”", corregir("dijo “hola", '"'));
        assertEquals("l’", corregir("l", '\''));
        assertEquals("a —", corregir("a -", '-'));
        assertEquals("ir →", corregir("ir -", '>'));
        assertEquals("©", corregir("(c", ')'));
    }

    @Test
    void mayusculaAlEmpezarUnaOracion() {
        assertEquals("Hola ", corregir("hola", ' '));
        assertEquals("Fin. Otra ", corregir("Fin. otra", ' '));
        assertEquals("Ver p. ej. ", corregir("Ver p. ej.", ' ')); // abreviaturas
        assertEquals("Y entonces, y luego ", corregir("Y entonces, y luego", ' '));
    }

    @Test
    void listasAutomaticas() {
        Autocorreccion.Cambio vineta = Autocorreccion.despuesDe("- ", ' ');
        assertTrue(vineta.lista());
        assertEquals("• ", vineta.texto());
        assertTrue(Autocorreccion.despuesDe("1. ", ' ').lista());
        Autocorreccion.Cambio enMedio = Autocorreccion.despuesDe("Texto - ", ' ');
        assertFalse(enMedio != null && enMedio.lista());
    }

    @Test
    void bordesYSombraDelParrafo() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Uno\nDos", null);
        BordesParrafo.ponerBorde(doc, 0, 1, BordesParrafo.Borde.CUADRO);
        BordesParrafo.sombrear(doc, 0, 1, Color.YELLOW);
        assertEquals(BordesParrafo.Borde.CUADRO, BordesParrafo.borde(doc.getParagraphElement(0).getAttributes()));
        assertEquals(Color.YELLOW, BordesParrafo.sombra(doc.getParagraphElement(0).getAttributes()));
        assertEquals(BordesParrafo.Borde.NINGUNO, BordesParrafo.borde(doc.getParagraphElement(5).getAttributes()));
        int despues = BordesParrafo.insertarLinea(doc, doc.getLength());
        assertTrue(despues <= doc.getLength());
    }

    private static DefaultStyledDocument conTitulos() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Intro\nAlcance\nTexto\nDetalle\nOtro\nFinal", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);    // Intro
        Estilo.TITULO_2.aplicar(doc, 6, 6);    // Alcance
        Estilo.TITULO_3.aplicar(doc, 20, 20);  // Detalle
        Estilo.TITULO_2.aplicar(doc, 28, 28);  // Otro
        Estilo.TITULO_1.aplicar(doc, 33, 33);  // Final
        return doc;
    }

    @Test
    void numerosDeLosTitulos() throws Exception {
        DefaultStyledDocument doc = conTitulos();
        assertNull(NumeracionTitulos.numero(doc, doc.getParagraphElement(0)), "apagada por defecto");
        NumeracionTitulos.setActiva(doc, true);
        assertEquals("1.", NumeracionTitulos.numero(doc, doc.getParagraphElement(0)));
        assertEquals("1.1", NumeracionTitulos.numero(doc, doc.getParagraphElement(6)));
        assertNull(NumeracionTitulos.numero(doc, doc.getParagraphElement(14)), "texto normal");
        assertEquals("1.1.1", NumeracionTitulos.numero(doc, doc.getParagraphElement(20)));
        assertEquals("1.2", NumeracionTitulos.numero(doc, doc.getParagraphElement(28)));
        assertEquals("2.", NumeracionTitulos.numero(doc, doc.getParagraphElement(33)));
        assertEquals(5, NumeracionTitulos.numeros(doc).size());
    }

    @Test
    void laTablaDeContenidoMuestraLosNumeros() throws Exception {
        DefaultStyledDocument doc = conTitulos();
        NumeracionTitulos.setActiva(doc, true);
        doc.insertString(0, "\n", null);
        int inicio = TablaDeContenido.actualizar(doc, 0, p -> 1, 400f);
        String texto = doc.getText(inicio, doc.getLength() - inicio);
        assertTrue(texto.contains("1. Intro\t1"), texto);
        assertTrue(texto.contains("1.1.1 Detalle\t1"), texto);
        assertTrue(texto.contains("2. Final\t1"), texto);
        // Las entradas de la tabla no cuentan como títulos.
        assertEquals(5, NumeracionTitulos.numeros(doc).size());
    }
}
