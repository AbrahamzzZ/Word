package word.io;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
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
import javax.xml.namespace.QName;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.BreakType;
import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.VerticalAlign;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFieldRun;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFHeaderFooter;
import org.apache.poi.xwpf.usermodel.XWPFHyperlink;
import org.apache.poi.xwpf.usermodel.XWPFHyperlinkRun;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.xmlbeans.XmlCursor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTabStop;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabJc;
import word.documento.DisenoPagina;
import word.documento.EncabezadoPie;
import word.documento.Estilo;
import word.documento.Imagenes;
import word.documento.SaltoDePagina;
import word.documento.TablaDeContenido;
import word.documento.Vinculos;

/**
 * Conversión entre {@link StyledDocument} y .docx (Apache POI).
 * <p>
 * Se conservan párrafos, alineación, negrita, cursiva, subrayado, color,
 * fuente, tamaño, sangría, imágenes, títulos (Título 1-3), interlineado,
 * espacio antes/después, saltos de página, y encabezado y pie con número de
 * página, y el tamaño de hoja, la orientación y los márgenes,
 * como se ven en el editor. Es la única clase que depende de POI.
 */
final class FormatoDocx {

    /** 1 punto tipográfico = 20 twips (la unidad de sangría y espaciado de Word). */
    private static final float TWIPS_POR_PUNTO = 20f;
    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private FormatoDocx() {
    }

    // ================================================================ leer

    static StyledDocument leer(InputStream entrada) throws IOException {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        try (XWPFDocument docx = new XWPFDocument(entrada)) {
            DisenoPagina diseno = leerDiseno(docx);
            boolean primero = true;
            for (XWPFParagraph parrafo : docx.getParagraphs()) {
                if (!primero) {
                    doc.insertString(doc.getLength(), "\n", null);
                    if (parrafo.isPageBreak()) { // "salto de página antes" del párrafo
                        doc.insertString(doc.getLength(), SaltoDePagina.CARACTER + "\n", null);
                        doc.setParagraphAttributes(doc.getLength() - 2, 0, sinFormato(doc), true);
                    }
                }
                primero = false;
                leerParrafo(docx, parrafo, doc, diseno);
            }
            leerEncabezadoPie(docx).aplicarA(doc);
            diseno.aplicarA(doc);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        return doc;
    }

    private static void leerParrafo(XWPFDocument docx, XWPFParagraph parrafo, DefaultStyledDocument doc,
                                    DisenoPagina diseno) throws BadLocationException, IOException {
        int inicio = doc.getLength();
        Estilo estilo = estiloDe(docx, parrafo);
        // Un salto de página termina el párrafo: si viene más texto, va en un párrafo nuevo.
        boolean despuesDeSalto = false;
        for (XWPFRun run : parrafo.getRuns()) {
            for (XWPFPicture imagen : run.getEmbeddedPictures()) {
                Icon icono = leerImagen(imagen);
                if (icono != null) {
                    if (despuesDeSalto) {
                        doc.insertString(doc.getLength(), "\n", null);
                        despuesDeSalto = false;
                    }
                    doc.insertString(doc.getLength(), " ", Imagenes.comoAtributos(icono));
                }
            }
            String[] tramos = textoDe(run).split(String.valueOf(SaltoDePagina.CARACTER), -1);
            SimpleAttributeSet formato = formatoDe(run, estilo);
            String vinculo = run instanceof XWPFHyperlinkRun h ? direccionDe(h, docx) : null;
            if (vinculo != null) {
                SimpleAttributeSet comoVinculo = Vinculos.formato(vinculo);
                if (run.getColor() != null) {
                    comoVinculo.removeAttribute(StyleConstants.Foreground); // el color propio del tramo manda
                }
                formato.addAttributes(comoVinculo);
            }
            for (int i = 0; i < tramos.length; i++) {
                boolean hayTexto = !tramos[i].isEmpty();
                boolean haySalto = i < tramos.length - 1;
                if (despuesDeSalto && (hayTexto || haySalto)) {
                    doc.insertString(doc.getLength(), "\n", null);
                    despuesDeSalto = false;
                }
                if (hayTexto) {
                    doc.insertString(doc.getLength(), tramos[i], formato);
                }
                if (haySalto) {
                    doc.insertString(doc.getLength(), String.valueOf(SaltoDePagina.CARACTER), null);
                    despuesDeSalto = true;
                }
            }
        }

        // Se reemplaza todo el formato del párrafo: al insertar "\n", Swing le copia el del párrafo anterior.
        SimpleAttributeSet formatoParrafo = formatoDe(parrafo, estilo);
        int nivelIndice = nivelDeIndice(docx, parrafo);
        if (nivelIndice >= 0) {
            marcarComoIndice(formatoParrafo, nivelIndice, diseno);
        }
        formatoParrafo.setResolveParent(doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE));
        Element raiz = doc.getDefaultRootElement();
        for (int i = raiz.getElementIndex(inicio); i <= raiz.getElementIndex(doc.getLength()); i++) {
            Element p = raiz.getElement(i);
            boolean soloSalto = p.getEndOffset() - p.getStartOffset() == 2 && SaltoDePagina.terminaConSalto(doc, p);
            doc.setParagraphAttributes(p.getStartOffset(), 0, soloSalto ? sinFormato(doc) : formatoParrafo, true);
        }
    }

    private static SimpleAttributeSet sinFormato(DefaultStyledDocument doc) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        a.setResolveParent(doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE));
        return a;
    }

    /** Texto de un tramo, con los saltos de página como {@code '\f'} (sin los códigos de campo). */
    private static String textoDe(XWPFRun run) {
        StringBuilder texto = new StringBuilder();
        try (XmlCursor c = run.getCTR().newCursor()) {
            if (!c.toFirstChild()) {
                return "";
            }
            do {
                switch (c.getName().getLocalPart()) {
                    case "t" -> texto.append(c.getTextValue());
                    case "tab", "ptab" -> texto.append('\t');
                    case "br" -> texto.append("page".equals(c.getAttributeText(new QName(W, "type")))
                            ? SaltoDePagina.CARACTER : '\n');
                    case "cr" -> texto.append('\n');
                    case "noBreakHyphen" -> texto.append('-');
                    default -> {
                        // instrText (código de un campo), dibujos, marcas de revisión...: no son texto visible
                    }
                }
            } while (c.toNextSibling());
        }
        return texto.toString();
    }

    /** Estilo de título del párrafo (por su id, como "Heading1" o "Ttulo1", o por su nombre); null si no es título. */
    private static Estilo estiloDe(XWPFDocument docx, XWPFParagraph parrafo) {
        String id = parrafo.getStyleID();
        if (id == null) {
            return null;
        }
        Estilo estilo = Estilo.deNombreWord(id);
        if (estilo == null && docx.getStyles() != null) {
            XWPFStyle definicion = docx.getStyles().getStyle(id);
            if (definicion != null) {
                estilo = Estilo.deNombreWord(definicion.getName());
            }
        }
        return estilo;
    }

    private static SimpleAttributeSet formatoDe(XWPFParagraph parrafo, Estilo estilo) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setAlignment(a, aSwing(parrafo.getAlignment()));
        if (parrafo.getIndentationLeft() > 0) {
            StyleConstants.setLeftIndent(a, parrafo.getIndentationLeft() / TWIPS_POR_PUNTO);
        }
        // En los títulos, si el párrafo no dice otra cosa, se usa el espacio del estilo.
        int antes = parrafo.getSpacingBefore();
        int despues = parrafo.getSpacingAfter();
        if (antes >= 0 || estilo != null) {
            StyleConstants.setSpaceAbove(a, antes >= 0 ? antes / TWIPS_POR_PUNTO : estilo.espacioAntes());
        }
        if (despues >= 0 || estilo != null) {
            StyleConstants.setSpaceBelow(a, despues >= 0 ? despues / TWIPS_POR_PUNTO : estilo.espacioDespues());
        }
        double entreLineas = parrafo.getSpacingBetween();
        if (entreLineas > 0 && parrafo.getSpacingLineRule() == LineSpacingRule.AUTO
                && Math.abs(entreLineas - 1) > 0.01) {
            StyleConstants.setLineSpacing(a, (float) (entreLineas - 1));
        }
        if (estilo != null) {
            a.addAttribute(Estilo.ATRIBUTO, estilo.nombre());
        }
        return a;
    }

    /** Formato de un tramo de texto. En un título, lo que el tramo no define lo pone el estilo. */
    private static SimpleAttributeSet formatoDe(XWPFRun run, Estilo estilo) {
        SimpleAttributeSet a = estilo == null ? new SimpleAttributeSet() : estilo.formatoDeLetra();
        StyleConstants.setBold(a, run.isBold() || (estilo != null && estilo.negrita()));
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
        if (run.isStrikeThrough()) {
            StyleConstants.setStrikeThrough(a, true);
        }
        String posicion = run.getVerticalAlignment() == null ? "" : run.getVerticalAlignment().toString();
        if (posicion.equals("subscript")) {
            StyleConstants.setSubscript(a, true);
        } else if (posicion.equals("superscript")) {
            StyleConstants.setSuperscript(a, true);
        }
        return a;
    }

    /** Dirección de un vínculo: externa, o "#marcador" si lleva a otra parte del documento. */
    private static String direccionDe(XWPFHyperlinkRun run, XWPFDocument docx) {
        XWPFHyperlink vinculo = run.getHyperlink(docx);
        if (vinculo != null && vinculo.getURL() != null) {
            return vinculo.getURL();
        }
        return run.getAnchor() == null ? null : "#" + run.getAnchor();
    }

    /** Una imagen del .docx, del tamaño con que se ve en Word (o reducida al ancho de la hoja si no lo dice). */
    private static Icon leerImagen(XWPFPicture imagen) throws IOException {
        java.awt.image.BufferedImage original =
                ImageIO.read(new ByteArrayInputStream(imagen.getPictureData().getData()));
        if (original == null) {
            return null;
        }
        double ancho = imagen.getWidth() * 96 / 72; // de puntos a píxeles
        double alto = imagen.getDepth() * 96 / 72;
        if (ancho < 1 || alto < 1) {
            ancho = Math.min(original.getWidth(), Imagenes.ANCHO_MAXIMO);
            alto = original.getHeight() * ancho / original.getWidth();
        }
        return new Imagenes.Escalada(original, (int) Math.round(ancho), (int) Math.round(alto));
    }

    /**
     * Nivel de un párrafo de tabla de contenido de Word (estilos "TOC 1", "TDC 1"...),
     * 0 para el título de la tabla, o -1 si no es parte de una.
     */
    private static int nivelDeIndice(XWPFDocument docx, XWPFParagraph parrafo) {
        String id = parrafo.getStyleID();
        if (id == null) {
            return -1;
        }
        String nombre = id;
        if (docx.getStyles() != null && docx.getStyles().getStyle(id) != null
                && docx.getStyles().getStyle(id).getName() != null) {
            nombre = id + " " + docx.getStyles().getStyle(id).getName();
        }
        String n = nombre.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:toc|tdc)([1-9])").matcher(n);
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        return n.contains("tocheading") || n.contains("tdc") && n.contains("ttulo") ? 0 : -1;
    }

    /** Marca un párrafo como parte de la tabla de contenido, con el número de página al borde derecho. */
    private static void marcarComoIndice(SimpleAttributeSet formato, int nivel, DisenoPagina diseno) {
        formato.addAttribute(TablaDeContenido.ATRIBUTO, nivel);
        if (nivel > 0) {
            float anchoTexto = diseno.anchoTexto() * 96f / 72f;
            float sangria = StyleConstants.getLeftIndent(formato);
            StyleConstants.setTabSet(formato, new javax.swing.text.TabSet(new javax.swing.text.TabStop[] {
                new javax.swing.text.TabStop(Math.max(10f, anchoTexto - sangria - 2f),
                        javax.swing.text.TabStop.ALIGN_RIGHT, javax.swing.text.TabStop.LEAD_DOTS)}));
        }
    }

    /** Encabezado y pie de las hojas (los de las hojas comunes, no los de la primera hoja). */
    private static EncabezadoPie leerEncabezadoPie(XWPFDocument docx) {
        XWPFHeaderFooterPolicy politica = docx.getHeaderFooterPolicy();
        XWPFHeader encabezado = politica == null ? null : politica.getDefaultHeader();
        if (encabezado == null && !docx.getHeaderList().isEmpty()) {
            encabezado = docx.getHeaderList().get(0);
        }
        XWPFFooter pie = politica == null ? null : politica.getDefaultFooter();
        if (pie == null && !docx.getFooterList().isEmpty()) {
            pie = docx.getFooterList().get(0);
        }
        String textoEncabezado = encabezado == null ? "" : textoSinCampos(encabezado);
        if (pie == null) {
            return new EncabezadoPie(textoEncabezado, "", EncabezadoPie.Numeracion.NINGUNA);
        }
        String codigo = pie._getHdrFtr().xmlText();
        boolean numeroDePagina = codigo.matches("(?s).*\\bPAGE\\b.*");
        boolean totalDePaginas = codigo.contains("NUMPAGES");
        String textoPie = textoSinCampos(pie);
        // Lo que acompaña al número ("Página", "de") no es parte del texto del pie.
        String sinPalabras = textoPie.replaceAll("(?iu)\\s*(p[áa]gina|page)\\s*((de|of)\\s*)?$", "");
        boolean conPalabra = !sinPalabras.equals(textoPie);
        EncabezadoPie.Numeracion numeracion;
        if (!numeroDePagina) {
            numeracion = EncabezadoPie.Numeracion.NINGUNA;
        } else if (totalDePaginas) {
            numeracion = EncabezadoPie.Numeracion.PAGINA_DE_TOTAL;
        } else {
            numeracion = conPalabra ? EncabezadoPie.Numeracion.PAGINA : EncabezadoPie.Numeracion.NUMERO;
        }
        return new EncabezadoPie(textoEncabezado, numeroDePagina ? sinPalabras : textoPie, numeracion);
    }

    /** Texto de un encabezado o pie en una sola línea, sin los campos (número de página, fecha...). */
    private static String textoSinCampos(XWPFHeaderFooter parte) {
        StringBuilder texto = new StringBuilder();
        for (XWPFParagraph parrafo : parte.getParagraphs()) {
            int campos = 0; // dentro de un campo (entre fldChar begin y end) se omite el texto
            for (XWPFRun run : parrafo.getRuns()) {
                if (run instanceof XWPFFieldRun) {
                    continue;
                }
                String tipo = tipoDeMarcaDeCampo(run);
                if ("begin".equals(tipo)) {
                    campos++;
                } else if ("end".equals(tipo)) {
                    campos = Math.max(0, campos - 1);
                } else if (campos == 0) {
                    texto.append(textoDe(run).replace(SaltoDePagina.CARACTER, ' '));
                }
            }
            texto.append(' ');
        }
        return texto.toString().replaceAll("\\s+", " ").strip();
    }

    private static String tipoDeMarcaDeCampo(XWPFRun run) {
        return run.getCTR().getFldCharList().isEmpty() ? null
                : run.getCTR().getFldCharList().get(0).getFldCharType().toString();
    }

    // ============================================================= escribir

    static void escribir(StyledDocument doc, OutputStream salida) throws IOException {
        try (XWPFDocument docx = new XWPFDocument()) {
            agregarEstilosDeTitulo(docx);
            Element raiz = doc.getDefaultRootElement();
            for (int i = 0; i < raiz.getElementCount(); i++) {
                escribirParrafo(doc, raiz.getElement(i), docx.createParagraph(), DisenoPagina.de(doc));
            }
            escribirEncabezadoPie(EncabezadoPie.de(doc), DisenoPagina.de(doc), docx);
            escribirDiseno(DisenoPagina.de(doc), docx);
            docx.write(salida);
        }
    }

    private static void escribirParrafo(StyledDocument doc, Element parrafoSwing, XWPFParagraph parrafo,
                                        DisenoPagina diseno)
            throws IOException {
        AttributeSet formatoParrafo = parrafoSwing.getAttributes();
        parrafo.setAlignment(aDocx(StyleConstants.getAlignment(formatoParrafo)));
        float sangria = StyleConstants.getLeftIndent(formatoParrafo);
        if (sangria > 0) {
            parrafo.setIndentationLeft(Math.round(sangria * TWIPS_POR_PUNTO));
        }
        float antes = StyleConstants.getSpaceAbove(formatoParrafo);
        float despues = StyleConstants.getSpaceBelow(formatoParrafo);
        float interlineado = StyleConstants.getLineSpacing(formatoParrafo);
        if (antes > 0) {
            parrafo.setSpacingBefore(Math.round(antes * TWIPS_POR_PUNTO));
        }
        if (despues > 0) {
            parrafo.setSpacingAfter(Math.round(despues * TWIPS_POR_PUNTO));
        }
        if (interlineado > 0) {
            parrafo.setSpacingBetween(1 + interlineado, LineSpacingRule.AUTO);
        }
        Estilo estilo = Estilo.de(formatoParrafo);
        if (estilo.esTitulo()) {
            parrafo.setStyle(idDeEstilo(estilo));
        }
        int nivelIndice = TablaDeContenido.nivel(formatoParrafo);
        if (nivelIndice == 0) {
            parrafo.setStyle("TOCHeading");
        } else if (nivelIndice > 0) {
            // Entrada de la tabla de contenido: número de página a la derecha, con puntos antes.
            parrafo.setStyle("TOC" + nivelIndice);
            CTPPr formato = parrafo.getCTP().isSetPPr() ? parrafo.getCTP().getPPr() : parrafo.getCTP().addNewPPr();
            CTTabStop tabulacion = formato.addNewTabs().addNewTab();
            tabulacion.setVal(STTabJc.RIGHT);
            tabulacion.setLeader(org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabTlc.DOT);
            tabulacion.setPos(twips(diseno.anchoTexto()));
        }
        for (int j = 0; j < parrafoSwing.getElementCount(); j++) {
            Element tramo = parrafoSwing.getElement(j);
            Icon icono = StyleConstants.getIcon(tramo.getAttributes());
            if (icono != null) {
                agregarImagen(parrafo.createRun(), icono);
                continue;
            }
            String[] partes = textoSinSaltoFinal(doc, tramo).split(String.valueOf(SaltoDePagina.CARACTER), -1);
            for (int k = 0; k < partes.length; k++) {
                if (!partes[k].isEmpty()) {
                    String vinculo = Vinculos.direccion(tramo.getAttributes());
                    boolean externo = vinculo != null && !vinculo.startsWith("#");
                    aplicarFormato(externo ? parrafo.createHyperlinkRun(vinculo) : parrafo.createRun(),
                            tramo.getAttributes(), partes[k]);
                }
                if (k < partes.length - 1) {
                    parrafo.createRun().addBreak(BreakType.PAGE);
                }
            }
        }
    }

    /** Define en el .docx los estilos Título 1-3 como títulos de Word (aparecen en el panel de navegación). */
    private static void agregarEstilosDeTitulo(XWPFDocument docx) {
        XWPFStyles estilos = docx.createStyles();
        for (Estilo estilo : Estilo.values()) {
            if (!estilo.esTitulo()) {
                continue;
            }
            CTStyle definicion = CTStyle.Factory.newInstance();
            definicion.setType(STStyleType.PARAGRAPH);
            definicion.setStyleId(idDeEstilo(estilo));
            definicion.addNewName().setVal("heading " + estilo.nivel());
            definicion.addNewUiPriority().setVal(BigInteger.valueOf(9));
            definicion.addNewQFormat();
            definicion.addNewPPr().addNewOutlineLvl().setVal(BigInteger.valueOf(estilo.nivel() - 1L));
            estilos.addStyle(new XWPFStyle(definicion, estilos));
        }
        // Estilos de la tabla de contenido, con los nombres que usa Word.
        String[][] indice = {{"TOCHeading", "TOC Heading"}, {"TOC1", "toc 1"}, {"TOC2", "toc 2"}, {"TOC3", "toc 3"}};
        for (String[] e : indice) {
            CTStyle definicion = CTStyle.Factory.newInstance();
            definicion.setType(STStyleType.PARAGRAPH);
            definicion.setStyleId(e[0]);
            definicion.addNewName().setVal(e[1]);
            estilos.addStyle(new XWPFStyle(definicion, estilos));
        }
    }

    private static String idDeEstilo(Estilo estilo) {
        return "Heading" + estilo.nivel();
    }

    private static void escribirEncabezadoPie(EncabezadoPie encabezadoPie, DisenoPagina diseno, XWPFDocument docx) {
        if (!encabezadoPie.encabezado().isEmpty()) {
            XWPFHeader encabezado = docx.createHeader(HeaderFooterType.DEFAULT);
            XWPFParagraph p = encabezado.createParagraph();
            p.setAlignment(ParagraphAlignment.CENTER);
            p.createRun().setText(encabezadoPie.encabezado());
        }
        String textoPie = encabezadoPie.pie();
        EncabezadoPie.Numeracion numeracion = encabezadoPie.numeracion();
        if (textoPie.isEmpty() && numeracion == EncabezadoPie.Numeracion.NINGUNA) {
            return;
        }
        XWPFFooter pie = docx.createFooter(HeaderFooterType.DEFAULT);
        XWPFParagraph p = pie.createParagraph();
        boolean ambos = !textoPie.isEmpty() && numeracion != EncabezadoPie.Numeracion.NINGUNA;
        if (ambos) {
            // Texto a la izquierda y número a la derecha, con una tabulación al borde del texto.
            CTPPr formato = p.getCTP().isSetPPr() ? p.getCTP().getPPr() : p.getCTP().addNewPPr();
            CTTabStop tabulacion = formato.addNewTabs().addNewTab();
            tabulacion.setVal(STTabJc.RIGHT);
            tabulacion.setPos(twips(diseno.anchoTexto()));
        } else {
            p.setAlignment(ParagraphAlignment.CENTER);
        }
        if (!textoPie.isEmpty()) {
            p.createRun().setText(textoPie);
        }
        if (ambos) {
            p.createRun().addTab();
        }
        switch (numeracion) {
            case NUMERO -> agregarCampo(p, "PAGE");
            case PAGINA -> {
                p.createRun().setText("Página ");
                agregarCampo(p, "PAGE");
            }
            case PAGINA_DE_TOTAL -> {
                p.createRun().setText("Página ");
                agregarCampo(p, "PAGE");
                p.createRun().setText(" de ");
                agregarCampo(p, "NUMPAGES");
            }
            case NINGUNA -> {
            }
        }
    }

    /** Campo de Word ({@code PAGE}, {@code NUMPAGES}) que Word reemplaza por su valor en cada hoja. */
    private static void agregarCampo(XWPFParagraph p, String instruccion) {
        p.createRun().getCTR().addNewFldChar().setFldCharType(STFldCharType.BEGIN);
        p.createRun().getCTR().addNewInstrText().setStringValue(" " + instruccion + " ");
        p.createRun().getCTR().addNewFldChar().setFldCharType(STFldCharType.SEPARATE);
        p.createRun().setText("1");
        p.createRun().getCTR().addNewFldChar().setFldCharType(STFldCharType.END);
    }

    /** Tamaño de hoja, orientación y márgenes del documento (Word los mide en twips). */
    private static void escribirDiseno(DisenoPagina diseno, XWPFDocument docx) {
        var cuerpo = docx.getDocument().getBody();
        CTSectPr seccion = cuerpo.isSetSectPr() ? cuerpo.getSectPr() : cuerpo.addNewSectPr();
        CTPageSz tamanio = seccion.isSetPgSz() ? seccion.getPgSz() : seccion.addNewPgSz();
        tamanio.setW(twips(diseno.ancho()));
        tamanio.setH(twips(diseno.alto()));
        if (diseno.horizontal()) {
            tamanio.setOrient(STPageOrientation.LANDSCAPE);
        }
        CTPageMar margenes = seccion.isSetPgMar() ? seccion.getPgMar() : seccion.addNewPgMar();
        margenes.setTop(twips(diseno.arriba()));
        margenes.setBottom(twips(diseno.abajo()));
        margenes.setLeft(twips(diseno.izquierda()));
        margenes.setRight(twips(diseno.derecha()));
        // El encabezado y el pie van en medio de los márgenes, como en el editor.
        margenes.setHeader(twips(diseno.arriba() / 2));
        margenes.setFooter(twips(diseno.abajo() / 2));
    }

    private static BigInteger twips(float puntos) {
        return BigInteger.valueOf(Math.round(puntos * TWIPS_POR_PUNTO));
    }

    /** Diseño de página del .docx (el de la última sección); el predeterminado si no lo dice. */
    private static DisenoPagina leerDiseno(XWPFDocument docx) {
        var cuerpo = docx.getDocument().getBody();
        if (!cuerpo.isSetSectPr()) {
            return DisenoPagina.PREDETERMINADO;
        }
        CTSectPr seccion = cuerpo.getSectPr();
        DisenoPagina p = DisenoPagina.PREDETERMINADO;
        float ancho = p.ancho();
        float alto = p.alto();
        if (seccion.isSetPgSz()) {
            ancho = puntos(seccion.getPgSz().getW(), ancho);
            alto = puntos(seccion.getPgSz().getH(), alto);
        }
        if (!seccion.isSetPgMar()) {
            return new DisenoPagina(ancho, alto, p.arriba(), p.abajo(), p.izquierda(), p.derecha());
        }
        CTPageMar m = seccion.getPgMar();
        return new DisenoPagina(ancho, alto, puntos(m.getTop(), p.arriba()), puntos(m.getBottom(), p.abajo()),
                puntos(m.getLeft(), p.izquierda()), puntos(m.getRight(), p.derecha()));
    }

    /** Twips (un número, o un texto como "1440") a puntos; {@code siFalta} si no se puede leer. */
    private static float puntos(Object twips, float siFalta) {
        if (twips instanceof Number n) {
            return Math.abs(n.floatValue()) / TWIPS_POR_PUNTO;
        }
        if (twips != null) {
            try {
                return Math.abs(Float.parseFloat(twips.toString())) / TWIPS_POR_PUNTO;
            } catch (NumberFormatException e) {
                return siFalta;
            }
        }
        return siFalta;
    }

    private static void agregarImagen(XWPFRun run, Icon icono) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        // Se guarda la imagen original (con toda su resolución) y el tamaño con que se ve.
        ImageIO.write(Imagenes.original(icono), "png", png);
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
        if (StyleConstants.isStrikeThrough(a)) {
            run.setStrikeThrough(true);
        }
        if (StyleConstants.isSubscript(a)) {
            run.setSubscript(VerticalAlign.SUBSCRIPT);
        } else if (StyleConstants.isSuperscript(a)) {
            run.setSubscript(VerticalAlign.SUPERSCRIPT);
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
