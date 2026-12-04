package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import word.documento.EdicionTexto;

class RecuperacionTest {

    @TempDir
    Path carpeta;

    private static StyledDocument documento(String texto) throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        SimpleAttributeSet negrita = new SimpleAttributeSet();
        StyleConstants.setBold(negrita, true);
        doc.insertString(0, texto, negrita);
        return doc;
    }

    @Test
    void unaSesionAbiertaNoSeOfreceParaRecuperar() throws Exception {
        try (Recuperacion abierta = Recuperacion.iniciar(carpeta);
             Recuperacion otra = Recuperacion.iniciar(carpeta)) {
            abierta.guardar("a", documento("hola"), null, "Sin título");
            assertTrue(otra.pendientes().isEmpty());
        }
    }

    @Test
    void alCerrarBienNoQuedaNada() throws Exception {
        try (Recuperacion sesion = Recuperacion.iniciar(carpeta)) {
            sesion.guardar("a", documento("hola"), null, "Sin título");
        }
        try (Recuperacion siguiente = Recuperacion.iniciar(carpeta)) {
            assertTrue(siguiente.pendientes().isEmpty());
        }
        try (var contenido = Files.list(carpeta)) {
            assertEquals(0, contenido.count());
        }
    }

    @Test
    void recuperaLoQueDejoUnaSesionQueTerminoMal() throws Exception {
        Path original = carpeta.resolve("carta.rtf");
        Recuperacion caida = Recuperacion.iniciar(carpeta);
        caida.guardar("a", documento("texto sin guardar"), original, "carta.rtf");
        caida.guardar("b", documento("se guardó"), null, "Sin título");
        caida.descartar("b");
        simularCierreInesperado(caida);

        try (Recuperacion nueva = Recuperacion.iniciar(carpeta)) {
            List<Recuperacion.Pendiente> pendientes = nueva.pendientes();
            assertEquals(1, pendientes.size());
            Recuperacion.Pendiente p = pendientes.get(0);
            assertEquals("carta.rtf", p.nombre());
            assertEquals(original, p.original());
            StyledDocument recuperado = ServicioArchivos.abrir(p.copia());
            assertEquals("texto sin guardar", EdicionTexto.textoCompleto(recuperado).strip());
            assertTrue(StyleConstants.isBold(recuperado.getCharacterElement(0).getAttributes()));

            nueva.descartarPendientes();
            assertTrue(nueva.pendientes().isEmpty());
        }
    }

    @Test
    void documentoSinArchivoNoTieneOriginal() throws Exception {
        Recuperacion caida = Recuperacion.iniciar(carpeta);
        caida.guardar("a", documento("x"), null, "Sin título");
        simularCierreInesperado(caida);
        try (Recuperacion nueva = Recuperacion.iniciar(carpeta)) {
            Recuperacion.Pendiente p = nueva.pendientes().get(0);
            assertNull(p.original());
            assertFalse(p.nombre().isEmpty());
        }
    }

    /** Suelta el bloqueo sin borrar la carpeta, como si el programa se hubiera cerrado de golpe. */
    private static void simularCierreInesperado(Recuperacion sesion) throws Exception {
        var bloqueo = Recuperacion.class.getDeclaredField("bloqueo");
        var canal = Recuperacion.class.getDeclaredField("canal");
        bloqueo.setAccessible(true);
        canal.setAccessible(true);
        ((java.nio.channels.FileLock) bloqueo.get(sesion)).release();
        ((java.nio.channels.FileChannel) canal.get(sesion)).close();
    }
}
