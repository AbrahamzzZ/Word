package word.io;

import java.nio.file.Path;
import java.util.Locale;

/** Formatos de archivo que el editor sabe abrir y guardar. */
public enum Formato {
    RTF("Texto enriquecido (*.rtf)", "rtf"),
    DOCX("Documento de Word (*.docx)", "docx"),
    TXT("Texto plano (*.txt)", "txt");

    private final String descripcion;
    private final String extension;

    Formato(String descripcion, String extension) {
        this.descripcion = descripcion;
        this.extension = extension;
    }

    public String descripcion() {
        return descripcion;
    }

    public String extension() {
        return extension;
    }

    /** {@code true} si el formato guarda negrita, colores, fuentes, etc. */
    public boolean conservaFormato() {
        return this != TXT;
    }

    /** Deduce el formato por la extensión. Cualquier extensión desconocida se trata como texto plano. */
    public static Formato de(Path archivo) {
        String nombre = archivo.getFileName().toString().toLowerCase(Locale.ROOT);
        for (Formato f : values()) {
            if (nombre.endsWith("." + f.extension)) {
                return f;
            }
        }
        return TXT;
    }

    /** Devuelve {@code archivo} con la extensión de este formato, añadiéndola si falta. */
    public Path conExtension(Path archivo) {
        String nombre = archivo.getFileName().toString();
        if (nombre.toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            return archivo;
        }
        return archivo.resolveSibling(nombre + "." + extension);
    }
}
