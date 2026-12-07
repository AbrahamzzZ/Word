package word.io;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Stream;
import javax.swing.text.StyledDocument;
import word.documento.EdicionTexto;

/**
 * Copias de seguridad de los documentos con cambios sin guardar, para
 * recuperarlos si el programa se cierra mal (corte de luz, error, etc.).
 * <p>
 * Cada vez que se abre la aplicación se crea una carpeta de sesión con un
 * archivo bloqueado mientras el programa está abierto. Al cerrar bien, la
 * carpeta se borra. Si al arrancar aparece una carpeta cuyo bloqueo está
 * libre, es de una sesión que terminó mal y sus copias se pueden recuperar.
 * Así, dos ventanas del programa abiertas a la vez no se confunden.
 * <p>
 * Por cada documento se guarda la copia (.rtf, o .docx si tiene algo que el RTF no guarda) y
 * un .properties con el nombre y la ruta del archivo original.
 */
public final class Recuperacion implements AutoCloseable {

    /** Una copia de una sesión anterior que se puede recuperar. */
    public record Pendiente(Path copia, Path original, String nombre, Instant fecha) {
    }

    private static final String PREFIJO_SESION = "sesion-";
    private static final String BLOQUEO = "en-uso.lock";

    private final Path base;
    private final Path sesion;
    private final FileChannel canal;
    private final FileLock bloqueo;

    private Recuperacion(Path base, Path sesion, FileChannel canal, FileLock bloqueo) {
        this.base = base;
        this.sesion = sesion;
        this.canal = canal;
        this.bloqueo = bloqueo;
    }

    /** Carpeta de datos de la aplicación del usuario: %APPDATA%\WordBasico en Windows. */
    public static Path carpetaDeDatos() {
        String appData = System.getenv("APPDATA");
        return appData != null ? Path.of(appData, "WordBasico")
                : Path.of(System.getProperty("user.home"), ".word-basico");
    }

    /** Empieza una sesión nueva dentro de {@code base}. */
    public static Recuperacion iniciar(Path base) throws IOException {
        Path sesion = Files.createDirectories(base.resolve(PREFIJO_SESION + UUID.randomUUID()));
        FileChannel canal = FileChannel.open(sesion.resolve(BLOQUEO),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock bloqueo = canal.tryLock();
        if (bloqueo == null) {
            canal.close();
            throw new IOException("No se pudo bloquear " + sesion);
        }
        return new Recuperacion(base, sesion, canal, bloqueo);
    }

    /** Guarda (o reemplaza) la copia de un documento. */
    public void guardar(String id, StyledDocument doc, Path original, String nombre) throws IOException {
        Formato formato = EdicionTexto.perdidasFueraDeDocx(doc).isEmpty() ? Formato.RTF : Formato.DOCX;
        Path copia = sesion.resolve(id + "." + formato.extension());
        ServicioArchivos.guardar(doc, copia);
        for (Formato otro : new Formato[] {Formato.DOCX, Formato.RTF}) {
            if (otro != formato) {
                Files.deleteIfExists(sesion.resolve(id + "." + otro.extension()));
            }
        }
        Properties datos = new Properties();
        datos.setProperty("copia", copia.getFileName().toString());
        datos.setProperty("nombre", nombre);
        if (original != null) {
            datos.setProperty("original", original.toString());
        }
        Path destino = sesion.resolve(id + ".properties");
        Path temporal = sesion.resolve(id + ".properties.tmp");
        try (Writer w = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
            datos.store(w, null);
        }
        Files.move(temporal, destino, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** Borra la copia de un documento (porque se guardó o se cerró). */
    public void descartar(String id) throws IOException {
        try (Stream<Path> archivos = Files.list(sesion)) {
            for (Path archivo : archivos.filter(a -> a.getFileName().toString().startsWith(id + ".")).toList()) {
                Files.deleteIfExists(archivo);
            }
        }
    }

    /** Copias que dejaron sesiones anteriores que terminaron mal, de la más vieja a la más nueva (el orden en que estaban las pestañas). */
    public List<Pendiente> pendientes() throws IOException {
        List<Pendiente> pendientes = new ArrayList<>();
        for (Path carpeta : sesionesAbandonadas()) {
            try (DirectoryStream<Path> datos = Files.newDirectoryStream(carpeta, "*.properties")) {
                for (Path archivo : datos) {
                    leer(archivo).ifPresent(pendientes::add);
                }
            }
        }
        pendientes.sort(Comparator.comparing(Pendiente::fecha));
        return pendientes;
    }

    /** Borra las copias de sesiones anteriores (ya recuperadas o descartadas por el usuario). */
    public void descartarPendientes() throws IOException {
        for (Path carpeta : sesionesAbandonadas()) {
            borrarCarpeta(carpeta);
        }
    }

    /** Termina la sesión: al cerrar bien el programa no queda nada que recuperar. */
    @Override
    public void close() throws IOException {
        try {
            bloqueo.release();
            canal.close();
        } finally {
            borrarCarpeta(sesion);
        }
    }

    private List<Path> sesionesAbandonadas() throws IOException {
        List<Path> abandonadas = new ArrayList<>();
        try (DirectoryStream<Path> carpetas = Files.newDirectoryStream(base, PREFIJO_SESION + "*")) {
            for (Path carpeta : carpetas) {
                if (!carpeta.equals(sesion) && Files.isDirectory(carpeta) && !estaEnUso(carpeta)) {
                    abandonadas.add(carpeta);
                }
            }
        }
        return abandonadas;
    }

    /** Una sesión está en uso si otro programa abierto tiene tomado su bloqueo. */
    private static boolean estaEnUso(Path carpeta) {
        Path archivo = carpeta.resolve(BLOQUEO);
        if (!Files.exists(archivo)) {
            return false;
        }
        try (FileChannel canal = FileChannel.open(archivo, StandardOpenOption.WRITE)) {
            FileLock prueba = canal.tryLock();
            if (prueba == null) {
                return true;
            }
            prueba.release();
            return false;
        } catch (OverlappingFileLockException e) {
            return true; // lo tiene otra sesión de este mismo programa
        } catch (IOException e) {
            return true; // ante la duda, no se toca
        }
    }

    private static java.util.Optional<Pendiente> leer(Path archivo) {
        Properties datos = new Properties();
        try (Reader r = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            datos.load(r);
            Path copia = archivo.resolveSibling(datos.getProperty("copia", ""));
            if (!Files.isRegularFile(copia)) {
                return java.util.Optional.empty();
            }
            String original = datos.getProperty("original");
            return java.util.Optional.of(new Pendiente(copia, original == null ? null : Path.of(original),
                    datos.getProperty("nombre", "Sin título"), Files.getLastModifiedTime(copia).toInstant()));
        } catch (IOException | RuntimeException e) {
            return java.util.Optional.empty(); // copia incompleta o dañada
        }
    }

    private static void borrarCarpeta(Path carpeta) throws IOException {
        try (Stream<Path> todo = Files.walk(carpeta)) {
            todo.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (NoSuchFileException e) {
            // ya no estaba
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }
}
