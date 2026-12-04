package word.documento;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DiccionarioTest {

    private static Diccionario espanol;

    @BeforeAll
    static void cargar() {
        espanol = Diccionario.espanol();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "casa", "casas", "árbol", "árboles", "canción", "canciones", "bonita", "bonitos",
        "cantar", "canto", "cantamos", "cantaban", "cantaré", "cantando", "cantándolo",
        "dámelo", "díselo", "hazlo", "rápidamente", "Ecuador", "Quito",
        "El", "ESCUELA", "por", "que", "qué", "y", "a"
    })
    void aceptaPalabrasCorrectas(String palabra) {
        assertTrue(espanol.esCorrecta(palabra), palabra);
    }

    @ParameterizedTest
    @ValueSource(strings = {"cassa", "arbol", "cancion", "kasa", "escrivir", "hechar", "habia"})
    void rechazaPalabrasMalEscritas(String palabra) {
        assertFalse(espanol.esCorrecta(palabra), palabra);
    }

    @Test
    void sugiereLaPalabraCorrecta() {
        assertTrue(espanol.sugerencias("arbol", 5).contains("árbol"), "tilde");
        assertTrue(espanol.sugerencias("cassa", 5).contains("casa"), "letra de más");
        assertTrue(espanol.sugerencias("escrivir", 5).contains("escribir"), "b/v");
        assertTrue(espanol.sugerencias("Arbol", 5).contains("Árbol"), "conserva la mayúscula");
    }

    @Test
    void palabrasAgregadasSeAceptan() {
        Diccionario d = Diccionario.espanol();
        assertFalse(d.esCorrecta("Viamatica"));
        d.agregar("Viamatica");
        assertTrue(d.esCorrecta("Viamatica"));
        assertTrue(d.esCorrecta("viamatica"));
    }

    @Test
    void entiendeElFormatoHunspell() throws IOException {
        String aff = """
                SET UTF-8
                TRY aeo
                PFX R Y 1
                PFX R 0 re .
                SFX S Y 2
                SFX S 0 s [aeiou]
                SFX S 0 es [^aeiou]
                SFX L Y 1
                SFX L 0 lo/S r
                """;
        String dic = """
                3
                hacer/RL
                gato/S
                papel/S
                """;
        Diccionario d = Diccionario.cargar(flujo(aff), flujo(dic));
        assertTrue(d.esCorrecta("gatos"));
        assertTrue(d.esCorrecta("papeles"));
        assertFalse(d.esCorrecta("papels"));
        assertTrue(d.esCorrecta("rehacer"), "prefijo");
        assertTrue(d.esCorrecta("hacerlo"), "sufijo");
        assertTrue(d.esCorrecta("hacerlos"), "dos sufijos encadenados");
        assertTrue(d.esCorrecta("rehacerlo"), "prefijo y sufijo");
        assertFalse(d.esCorrecta("gatolo"));
        assertTrue(List.of("gato", "gatos").containsAll(d.sugerencias("gatoo", 5)));
    }

    private static ByteArrayInputStream flujo(String texto) {
        return new ByteArrayInputStream(texto.getBytes(StandardCharsets.UTF_8));
    }
}
