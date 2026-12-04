package word.io;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Lista de los últimos archivos abiertos o guardados, del más reciente al más antiguo.
 * <p>
 * Se guarda con {@link Preferences}, así que persiste entre ejecuciones sin
 * necesitar archivos de configuración propios.
 */
public final class ArchivosRecientes {

    public static final int MAXIMO = 8;
    private static final String CLAVE = "archivo";

    private final Preferences preferencias;

    public ArchivosRecientes(Preferences preferencias) {
        this.preferencias = preferencias;
    }

    /** Lista guardada en las preferencias del usuario actual. */
    public static ArchivosRecientes delUsuario() {
        return new ArchivosRecientes(Preferences.userNodeForPackage(ArchivosRecientes.class).node("recientes"));
    }

    public List<Path> listar() {
        List<Path> archivos = new ArrayList<>();
        for (int i = 0; i < MAXIMO; i++) {
            String ruta = preferencias.get(CLAVE + i, null);
            if (ruta == null) {
                break;
            }
            try {
                archivos.add(Path.of(ruta));
            } catch (InvalidPathException e) {
                // Entrada dañada: se ignora.
            }
        }
        return archivos;
    }

    public void agregar(Path archivo) {
        guardar(conArchivoAlInicio(listar(), archivo, MAXIMO));
    }

    public void quitar(Path archivo) {
        List<Path> archivos = listar();
        archivos.remove(normalizar(archivo));
        guardar(archivos);
    }

    public void borrarTodo() {
        guardar(List.of());
    }

    /** Devuelve una lista nueva con {@code archivo} al inicio, sin duplicados y con a lo sumo {@code maximo} elementos. */
    static List<Path> conArchivoAlInicio(List<Path> actuales, Path archivo, int maximo) {
        Path normalizado = normalizar(archivo);
        List<Path> resultado = new ArrayList<>();
        resultado.add(normalizado);
        for (Path p : actuales) {
            if (resultado.size() == maximo) {
                break;
            }
            if (!normalizar(p).equals(normalizado)) {
                resultado.add(p);
            }
        }
        return resultado;
    }

    private static Path normalizar(Path archivo) {
        return archivo.toAbsolutePath().normalize();
    }

    private void guardar(List<Path> archivos) {
        for (int i = 0; i < MAXIMO; i++) {
            if (i < archivos.size()) {
                preferencias.put(CLAVE + i, archivos.get(i).toString());
            } else {
                preferencias.remove(CLAVE + i);
            }
        }
    }
}
