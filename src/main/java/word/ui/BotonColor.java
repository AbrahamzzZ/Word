package word.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

/**
 * Botón dividido para elegir un color, como el de "Color de fuente" de Word:
 * la parte principal aplica el último color usado y la flecha abre una paleta.
 */
final class BotonColor extends JPanel {

    private final JButton principal = new JButton();
    private final JButton flecha = new JButton(Iconos.flechaAbajo());
    private final Function<Color, Icon> icono;
    private final Consumer<Color> alAplicar;
    private final String titulo;
    private Color color;

    /**
     * @param icono     dibuja el ícono del botón principal para un color dado
     * @param alAplicar se llama con el color elegido
     */
    BotonColor(String titulo, Color inicial, Map<String, Color> paleta,
               Function<Color, Icon> icono, Consumer<Color> alAplicar) {
        super(new BorderLayout(0, 0));
        this.titulo = titulo;
        this.icono = icono;
        this.alAplicar = alAplicar;
        setOpaque(false);

        principal.setFocusable(false);
        principal.setToolTipText(titulo);
        principal.addActionListener(e -> alAplicar.accept(color));
        flecha.setFocusable(false);
        flecha.setToolTipText(titulo + ": elegir color");
        flecha.setMargin(new Insets(3, 2, 3, 2));
        principal.setMargin(new Insets(3, 4, 3, 4));
        principal.putClientProperty("JButton.buttonType", "toolBarButton");
        flecha.putClientProperty("JButton.buttonType", "toolBarButton");

        JPopupMenu menu = new JPopupMenu();
        JPanel muestras = new JPanel(new GridLayout(0, 6, 3, 3));
        muestras.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        muestras.setOpaque(false);
        paleta.forEach((nombre, c) -> {
            JButton muestra = new JButton(Iconos.color(c, 16));
            muestra.setToolTipText(nombre);
            muestra.setFocusable(false);
            muestra.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
            muestra.setContentAreaFilled(false);
            muestra.addActionListener(e -> {
                menu.setVisible(false);
                elegir(c);
            });
            muestras.add(muestra);
        });
        menu.add(muestras);
        menu.addSeparator();
        JMenuItem mas = new JMenuItem("Más colores...", Iconos.arcoiris());
        mas.addActionListener(e -> {
            Color elegido = JColorChooser.showDialog(this, titulo, color);
            if (elegido != null) {
                elegir(elegido);
            }
        });
        menu.add(mas);
        flecha.addActionListener(e -> menu.show(principal, 0, principal.getHeight()));

        add(principal, BorderLayout.CENTER);
        add(flecha, BorderLayout.EAST);
        setColor(inicial);
    }

    Color getColor() {
        return color;
    }

    private void setColor(Color nuevo) {
        color = nuevo;
        principal.setIcon(icono.apply(nuevo));
    }

    private void elegir(Color nuevo) {
        setColor(nuevo);
        alAplicar.accept(nuevo);
    }

    @Override
    public String getToolTipText() {
        return titulo;
    }
}
