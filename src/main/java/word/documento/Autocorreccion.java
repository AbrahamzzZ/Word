package word.documento;

import java.util.Locale;
import java.util.Set;

/**
 * Correcciones automáticas mientras se escribe, como las de Word:
 * <ul>
 * <li>comillas tipográficas: "hola" → “hola”, y el apóstrofo ’;</li>
 * <li>"--" → "—", "-&gt;" → "→", "&lt;-" → "←", "=&gt;" → "⇒";</li>
 * <li>(c) → ©, (r) → ®, (tm) → ™;</li>
 * <li>mayúscula al comenzar una oración (o un párrafo);</li>
 * <li>listas al escribir "1. ", "- " o "* " al comienzo de un párrafo.</li>
 * </ul>
 * Aquí solo se decide qué cambiar; el editor aplica el cambio.
 */
public final class Autocorreccion {

    /**
     * Un cambio en el párrafo: reemplazar {@code largo} caracteres desde
     * {@code inicio} (contado desde el comienzo del párrafo) por {@code texto}.
     *
     * @param lista si además el párrafo pasa a ser un ítem de lista (lleva sangría)
     */
    public record Cambio(int inicio, int largo, String texto, boolean lista) {
    }

    /** Abreviaturas comunes: después de su punto no empieza una oración. */
    private static final Set<String> ABREVIATURAS = Set.of(
            "sr", "sra", "srta", "dr", "dra", "lic", "ing", "arq", "prof", "etc", "pág", "pag", "págs", "núm",
            "num", "no", "nro", "art", "cap", "vol", "ej", "aprox", "av", "tel", "ud", "uds", "vs", "fig",
            "mr", "mrs", "ms", "st", "inc", "ltda", "cía", "dpto", "depto", "atte");

    private Autocorreccion() {
    }

    /**
     * Qué corregir después de escribir {@code tecla}, dado el texto del párrafo
     * hasta el cursor (que ya termina con esa tecla).
     *
     * @return el cambio, o null si no hay nada que corregir
     */
    public static Cambio despuesDe(String parrafo, char tecla) {
        int n = parrafo.length();
        if (n == 0 || parrafo.charAt(n - 1) != tecla) {
            return null;
        }
        char anterior = n >= 2 ? parrafo.charAt(n - 2) : '\n';
        switch (tecla) {
            case '"' -> {
                return new Cambio(n - 1, 1, abre(anterior) ? "“" : "”", false);
            }
            case '\'' -> {
                return new Cambio(n - 1, 1, abre(anterior) ? "‘" : "’", false);
            }
            case '-' -> {
                if (anterior == '-') {
                    return new Cambio(n - 2, 2, "—", false);
                }
                if (anterior == '<') {
                    return new Cambio(n - 2, 2, "←", false);
                }
                return null;
            }
            case '>' -> {
                if (anterior == '-') {
                    return new Cambio(n - 2, 2, "→", false);
                }
                if (anterior == '=') {
                    return new Cambio(n - 2, 2, "⇒", false);
                }
                return null;
            }
            case ')' -> {
                String minusculas = parrafo.toLowerCase(Locale.ROOT);
                if (minusculas.endsWith("(c)")) {
                    return new Cambio(n - 3, 3, "©", false);
                }
                if (minusculas.endsWith("(r)")) {
                    return new Cambio(n - 3, 3, "®", false);
                }
                if (minusculas.endsWith("(tm)")) {
                    return new Cambio(n - 4, 4, "™", false);
                }
                return null;
            }
            default -> {
                if (tecla == ' ') {
                    Cambio lista = lista(parrafo);
                    if (lista != null) {
                        return lista;
                    }
                }
                if (tecla == ' ' || ".,;:!?".indexOf(tecla) >= 0) {
                    return mayuscula(parrafo.substring(0, n - 1));
                }
                return null;
            }
        }
    }

    /** Una comilla abre si va al comienzo o después de un espacio o de un signo de apertura. */
    private static boolean abre(char anterior) {
        return Character.isWhitespace(anterior) || "([{¿¡—–-“‘".indexOf(anterior) >= 0;
    }

    /** "1. ", "- " o "* " recién escritos al comienzo del párrafo. */
    private static Cambio lista(String parrafo) {
        if (parrafo.equals("- ") || parrafo.equals("* ")) {
            return new Cambio(0, 2, "• ", true);
        }
        if (parrafo.equals("1. ")) {
            return new Cambio(0, 3, "1. ", true);
        }
        return null;
    }

    /**
     * Si la palabra que termina al final de {@code texto} empieza una oración
     * y está en minúscula, la pone con mayúscula inicial.
     */
    private static Cambio mayuscula(String texto) {
        int fin = texto.length();
        int inicio = fin;
        while (inicio > 0 && Character.isLetter(texto.charAt(inicio - 1))) {
            inicio--;
        }
        if (inicio == fin || !Character.isLowerCase(texto.charAt(inicio))) {
            return null;
        }
        // Una palabra pegada a números o símbolos ("3er", "e-mail", "www.sitio") no se toca.
        if (inicio > 0 && !Character.isWhitespace(texto.charAt(inicio - 1))
                && "¿¡\"“‘'(".indexOf(texto.charAt(inicio - 1)) < 0) {
            return null;
        }
        if (!empiezaOracion(texto, inicio)) {
            return null;
        }
        String letra = texto.substring(inicio, inicio + 1).toUpperCase(new Locale("es"));
        return new Cambio(inicio, 1, letra, false);
    }

    /** {@code true} si en {@code inicio} empieza una oración: al comienzo del párrafo (o de un ítem) o tras . ? ! */
    private static boolean empiezaOracion(String texto, int inicio) {
        int i = inicio;
        // Se saltan los signos de apertura y los espacios.
        while (i > 0 && "¿¡\"“‘'(".indexOf(texto.charAt(i - 1)) >= 0) {
            i--;
        }
        boolean hayEspacio = false;
        while (i > 0 && Character.isWhitespace(texto.charAt(i - 1))) {
            i--;
            hayEspacio = true;
        }
        if (i == 0) {
            return true;
        }
        String antes = texto.substring(0, i);
        if (antes.equals("•") || antes.matches("[0-9]{1,4}\\.")) {
            return true; // primera palabra de un ítem de lista
        }
        char fin = texto.charAt(i - 1);
        if (!hayEspacio || (fin != '.' && fin != '?' && fin != '!')) {
            return false;
        }
        if (fin == '.') {
            // La palabra antes del punto: una abreviatura o una sola letra (iniciales) no cierran la oración.
            int p = i - 1;
            int desde = p;
            while (desde > 0 && Character.isLetter(texto.charAt(desde - 1))) {
                desde--;
            }
            String palabra = texto.substring(desde, p).toLowerCase(Locale.ROOT);
            if (palabra.length() == 1 || ABREVIATURAS.contains(palabra)
                    || (desde > 0 && texto.charAt(desde - 1) == '.')) {
                return false;
            }
        }
        return true;
    }
}
