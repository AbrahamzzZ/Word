package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArchivosRecientesTest {

    private static Path ruta(String nombre) {
        return Path.of(nombre).toAbsolutePath().normalize();
    }

    @Test
    void elNuevoQuedaPrimero() {
        List<Path> resultado = ArchivosRecientes.conArchivoAlInicio(
                List.of(ruta("a.rtf"), ruta("b.rtf")), Path.of("c.rtf"), 8);
        assertEquals(List.of(ruta("c.rtf"), ruta("a.rtf"), ruta("b.rtf")), resultado);
    }

    @Test
    void unArchivoRepetidoSeMueveAlInicioSinDuplicarse() {
        List<Path> resultado = ArchivosRecientes.conArchivoAlInicio(
                List.of(ruta("a.rtf"), ruta("b.rtf"), ruta("c.rtf")), Path.of("./b.rtf"), 8);
        assertEquals(List.of(ruta("b.rtf"), ruta("a.rtf"), ruta("c.rtf")), resultado);
    }

    @Test
    void respetaElMaximo() {
        List<Path> resultado = ArchivosRecientes.conArchivoAlInicio(
                List.of(ruta("a.rtf"), ruta("b.rtf"), ruta("c.rtf")), Path.of("d.rtf"), 3);
        assertEquals(List.of(ruta("d.rtf"), ruta("a.rtf"), ruta("b.rtf")), resultado);
    }
}
