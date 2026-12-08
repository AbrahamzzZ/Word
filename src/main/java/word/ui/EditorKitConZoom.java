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

    float getZoom() {
        return zoom;
    }

    @Override
    public ViewFactory getViewFactory() {
        return fabrica;
    }

    /**
     * Lo que se escribe justo después de un vínculo no forma parte de él (ni
     * lleva su azul subrayado), como en Word.
     */
    @Override
    protected void createInputAttributes(Element elemento, javax.swing.text.MutableAttributeSet atributos) {
        super.createInputAttributes(elemento, atributos);
        atributos.removeAttribute(word.documento.Tablas.ATRIBUTO); // lo que se escribe no es parte de la tabla
        word.documento.NotasAlPie.quitarLlamada(atributos); // lo que se escribe después de una nota es texto común
        if (word.documento.Vinculos.direccion(atributos) != null) {
            atributos.removeAttribute(word.documento.Vinculos.ATRIBUTO);
            atributos.removeAttribute(StyleConstants.Underline);
            atributos.removeAttribute(StyleConstants.Foreground);
        }
    }

    /** El salto de línea que cierra el párrafo de una fila de tabla. */
    private static boolean esSaltoDeFila(Element elemento) {
        Element parrafo = elemento.getParentElement();
        return parrafo != null && elemento.isLeaf() && word.documento.Tablas.fila(elemento.getAttributes()) == null
                && elemento.getDocument() instanceof javax.swing.text.StyledDocument doc
                && word.documento.Tablas.posicionDeFila(doc, parrafo) >= 0;
    }

    /** Igual que la fábrica de {@link StyledEditorKit}, pero con {@link VistaTexto} para el texto. */
    private final class Fabrica implements ViewFactory {
        @Override
        public View create(Element elemento) {
            String tipo = elemento.getName();
            if (AbstractDocument.ParagraphElementName.equals(tipo)) {
                return new VistasPaginadas.Parrafo(elemento, () -> zoom);
            }
            if (AbstractDocument.SectionElementName.equals(tipo)) {
                return new VistasPaginadas.Seccion(elemento, () -> zoom);
            }
            if (word.documento.Tablas.ELEMENTO.equals(tipo)) {
                return new VistaFila(elemento, () -> zoom);
            }
            if (esSaltoDeFila(elemento)) {
                return new VistaFila.SaltoDeFila(elemento);
            }
            if (StyleConstants.ComponentElementName.equals(tipo)) {
                return new ComponentView(elemento);
            }
            if (StyleConstants.IconElementName.equals(tipo)) {
                return new VistaImagen(elemento);
            }
            if (word.documento.NotasAlPie.texto(elemento.getAttributes()) != null) {
                return new VistaNota(elemento, () -> zoom);
            }
            return new VistaTexto(elemento);
        }
    }

    /** Imagen insertada, ampliada o reducida con el zoom igual que el texto. */
    private final class VistaImagen extends IconView {
        VistaImagen(Element elemento) {
            super(elemento);
        }

        /** Se usa el ícono actual de los atributos: cambia al ajustar el tamaño de la imagen. */
        @Override
        public float getPreferredSpan(int eje) {
            javax.swing.Icon icono = StyleConstants.getIcon(getAttributes());
            if (icono == null) {
                return super.getPreferredSpan(eje) * zoom;
            }
            return (eje == View.X_AXIS ? icono.getIconWidth() : icono.getIconHeight()) * zoom;
        }

        @Override
        public void changedUpdate(javax.swing.event.DocumentEvent e, java.awt.Shape a, ViewFactory f) {
            super.changedUpdate(e, a, f);
            preferenceChanged(null, true, true); // la imagen pudo cambiar de tamaño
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

        /** Dónde empezaba el elemento cuando Swing calculó los cortes de línea (-1: todavía no). */
        private int inicioDeCortes = -1;

        VistaTexto(Element elemento) {
            super(elemento);
        }

        /**
         * Swing guarda dónde se pueden cortar las líneas con posiciones
         * absolutas del documento y no las actualiza cuando se escribe antes
         * del párrafo: al volver a acomodar las líneas (por ejemplo, después
         * de insertar la tabla de contenido arriba) cortaba palabras por la
         * mitad. Si el texto se corrió, se descartan esos cortes.
         */
        private void revisarCortes() {
            int inicio = getElement().getStartOffset();
            if (inicioDeCortes != inicio) {
                if (inicioDeCortes >= 0) {
                    // insertUpdate de GlyphView borra los cortes guardados (no usa sus argumentos).
                    super.insertUpdate(null, null, null);
                }
                inicioDeCortes = inicio;
            }
        }

        @Override
        public int getBreakWeight(int eje, float pos, float largo) {
            revisarCortes();
            return super.getBreakWeight(eje, pos, largo);
        }

        @Override
        public View breakView(int eje, int p0, float pos, float largo) {
            revisarCortes();
            return super.breakView(eje, p0, pos, largo);
        }

        @Override
        public float getMinimumSpan(int eje) {
            revisarCortes();
            return super.getMinimumSpan(eje);
        }

        /**
         * El carácter de salto de página no tiene dibujo propio (algunas
         * fuentes muestran una flechita): se mide y se dibuja como un espacio.
         * El salto se ve como la línea "Salto de página" del párrafo.
         */
        @Override
        public javax.swing.text.Segment getText(int p0, int p1) {
            javax.swing.text.Segment texto = super.getText(p0, p1);
            for (int i = texto.offset; i < texto.offset + texto.count; i++) {
                if (texto.array[i] == word.documento.SaltoDePagina.CARACTER) {
                    char[] copia = texto.toString().replace(word.documento.SaltoDePagina.CARACTER, ' ').toCharArray();
                    return new javax.swing.text.Segment(copia, 0, copia.length);
                }
            }
            return texto;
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
