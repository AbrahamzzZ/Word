package word.ui;

import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import javax.swing.JOptionPane;
import javax.swing.JTextPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import word.documento.TablaDeContenido;
import word.documento.Vinculos;

/**
 * Seguir vínculos con Ctrl+clic, como en Word. Al pasar el mouse por encima
 * se muestra la dirección; con Ctrl apretado el cursor pasa a ser una mano.
 * Un vínculo "#título" (los de la tabla de contenido) lleva a ese título.
 */
final class VinculosEnEditor extends MouseAdapter {

    private final JTextPane editor;
    private boolean mano;

    private VinculosEnEditor(JTextPane editor) {
        this.editor = editor;
    }

    static void instalar(JTextPane editor) {
        VinculosEnEditor vinculos = new VinculosEnEditor(editor);
        editor.addMouseListener(vinculos);
        editor.addMouseMotionListener(vinculos);
        editor.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_CONTROL) {
                    vinculos.usarMano(false);
                }
            }
        });
    }

    /** El vínculo bajo el mouse, o null. */
    private String vinculoEn(Point punto) {
        int pos = editor.viewToModel2D(punto);
        try {
            // viewToModel da el borde más cercano: se mira el carácter que de verdad está bajo el mouse.
            Rectangle lugar = editor.modelToView2D(pos).getBounds();
            if (punto.x < lugar.x && pos > 0) {
                pos--;
            }
        } catch (BadLocationException e) {
            return null;
        }
        if (pos >= editor.getDocument().getLength()) {
            return null;
        }
        return Vinculos.en(editor.getStyledDocument(), pos);
    }

    /** Posición de la llamada de nota al pie que está bajo el mouse, o -1. */
    static int notaEn(javax.swing.JTextPane editor, java.awt.Point punto) {
        int pos = editor.viewToModel2D(punto);
        javax.swing.text.StyledDocument doc = editor.getStyledDocument();
        for (int candidato : new int[] {pos, pos - 1}) {
            if (word.documento.NotasAlPie.textoEn(doc, candidato) == null) {
                continue;
            }
            try {
                java.awt.Rectangle lugar = editor.modelToView2D(candidato).getBounds();
                java.awt.Rectangle despues = editor.modelToView2D(candidato + 1).getBounds();
                if (lugar.y == despues.y && punto.x >= lugar.x - 2 && punto.x <= despues.x + 2
                        && punto.y >= lugar.y && punto.y <= lugar.y + lugar.height) {
                    return candidato;
                }
            } catch (BadLocationException ex) {
                return -1;
            }
        }
        return -1;
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        String vinculo = vinculoEn(e.getPoint());
        String ayuda = null;
        if (vinculo != null) {
            String destino = vinculo.startsWith("#") ? "Ir a \"" + vinculo.substring(1) + "\"" : vinculo;
            ayuda = "<html>" + escapar(destino) + "<br><b>Ctrl+clic</b> para seguir el vínculo</html>";
        } else {
            int nota = notaEn(editor, e.getPoint());
            if (nota >= 0) {
                javax.swing.text.StyledDocument doc = editor.getStyledDocument();
                ayuda = "<html><b>Nota " + word.documento.NotasAlPie.numero(doc, nota) + ":</b> "
                        + escapar(word.documento.NotasAlPie.textoEn(doc, nota))
                        + "<br>Doble clic para cambiarla</html>";
            }
        }
        if (!java.util.Objects.equals(ayuda, editor.getToolTipText())) {
            editor.setToolTipText(ayuda);
        }
        usarMano(vinculo != null && e.isControlDown());
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        if (!e.isControlDown() || !SwingUtilities.isLeftMouseButton(e)) {
            return;
        }
        String vinculo = vinculoEn(e.getPoint());
        if (vinculo != null) {
            abrir(vinculo);
        }
    }

    private void usarMano(boolean usar) {
        if (usar != mano) {
            mano = usar;
            editor.setCursor(Cursor.getPredefinedCursor(usar ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR));
        }
    }

    private void abrir(String vinculo) {
        if (vinculo.startsWith("#")) {
            int titulo = TablaDeContenido.buscarTitulo(editor.getStyledDocument(), vinculo);
            if (titulo < 0) {
                JOptionPane.showMessageDialog(editor, "No se encontró el título \"" + vinculo.substring(1)
                        + "\".\nSi lo cambiaste, actualiza la tabla de contenido.", "Vínculo",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            mostrarArriba(editor, titulo);
            return;
        }
        try {
            URI direccion = new URI(vinculo);
            if ("mailto".equalsIgnoreCase(direccion.getScheme())) {
                Desktop.getDesktop().mail(direccion);
            } else {
                Desktop.getDesktop().browse(direccion);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(editor, "No se pudo abrir " + vinculo + "\n" + ex.getMessage(),
                    "Vínculo", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** Lleva el cursor a {@code posicion} y la muestra arriba de la ventana. */
    static void mostrarArriba(JTextPane editor, int posicion) {
        posicion = Math.min(posicion, editor.getDocument().getLength());
        editor.setCaretPosition(posicion);
        try {
            Rectangle lugar = editor.modelToView2D(posicion).getBounds();
            int altoVisible = SwingUtilities.getAncestorOfClass(JViewport.class, editor) instanceof JViewport v
                    ? v.getHeight() : lugar.height;
            editor.scrollRectToVisible(new Rectangle(lugar.x, Math.max(0, lugar.y - 40), 1, altoVisible));
        } catch (BadLocationException e) {
            // se queda donde está
        }
        editor.requestFocusInWindow();
    }

    private static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
