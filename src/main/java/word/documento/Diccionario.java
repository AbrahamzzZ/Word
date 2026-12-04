package word.documento;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Diccionario ortográfico en formato Hunspell (archivos {@code .aff} y {@code .dic}),
 * el que usan LibreOffice y Firefox.
 * <p>
 * El {@code .dic} trae las raíces ("cantar/RED") y el {@code .aff} las reglas
 * que generan las demás formas a partir de las letras que siguen a la barra
 * (plurales, femeninos, conjugaciones, pronombres pegados...). En lugar de
 * generar todas las formas, que serían millones, se hace al revés: a la
 * palabra se le quitan prefijos y sufijos posibles hasta llegar a una raíz.
 * <p>
 * Implementa lo que usan los diccionarios de español: banderas de un
 * carácter, prefijos, sufijos, dos sufijos encadenados, prefijo + sufijo,
 * y las tablas REP, MAP y TRY para las sugerencias.
 * <p>
 * Se puede consultar desde varios hilos a la vez.
 */
public final class Diccionario {

    private static final String RUTA_ESPANOL = "/word/diccionario/es_EC";

    /** Regla de un prefijo o sufijo del archivo .aff. */
    private record Afijo(int bandera, boolean cruzado, String quitar, String agregar,
                         String continuacion, Pattern condicion) {
        boolean continuaCon(int otraBandera) {
            return continuacion.indexOf(otraBandera) >= 0;
        }
    }

    /** Raíz → sus banderas. */
    private final Map<String, String> raices = new HashMap<>();
    /** Texto que agrega el sufijo → reglas. */
    private final Map<String, List<Afijo>> sufijos = new HashMap<>();
    private final Map<String, List<Afijo>> prefijos = new HashMap<>();
    private final List<String[]> reemplazos = new ArrayList<>();
    private final List<String> grupos = new ArrayList<>();
    private String letrasProbables = "";
    private final Set<String> palabrasAgregadas = ConcurrentHashMap.newKeySet();

    private Diccionario() {
    }

    /** Carga el diccionario de español incluido en la aplicación. */
    public static Diccionario espanol() {
        try (InputStream aff = Diccionario.class.getResourceAsStream(RUTA_ESPANOL + ".aff");
             InputStream dic = Diccionario.class.getResourceAsStream(RUTA_ESPANOL + ".dic")) {
            if (aff == null || dic == null) {
                throw new IllegalStateException("No se encontró el diccionario " + RUTA_ESPANOL);
            }
            return cargar(aff, dic);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Lee un diccionario Hunspell codificado en UTF-8. */
    public static Diccionario cargar(InputStream aff, InputStream dic) throws IOException {
        Diccionario d = new Diccionario();
        d.leerAfijos(lector(aff));
        d.leerRaices(lector(dic));
        return d;
    }

    private static BufferedReader lector(InputStream entrada) {
        return new BufferedReader(new InputStreamReader(entrada, StandardCharsets.UTF_8));
    }

    private void leerAfijos(BufferedReader lector) throws IOException {
        Map<String, Pattern> condiciones = new HashMap<>();
        Map<String, Boolean> cruzados = new HashMap<>();
        String linea;
        while ((linea = lector.readLine()) != null) {
            String[] partes = linea.trim().split("\\s+");
            switch (partes[0]) {
                case "TRY" -> letrasProbables = partes.length > 1 ? partes[1] : "";
                case "REP" -> {
                    if (partes.length == 3) {
                        reemplazos.add(new String[] {partes[1].replace('_', ' '), partes[2].replace('_', ' ')});
                    }
                }
                case "MAP" -> {
                    if (partes.length == 2 && !partes[1].chars().allMatch(Character::isDigit)) {
                        grupos.add(partes[1]);
                    }
                }
                case "PFX", "SFX" -> {
                    boolean esPrefijo = partes[0].equals("PFX");
                    if (partes.length == 4) { // cabecera: SFX A Y 12
                        cruzados.put(partes[0] + partes[1], partes[2].equals("Y"));
                    } else if (partes.length >= 5) {
                        String[] agregar = partes[3].split("/", 2);
                        String condicion = partes[4];
                        Pattern patron = condicion.equals(".") ? null : condiciones.computeIfAbsent(
                                (esPrefijo ? "^" : "") + condicion + (esPrefijo ? "" : "$"), Pattern::compile);
                        Afijo afijo = new Afijo(partes[1].codePointAt(0),
                                cruzados.getOrDefault(partes[0] + partes[1], false),
                                partes[2].equals("0") ? "" : partes[2],
                                agregar[0].equals("0") ? "" : agregar[0],
                                agregar.length > 1 ? agregar[1] : "",
                                patron);
                        (esPrefijo ? prefijos : sufijos)
                                .computeIfAbsent(afijo.agregar(), k -> new ArrayList<>()).add(afijo);
                    }
                }
                default -> {
                    // Otras opciones de Hunspell que estos diccionarios no usan.
                }
            }
        }
    }

    private void leerRaices(BufferedReader lector) throws IOException {
        lector.readLine(); // la primera línea es la cantidad de palabras
        String linea;
        while ((linea = lector.readLine()) != null) {
            linea = linea.strip();
            if (linea.isEmpty()) {
                continue;
            }
            // "palabra/BANDERAS datos morfológicos..." (los datos se ignoran)
            int espacio = linea.indexOf('\t');
            if (espacio < 0) {
                espacio = linea.indexOf(' ');
            }
            String entrada = espacio < 0 ? linea : linea.substring(0, espacio);
            int barra = entrada.indexOf('/');
            String palabra = barra < 0 ? entrada : entrada.substring(0, barra);
            String banderas = barra < 0 ? "" : entrada.substring(barra + 1);
            raices.merge(palabra, banderas, String::concat);
        }
    }

    // ------------------------------------------------------------ consultar

    /** Agrega una palabra que se aceptará como correcta (sin distinguir mayúsculas). */
    public void agregar(String palabra) {
        palabrasAgregadas.add(palabra.toLowerCase(Locale.ROOT));
    }

    /**
     * Indica si la palabra está bien escrita. Acepta también la versión en
     * minúsculas de palabras que empiezan con mayúscula (inicio de oración) o
     * que están todas en mayúsculas.
     */
    public boolean esCorrecta(String palabra) {
        if (palabra.isEmpty() || palabrasAgregadas.contains(palabra.toLowerCase(Locale.ROOT))) {
            return true;
        }
        if (existe(palabra)) {
            return true;
        }
        String minusculas = palabra.toLowerCase(Locale.ROOT);
        if (!minusculas.equals(palabra)) {
            if (existe(minusculas)) {
                return true;
            }
            // "ECUADOR" → "Ecuador"
            return palabra.equals(palabra.toUpperCase(Locale.ROOT)) && existe(capitalizar(minusculas));
        }
        return false;
    }

    private boolean existe(String palabra) {
        return raices.containsKey(palabra)
                || conSufijo(palabra, -1, -1, true)
                || conPrefijo(palabra);
    }

    /**
     * Busca un sufijo que, quitado de {@code palabra}, deje una raíz que lo admita.
     *
     * @param continuacion si es &gt;= 0, solo vale un sufijo que admita detrás esa bandera
     *                     (el caso "cantar" + "ando" + "lo" = "cantándolo")
     * @param prefijo      si es &gt;= 0, la raíz también debe admitir ese prefijo
     * @param anidar       si se permite buscar un segundo sufijo antes de este
     */
    private boolean conSufijo(String palabra, int continuacion, int prefijo, boolean anidar) {
        for (int i = 0; i <= palabra.length(); i++) {
            List<Afijo> reglas = sufijos.get(palabra.substring(i));
            if (reglas == null) {
                continue;
            }
            String base = palabra.substring(0, i);
            for (Afijo regla : reglas) {
                if ((continuacion >= 0 && !regla.continuaCon(continuacion))
                        || (prefijo >= 0 && !regla.cruzado())) {
                    continue;
                }
                String raiz = base + regla.quitar();
                if (raiz.isEmpty() || (regla.condicion() != null && !regla.condicion().matcher(raiz).find())) {
                    continue;
                }
                String banderas = raices.get(raiz);
                if (banderas != null && banderas.indexOf(regla.bandera()) >= 0
                        && (prefijo < 0 || banderas.indexOf(prefijo) >= 0)) {
                    return true;
                }
                if (anidar && conSufijo(raiz, regla.bandera(), prefijo, false)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean conPrefijo(String palabra) {
        for (int i = 0; i <= palabra.length(); i++) {
            List<Afijo> reglas = prefijos.get(palabra.substring(0, i));
            if (reglas == null) {
                continue;
            }
            String resto = palabra.substring(i);
            for (Afijo regla : reglas) {
                String raiz = regla.quitar() + resto;
                if (raiz.isEmpty() || (regla.condicion() != null && !regla.condicion().matcher(raiz).find())) {
                    continue;
                }
                String banderas = raices.get(raiz);
                if (banderas != null && banderas.indexOf(regla.bandera()) >= 0) {
                    return true;
                }
                if (regla.cruzado() && conSufijo(raiz, -1, regla.bandera(), true)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ----------------------------------------------------------- sugerencias

    /**
     * Propone palabras correctas parecidas: primero errores típicos (tabla REP
     * del diccionario, tildes) y luego las que difieren en una letra.
     */
    public List<String> sugerencias(String palabra, int maximo) {
        boolean mayuscula = !palabra.isEmpty() && Character.isUpperCase(palabra.codePointAt(0));
        String base = palabra.toLowerCase(Locale.ROOT);
        Set<String> candidatas = new LinkedHashSet<>();

        for (String[] rep : reemplazos) {
            for (int i = base.indexOf(rep[0]); i >= 0; i = base.indexOf(rep[0], i + 1)) {
                candidatas.add(base.substring(0, i) + rep[1] + base.substring(i + rep[0].length()));
            }
        }
        for (int i = 0; i < base.length(); i++) {
            for (String grupo : grupos) {
                if (grupo.indexOf(base.charAt(i)) >= 0) {
                    for (char c : grupo.toCharArray()) {
                        candidatas.add(base.substring(0, i) + c + base.substring(i + 1));
                    }
                }
            }
        }
        String letras = letrasProbables.toLowerCase(Locale.ROOT).chars().distinct()
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
        for (int i = 0; i < base.length(); i++) {
            candidatas.add(base.substring(0, i) + base.substring(i + 1));
            if (i + 1 < base.length()) {
                candidatas.add(base.substring(0, i) + base.charAt(i + 1) + base.charAt(i) + base.substring(i + 2));
            }
        }
        for (int i = 0; i <= base.length(); i++) {
            for (char c : letras.toCharArray()) {
                if (i < base.length()) {
                    candidatas.add(base.substring(0, i) + c + base.substring(i + 1));
                }
                candidatas.add(base.substring(0, i) + c + base.substring(i));
            }
        }
        for (int i = 1; i < base.length(); i++) {
            candidatas.add(base.substring(0, i) + " " + base.substring(i));
        }

        List<String> resultado = new ArrayList<>();
        for (String candidata : candidatas) {
            if (candidata.equals(base) || candidata.isBlank()) {
                continue;
            }
            boolean correcta = candidata.contains(" ")
                    ? candidata.chars().filter(c -> c == ' ').count() == 1
                            && java.util.Arrays.stream(candidata.split(" ")).allMatch(p -> p.length() > 1 && existe(p))
                    : existe(candidata);
            if (correcta) {
                resultado.add(mayuscula ? capitalizar(candidata) : candidata);
                if (resultado.size() >= maximo) {
                    break;
                }
            }
        }
        return resultado;
    }

    private static String capitalizar(String palabra) {
        return palabra.isEmpty() ? palabra
                : palabra.substring(0, 1).toUpperCase(Locale.ROOT) + palabra.substring(1);
    }
}
