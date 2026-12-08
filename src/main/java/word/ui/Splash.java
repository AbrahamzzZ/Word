package word.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.concurrent.TimeUnit;
import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Pantalla de carga: el logo, el nombre, lo que se está cargando de verdad
 * (el diccionario, la ventana) y unos puntitos que avanzan mientras tanto.
 * Se cierra con un fundido cuando la ventana principal ya está abierta.
 * No bloquea el hilo de la interfaz.
 */
public final class Splash {

    private static final int ANCHO = 480;
    private static final int ALTO = 270;
    /** Margen transparente alrededor de la tarjeta, para la sombra. */
    private static final int SOMBRA = 12;
    private static final int RADIO = 12;
    /** Tiempo mínimo en pantalla, para que no sea un parpadeo si todo carga rápido. */
    private static final long MINIMO_MS = 900;
    /** Lo más que se espera al diccionario antes de abrir igual la ventana (sigue cargando después). */
    private static final long ESPERA_DICCIONARIO_S = 6;

    private static final Color AZUL = new Color(0x1F, 0x5F, 0xBF);

    private final JWindow ventana = new JWindow();
    private final Lienzo lienzo = new Lienzo();
    private final boolean oscuro = Tema.esOscuro();
    private final boolean conTransparencia;
    private final long inicio = System.currentTimeMillis();
    private final Timer animacion;
    private String estado = "Iniciando...";

    private Splash() {
        GraphicsDevice pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        conTransparencia = pantalla.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)
                && pantalla.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        int margen = conTransparencia ? SOMBRA : 0;
        lienzo.setPreferredSize(new Dimension(ANCHO + 2 * margen, ALTO + 2 * margen));
        ventana.setContentPane(lienzo);
        if (conTransparencia) {
            ventana.setBackground(new Color(0, 0, 0, 0)); // esquinas redondeadas y sombra
            ventana.setOpacity(0f);
        }
        ventana.setAlwaysOnTop(true);
        ventana.pack();
        ventana.setLocationRelativeTo(null);
        animacion = new Timer(16, e -> lienzo.repaint());
    }

    /**
     * Muestra la pantalla de carga, espera al diccionario de español, abre
     * la ventana con {@code abrir} y se cierra. Llamar desde el EDT.
     */
    public static void iniciar(Runnable abrir) {
        Splash splash = new Splash();
        splash.ventana.setVisible(true);
        splash.animacion.start();
        splash.fundido(0f, 1f, 180, null);
        splash.cargar(abrir);
    }

    private void cargar(Runnable abrir) {
        estado = "Cargando el diccionario de español...";
        Ortografia.diccionario()
                .completeOnTimeout(null, ESPERA_DICCIONARIO_S, TimeUnit.SECONDS)
                .whenComplete((d, error) -> SwingUtilities.invokeLater(() -> {
                    estado = "Abriendo la ventana...";
                    lienzo.paintImmediately(lienzo.getBounds());
                    // Un paso más para que se vea el mensaje antes de armar la ventana.
                    SwingUtilities.invokeLater(() -> abrirYCerrar(abrir));
                }));
    }

    private void abrirYCerrar(Runnable abrir) {
        try {
            abrir.run();
        } catch (RuntimeException e) {
            cerrar();
            throw e;
        }
        long falta = MINIMO_MS - (System.currentTimeMillis() - inicio);
        Timer espera = new Timer((int) Math.max(1, falta), e -> fundido(1f, 0f, 220, this::cerrar));
        espera.setRepeats(false);
        espera.start();
    }

    private void cerrar() {
        animacion.stop();
        ventana.dispose();
    }

    /** Cambia la opacidad de la ventana de {@code desde} a {@code hasta}; sin transparencia, salta al final. */
    private void fundido(float desde, float hasta, int ms, Runnable alTerminar) {
        if (!conTransparencia) {
            if (alTerminar != null) {
                alTerminar.run();
            }
            return;
        }
        long comienzo = System.currentTimeMillis();
        Timer timer = new Timer(15, null);
        timer.addActionListener(e -> {
            float t = Math.min(1f, (System.currentTimeMillis() - comienzo) / (float) ms);
            ventana.setOpacity(Math.max(0f, Math.min(1f, desde + (hasta - desde) * t)));
            if (t >= 1f) {
                timer.stop();
                if (alTerminar != null) {
                    alTerminar.run();
                }
            }
        });
        timer.start();
    }

    private static Font letra(String familia, int estilo, int tamanio) {
        Font f = new Font(familia, estilo, tamanio);
        return f.getFamily().equals(familia) ? f : new Font("Segoe UI", estilo, tamanio);
    }

    /** Dibuja toda la tarjeta (no usa componentes, así el fondo puede ser transparente). */
    private final class Lienzo extends JComponent {

        private final Font titulo = letra("Segoe UI Light", Font.PLAIN, 34);
        private final Font subtitulo = new Font("Segoe UI", Font.PLAIN, 13);
        private final Font chica = new Font("Segoe UI", Font.PLAIN, 12);

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
                int m = conTransparencia ? SOMBRA : 0;
                if (conTransparencia) {
                    g2.setComposite(AlphaComposite.Clear);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.setComposite(AlphaComposite.SrcOver);
                    dibujarSombra(g2, m);
                }
                Color fondo = oscuro ? new Color(0x1E, 0x23, 0x29) : Color.WHITE;
                Color texto = oscuro ? new Color(0xE6, 0xE9, 0xEE) : new Color(0x1B, 0x25, 0x33);
                Color secundario = oscuro ? new Color(0xA3, 0xAD, 0xBA) : new Color(0x4A, 0x56, 0x68);
                Color borde = oscuro ? new Color(0x34, 0x3B, 0x45) : new Color(0xDD, 0xE3, 0xEC);
                int radio = conTransparencia ? RADIO : 0;

                RoundRectangle2D tarjeta = new RoundRectangle2D.Float(m, m, ANCHO - 1f, ALTO - 1f, radio, radio);
                g2.setColor(fondo);
                g2.fill(tarjeta);
                // Franja azul arriba, recortada a las esquinas redondeadas.
                Graphics2D franja = (Graphics2D) g2.create();
                franja.clip(tarjeta);
                franja.setColor(AZUL);
                franja.fillRect(m, m, ANCHO, 5);
                franja.dispose();
                g2.setColor(borde);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(tarjeta);

                int x = m + 36;
                Iconos.dibujarLogo(g2, x, m + 38, 56);
                g2.setColor(texto);
                g2.setFont(titulo);
                FontMetrics fm = g2.getFontMetrics();
                int base = m + 38 + 28 + (fm.getAscent() - fm.getDescent()) / 2 - 8;
                g2.drawString("Word", x + 70, base);
                g2.setColor(secundario);
                g2.setFont(subtitulo);
                g2.drawString("Procesador de textos", x + 72, base + 22);

                g2.setFont(chica);
                g2.drawString(estado, x, m + ALTO - 70);
                dibujarPuntos(g2, x, m + ALTO - 57, ANCHO - 72, oscuro ? new Color(0x6E, 0xA1, 0xF0) : AZUL);
                g2.setColor(oscuro ? new Color(0x8C, 0x97, 0xA6) : new Color(0x5E, 0x6B, 0x7D));
                g2.drawString("Versión " + version(), x, m + ALTO - 22);
                String anio = "© " + java.time.Year.now();
                g2.drawString(anio, m + ANCHO - 36 - g2.getFontMetrics().stringWidth(anio), m + ALTO - 22);
            } finally {
                g2.dispose();
            }
        }

        /** Sombra suave: varios rectángulos redondeados casi transparentes, uno dentro de otro. */
        private void dibujarSombra(Graphics2D g2, int m) {
            for (int i = SOMBRA; i > 0; i--) {
                float alfa = 0.035f * (1f - i / (float) (SOMBRA + 1));
                g2.setColor(new Color(0f, 0f, 0f, alfa));
                g2.fill(new RoundRectangle2D.Float(m - i, m - i + 3, ANCHO + 2f * i, ALTO + 2f * i,
                        RADIO + 2f * i, RADIO + 2f * i));
            }
        }

        /**
         * Cinco puntitos que cruzan de izquierda a derecha, rápidos en los
         * bordes y lentos en el medio, uno detrás de otro (como en Office).
         */
        private void dibujarPuntos(Graphics2D g2, int x, int y, int ancho, Color color) {
            long ahora = System.currentTimeMillis() - inicio;
            int ciclo = 2400;
            int punto = 5;
            for (int i = 0; i < 5; i++) {
                long tiempo = ahora - i * 140L;
                if (tiempo < 0) {
                    continue;
                }
                float t = (tiempo % ciclo) / (float) ciclo;
                if (t > 0.8f) {
                    continue; // pausa entre una pasada y la siguiente
                }
                float u = t / 0.8f;
                float avance = 0.5f + 4f * (u - 0.5f) * (u - 0.5f) * (u - 0.5f); // lento en el medio
                float alfa = Math.min(1f, Math.min(u, 1f - u) * 8f);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(255 * alfa)));
                g2.fillOval(x + Math.round(avance * (ancho - punto)), y, punto, punto);
            }
        }
    }

    /** Versión del programa (la del manifiesto del .jar; al correr desde el IDE no hay). */
    private static String version() {
        String v = Splash.class.getPackage().getImplementationVersion();
        return v != null ? v : "1.0.0";
    }
}
