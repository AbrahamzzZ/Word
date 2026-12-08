package word.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.List;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.undo.CompoundEdit;
import org.junit.jupiter.api.Test;
import word.documento.Tablas.Celda;
import word.documento.Tablas.Combinacion;
import word.documento.Tablas.Fila;
import word.documento.Tablas.Rango;

class TablasTest {

    private static final char F = Tablas.CARACTER;

    /** "Hola", una tabla de 2 x 2 con "a b / c d" y "Fin". Las filas quedan en 5 y 7. */
    private static DefaultStyledDocument conTabla() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Hola\nFin", null);
        List<Fila> filas = Tablas.nueva(2, 2, 400);
        filas = List.of(
                filas.get(0).conCeldas(List.of(Celda.conTexto("a"), Celda.conTexto("b"))),
                filas.get(1).conCeldas(List.of(Celda.conTexto("c"), Celda.conTexto("d"))));
        assertEquals(5, Tablas.insertar(doc, 5, filas));
        return doc;
    }

    private static String texto(DefaultStyledDocument doc) throws Exception {
        return doc.getText(0, doc.getLength());
    }

    @Test
    void cadaFilaQuedaSolaEnSuParrafo() throws Exception {
        DefaultStyledDocument doc = conTabla();
        assertEquals("Hola\n" + F + "\n" + F + "\nFin", texto(doc));
        assertEquals(List.of(5, 7), Tablas.filasDeTabla(doc, 7));
        assertTrue(Tablas.contiene(doc));
        assertEquals("b", Tablas.filaEn(doc, 5).celdas().get(1).texto());
        assertNull(Tablas.filaEn(doc, 0));
        assertEquals(400f, Tablas.filaEn(doc, 5).ancho(), 0.01f);
    }

    @Test
    void insertarEnMedioDeUnParrafoLoCorta() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "AntesDespues", null);
        int fila = Tablas.insertar(doc, 5, Tablas.nueva(1, 3, 300));
        assertEquals(6, fila);
        assertEquals("Antes\n" + F + "\nDespues", texto(doc));
        assertEquals(3, Tablas.filaEn(doc, fila).celdas().size());
    }

    @Test
    void alFinalDelDocumentoQuedaUnParrafoParaSeguirEscribiendo() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        Tablas.insertar(doc, 0, Tablas.nueva(1, 1, 100));
        assertEquals(F + "\n", texto(doc));
        assertNull(Tablas.filaEn(doc, doc.getLength()));
    }

    @Test
    void laProteccionNoDejaMezclarTextoConUnaFila() throws Exception {
        DefaultStyledDocument doc = conTabla();
        doc.setDocumentFilter(new Tablas.Proteccion());
        String antes = texto(doc);

        doc.insertString(5, "x", null); // antes de la fila, en su párrafo
        doc.insertString(6, "x", null); // entre la fila y su salto
        doc.remove(4, 1);               // uniría "Hola" con la fila
        doc.remove(5, 1);               // borraría la fila pero no su párrafo
        doc.remove(6, 1);               // uniría la fila con la siguiente
        doc.insertString(0, String.valueOf(F), null); // el carácter pegado como texto
        assertEquals(antes, texto(doc));

        doc.insertString(4, "!", null); // texto normal: pasa
        assertEquals("Hola!", texto(doc).substring(0, 5));
        doc.remove(4, 1);
        doc.remove(5, 2);               // la fila entera: pasa
        assertEquals("Hola\n" + F + "\nFin", texto(doc));
        doc.remove(0, 5);               // "Hola" con su salto: la fila sigue sola
        assertEquals(F + "\nFin", texto(doc));
    }

    @Test
    void combinarYDividirALoAncho() throws Exception {
        DefaultStyledDocument doc = conTabla();
        Rango rango = Tablas.combinar(doc, 5, new Rango(0, 0, 0, 1));
        assertEquals(new Rango(0, 0, 0, 1), rango);
        Fila fila = Tablas.filaEn(doc, 5);
        assertEquals(1, fila.celdas().size());
        assertEquals(2, fila.celdas().get(0).columnas());
        assertEquals("a\nb", fila.celdas().get(0).texto());

        Tablas.dividir(doc, 5, 0);
        fila = Tablas.filaEn(doc, 5);
        assertEquals(2, fila.celdas().size());
        assertEquals("a\nb", fila.celdas().get(0).texto());
        assertTrue(fila.celdas().get(1).estaVacia());
    }

    @Test
    void combinarHaciaAbajoYBorrarLaFilaDeArriba() throws Exception {
        DefaultStyledDocument doc = conTabla();
        Tablas.combinar(doc, 5, new Rango(0, 1, 0, 0));
        assertEquals(Combinacion.INICIO, Tablas.filaEn(doc, 5).celdas().get(0).vertical());
        assertEquals(Combinacion.CONTINUA, Tablas.filaEn(doc, 7).celdas().get(0).vertical());
        assertEquals("a\nc", Tablas.filaEn(doc, 5).celdas().get(0).texto());

        Tablas.eliminarFilas(doc, List.of(5));
        Fila queda = Tablas.filaEn(doc, 5);
        assertEquals(Combinacion.NINGUNA, queda.celdas().get(0).vertical()); // ya no continúa nada
        assertEquals("Hola\n" + F + "\nFin", texto(doc));
    }

    @Test
    void laSeleccionSeAgrandaParaCubrirCeldasUnidas() throws Exception {
        DefaultStyledDocument doc = conTabla();
        Tablas.combinar(doc, 5, new Rango(0, 1, 1, 1));
        Rango ajustado = Tablas.ajustar(Tablas.filas(doc, List.of(5, 7)), new Rango(1, 1, 0, 1));
        assertEquals(new Rango(0, 1, 0, 1), ajustado);
    }

    @Test
    void columnasNuevasMantienenElAnchoDeLaTabla() throws Exception {
        DefaultStyledDocument doc = conTabla();
        Tablas.insertarColumna(doc, 5, 0, true);
        Fila fila = Tablas.filaEn(doc, 7);
        assertEquals(3, fila.columnas());
        assertEquals(3, fila.celdas().size());
        assertEquals("c", fila.celdas().get(0).texto());
        assertTrue(fila.celdas().get(1).estaVacia());
        assertEquals(400f, fila.ancho(), 0.5f);

        Tablas.eliminarColumnas(doc, 5, 1, 1);
        assertEquals(2, Tablas.filaEn(doc, 5).columnas());
        assertEquals("d", Tablas.filaEn(doc, 7).celdas().get(1).texto());

        Tablas.eliminarColumnas(doc, 5, 0, 1); // sin columnas no queda tabla
        assertFalse(Tablas.contiene(doc));
        assertEquals("Hola\nFin", texto(doc));
    }

    @Test
    void insertarFilaCopiaLasColumnasYElSombreado() throws Exception {
        DefaultStyledDocument doc = conTabla();
        Tablas.sombrear(doc, 5, new Rango(0, 0, 0, 0), Color.YELLOW);
        int nueva = Tablas.insertarFila(doc, 5, true);
        assertEquals(7, nueva);
        assertEquals(List.of(5, 7, 9), Tablas.filasDeTabla(doc, 5));
        Fila fila = Tablas.filaEn(doc, nueva);
        assertEquals(Color.YELLOW, fila.celdas().get(0).fondo());
        assertTrue(fila.celdas().get(0).estaVacia());
    }

    @Test
    void bordesYDistribuirAfectanATodaLaTabla() throws Exception {
        DefaultStyledDocument doc = conTabla();
        Tablas.cambiarAnchos(doc, 5, new float[] {100, 300});
        Tablas.ponerBordes(doc, 7, false);
        Tablas.distribuirColumnas(doc, 7, 500);
        for (int pos : List.of(5, 7)) {
            Fila fila = Tablas.filaEn(doc, pos);
            assertFalse(fila.bordes());
            assertEquals(250f, fila.anchos()[0], 0.01f);
            assertEquals(250f, fila.anchos()[1], 0.01f);
        }
    }

    @Test
    void comoTextoSeparaLasCeldasConTabulaciones() throws Exception {
        DefaultStyledDocument doc = conTabla();
        assertEquals("Hola\na\tb\nc\td\nFin", Tablas.textoPlano(doc));
        DefaultStyledDocument sinTablas = Tablas.conTablasComoTexto(doc);
        assertEquals("Hola\na\tb\nc\td\nFin", texto(sinTablas));
        assertFalse(Tablas.contiene(sinTablas));
        assertTrue(EdicionTexto.perdidasFueraDeDocx(doc).stream().anyMatch(p -> p.contains("tablas")));
    }

    @Test
    void cambiarUnaCeldaSeDeshace() throws Exception {
        DefaultStyledDocument doc = conTabla();
        CompoundEdit edicion = new CompoundEdit();
        doc.addUndoableEditListener(e -> edicion.addEdit(e.getEdit()));
        Tablas.reemplazarCelda(doc, 7, 1, Celda.conTexto("nuevo").contenido());
        edicion.end();
        assertEquals("nuevo", Tablas.filaEn(doc, 7).celdas().get(1).texto());
        edicion.undo();
        assertEquals("d", Tablas.filaEn(doc, 7).celdas().get(1).texto());
    }

    @Test
    void buscarSoloPalabrasCompletas() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "El sol, el soldado y el girasol. SOL_2 sol", null);
        assertEquals(List.of(3, 11, 28, 33, 39), EdicionTexto.buscar(doc, "sol", false));
        assertEquals(List.of(3, 39), EdicionTexto.buscar(doc, "sol", false, true));
        assertEquals(List.of(), EdicionTexto.buscar(doc, "SOL", true, true)); // "SOL_2" es otra palabra
        assertEquals(2, EdicionTexto.reemplazar(doc, "sol", "luna", true, true));
        assertEquals("El luna, el soldado y el girasol. SOL_2 luna", texto(doc));
        // Buscar algo que empieza o termina con un signo también funciona.
        assertEquals(List.of(7), EdicionTexto.buscar(doc, ", el", true, true));
    }

    @Test
    void laCopiaDeUnaCeldaNoComparteElDocumento() throws Exception {
        Celda celda = Celda.conTexto("abc");
        DefaultStyledDocument copia = Tablas.copia(celda.contenido());
        copia.insertString(0, "x", null);
        assertEquals("abc", celda.texto());
        assertNotNull(copia.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE));
    }
}
