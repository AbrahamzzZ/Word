package word.documento;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

/** Carga, ajusta y convierte las imágenes que se insertan en el documento. */
public final class Imagenes {

    /** Ancho máximo (en píxeles) de una imagen dentro de la hoja. */
    public static final int ANCHO_MAXIMO = 600;

    private Imagenes() {
    }

    /** Lee una imagen (PNG, JPG, GIF, BMP) y la reduce si es más ancha que la hoja. */
    public static ImageIcon cargar(Path archivo) throws IOException {
        try (InputStream entrada = Files.newInputStream(archivo)) {
            return desdeStream(entrada);
        }
    }

    /** @return la imagen, o {@code null} si el formato no es una imagen reconocida */
    public static ImageIcon desdeStream(InputStream entrada) throws IOException {
        BufferedImage imagen = ImageIO.read(entrada);
        if (imagen == null) {
            return null;
        }
        return new ImageIcon(ajustarAncho(imagen, ANCHO_MAXIMO));
    }

    /** Atributos de texto que representan una imagen dentro del documento. */
    public static SimpleAttributeSet comoAtributos(Icon icono) {
        SimpleAttributeSet atributos = new SimpleAttributeSet();
        StyleConstants.setIcon(atributos, icono);
        return atributos;
    }

    /** Dibuja cualquier {@link Icon} en una imagen, p. ej. para guardarla como PNG. */
    public static BufferedImage aImagen(Icon icono) {
        BufferedImage imagen = new BufferedImage(Math.max(1, icono.getIconWidth()), Math.max(1, icono.getIconHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagen.createGraphics();
        try {
            icono.paintIcon(null, g, 0, 0);
        } finally {
            g.dispose();
        }
        return imagen;
    }

    /**
     * Imagen dibujada a un tamaño distinto del original. Guarda el original,
     * así se puede agrandar o achicar varias veces sin perder calidad.
     */
    public static final class Escalada implements Icon {
        private final BufferedImage original;
        private final int ancho;
        private final int alto;

        public Escalada(BufferedImage original, int ancho, int alto) {
            this.original = original;
            this.ancho = Math.max(1, ancho);
            this.alto = Math.max(1, alto);
        }

        @Override
        public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.drawImage(original, x, y, ancho, alto, null);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return ancho;
        }

        @Override
        public int getIconHeight() {
            return alto;
        }
    }

    /** La imagen de un ícono a su resolución original (sin la reducción con que se muestra). */
    public static BufferedImage original(Icon icono) {
        if (icono instanceof Escalada e) {
            return e.original;
        }
        if (icono instanceof ImageIcon i && i.getImage() instanceof BufferedImage b) {
            return b;
        }
        return aImagen(icono);
    }

    /** La misma imagen con otro tamaño en pantalla (en píxeles), sin perder la original. */
    public static Icon conTamanio(Icon icono, int ancho, int alto) {
        return new Escalada(original(icono), ancho, alto);
    }

    static BufferedImage ajustarAncho(BufferedImage imagen, int anchoMaximo) {
        if (imagen.getWidth() <= anchoMaximo) {
            return imagen;
        }
        int alto = Math.max(1, Math.round(imagen.getHeight() * (anchoMaximo / (float) imagen.getWidth())));
        BufferedImage reducida = new BufferedImage(anchoMaximo, alto, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = reducida.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(imagen, 0, 0, anchoMaximo, alto, null);
        } finally {
            g.dispose();
        }
        return reducida;
    }
}
