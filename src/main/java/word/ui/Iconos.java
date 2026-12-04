package word.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.net.URL;
import javax.swing.Icon;
import javax.swing.ImageIcon;

/** Carga los íconos de {@code /word/iconos}. Si falta uno, la app sigue funcionando sin él. */
public final class Iconos {

    private Iconos() {
    }

    public static ImageIcon cargar(String nombre) {
        URL url = Iconos.class.getResource("/word/iconos/" + nombre);
        if (url == null) {
            System.err.println("Icono no encontrado: " + nombre);
            return null;
        }
        return new ImageIcon(url);
    }

    /**
     * Ícono PNG que se ve bien en ambos temas: en modo oscuro se dibuja una
     * versión con los grises oscuros aclarados (los colores no se tocan).
     */
    static Icon adaptable(String nombre) {
        ImageIcon base = cargar(nombre);
        if (base == null) {
            return null;
        }
        return new Icon() {
            private java.awt.Image clara;

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                if (!Tema.esOscuro()) {
                    base.paintIcon(c, g, x, y);
                    return;
                }
                if (clara == null) {
                    clara = aclarar(base);
                }
                g.drawImage(clara, x, y, null);
            }

            @Override
            public int getIconWidth() {
                return base.getIconWidth();
            }

            @Override
            public int getIconHeight() {
                return base.getIconHeight();
            }
        };
    }

    private static java.awt.Image aclarar(ImageIcon icono) {
        java.awt.image.BufferedImage imagen = new java.awt.image.BufferedImage(
                icono.getIconWidth(), icono.getIconHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagen.createGraphics();
        icono.paintIcon(null, g, 0, 0);
        g.dispose();
        for (int y = 0; y < imagen.getHeight(); y++) {
            for (int x = 0; x < imagen.getWidth(); x++) {
                int argb = imagen.getRGB(x, y);
                int r = (argb >> 16) & 0xFF;
                int v = (argb >> 8) & 0xFF;
                int a = argb & 0xFF;
                int maximo = Math.max(r, Math.max(v, a));
                int minimo = Math.min(r, Math.min(v, a));
                int promedio = (r + v + a) / 3;
                if (maximo - minimo < 40 && promedio < 140) { // gris oscuro o negro
                    int claro = 255 - promedio * 3 / 4;
                    imagen.setRGB(x, y, (argb & 0xFF000000) | (claro << 16) | (claro << 8) | claro);
                }
            }
        }
        return imagen;
    }

    /** Ícono de 16x16 dibujado con código (para botones sin imagen PNG). */
    private static Icon dibujado(java.util.function.Consumer<Graphics2D> dibujo) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.translate(x, y);
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Tema.iconos());
                    dibujo.accept(g2);
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }
        };
    }

    static Icon vinetas() {
        return dibujado(g -> {
            for (int y = 3; y <= 13; y += 5) {
                g.fillOval(1, y - 1, 3, 3);
                g.fillRect(6, y, 9, 1);
            }
        });
    }

    static Icon numeracion() {
        return dibujado(g -> {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 6));
            for (int i = 0; i < 3; i++) {
                int y = 3 + i * 5;
                g.drawString(String.valueOf(i + 1), 0, y + 3);
                g.fillRect(6, y, 9, 1);
            }
        });
    }

    /** Líneas de texto con una flecha hacia la derecha (aumentar) o izquierda (disminuir). */
    static Icon sangria(boolean aumentar) {
        return dibujado(g -> {
            g.fillRect(1, 1, 14, 1);
            g.fillRect(1, 14, 14, 1);
            for (int y = 5; y <= 10; y += 5) {
                g.fillRect(8, y, 7, 1);
            }
            int[] xs = aumentar ? new int[] {1, 5, 1} : new int[] {5, 1, 5};
            g.fillPolygon(xs, new int[] {5, 8, 11}, 3);
        });
    }

    /** Letra "A" con una barra del color elegido debajo (botón "Color de fuente"). */
    static Icon letraConColor(Color color) {
        return dibujado(g -> {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            g.drawString("A", 3, 11);
            barraDeColor(g, color);
        });
    }

    /** Ícono existente con una barra del color elegido debajo (botón "Resaltar"). */
    static Icon conBarraDeColor(Icon base, Color color) {
        return dibujado(g -> {
            if (base != null) {
                base.paintIcon(null, g, 0, -2);
            }
            barraDeColor(g, color);
        });
    }

    private static void barraDeColor(Graphics2D g, Color color) {
        g.setColor(color);
        g.fillRect(1, 13, 14, 3);
        g.setColor(new Color(0, 0, 0, 60));
        g.drawRect(1, 13, 13, 2);
    }

    /** Líneas de texto alineadas según {@code javax.swing.text.StyleConstants.ALIGN_*}. */
    static Icon alineacion(int alineacion) {
        int[] largos = {14, 9, 14, 10};
        return dibujado(g -> {
            for (int i = 0; i < largos.length; i++) {
                int largo = alineacion == javax.swing.text.StyleConstants.ALIGN_JUSTIFIED ? 14 : largos[i];
                int x = switch (alineacion) {
                    case javax.swing.text.StyleConstants.ALIGN_CENTER -> 1 + (14 - largo) / 2;
                    case javax.swing.text.StyleConstants.ALIGN_RIGHT -> 15 - largo;
                    default -> 1;
                };
                g.fillRect(x, 2 + i * 4, largo, 2);
            }
        });
    }

    /** Flechita hacia abajo para abrir un menú desplegable (no depende de que la fuente tenga "▾"). */
    static Icon flechaAbajo() {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Tema.iconos());
                    g2.fillPolygon(new int[] {x, x + 7, x + 3}, new int[] {y + 6, y + 6, y + 10}, 3);
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return 7;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }
        };
    }

    /** Cruz pequeña para cerrar una pestaña. */
    static Icon cerrar() {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean encima = c instanceof javax.swing.AbstractButton b && b.getModel().isRollover();
                    g2.setColor(encima ? new Color(0xD0, 0x30, 0x30) : Tema.textoSecundario());
                    g2.setStroke(new java.awt.BasicStroke(1.4f));
                    g2.drawLine(x + 2, y + 2, x + 8, y + 8);
                    g2.drawLine(x + 8, y + 2, x + 2, y + 8);
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return 10;
            }

            @Override
            public int getIconHeight() {
                return 10;
            }
        };
    }

    /** Marco con una montaña y un sol (botón "Imagen"). */
    static Icon imagen() {
        return dibujado(g -> {
            g.drawRect(1, 2, 13, 11);
            g.setColor(new Color(0xF2, 0xB1, 0x34));
            g.fillOval(9, 4, 3, 3);
            g.setColor(new Color(0x2E, 0x8B, 0x57));
            g.fillPolygon(new int[] {2, 6, 9, 11, 14}, new int[] {13, 7, 10, 8, 13}, 5);
        });
    }

    static Icon arcoiris() {
        return dibujado(g -> {
            Color[] colores = {Color.RED, Color.ORANGE, Color.YELLOW, Color.GREEN, Color.BLUE, Color.MAGENTA};
            for (int i = 0; i < colores.length; i++) {
                g.setColor(colores[i]);
                g.fillRect(1 + i * 14 / colores.length, 2, 3, 12);
            }
            g.setColor(Color.GRAY);
            g.drawRect(1, 2, 13, 11);
        });
    }

    /** Cuadrado de color sólido, usado en la paleta de colores. */
    static Icon color(Color color, int tamanio) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(color);
                g.fillRect(x, y, tamanio, tamanio);
                g.setColor(Color.GRAY);
                g.drawRect(x, y, tamanio - 1, tamanio - 1);
            }

            @Override
            public int getIconWidth() {
                return tamanio;
            }

            @Override
            public int getIconHeight() {
                return tamanio;
            }
        };
    }
}
