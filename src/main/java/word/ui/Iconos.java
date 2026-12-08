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

    // ------------------------------------------------------------------ logo

    private static final Color AZUL_LOGO = new Color(0x1F, 0x5F, 0xBF);
    private static final Color CELESTE_LOGO = new Color(0x9C, 0xC0, 0xF2);
    private static final Color NARANJA_LOGO = new Color(0xE8, 0x83, 0x3A);
    private static final Color AZUL_OSCURO_LOGO = new Color(0x17, 0x3A, 0x73);

    /**
     * Dibuja el logo de la aplicación (una hoja con la esquina doblada,
     * renglones y una pluma) en un cuadrado de {@code lado} píxeles. En
     * tamaños chicos se simplifica para que no se empaste.
     */
    static void dibujarLogo(Graphics2D g, int x, int y, int lado) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);
            g2.scale(lado / 64.0, lado / 64.0); // el logo está diseñado en 64 x 64

            java.awt.geom.Path2D hoja = new java.awt.geom.Path2D.Double();
            hoja.moveTo(14, 6);
            hoja.lineTo(40, 6);
            hoja.lineTo(52, 18);
            hoja.lineTo(52, 56);
            hoja.quadTo(52, 58, 50, 58);
            hoja.lineTo(14, 58);
            hoja.quadTo(12, 58, 12, 56);
            hoja.lineTo(12, 8);
            hoja.quadTo(12, 6, 14, 6);
            hoja.closePath();
            g2.setColor(AZUL_LOGO);
            g2.fill(hoja);

            java.awt.geom.Path2D esquina = new java.awt.geom.Path2D.Double();
            esquina.moveTo(40, 6);
            esquina.lineTo(40, 16);
            esquina.quadTo(40, 18, 42, 18);
            esquina.lineTo(52, 18);
            esquina.closePath();
            g2.setColor(CELESTE_LOGO);
            g2.fill(esquina);

            g2.setColor(Color.WHITE);
            if (lado <= 24) {
                g2.fill(new java.awt.geom.RoundRectangle2D.Double(19, 28, 26, 6, 6, 6));
            } else if (lado <= 40) {
                g2.fill(new java.awt.geom.RoundRectangle2D.Double(19, 26, 22, 4, 4, 4));
                g2.fill(new java.awt.geom.RoundRectangle2D.Double(19, 36, 26, 4, 4, 4));
            } else {
                g2.fill(new java.awt.geom.RoundRectangle2D.Double(19, 26, 22, 3.5, 3.5, 3.5));
                g2.fill(new java.awt.geom.RoundRectangle2D.Double(19, 34, 26, 3.5, 3.5, 3.5));
                g2.fill(new java.awt.geom.RoundRectangle2D.Double(19, 42, 12, 3.5, 3.5, 3.5));
            }

            java.awt.geom.Path2D pluma = new java.awt.geom.Path2D.Double();
            pluma.moveTo(47, 39);
            pluma.lineTo(55, 47);
            pluma.lineTo(44, 58);
            pluma.lineTo(38, 58);
            pluma.lineTo(38, 52);
            pluma.closePath();
            g2.setColor(NARANJA_LOGO);
            g2.fill(pluma);
            if (lado >= 64) { // la ranura de la pluma solo se ve en grande
                g2.setColor(AZUL_OSCURO_LOGO);
                g2.setStroke(new java.awt.BasicStroke(1.5f, java.awt.BasicStroke.CAP_ROUND,
                        java.awt.BasicStroke.JOIN_ROUND));
                g2.draw(new java.awt.geom.Line2D.Double(38, 58, 43, 53));
            }
        } finally {
            g2.dispose();
        }
    }

    /** El logo como imagen de {@code lado} x {@code lado} píxeles. */
    static java.awt.image.BufferedImage logo(int lado) {
        java.awt.image.BufferedImage imagen =
                new java.awt.image.BufferedImage(lado, lado, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagen.createGraphics();
        dibujarLogo(g, 0, 0, lado);
        g.dispose();
        return imagen;
    }

    /** El logo en los tamaños que piden la barra de título, la barra de tareas y Alt+Tab. */
    static java.util.List<java.awt.Image> logosDeVentana() {
        java.util.List<java.awt.Image> logos = new java.util.ArrayList<>();
        for (int lado : new int[] {16, 20, 24, 32, 40, 48, 64, 128, 256}) {
            logos.add(logo(lado));
        }
        return logos;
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

    /** Marcador resaltador inclinado (botón "Color de resaltado"; la barra de color se agrega aparte). */
    static Icon resaltador() {
        return dibujado(g -> {
            g.rotate(Math.toRadians(40), 8, 8);
            g.setStroke(new java.awt.BasicStroke(1.2f));
            g.drawRoundRect(5, 0, 6, 8, 2, 2);                                  // cuerpo
            g.fillPolygon(new int[] {5, 11, 10, 6}, new int[] {8, 8, 11, 11}, 4); // cuello
            g.fillPolygon(new int[] {6, 10, 9, 7}, new int[] {11, 11, 14, 14}, 4); // punta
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

    /** Dos hojas, una sobre otra, separadas por una línea punteada (botón "Salto de página"). */
    static Icon saltoDePagina() {
        return dibujado(g -> {
            g.drawPolyline(new int[] {3, 3, 13, 13}, new int[] {0, 5, 5, 0}, 4);   // final de una hoja
            g.drawPolyline(new int[] {3, 3, 13, 13}, new int[] {16, 11, 11, 16}, 4); // comienzo de la otra
            for (int x = 0; x <= 15; x += 3) {
                g.fillRect(x, 8, 2, 1);
            }
        });
    }

    /** Hoja con una franja arriba y otra abajo (botón "Encabezado y pie"). */
    static Icon encabezadoPie() {
        return dibujado(g -> {
            g.drawRect(2, 0, 11, 15);
            g.fillRect(4, 2, 7, 2);
            g.fillRect(4, 12, 7, 2);
            Color tenue = new Color(g.getColor().getRed(), g.getColor().getGreen(), g.getColor().getBlue(), 90);
            g.setColor(tenue);
            g.fillRect(4, 6, 7, 1);
            g.fillRect(4, 8, 7, 1);
            g.fillRect(4, 10, 5, 1);
        });
    }

    /** Líneas de texto con una flecha doble vertical (botón "Interlineado"). */
    static Icon interlineado() {
        return dibujado(g -> {
            for (int y = 2; y <= 14; y += 4) {
                g.fillRect(7, y, 8, 1);
            }
            g.fillRect(2, 3, 2, 10);
            g.fillPolygon(new int[] {0, 6, 3}, new int[] {4, 4, 1}, 3);
            g.fillPolygon(new int[] {0, 6, 3}, new int[] {12, 12, 15}, 3);
        });
    }

    /** "ab" con una línea encima (botón "Tachado"). */
    static Icon tachado() {
        return dibujado(g -> {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            g.drawString("ab", 2, 12);
            g.fillRect(1, 8, 14, 1);
        });
    }

    /** "x" con un 2 abajo (subíndice) o arriba (superíndice). */
    static Icon indice(boolean arriba) {
        return dibujado(g -> {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            g.drawString("x", 1, 12);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 8));
            g.setColor(new Color(0x2F, 0x6F, 0xD6));
            g.drawString("2", 9, arriba ? 7 : 15);
        });
    }

    /** Brocha (botón "Copiar formato"). */
    static Icon brocha() {
        return dibujado(g -> {
            g.fillRoundRect(2, 1, 11, 5, 2, 2);                 // cerdas
            g.fillRect(7, 6, 2, 3);                             // cuello
            g.setStroke(new java.awt.BasicStroke(1.6f));
            g.drawLine(8, 9, 8, 15);                            // mango
            g.setColor(new Color(0xF2, 0xB1, 0x34));
            g.fillRect(3, 2, 9, 2);                             // pintura
        });
    }

    /** Dos eslabones de cadena (botón "Vínculo"). */
    static Icon vinculo() {
        return dibujado(g -> {
            g.setStroke(new java.awt.BasicStroke(1.6f));
            g.rotate(Math.toRadians(-45), 8, 8);
            g.drawRoundRect(0, 5, 9, 6, 6, 6);
            g.drawRoundRect(7, 5, 9, 6, 6, 6);
        });
    }

    /** Líneas con números a la derecha (botón "Tabla de contenido"). */
    static Icon tablaDeContenido() {
        return dibujado(g -> {
            g.fillRect(1, 1, 9, 2);
            for (int y = 6; y <= 14; y += 4) {
                int x = y == 10 ? 3 : 1;
                g.fillRect(x, y, 8 - x, 1);
                for (int p = 10; p < 13; p += 2) {
                    g.fillRect(p, y, 1, 1);
                }
                g.fillRect(14, y - 1, 2, 2);
            }
        });
    }

    /** Omega (botón "Símbolo"). */
    static Icon simbolo() {
        return dibujado(g -> {
            g.setFont(new java.awt.Font(java.awt.Font.SERIF, java.awt.Font.BOLD, 16));
            g.drawString("Ω", 1, 14);
        });
    }

    /** "ab" con un 1 elevado y una nota abajo (botón "Nota al pie"). */
    static Icon notaAlPie() {
        return dibujado(g -> {
            g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 9));
            g.drawString("ab", 0, 8);
            g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 7));
            g.drawString("1", 12, 5);
            g.fillRect(0, 11, 6, 1);
            g.fillRect(0, 14, 16, 1);
        });
    }

    /** Hoja de calendario (botón "Fecha y hora"). */
    static Icon fecha() {
        return dibujado(g -> {
            g.drawRect(0, 2, 15, 13);
            g.fillRect(0, 2, 16, 4);
            g.fillRect(3, 0, 2, 4);
            g.fillRect(11, 0, 2, 4);
            for (int y = 8; y <= 12; y += 4) {
                for (int x = 3; x <= 12; x += 3) {
                    g.fillRect(x, y, 2, 2);
                }
            }
        });
    }

    /** Recuadro punteado con el borde de abajo marcado (botón de bordes de párrafo). */
    static Icon bordesParrafo() {
        return dibujado(g -> {
            for (int i = 0; i < 16; i += 3) {
                g.fillRect(i, 0, 1, 1);
                g.fillRect(0, i, 1, 1);
                g.fillRect(15, i, 1, 1);
            }
            g.fillRect(0, 14, 16, 2);
            g.fillRect(4, 5, 8, 1);
            g.fillRect(4, 9, 8, 1);
        });
    }

    /** Imagen con una línea de texto debajo (botón "Pie de foto"). */
    static Icon pieDeFoto() {
        return dibujado(g -> {
            g.drawRect(2, 0, 11, 9);
            g.fillPolygon(new int[] {3, 7, 10}, new int[] {9, 4, 9}, 3);
            g.fillRect(1, 12, 14, 1);
            g.fillRect(4, 15, 8, 1);
        });
    }

    /** Cuadrícula de 3 x 3 (botón "Tabla"). */
    static Icon tabla() {
        return dibujado(g -> {
            g.drawRect(0, 1, 15, 13);
            g.fillRect(0, 1, 16, 3);
            g.fillRect(5, 1, 1, 14);
            g.fillRect(10, 1, 1, 14);
            g.fillRect(0, 9, 16, 1);
        });
    }

    /** Tabla con una fila o columna resaltada y un "+" (botón "Insertar" de tablas). */
    static Icon tablaInsertar() {
        return dibujado(g -> {
            g.drawRect(0, 5, 10, 10);
            g.fillRect(0, 10, 11, 1);
            g.fillRect(5, 5, 1, 11);
            g.fillRect(12, 0, 1, 7);
            g.fillRect(9, 3, 7, 1);
        });
    }

    /** Tabla con una cruz (botón "Eliminar" de tablas). */
    static Icon tablaEliminar() {
        return dibujado(g -> {
            g.drawRect(0, 5, 10, 10);
            g.fillRect(0, 10, 11, 1);
            g.fillRect(5, 5, 1, 11);
            for (int i = 0; i < 6; i++) {
                g.fillRect(10 + i, i, 1, 1);
                g.fillRect(15 - i, i, 1, 1);
            }
        });
    }

    /** Dos celdas que se juntan en una (botón "Combinar"). */
    static Icon combinarCeldas() {
        return dibujado(g -> {
            g.drawRect(0, 3, 15, 9);
            g.fillRect(3, 7, 3, 1);
            g.fillRect(10, 7, 3, 1);
            g.fillRect(5, 6, 1, 3);
            g.fillRect(10, 6, 1, 3);
        });
    }

    /** Una celda partida en dos (botón "Dividir"). */
    static Icon dividirCelda() {
        return dibujado(g -> {
            g.drawRect(0, 3, 15, 9);
            g.fillRect(7, 3, 2, 10);
        });
    }

    /** Celda con fondo (botón "Sombreado"). */
    static Icon sombreado() {
        return dibujado(g -> {
            g.drawRect(0, 2, 15, 11);
            Color tenue = new Color(g.getColor().getRed(), g.getColor().getGreen(), g.getColor().getBlue(), 90);
            g.setColor(tenue);
            g.fillRect(2, 4, 12, 8);
        });
    }

    /** Cuadrícula de líneas finas (botón "Bordes"). */
    static Icon bordes() {
        return dibujado(g -> {
            g.drawRect(0, 0, 15, 15);
            g.drawLine(8, 0, 8, 15);
            g.drawLine(0, 8, 15, 8);
        });
    }

    /** Columnas del mismo ancho con flechas (botón "Distribuir columnas"). */
    static Icon distribuirColumnas() {
        return dibujado(g -> {
            g.drawRect(0, 3, 15, 9);
            g.fillRect(5, 3, 1, 10);
            g.fillRect(10, 3, 1, 10);
            g.fillRect(1, 15, 14, 1);
            g.fillRect(1, 14, 1, 2);
            g.fillRect(14, 14, 1, 2);
        });
    }

    /** Hoja con las esquinas de los márgenes marcadas (botón "Tamaño y márgenes"). */
    static Icon disenoPagina() {
        return dibujado(g -> {
            g.drawRect(2, 0, 11, 15);
            Color tenue = new Color(g.getColor().getRed(), g.getColor().getGreen(), g.getColor().getBlue(), 110);
            g.setColor(tenue);
            g.drawRect(4, 3, 7, 9);
        });
    }

    /** Lista con sangrías (opción "Panel de navegación"). */
    static Icon navegacion() {
        return dibujado(g -> {
            g.drawRect(0, 1, 15, 13);
            g.fillRect(0, 1, 5, 14);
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
