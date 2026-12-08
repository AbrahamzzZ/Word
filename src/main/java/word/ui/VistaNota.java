package word.ui;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.util.function.DoubleSupplier;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.Position;
import javax.swing.text.StyledDocument;
import javax.swing.text.View;
import word.documento.NotasAlPie;

/**
 * Llamada de una nota al pie: se dibuja como su número, chico y elevado
 * (el carácter que la representa en el documento no se ve).
 */
final class VistaNota extends View {

    /** Tamaño del número respecto de la letra del texto. */
    private static final float ESCALA_NUMERO = 0.65f;

    private final DoubleSupplier zoom;

    VistaNota(Element elemento, DoubleSupplier zoom) {
        super(elemento);
        this.zoom = zoom;
    }

    private StyledDocument doc() {
        return (StyledDocument) getDocument();
    }

    /** La letra del texto de alrededor, con el zoom. */
    private Font letraTexto() {
        Font letra = doc().getFont(getAttributes());
        return letra.deriveFont(letra.getSize2D() * (float) zoom.getAsDouble());
    }

    private Font letraNumero() {
        Font texto = letraTexto();
        return texto.deriveFont(texto.getSize2D() * ESCALA_NUMERO);
    }

    private FontMetrics medidas(Font letra) {
        java.awt.Container c = getContainer();
        return c != null ? c.getFontMetrics(letra)
                : java.awt.Toolkit.getDefaultToolkit().getFontMetrics(letra); // sin editor (al imprimir, no pasa)
    }

    /** Texto de cada llamada de este tramo (casi siempre una sola). */
    private String[] numeros() {
        int inicio = getStartOffset();
        int n = Math.max(0, getEndOffset() - inicio);
        String[] numeros = new String[n];
        int primero = n == 0 ? 1 : NotasAlPie.numero(doc(), inicio);
        for (int i = 0; i < n; i++) {
            numeros[i] = String.valueOf(primero + i);
        }
        return numeros;
    }

    /** Dónde empieza cada llamada, desde el borde izquierdo de la vista; el último es el ancho total. */
    private int[] bordes() {
        String[] numeros = numeros();
        FontMetrics fm = medidas(letraNumero());
        int[] bordes = new int[numeros.length + 1];
        for (int i = 0; i < numeros.length; i++) {
            bordes[i + 1] = bordes[i] + fm.stringWidth(numeros[i]) + (i < numeros.length - 1 ? 2 : 1);
        }
        return bordes;
    }

    @Override
    public float getPreferredSpan(int eje) {
        if (eje == View.X_AXIS) {
            int[] bordes = bordes();
            return bordes[bordes.length - 1];
        }
        return medidas(letraTexto()).getHeight();
    }

    /** Se apoya en la misma línea de base que el texto. */
    @Override
    public float getAlignment(int eje) {
        if (eje == View.Y_AXIS) {
            FontMetrics fm = medidas(letraTexto());
            return fm.getAscent() / (float) Math.max(1, fm.getHeight());
        }
        return super.getAlignment(eje);
    }

    @Override
    public void paint(Graphics g, Shape lugar) {
        Rectangle area = lugar.getBounds();
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            FontMetrics texto = medidas(letraTexto());
            Font letra = letraNumero();
            g2.setFont(letra);
            g2.setColor(doc().getForeground(getAttributes()));
            // La base del número queda a media altura de las mayúsculas del texto.
            int base = area.y + texto.getAscent() - Math.round(texto.getAscent() * 0.38f);
            String[] numeros = numeros();
            int[] bordes = bordes();
            for (int i = 0; i < numeros.length; i++) {
                g2.drawString(numeros[i], area.x + bordes[i], base);
            }
        } finally {
            g2.dispose();
        }
    }

    @Override
    public Shape modelToView(int posicion, Shape lugar, Position.Bias sesgo) throws BadLocationException {
        int inicio = getStartOffset();
        int fin = getEndOffset();
        if (posicion < inicio || posicion > fin) {
            throw new BadLocationException("Fuera de la nota", posicion);
        }
        Rectangle area = lugar.getBounds();
        int[] bordes = bordes();
        int x = area.x + bordes[Math.min(bordes.length - 1, posicion - inicio)];
        return new Rectangle(x, area.y, 0, area.height);
    }

    @Override
    public int viewToModel(float x, float y, Shape lugar, Position.Bias[] sesgo) {
        Rectangle area = lugar.getBounds();
        int[] bordes = bordes();
        sesgo[0] = Position.Bias.Forward;
        for (int i = 0; i < bordes.length - 1; i++) {
            if (x < area.x + (bordes[i] + bordes[i + 1]) / 2f) {
                return getStartOffset() + i;
            }
        }
        return getEndOffset();
    }

    /** Al dejar el mouse sobre el número se ve el texto de la nota. */
    @Override
    public String getToolTipText(float x, float y, Shape lugar) {
        String texto = NotasAlPie.texto(getAttributes());
        return texto == null ? null : "Nota al pie: " + texto;
    }
}
