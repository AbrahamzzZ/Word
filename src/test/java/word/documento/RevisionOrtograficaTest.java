package word.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class RevisionOrtograficaTest {

    /** Diccionario de prueba: solo conoce estas palabras. */
    private static final Predicate<String> CONOCIDAS =
            Set.of("hola", "mundo", "el", "es", "mi", "correo", "visita")::contains;

    private static List<String> errores(String texto, int omitir) {
        return RevisionOrtografica.revisar(texto, CONOCIDAS, omitir).stream()
                .map(RevisionOrtografica.Error::palabra).toList();
    }

    @Test
    void marcaLasPalabrasDesconocidasConSuPosicion() {
        List<RevisionOrtografica.Error> errores = RevisionOrtografica.revisar("hola mumdo", CONOCIDAS, -1);
        assertEquals(List.of(new RevisionOrtografica.Error(5, 10, "mumdo")), errores);
    }

    @Test
    void noMarcaSiglasNumerosNiDirecciones() {
        assertEquals(List.of(), errores("ONU mp3 iPhone www.algo.com yo@correo.ec ruta/archivo #etiqueta x", -1));
    }

    @Test
    void noMarcaLaPalabraQueSeEstaEscribiendo() {
        assertEquals(List.of(), errores("hola mun", 8));
        assertEquals(List.of("mun"), errores("hola mun ", 9));
    }

    @Test
    void separaPorSignosDePuntuacion() {
        assertEquals(List.of("ola"), errores("¡hola, mundo! ¿ola?", -1));
    }
}
