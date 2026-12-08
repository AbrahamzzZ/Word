package word.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;

/**
 * Ventana "Símbolo": cuadrículas de símbolos por categoría. Un clic inserta
 * el símbolo donde está el cursor; la ventana queda abierta para seguir
 * insertando, como en Word.
 */
final class DialogoSimbolo extends JDialog {

    private static final String[][] CATEGORIAS = {
            {"Comunes", "©®™°±×÷€$£¥¢§¶•…–—«»¿¡“”‘’†‡‰№℃½¼¾¹²³µ"},
            {"Flechas", "←→↑↓↔↕⇐⇒⇑⇓⇔↖↗↘↙➔➜✓✗✔✘☐☑☒★☆♥♦♣♠●○■□▲△▼▽◆◇"},
            {"Griego", "αβγδεζηθικλμνξοπρστυφχψωΑΒΓΔΕΖΗΘΙΚΛΜΝΞΟΠΡΣΤΥΦΧΨΩ"},
            {"Matemáticas", "≈≠≤≥∞∑∏√∫∂∆∇∈∉⊂⊃∩∪∧∨¬∀∃∅∝∠⊥∥≡≅∴∵ℕℤℚℝℂ‰′″"},
            {"Monedas y otros", "€$£¥¢₩₹₽₿¤♀♂☺☹☼☀☁☂☎✉✂✏⌚⌛♪♫ªº¨´`^~|¦"},
    };

    private final JLabel nombre = new JLabel(" ");

    DialogoSimbolo(JFrame duenio, Consumer<String> insertar) {
        super(duenio, "Símbolo", false);
        JTabbedPane pestanas = new JTabbedPane();
        Font letra = new Font("Segoe UI Symbol", Font.PLAIN, 18);
        for (String[] categoria : CATEGORIAS) {
            String simbolos = categoria[1];
            JPanel grilla = new JPanel(new GridLayout(0, 12, 2, 2));
            grilla.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
            simbolos.codePoints().forEach(cp -> {
                String s = new String(Character.toChars(cp));
                JButton boton = new JButton(s);
                boton.setFont(letra.canDisplay(cp) ? letra : boton.getFont().deriveFont(18f));
                boton.setMargin(new java.awt.Insets(2, 2, 2, 2));
                boton.setPreferredSize(new Dimension(38, 36));
                boton.setFocusable(false);
                boton.setToolTipText(descripcion(cp));
                boton.addActionListener(e -> {
                    insertar.accept(s);
                    nombre.setText("Insertado: " + s + "   " + descripcion(cp));
                });
                grilla.add(boton);
            });
            JPanel arriba = new JPanel(new BorderLayout());
            arriba.add(grilla, BorderLayout.NORTH);
            pestanas.addTab(categoria[0], arriba);
        }
        JButton cerrar = new JButton("Cerrar");
        cerrar.addActionListener(e -> setVisible(false));
        JPanel abajo = new JPanel(new BorderLayout());
        abajo.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
        abajo.add(nombre, BorderLayout.CENTER);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        derecha.add(cerrar);
        abajo.add(derecha, BorderLayout.EAST);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(pestanas, BorderLayout.CENTER);
        getContentPane().add(abajo, BorderLayout.SOUTH);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                setVisible(false);
            }
        });
        setFocusableWindowState(false); // el cursor sigue en el documento mientras se insertan símbolos
        pack();
        setResizable(false);
        setLocationRelativeTo(duenio);
    }

    /** Nombre Unicode del símbolo en minúsculas, como ayuda. */
    private static String descripcion(int cp) {
        String n = Character.getName(cp);
        return n == null ? "" : n.toLowerCase(java.util.Locale.ROOT) + String.format("  (U+%04X)", cp);
    }
}
