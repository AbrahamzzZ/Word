package word.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import word.documento.NotasAlPie;

/**
 * Las notas al pie de cada hoja, que se reparten al paginar: cada línea con
 * una llamada le reserva a su hoja el lugar de la nota, abajo del texto. Si
 * no cabe la línea más su nota, las dos pasan a la hoja siguiente (como en
 * Word, la nota queda en la misma hoja que su llamada).
 */
final class NotasPorHoja {

    /** Tamaño de la letra de las notas, en puntos (sin zoom). */
    static final float TAMANIO = 12f;

    /** Un renglón de una nota; {@code numero} solo en el primero. */
    private record Renglon(String numero, String texto, int sangria) {
    }

    private final Map<Integer, List<Renglon>> renglones = new TreeMap<>();
    private final Map<Integer, Integer> reservas = new HashMap<>();
    private final Font letra;
    private final Font letraNumero;
    private final FontMetrics medidas;
    private final int ancho;
    private final int separador;
    private final Color color;

    /**
     * @param ancho ancho del texto de la hoja, en píxeles con zoom
     */
    NotasPorHoja(java.awt.Component editor, String familia, Color color, float zoom, int ancho) {
        this.letra = new Font(familia, Font.PLAIN, 1).deriveFont(TAMANIO * zoom);
        this.letraNumero = letra.deriveFont(letra.getSize2D() * 0.75f);
        this.medidas = editor.getFontMetrics(letra);
        this.ancho = Math.max(40, ancho);
        this.separador = Math.round(12 * zoom);
        this.color = color;
    }

    int reservaDe(int pagina) {
        return reservas.getOrDefault(pagina, 0);
    }

    /** Cuánto lugar ocupan {@code notas} si se agregan a la hoja {@code pagina}. */
    private int costo(int pagina, List<NotasAlPie.Nota> notas) {
        if (notas.isEmpty()) {
            return 0;
        }
        int lineas = 0;
        for (NotasAlPie.Nota nota : notas) {
            lineas += envolver(nota).size();
        }
        return lineas * medidas.getHeight() + (reservaDe(pagina) == 0 ? separador : 0);
    }

    /**
     * Como {@link Paginacion#ubicar}, pero teniendo en cuenta el lugar que ya
     * ocupan las notas de la hoja y el de las notas que trae la línea.
     */
    int ubicar(Paginacion paginacion, int y, int alto, List<NotasAlPie.Nota> notas) {
        int pagina = paginacion.paginaEn(y);
        int dentro = y - pagina * paginacion.paso();
        int limite = paginacion.altoContenido() - reservaDe(pagina);
        int costo = costo(pagina, notas);
        boolean enElHueco = dentro >= limite;
        boolean noCabe = dentro > 0 && dentro + alto > limite - costo;
        if (enElHueco || noCabe) {
            pagina++;
            y = pagina * paginacion.paso();
            costo = costo(pagina, notas);
        }
        if (!notas.isEmpty()) {
            reservas.merge(pagina, costo, Integer::sum);
            List<Renglon> deLaHoja = renglones.computeIfAbsent(pagina, p -> new ArrayList<>());
            for (NotasAlPie.Nota nota : notas) {
                deLaHoja.addAll(envolver(nota));
            }
        }
        return y;
    }

    /** Parte el texto de la nota en renglones del ancho de la hoja, con sangría francesa después del número. */
    private List<Renglon> envolver(NotasAlPie.Nota nota) {
        String numero = String.valueOf(nota.numero());
        int sangria = medidas.stringWidth(numero + "  ");
        int disponible = Math.max(20, ancho - sangria);
        List<Renglon> lineas = new ArrayList<>();
        StringBuilder linea = new StringBuilder();
        for (String palabra : nota.texto().split("\\s+")) {
            String prueba = linea.isEmpty() ? palabra : linea + " " + palabra;
            if (!linea.isEmpty() && medidas.stringWidth(prueba) > disponible) {
                lineas.add(new Renglon(lineas.isEmpty() ? numero : null, linea.toString(), sangria));
                linea.setLength(0);
                linea.append(palabra);
            } else {
                linea.setLength(0);
                linea.append(prueba);
            }
        }
        lineas.add(new Renglon(lineas.isEmpty() ? numero : null, linea.toString(), sangria));
        return lineas;
    }

    /**
     * Dibuja las notas al pie de cada hoja, abajo de su texto, con una
     * rayita encima como en Word.
     *
     * @param seccion lugar del texto en el editor (la parte de arriba de la primera hoja)
     */
    void dibujar(Graphics g, Rectangle seccion, Paginacion paginacion) {
        if (renglones.isEmpty()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(color);
            for (Map.Entry<Integer, List<Renglon>> hoja : renglones.entrySet()) {
                int pagina = hoja.getKey();
                int arriba = seccion.y + pagina * paginacion.paso() + paginacion.altoContenido() - reservaDe(pagina);
                g2.setStroke(new BasicStroke(1f));
                int raya = arriba + separador / 2;
                g2.drawLine(seccion.x, raya, seccion.x + Math.min(ancho, seccion.width) / 3, raya);
                int base = arriba + separador + medidas.getAscent();
                for (Renglon renglon : hoja.getValue()) {
                    if (renglon.numero() != null) {
                        g2.setFont(letraNumero);
                        g2.drawString(renglon.numero(), seccion.x, base - medidas.getAscent() / 3);
                    }
                    g2.setFont(letra);
                    g2.drawString(renglon.texto(), seccion.x + renglon.sangria(), base);
                    base += medidas.getHeight();
                }
            }
        } finally {
            g2.dispose();
        }
    }
}
