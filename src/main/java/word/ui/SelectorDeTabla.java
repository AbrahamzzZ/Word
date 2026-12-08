package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

/**
 * Menú del botón "Tabla": una cuadrícula para elegir filas y columnas con el
 * mouse, como en Word, y la opción "Insertar tabla..." para tablas más grandes.
 */
final class SelectorDeTabla extends JPopupMenu {

    private static final int COLUMNAS = 10;
    private static final int FILAS = 8;
    private static final int CUADRO = 18;

    private final BiConsumer<Integer, Integer> alElegir;
    private final JLabel titulo = new JLabel("Insertar tabla", SwingConstants.LEFT);
    private int filas;
    private int columnas;

    /** @param alElegir recibe las filas y las columnas elegidas */
    SelectorDeTabla(BiConsumer<Integer, Integer> alElegir) {
        this.alElegir = alElegir;
        titulo.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        JComponent cuadricula = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Color borde = UIManager.getColor("Component.borderColor");
                Color marcado = UIManager.getColor("Component.focusColor");
                for (int f = 0; f < FILAS; f++) {
                    for (int c = 0; c < COLUMNAS; c++) {
                        int x = c * CUADRO + 2;
                        int y = f * CUADRO + 2;
                        boolean elegido = f < filas && c < columnas;
                        g.setColor(elegido ? new Color(0xFFE2B6) : Color.WHITE);
                        g.fillRect(x, y, CUADRO - 3, CUADRO - 3);
                        g.setColor(elegido ? (marcado != null ? marcado : new Color(0xD08B2C))
                                : (borde != null ? borde : Color.GRAY));
                        g.drawRect(x, y, CUADRO - 3, CUADRO - 3);
                    }
                }
            }
        };
        cuadricula.setPreferredSize(new Dimension(COLUMNAS * CUADRO + 3, FILAS * CUADRO + 3));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                marcar(Math.min(FILAS, e.getY() / CUADRO + 1), Math.min(COLUMNAS, e.getX() / CUADRO + 1));
                cuadricula.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                marcar(0, 0);
                cuadricula.repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (filas > 0 && columnas > 0) {
                    int f = filas;
                    int c = columnas;
                    setVisible(false);
                    alElegir.accept(f, c);
                }
            }
        };
        cuadricula.addMouseListener(mouse);
        cuadricula.addMouseMotionListener(mouse);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(0, 6, 4, 6));
        panel.add(cuadricula, BorderLayout.CENTER);

        add(titulo);
        add(panel);
        addSeparator();
        JMenuItem dialogo = new JMenuItem("Insertar tabla...");
        dialogo.addActionListener(e -> preguntar());
        add(dialogo);
    }

    private void marcar(int f, int c) {
        filas = f;
        columnas = c;
        titulo.setText(f > 0 ? "Tabla de " + c + " x " + f : "Insertar tabla");
    }

    @Override
    public void show(Component invocador, int x, int y) {
        marcar(0, 0);
        super.show(invocador, x, y);
    }

    /** Pide el número de columnas y de filas. */
    private void preguntar() {
        Component padre = getInvoker();
        JSpinner columnasElegidas = new JSpinner(new SpinnerNumberModel(2, 1, word.documento.Tablas.MAXIMO, 1));
        JSpinner filasElegidas = new JSpinner(new SpinnerNumberModel(2, 1, word.documento.Tablas.MAXIMO, 1));
        JPanel campos = new JPanel(new java.awt.GridLayout(2, 2, 8, 6));
        campos.add(new JLabel("Número de columnas:"));
        campos.add(columnasElegidas);
        campos.add(new JLabel("Número de filas:"));
        campos.add(filasElegidas);
        int respuesta = JOptionPane.showConfirmDialog(padre, campos, "Insertar tabla",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta == JOptionPane.OK_OPTION) {
            alElegir.accept((Integer) filasElegidas.getValue(), (Integer) columnasElegidas.getValue());
        }
    }
}
