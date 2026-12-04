package word.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;

/**
 * {@link FlowLayout} que, cuando los componentes no caben a lo ancho, los
 * baja a una nueva fila y además informa la altura real que necesita.
 * <p>
 * El {@code FlowLayout} normal también reparte en filas, pero sigue pidiendo
 * la altura de una sola, por lo que lo que no cabe queda cortado.
 */
final class WrapLayout extends FlowLayout {

    WrapLayout(int alineacion, int separacionH, int separacionV) {
        super(alineacion, separacionH, separacionV);
    }

    @Override
    public Dimension preferredLayoutSize(Container destino) {
        return calcular(destino, true);
    }

    @Override
    public Dimension minimumLayoutSize(Container destino) {
        Dimension minimo = calcular(destino, false);
        minimo.width -= getHgap() + 1;
        return minimo;
    }

    private Dimension calcular(Container destino, boolean preferido) {
        synchronized (destino.getTreeLock()) {
            int anchoMaximo = anchoDisponible(destino);
            Insets bordes = destino.getInsets();
            int limite = anchoMaximo - bordes.left - bordes.right - getHgap() * 2;

            Dimension total = new Dimension(0, 0);
            int anchoFila = 0;
            int altoFila = 0;
            for (Component c : destino.getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                Dimension d = preferido ? c.getPreferredSize() : c.getMinimumSize();
                if (anchoFila > 0 && anchoFila + getHgap() + d.width > limite) {
                    agregarFila(total, anchoFila, altoFila);
                    anchoFila = 0;
                    altoFila = 0;
                }
                anchoFila += (anchoFila > 0 ? getHgap() : 0) + d.width;
                altoFila = Math.max(altoFila, d.height);
            }
            agregarFila(total, anchoFila, altoFila);
            total.width += bordes.left + bordes.right + getHgap() * 2;
            total.height += bordes.top + bordes.bottom + getVgap() * 2;
            return total;
        }
    }

    /**
     * Ancho con el que se va a acomodar el contenedor. Se usa el del padre,
     * que ya tiene su tamaño nuevo cuando se redimensiona la ventana.
     */
    private static int anchoDisponible(Container destino) {
        Container padre = destino.getParent();
        int ancho = padre != null && padre.getWidth() > 0 ? padre.getWidth() : destino.getWidth();
        return ancho > 0 ? ancho : Integer.MAX_VALUE;
    }

    private void agregarFila(Dimension total, int anchoFila, int altoFila) {
        if (anchoFila == 0) {
            return;
        }
        total.width = Math.max(total.width, anchoFila);
        if (total.height > 0) {
            total.height += getVgap();
        }
        total.height += altoFila;
    }
}
