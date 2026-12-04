package word.documento;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Recorre un texto y encuentra las palabras mal escritas.
 * <p>
 * No revisa lo que suele dar falsas alarmas: siglas en mayúsculas (ONU),
 * palabras con números (mp3), nombres con mayúsculas en medio (iPhone),
 * direcciones web y correos.
 */
public final class RevisionOrtografica {

    /** Una palabra mal escrita y su posición en el texto. */
    public record Error(int inicio, int fin, String palabra) {
    }

    private RevisionOrtografica() {
    }

    /**
     * @param esCorrecta decide si una palabra está bien escrita
     * @param omitir     posición del cursor: la palabra que termina justo ahí
     *                   se está escribiendo y no se marca todavía (-1 para revisar todo)
     */
    public static List<Error> revisar(String texto, Predicate<String> esCorrecta, int omitir) {
        List<Error> errores = new ArrayList<>();
        int i = 0;
        while (i < texto.length()) {
            if (!Character.isLetter(texto.charAt(i))) {
                i++;
                continue;
            }
            int inicio = i;
            while (i < texto.length() && Character.isLetter(texto.charAt(i))) {
                i++;
            }
            if (i != omitir && revisable(texto, inicio, i)) {
                String palabra = texto.substring(inicio, i);
                if (!esCorrecta.test(palabra)) {
                    errores.add(new Error(inicio, i, palabra));
                }
            }
        }
        return errores;
    }

    private static boolean revisable(String texto, int inicio, int fin) {
        if (fin - inicio < 2) {
            return false;
        }
        char antes = inicio > 0 ? texto.charAt(inicio - 1) : ' ';
        char despues = fin < texto.length() ? texto.charAt(fin) : ' ';
        if (esParteDeCodigo(antes) || esParteDeCodigo(despues)) {
            return false;
        }
        // "google.com", "www.algo": un punto pegado a letras de ambos lados.
        if ((despues == '.' && fin + 1 < texto.length() && Character.isLetterOrDigit(texto.charAt(fin + 1)))
                || (antes == '.' && inicio >= 2 && Character.isLetterOrDigit(texto.charAt(inicio - 2)))) {
            return false;
        }
        for (int j = inicio + 1; j < fin; j++) {
            if (Character.isUpperCase(texto.charAt(j))) {
                return false; // ONU, iPhone, McDonald
            }
        }
        return true;
    }

    private static boolean esParteDeCodigo(char c) {
        return Character.isDigit(c) || c == '_' || c == '@' || c == '/' || c == '\\' || c == '#';
    }
}
