package word.io;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import word.documento.Imagenes;

/**
 * Conversión entre {@link StyledDocument} y .docx (Apache POI).
 * <p>
 * Se conservan párrafos, alineación, negrita, cursiva, subrayado, color,
 * fuente, tamaño, sangría e imágenes. Es la única clase que depende de POI.
 */
final class FormatoDocx {

    /** 1 punto tipográfico = 20 twips (la unidad de sangría de Word). */
    private static final float TWIPS_POR_PUNTO = 20f;

    private FormatoDocx() {
    }

    static StyledDocument leer(InputStream entrada) throws IOException {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        try (XWPFDocument docx = new XWPFDocument(entrada)) {
            boolean primero = true;
            for (XWPFParagraph parrafo : docx.getParagraphs()) {
                if (!primero) {
                    doc.insertString(doc.getLength(), "\n", null);
                }
                primero = false;
                int inicio = doc.getLength();
                for (XWPFRun run : parrafo.getRuns()) {
                    for (XWPFPicture imagen : run.getEmbeddedPictures()) {
                        ImageIcon icono = Imagenes.desdeStream(
                                new ByteArrayInputStream(imagen.getPictureData().getData()));
                        if (icono != null) {
                            doc.insertString(doc.getLength(), " ", Imagenes.comoAtributos(icono));
                        }
                    }
                    String texto = run.text();
                    if (texto != null && !texto.isEmpty()) {
                        doc.insertString(doc.getLength(), texto, formatoDe(run));
                    }
                }
                SimpleAttributeSet formatoParrafo = new SimpleAttributeSet();
                StyleConstants.setAlignment(formatoParrafo, aSwing(parrafo.getAlignment()));
                if (parrafo.getIndentationLeft() > 0) {
                    StyleConstants.setLeftIndent(formatoParrafo, parrafo.getIndentationLeft() / TWIPS_POR_PUNTO);
                }
                doc.setParagraphAttributes(inicio, Math.max(0, doc.getLength() - inicio), formatoParrafo, false);
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        return doc;
    }

    static void escribir(StyledDocument doc, OutputStream salida) throws IOException {
        try (XWPFDocument docx = new XWPFDocument()) {
            Element raiz = doc.getDefaultRootElement();
            for (int i = 0; i < raiz.getElementCount(); i++) {
                Element parrafoSwing = raiz.getElement(i);
                XWPFParagraph parrafo = docx.createParagraph();
                AttributeSet formatoParrafo = parrafoSwing.getAttributes();
                parrafo.setAlignment(aDocx(StyleConstants.getAlignment(formatoParrafo)));
                float sangria = StyleConstants.getLeftIndent(formatoParrafo);
                if (sangria > 0) {
                    parrafo.setIndentationLeft(Math.round(sangria * TWIPS_POR_PUNTO));
                }
                for (int j = 0; j < parrafoSwing.getElementCount(); j++) {
                    Element tramo = parrafoSwing.getElement(j);
                    Icon icono = StyleConstants.getIcon(tramo.getAttributes());
                    if (icono != null) {
                        agregarImagen(parrafo.createRun(), icono);
                        continue;
                    }
                    String texto = textoSinSaltoFinal(doc, tramo);
                    if (!texto.isEmpty()) {
                        aplicarFormato(parrafo.createRun(), tramo.getAttributes(), texto);
                    }
                }
            }
            docx.write(salida);
        }
    }

    private static void agregarImagen(XWPFRun run, Icon icono) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(Imagenes.aImagen(icono), "png", png);
        // El tamaño en Word se da en EMU; se asume una pantalla de 96 píxeles por pulgada.
        double anchoPuntos = icono.getIconWidth() * 72.0 / 96;
        double altoPuntos = icono.getIconHeight() * 72.0 / 96;
        try {
            run.addPicture(new ByteArrayInputStream(png.toByteArray()),
                    org.apache.poi.xwpf.usermodel.Document.PICTURE_TYPE_PNG, "imagen.png",
                    Units.toEMU(anchoPuntos), Units.toEMU(altoPuntos));
        } catch (InvalidFormatException e) {
            throw new IOException("No se pudo guardar una imagen", e);
        }
    }

    private static SimpleAttributeSet formatoDe(XWPFRun run) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setBold(a, run.isBold());
        StyleConstants.setItalic(a, run.isItalic());
        StyleConstants.setUnderline(a, run.getUnderline() != UnderlinePatterns.NONE);
        String color = run.getColor();
        if (color != null && color.matches("[0-9A-Fa-f]{6}")) {
            StyleConstants.setForeground(a, new Color(Integer.parseInt(color, 16)));
        }
        if (run.getFontFamily() != null) {
            StyleConstants.setFontFamily(a, run.getFontFamily());
        }
        Double tamanio = run.getFontSizeAsDouble();
        if (tamanio != null && tamanio > 0) {
            StyleConstants.setFontSize(a, (int) Math.round(tamanio));
        }
        return a;
    }

    private static void aplicarFormato(XWPFRun run, AttributeSet a, String texto) {
        run.setText(texto);
        run.setBold(StyleConstants.isBold(a));
        run.setItalic(StyleConstants.isItalic(a));
        if (StyleConstants.isUnderline(a)) {
            run.setUnderline(UnderlinePatterns.SINGLE);
        }
        if (a.isDefined(StyleConstants.Foreground)) {
            Color c = StyleConstants.getForeground(a);
            run.setColor(String.format("%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue()));
        }
        if (a.isDefined(StyleConstants.FontFamily)) {
            run.setFontFamily(StyleConstants.getFontFamily(a));
        }
        if (a.isDefined(StyleConstants.FontSize)) {
            run.setFontSize(StyleConstants.getFontSize(a));
        }
    }

    private static String textoSinSaltoFinal(StyledDocument doc, Element tramo) {
        int inicio = tramo.getStartOffset();
        // El último tramo del documento incluye un salto de línea implícito fuera de getLength().
        int fin = Math.min(tramo.getEndOffset(), doc.getLength());
        if (fin <= inicio) {
            return "";
        }
        try {
            String texto = doc.getText(inicio, fin - inicio);
            return texto.endsWith("\n") ? texto.substring(0, texto.length() - 1) : texto;
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int aSwing(ParagraphAlignment alineacion) {
        if (alineacion == null) {
            return StyleConstants.ALIGN_LEFT;
        }
        return switch (alineacion) {
            case CENTER -> StyleConstants.ALIGN_CENTER;
            case RIGHT -> StyleConstants.ALIGN_RIGHT;
            case BOTH, DISTRIBUTE -> StyleConstants.ALIGN_JUSTIFIED;
            default -> StyleConstants.ALIGN_LEFT;
        };
    }

    private static ParagraphAlignment aDocx(int alineacion) {
        return switch (alineacion) {
            case StyleConstants.ALIGN_CENTER -> ParagraphAlignment.CENTER;
            case StyleConstants.ALIGN_RIGHT -> ParagraphAlignment.RIGHT;
            case StyleConstants.ALIGN_JUSTIFIED -> ParagraphAlignment.BOTH;
            default -> ParagraphAlignment.LEFT;
        };
    }
}
