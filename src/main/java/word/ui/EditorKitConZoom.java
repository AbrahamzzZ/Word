package word.ui;

import java.awt.Font;
import javax.swing.text.AbstractDocument;
import javax.swing.text.ComponentView;
import javax.swing.text.Element;
import javax.swing.text.IconView;
import javax.swing.text.LabelView;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;

/**
 * {@link StyledEditorKit} que dibuja el texto y las imágenes ampliados o reducidos, repartidos en páginas.
 * <p>
 * El zoom solo afecta a cómo se ve: el tamaño de letra guardado en el
 * documento no cambia. Después de llamar a {@link #setZoom} hay que volver a
 * crear las vistas del editor para que se apliquen las nuevas medidas.
 */
final class EditorKitConZoom extends StyledEditorKit {

    private final ViewFactory fabrica = new Fabrica();
    private float zoom = 1f;

    void setZoom(float zoom) {
        this.zoom = zoom;
    }

    @Override
    public ViewFactory getViewFactory() {
        return fabrica;
    }

    /** Igual que la fábrica de {@link StyledEditorKit}, pero con {@link VistaTexto} para el texto. */
    private final class Fabrica implements ViewFactory {
        @Override
        public View create(Element elemento) {
            String tipo = elemento.getName();
            if (AbstractDocument.ParagraphElementName.equals(tipo)) {
                return new VistasPaginadas.Parrafo(elemento);
            }
            if (AbstractDocument.SectionElementName.equals(tipo)) {
                return new VistasPaginadas.Seccion(elemento);
            }
            if (StyleConstants.ComponentElementName.equals(tipo)) {
                return new ComponentView(elemento);
            }
            if (StyleConstants.IconElementName.equals(tipo)) {
                return new VistaImagen(elemento);
            }
            return new VistaTexto(elemento);
        }
    }

    /** Imagen insertada, ampliada o reducida con el zoom igual que el texto. */
    private final class VistaImagen extends IconView {
        VistaImagen(Element elemento) {
            super(elemento);
        }

        @Override
        public float getPreferredSpan(int eje) {
            return super.getPreferredSpan(eje) * zoom;
        }

        @Override
        public void paint(java.awt.Graphics g, java.awt.Shape lugar) {
            java.awt.Rectangle zona = lugar.getBounds();
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            try {
                g2.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                        java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.translate(zona.x, zona.y);
                g2.scale(zoom, zoom);
                StyleConstants.getIcon(getAttributes()).paintIcon(getContainer(), g2, 0, 0);
            } finally {
                g2.dispose();
            }
        }
    }

    /** Tramo de texto que usa la fuente del documento escalada por el zoom. */
    private final class VistaTexto extends LabelView {
        private Font base;
        private Font escalada;
        private float zoomDeEscalada;

        VistaTexto(Element elemento) {
            super(elemento);
        }

        @Override
        public Font getFont() {
            Font fuente = super.getFont();
            if (zoom == 1f) {
                return fuente;
            }
            if (fuente != base || zoomDeEscalada != zoom) {
                base = fuente;
                zoomDeEscalada = zoom;
                escalada = fuente.deriveFont(fuente.getSize2D() * zoom);
            }
            return escalada;
        }
    }
}
