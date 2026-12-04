package word.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CompletableFuture;
import java.util.prefs.Preferences;
import word.documento.Diccionario;
import word.io.Recuperacion;

/**
 * Diccionario compartido por todas las pestañas, más las palabras que el
 * usuario agregó (guardadas en {@code palabras.txt} de su carpeta de datos).
 * <p>
 * El diccionario se carga en segundo plano la primera vez que se pide, para
 * no demorar la apertura del programa.
 */
final class Ortografia {

    private static final String PREFERENCIA = "revisarOrtografia";
    private static final Preferences PREFERENCIAS = Preferences.userNodeForPackage(Ortografia.class);
    private static CompletableFuture<Diccionario> diccionario;

    private Ortografia() {
    }

    static synchronized CompletableFuture<Diccionario> diccionario() {
        if (diccionario == null) {
            diccionario = CompletableFuture.supplyAsync(() -> {
                Diccionario d = Diccionario.espanol();
                try {
                    Path propias = archivoPalabras();
                    if (Files.exists(propias)) {
                        Files.readAllLines(propias, StandardCharsets.UTF_8).stream()
                                .map(String::strip).filter(p -> !p.isEmpty()).forEach(d::agregar);
                    }
                } catch (IOException e) {
                    System.err.println("No se pudieron leer las palabras agregadas: " + e.getMessage());
                }
                return d;
            });
        }
        return diccionario;
    }

    /** Agrega la palabra al diccionario y la guarda para las próximas veces. */
    static void agregarPalabra(Diccionario d, String palabra) {
        d.agregar(palabra);
        try {
            Path archivo = archivoPalabras();
            Files.createDirectories(archivo.getParent());
            Files.writeString(archivo, palabra + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("No se pudo guardar la palabra: " + e.getMessage());
        }
    }

    static boolean activada() {
        return PREFERENCIAS.getBoolean(PREFERENCIA, true);
    }

    static void setActivada(boolean valor) {
        PREFERENCIAS.putBoolean(PREFERENCIA, valor);
    }

    private static Path archivoPalabras() {
        return Recuperacion.carpetaDeDatos().resolve("palabras.txt");
    }
}
