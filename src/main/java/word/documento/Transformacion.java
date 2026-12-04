package word.documento;

/**
 * Cambios de mayúsculas/minúsculas que se pueden aplicar al texto.
 * <p>
 * Todas trabajan carácter a carácter, así que el texto resultante tiene
 * siempre la misma longitud que el original y el formato se puede conservar.
 */
public enum Transformacion {
    MAYUSCULAS,
    MINUSCULAS,
    /** Primera letra de cada palabra en mayúscula y el resto en minúscula. */
    TITULO;

    /**
     * Aplica la transformación a {@code texto}.
     *
     * @param anterior carácter que precede al texto en el documento (o
     *                 {@code '\n'} si no hay ninguno); sirve para saber si el
     *                 primer carácter empieza palabra.
     */
    public String aplicar(String texto, char anterior) {
        char[] resultado = texto.toCharArray();
        char previo = anterior;
        for (int i = 0; i < resultado.length; i++) {
            char c = resultado[i];
            resultado[i] = switch (this) {
                case MAYUSCULAS -> Character.toUpperCase(c);
                case MINUSCULAS -> Character.toLowerCase(c);
                case TITULO -> Character.isLetterOrDigit(previo)
                        ? Character.toLowerCase(c)
                        : Character.toUpperCase(c);
            };
            previo = c;
        }
        return new String(resultado);
    }

    public String aplicar(String texto) {
        return aplicar(texto, '\n');
    }
}
