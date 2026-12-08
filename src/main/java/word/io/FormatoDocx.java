package word.io;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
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
import javax.swing.text.TabSet;
import javax.swing.text.TabStop;
import javax.xml.namespace.QName;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.Borders;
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
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.xmlbeans.XmlCursor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTabStop;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGrid;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGridCol;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblLayoutType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabJc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabTlc;
import word.documento.BordesParrafo;
import word.documento.DisenoPagina;
import word.documento.EncabezadoPie;
import word.documento.Estilo;
import word.documento.EstilosPropios;
import word.documento.Imagenes;
import word.documento.NotasAlPie;
import word.documento.SaltoDePagina;
import word.documento.Tablas;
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
    /** Los anchos de columna de las tablas están en píxeles de pantalla (96 por pulgada). */
    private static final float PIXELES_POR_PUNTO = 96f / 72f;
    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private FormatoDocx() {
    }

    // ================================================================ leer

    static StyledDocument leer(InputStream entrada) throws IOException {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        try (XWPFDocument docx = new XWPFDocument(entrada)) {
            DisenoPagina diseno = leerDiseno(docx);
            EstilosPropios.cargar(doc, leerEstilosPropios(docx)); // antes de los párrafos, que los nombran
            // Después de una tabla ya queda un párrafo vacío donde sigue el texto.
            boolean hayParrafoLibre = true;
            boolean titulosNumerados = false;
            for (IBodyElement elemento : docx.getBodyElements()) {
                if (elemento instanceof XWPFTable tabla) {
                    if (!hayParrafoLibre) {
                        doc.insertString(doc.getLength(), "\n", null);
                    }
                    leerTabla(docx, tabla, doc, diseno);
                    hayParrafoLibre = true;
                    continue;
                }
                if (!(elemento instanceof XWPFParagraph parrafo)) {
                    continue;
                }
                if (!hayParrafoLibre) {
                    doc.insertString(doc.getLength(), "\n", null);
                }
                if (parrafo.isPageBreak() && doc.getLength() > 0) { // "salto de página antes" del párrafo
                    doc.insertString(doc.getLength(), SaltoDePagina.CARACTER + "\n", null);
                    doc.setParagraphAttributes(doc.getLength() - 2, 0, sinFormato(doc), true);
                }
                hayParrafoLibre = false;
                leerParrafo(docx, parrafo, doc, diseno);
                Estilo estilo = estiloDe(docx, parrafo);
                titulosNumerados |= estilo != null && estilo.esTitulo() && tituloNumerado(docx, parrafo);
            }
            leerEncabezadoPie(docx).aplicarA(doc);
            word.documento.NumeracionTitulos.setActiva(doc, titulosNumerados);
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
            for (var referencia : run.getCTR().getFootnoteReferenceList()) {
                String nota = referencia.getId() == null ? null : textoDeNota(docx, referencia.getId());
                if (nota == null || nota.isEmpty()) {
                    continue;
                }
                if (despuesDeSalto) {
                    doc.insertString(doc.getLength(), "\n", null);
                    despuesDeSalto = false;
                }
                SimpleAttributeSet llamada = formatoDe(run, estilo);
                llamada.removeAttribute(StyleConstants.Superscript); // el número ya se dibuja elevado
                llamada.addAttribute(NotasAlPie.ATRIBUTO, nota);
                doc.insertString(doc.getLength(), String.valueOf(NotasAlPie.CARACTER), llamada);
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
        String propio = estilo == null ? nombreDeEstiloPropio(docx, parrafo, doc) : null;
        if (propio != null) {
            formatoParrafo.addAttribute(Estilo.ATRIBUTO, propio);
        }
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

    /**
     * Agrega una tabla al final del documento (que termina en un párrafo vacío).
     * Los anchos de columna vienen de la grilla de la tabla (twips a píxeles);
     * si no tiene grilla, las columnas se reparten el ancho del texto.
     */
    private static void leerTabla(XWPFDocument docx, XWPFTable tabla, DefaultStyledDocument doc, DisenoPagina diseno)
            throws BadLocationException, IOException {
        List<List<Tablas.Celda>> filas = new ArrayList<>();
        int columnas = 0;
        for (XWPFTableRow filaDocx : tabla.getRows()) {
            List<Tablas.Celda> celdas = new ArrayList<>();
            int ancho = 0;
            for (XWPFTableCell celdaDocx : filaDocx.getTableCells()) {
                Tablas.Celda celda = leerCelda(docx, celdaDocx, diseno);
                celdas.add(celda);
                ancho += celda.columnas();
            }
            if (!celdas.isEmpty()) {
                filas.add(celdas);
                columnas = Math.max(columnas, ancho);
            }
        }
        if (filas.isEmpty()) {
            return;
        }
        columnas = Math.min(columnas, Tablas.MAXIMO);

        float[] anchos = new float[columnas];
        List<CTTblGridCol> grilla = tabla.getCTTbl().getTblGrid() != null
                ? tabla.getCTTbl().getTblGrid().getGridColList() : List.of();
        float porDefecto = diseno.anchoTexto() * PIXELES_POR_PUNTO / columnas;
        for (int c = 0; c < columnas; c++) {
            float px = c < grilla.size() ? puntos(grilla.get(c).getW(), 0) * PIXELES_POR_PUNTO : 0;
            anchos[c] = Math.max(Tablas.ANCHO_MINIMO, px > 0 ? px : porDefecto);
        }

        boolean bordes = tieneBordes(tabla);
        long id = Tablas.nuevoId();
        List<Tablas.Fila> resultado = new ArrayList<>();
        for (List<Tablas.Celda> celdas : filas) {
            resultado.add(new Tablas.Fila(id, ajustarAColumnas(celdas, columnas), anchos, bordes));
        }
        int inicio = Tablas.insertar(doc, doc.getLength(), resultado);
        Tablas.normalizar(doc, inicio);
    }

    /** Hace que las celdas de una fila cubran justo {@code columnas} columnas. */
    private static List<Tablas.Celda> ajustarAColumnas(List<Tablas.Celda> celdas, int columnas) {
        List<Tablas.Celda> ajustadas = new ArrayList<>();
        int usadas = 0;
        for (Tablas.Celda celda : celdas) {
            if (usadas >= columnas) {
                break;
            }
            int ancho = Math.min(celda.columnas(), columnas - usadas);
            ajustadas.add(celda.conColumnas(ancho));
            usadas += ancho;
        }
        while (usadas < columnas) {
            ajustadas.add(Tablas.Celda.vacia());
            usadas++;
        }
        return ajustadas;
    }

    private static Tablas.Celda leerCelda(XWPFDocument docx, XWPFTableCell celda, DisenoPagina diseno)
            throws BadLocationException, IOException {
        DefaultStyledDocument contenido = Tablas.contenidoNuevo();
        boolean primero = true;
        for (XWPFParagraph parrafo : parrafosDe(celda.getBodyElements())) {
            if (!primero) {
                contenido.insertString(contenido.getLength(), "\n", null);
            }
            primero = false;
            leerParrafo(docx, parrafo, contenido, diseno);
        }
        int columnas = 1;
        Tablas.Combinacion vertical = Tablas.Combinacion.NINGUNA;
        CTTcPr propiedades = celda.getCTTc().getTcPr();
        if (propiedades != null) {
            if (propiedades.getGridSpan() != null && propiedades.getGridSpan().getVal() != null) {
                columnas = Math.max(1, propiedades.getGridSpan().getVal().intValue());
            }
            if (propiedades.getVMerge() != null) {
                vertical = STMerge.RESTART.equals(propiedades.getVMerge().getVal())
                        ? Tablas.Combinacion.INICIO : Tablas.Combinacion.CONTINUA;
            }
        }
        return new Tablas.Celda(contenido, color(celda.getColor()), columnas, vertical);
    }

    /** Los párrafos de una celda; las tablas dentro de la celda se leen como párrafos de texto. */
    private static List<XWPFParagraph> parrafosDe(List<IBodyElement> elementos) {
        List<XWPFParagraph> parrafos = new ArrayList<>();
        for (IBodyElement elemento : elementos) {
            if (elemento instanceof XWPFParagraph p) {
                parrafos.add(p);
            } else if (elemento instanceof XWPFTable anidada) {
                for (XWPFTableRow fila : anidada.getRows()) {
                    for (XWPFTableCell celda : fila.getTableCells()) {
                        parrafos.addAll(parrafosDe(celda.getBodyElements()));
                    }
                }
            }
        }
        return parrafos;
    }

    /** Color de sombreado ("FFC000"), o null si es automático o no se puede leer. */
    private static Color color(String hexadecimal) {
        if (hexadecimal == null || hexadecimal.length() != 6) {
            return null;
        }
        try {
            return new Color(Integer.parseInt(hexadecimal, 16));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * La tabla tiene bordes salvo que todos estén quitados a propósito. (Los
     * estilos de tabla de Word no se leen: sin bordes propios, se dibujan.)
     */
    private static boolean tieneBordes(XWPFTable tabla) {
        XWPFTable.XWPFBorderType[] tipos = {
                tabla.getTopBorderType(), tabla.getBottomBorderType(), tabla.getLeftBorderType(),
                tabla.getRightBorderType(), tabla.getInsideHBorderType(), tabla.getInsideVBorderType()};
        boolean alguno = false;
        for (XWPFTable.XWPFBorderType tipo : tipos) {
            if (tipo == null) {
                continue;
            }
            alguno = true;
            if (tipo != XWPFTable.XWPFBorderType.NONE && tipo != XWPFTable.XWPFBorderType.NIL) {
                return true;
            }
        }
        return !alguno;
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
        float izquierda = Math.max(0, parrafo.getIndentationLeft()) / TWIPS_POR_PUNTO;
        if (izquierda > 0) {
            StyleConstants.setLeftIndent(a, izquierda);
        }
        if (parrafo.getIndentationRight() > 0) {
            StyleConstants.setRightIndent(a, parrafo.getIndentationRight() / TWIPS_POR_PUNTO);
        }
        if (parrafo.getIndentationHanging() > 0) {
            // Sangría francesa: la primera línea sale hacia la izquierda (sin pasar el margen).
            StyleConstants.setFirstLineIndent(a, -Math.min(izquierda, parrafo.getIndentationHanging() / TWIPS_POR_PUNTO));
        } else if (parrafo.getIndentationFirstLine() > 0) {
            StyleConstants.setFirstLineIndent(a, parrafo.getIndentationFirstLine() / TWIPS_POR_PUNTO);
        }
        leerBordesYSombra(parrafo, a);
        TabSet tabulaciones = tabulacionesDe(parrafo, izquierda);
        if (tabulaciones != null) {
            StyleConstants.setTabSet(a, tabulaciones);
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

    /** Borde de cuadro (o solo abajo) y color de fondo del párrafo. */
    private static void leerBordesYSombra(XWPFParagraph parrafo, SimpleAttributeSet a) {
        boolean arriba = hayLinea(parrafo.getBorderTop());
        boolean abajo = hayLinea(parrafo.getBorderBottom());
        boolean lados = hayLinea(parrafo.getBorderLeft()) || hayLinea(parrafo.getBorderRight());
        if (arriba || lados) {
            a.addAttribute(BordesParrafo.BORDE, BordesParrafo.Borde.CUADRO);
        } else if (abajo) {
            a.addAttribute(BordesParrafo.BORDE, BordesParrafo.Borde.ABAJO);
        }
        CTPPr formato = parrafo.getCTP().getPPr();
        if (formato != null && formato.getShd() != null && formato.getShd().isSetFill()) {
            Color fondo = color(formato.getShd().xgetFill().getStringValue().toUpperCase(java.util.Locale.ROOT));
            if (fondo != null && !Color.WHITE.equals(fondo)) {
                a.addAttribute(BordesParrafo.SOMBRA, fondo);
            }
        }
    }

    private static boolean hayLinea(Borders borde) {
        return borde != null && borde != Borders.NONE && borde != Borders.NIL;
    }

    private static void escribirBordesYSombra(XWPFParagraph parrafo, AttributeSet formato) {
        BordesParrafo.Borde borde = BordesParrafo.borde(formato);
        if (borde == BordesParrafo.Borde.CUADRO) {
            parrafo.setBorderTop(Borders.SINGLE);
            parrafo.setBorderLeft(Borders.SINGLE);
            parrafo.setBorderRight(Borders.SINGLE);
        }
        if (borde != BordesParrafo.Borde.NINGUNO) {
            parrafo.setBorderBottom(Borders.SINGLE);
        }
        Color fondo = BordesParrafo.sombra(formato);
        if (fondo != null) {
            CTPPr ppr = parrafo.getCTP().isSetPPr() ? parrafo.getCTP().getPPr() : parrafo.getCTP().addNewPPr();
            org.openxmlformats.schemas.wordprocessingml.x2006.main.CTShd shd = ppr.addNewShd();
            shd.setVal(org.openxmlformats.schemas.wordprocessingml.x2006.main.STShd.CLEAR);
            shd.setColor("auto");
            shd.setFill(String.format("%06X", fondo.getRGB() & 0xFFFFFF));
        }
    }

    /**
     * Las tabulaciones propias del párrafo. Word las mide desde el margen y
     * Swing desde la sangría izquierda: se resta la sangría.
     */
    private static TabSet tabulacionesDe(XWPFParagraph parrafo, float izquierda) {
        CTPPr formato = parrafo.getCTP().getPPr();
        if (formato == null || formato.getTabs() == null) {
            return null;
        }
        List<TabStop> lista = new ArrayList<>();
        for (CTTabStop t : formato.getTabs().getTabList()) {
            if (t.getVal() == null || t.getVal() == STTabJc.CLEAR || t.getVal() == STTabJc.BAR
                    || t.getVal() == STTabJc.NUM) {
                continue;
            }
            float posicion = puntos(t.getPos(), -1) - izquierda;
            if (posicion <= 0) {
                continue;
            }
            int alineacion = switch (t.getVal().intValue()) {
                case STTabJc.INT_RIGHT, STTabJc.INT_END -> TabStop.ALIGN_RIGHT;
                case STTabJc.INT_CENTER -> TabStop.ALIGN_CENTER;
                case STTabJc.INT_DECIMAL -> TabStop.ALIGN_DECIMAL;
                default -> TabStop.ALIGN_LEFT;
            };
            int relleno = t.getLeader() == null ? TabStop.LEAD_NONE : switch (t.getLeader().intValue()) {
                case STTabTlc.INT_DOT, STTabTlc.INT_MIDDLE_DOT -> TabStop.LEAD_DOTS;
                case STTabTlc.INT_HYPHEN -> TabStop.LEAD_HYPHENS;
                case STTabTlc.INT_UNDERSCORE -> TabStop.LEAD_UNDERLINE;
                case STTabTlc.INT_HEAVY -> TabStop.LEAD_THICKLINE;
                default -> TabStop.LEAD_NONE;
            };
            lista.add(new TabStop(posicion, alineacion, relleno));
        }
        if (lista.isEmpty()) {
            return null;
        }
        lista.sort((a, b) -> Float.compare(a.getPosition(), b.getPosition()));
        return new TabSet(lista.toArray(new TabStop[0]));
    }

    /** Escribe las tabulaciones de Swing (medidas desde la sangría) como las de Word (desde el margen). */
    private static void escribirTabulaciones(XWPFParagraph parrafo, TabSet tabs, float izquierda) {
        CTPPr formato = parrafo.getCTP().isSetPPr() ? parrafo.getCTP().getPPr() : parrafo.getCTP().addNewPPr();
        org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTabs lista = formato.addNewTabs();
        for (int i = 0; i < tabs.getTabCount(); i++) {
            TabStop t = tabs.getTab(i);
            CTTabStop tab = lista.addNewTab();
            tab.setVal(switch (t.getAlignment()) {
                case TabStop.ALIGN_RIGHT -> STTabJc.RIGHT;
                case TabStop.ALIGN_CENTER -> STTabJc.CENTER;
                case TabStop.ALIGN_DECIMAL -> STTabJc.DECIMAL;
                default -> STTabJc.LEFT;
            });
            switch (t.getLeader()) {
                case TabStop.LEAD_DOTS -> tab.setLeader(STTabTlc.DOT);
                case TabStop.LEAD_HYPHENS -> tab.setLeader(STTabTlc.HYPHEN);
                case TabStop.LEAD_UNDERLINE -> tab.setLeader(STTabTlc.UNDERSCORE);
                case TabStop.LEAD_THICKLINE -> tab.setLeader(STTabTlc.HEAVY);
                default -> {
                    // sin relleno
                }
            }
            tab.setPos(twips(izquierda + t.getPosition()));
        }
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

    /** Encabezado y pie de las hojas, y los de la primera hoja y las pares si son distintos. */
    private static EncabezadoPie leerEncabezadoPie(XWPFDocument docx) {
        XWPFHeaderFooterPolicy politica = docx.getHeaderFooterPolicy();
        XWPFHeader encabezado = politica == null ? null : politica.getDefaultHeader();
        if (politica == null && !docx.getHeaderList().isEmpty()) {
            encabezado = docx.getHeaderList().get(0);
        }
        XWPFFooter pie = politica == null ? null : politica.getDefaultFooter();
        if (politica == null && !docx.getFooterList().isEmpty()) {
            pie = docx.getFooterList().get(0);
        }
        EncabezadoPie comun = leerTextos(encabezado, pie);
        EncabezadoPie.Textos primera = null;
        EncabezadoPie.Textos pares = null;
        if (politica != null) {
            CTSectPr seccion = docx.getDocument().getBody().getSectPr();
            if (seccion != null && seccion.isSetTitlePg()
                    && org.apache.poi.ooxml.util.POIXMLUnits.parseOnOff(seccion.getTitlePg())) {
                EncabezadoPie t = leerTextos(politica.getFirstPageHeader(), politica.getFirstPageFooter());
                primera = new EncabezadoPie.Textos(t.encabezado(), t.pie());
            }
            // Word solo usa los de las hojas pares si el documento lo pide (evenAndOddHeaders).
            if (docx.getEvenAndOddHeadings()
                    && (politica.getEvenPageHeader() != null || politica.getEvenPageFooter() != null)) {
                EncabezadoPie t = leerTextos(politica.getEvenPageHeader(), politica.getEvenPageFooter());
                pares = new EncabezadoPie.Textos(t.encabezado(), t.pie());
            }
        }
        return new EncabezadoPie(comun.encabezado(), comun.pie(), comun.numeracion(), primera, pares);
    }

    /** Texto de un encabezado y un pie (cualquiera puede ser null), y el formato del número de página. */
    private static EncabezadoPie leerTextos(XWPFHeader encabezado, XWPFFooter pie) {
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
            escribirEstilosPropios(doc, docx);
            Element raiz = doc.getDefaultRootElement();
            for (int i = 0; i < raiz.getElementCount(); i++) {
                int posicion = Tablas.posicionDeFila(doc, raiz.getElement(i));
                if (posicion >= 0) {
                    List<Integer> posiciones = Tablas.filasDeTabla(doc, posicion);
                    escribirTabla(docx, Tablas.filas(doc, posiciones), DisenoPagina.de(doc));
                    i += posiciones.size() - 1;
                    continue;
                }
                escribirParrafo(doc, raiz.getElement(i), docx.createParagraph(), DisenoPagina.de(doc));
            }
            if (word.documento.NumeracionTitulos.activa(doc)) {
                numerarTitulos(docx);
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
        escribirBordesYSombra(parrafo, formatoParrafo);
        float derecha = StyleConstants.getRightIndent(formatoParrafo);
        if (derecha > 0) {
            parrafo.setIndentationRight(Math.round(derecha * TWIPS_POR_PUNTO));
        }
        float primeraLinea = StyleConstants.getFirstLineIndent(formatoParrafo);
        if (primeraLinea > 0) {
            parrafo.setIndentationFirstLine(Math.round(primeraLinea * TWIPS_POR_PUNTO));
        } else if (primeraLinea < 0) {
            parrafo.setIndentationHanging(Math.round(-primeraLinea * TWIPS_POR_PUNTO));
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
        } else if (formatoParrafo.getAttribute(Estilo.ATRIBUTO) instanceof String propio
                && EstilosPropios.deSiempre(propio) == null && EstilosPropios.formato(doc, propio) != null) {
            parrafo.setStyle(idDeEstiloPropio(propio));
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
            tabulacion.setLeader(STTabTlc.DOT);
            tabulacion.setPos(twips(diseno.anchoTexto()));
        } else {
            TabSet tabs = StyleConstants.getTabSet(formatoParrafo);
            if (tabs != null && tabs.getTabCount() > 0) {
                escribirTabulaciones(parrafo, tabs, Math.max(0, sangria));
            }
        }
        for (int j = 0; j < parrafoSwing.getElementCount(); j++) {
            Element tramo = parrafoSwing.getElement(j);
            Icon icono = StyleConstants.getIcon(tramo.getAttributes());
            if (icono != null) {
                agregarImagen(parrafo.createRun(), icono);
                continue;
            }
            String nota = NotasAlPie.texto(tramo.getAttributes());
            if (nota != null) {
                for (int c = tramo.getStartOffset(); c < tramo.getEndOffset(); c++) {
                    agregarNota(parrafo, nota, tramo.getAttributes());
                }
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

    private static void escribirTabla(XWPFDocument docx, List<Tablas.Fila> filas, DisenoPagina diseno)
            throws IOException {
        XWPFTable tabla = docx.createTable(); // trae una fila con una celda y bordes simples
        float[] anchos = filas.get(0).anchos();
        CTTbl ct = tabla.getCTTbl();
        CTTblGrid grilla = ct.getTblGrid() != null ? ct.getTblGrid() : ct.addNewTblGrid();
        while (grilla.sizeOfGridColArray() > 0) {
            grilla.removeGridCol(0);
        }
        for (float ancho : anchos) {
            grilla.addNewGridCol().setW(twipsDePixeles(ancho));
        }
        CTTblPr propiedades = ct.getTblPr() != null ? ct.getTblPr() : ct.addNewTblPr();
        CTTblWidth total = propiedades.isSetTblW() ? propiedades.getTblW() : propiedades.addNewTblW();
        total.setType(STTblWidth.DXA);
        total.setW(twipsDePixeles(filas.get(0).ancho()));
        (propiedades.isSetTblLayout() ? propiedades.getTblLayout() : propiedades.addNewTblLayout())
                .setType(STTblLayoutType.FIXED);
        if (!filas.get(0).bordes()) {
            XWPFTable.XWPFBorderType nada = XWPFTable.XWPFBorderType.NONE;
            tabla.setTopBorder(nada, 0, 0, "auto");
            tabla.setBottomBorder(nada, 0, 0, "auto");
            tabla.setLeftBorder(nada, 0, 0, "auto");
            tabla.setRightBorder(nada, 0, 0, "auto");
            tabla.setInsideHBorder(nada, 0, 0, "auto");
            tabla.setInsideVBorder(nada, 0, 0, "auto");
        }

        for (int f = 0; f < filas.size(); f++) {
            Tablas.Fila fila = filas.get(f);
            XWPFTableRow filaDocx = f == 0 ? tabla.getRow(0) : tabla.createRow();
            while (filaDocx.getTableCells().size() > fila.celdas().size()) {
                filaDocx.removeCell(filaDocx.getTableCells().size() - 1);
            }
            while (filaDocx.getTableCells().size() < fila.celdas().size()) {
                filaDocx.addNewTableCell();
            }
            for (int i = 0; i < fila.celdas().size(); i++) {
                escribirCelda(fila.celdas().get(i), fila.anchoDe(i), filaDocx.getCell(i), diseno);
            }
        }
    }

    private static void escribirCelda(Tablas.Celda celda, float ancho, XWPFTableCell celdaDocx, DisenoPagina diseno)
            throws IOException {
        CTTcPr propiedades = celdaDocx.getCTTc().isSetTcPr() ? celdaDocx.getCTTc().getTcPr()
                : celdaDocx.getCTTc().addNewTcPr();
        CTTblWidth w = propiedades.isSetTcW() ? propiedades.getTcW() : propiedades.addNewTcW();
        w.setType(STTblWidth.DXA);
        w.setW(twipsDePixeles(ancho));
        if (celda.columnas() > 1) {
            propiedades.addNewGridSpan().setVal(BigInteger.valueOf(celda.columnas()));
        }
        if (celda.vertical() != Tablas.Combinacion.NINGUNA) {
            propiedades.addNewVMerge().setVal(celda.vertical() == Tablas.Combinacion.INICIO
                    ? STMerge.RESTART : STMerge.CONTINUE);
        }
        if (celda.fondo() != null) {
            celdaDocx.setColor(String.format("%06X", celda.fondo().getRGB() & 0xFFFFFF));
        }
        StyledDocument contenido = celda.contenido();
        Element raiz = contenido.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            XWPFParagraph parrafo = i == 0 ? celdaDocx.getParagraphs().get(0) : celdaDocx.addParagraph();
            escribirParrafo(contenido, raiz.getElement(i), parrafo, diseno);
        }
    }

    private static BigInteger twipsDePixeles(float pixeles) {
        return BigInteger.valueOf(Math.round(pixeles / PIXELES_POR_PUNTO * TWIPS_POR_PUNTO));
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

    /**
     * Títulos numerados: una lista multinivel ("1.", "1.1", "1.1.1") que se
     * aplica a todos los párrafos con estilo de título, como en Word.
     */
    private static void numerarTitulos(XWPFDocument docx) {
        org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum lista =
                org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum.Factory.newInstance();
        lista.setAbstractNumId(BigInteger.valueOf(90));
        String[] textos = {"%1.", "%1.%2", "%1.%2.%3"};
        for (int k = 0; k < textos.length; k++) {
            org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl nivel = lista.addNewLvl();
            nivel.setIlvl(BigInteger.valueOf(k));
            nivel.addNewStart().setVal(BigInteger.ONE);
            nivel.addNewNumFmt().setVal(org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat.DECIMAL);
            nivel.addNewLvlText().setVal(textos[k]);
            nivel.addNewPStyle().setVal(idDeEstilo(Estilo.values()[k + 1]));
        }
        org.apache.poi.xwpf.usermodel.XWPFNumbering numeracion = docx.createNumbering();
        BigInteger idLista = numeracion.addAbstractNum(new org.apache.poi.xwpf.usermodel.XWPFAbstractNum(lista));
        BigInteger id = numeracion.addNum(idLista);
        for (XWPFParagraph parrafo : docx.getParagraphs()) {
            String estilo = parrafo.getStyleID();
            for (int k = 1; k <= 3; k++) {
                if (idDeEstilo(Estilo.values()[k]).equals(estilo)) {
                    parrafo.setNumID(id);
                    parrafo.setNumILvl(BigInteger.valueOf(k - 1L));
                }
            }
        }
    }

    /** Si el título viene numerado en el .docx (con números 1, 2, 3, por el párrafo o por su estilo). */
    private static boolean tituloNumerado(XWPFDocument docx, XWPFParagraph parrafo) {
        BigInteger id = parrafo.getNumID();
        if (id == null && docx.getStyles() != null && parrafo.getStyleID() != null) {
            XWPFStyle definicion = docx.getStyles().getStyle(parrafo.getStyleID());
            org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPrGeneral formato =
                    definicion == null ? null : definicion.getCTStyle().getPPr();
            if (formato != null && formato.isSetNumPr() && formato.getNumPr().isSetNumId()) {
                id = formato.getNumPr().getNumId().getVal();
            }
        }
        if (id == null || id.signum() == 0 || docx.getNumbering() == null) {
            return false;
        }
        try {
            org.apache.poi.xwpf.usermodel.XWPFNum num = docx.getNumbering().getNum(id);
            if (num == null) {
                return false;
            }
            org.apache.poi.xwpf.usermodel.XWPFAbstractNum lista =
                    docx.getNumbering().getAbstractNum(num.getCTNum().getAbstractNumId().getVal());
            return lista != null && lista.getCTAbstractNum().sizeOfLvlArray() > 0
                    && lista.getCTAbstractNum().getLvlArray(0).isSetNumFmt()
                    && lista.getCTAbstractNum().getLvlArray(0).getNumFmt().getVal()
                    == org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat.DECIMAL;
        } catch (RuntimeException e) {
            return false; // numeración rara: los títulos quedan sin número
        }
    }

    // ------------------------------------------------------------ estilos propios

    /** Propiedad personalizada del .docx con los estilos cambiados y los nuevos (Word la conserva). */
    private static final String PROPIEDAD_ESTILOS = "word.estilos";

    /**
     * Guarda los estilos del documento: todos en una propiedad del archivo
     * (para recuperarlos tal cual) y los nuevos también como estilos de Word,
     * para que Word los muestre en su galería.
     */
    private static void escribirEstilosPropios(StyledDocument doc, XWPFDocument docx) {
        java.util.Map<String, EstilosPropios.Formato> estilos = EstilosPropios.todos(doc);
        if (estilos.isEmpty()) {
            return;
        }
        StringBuilder codigo = new StringBuilder();
        estilos.forEach((nombre, f) -> codigo.append(codificar(nombre)).append('|')
                .append(f.fuente() == null ? "" : codificar(f.fuente())).append('|')
                .append(f.tamanio()).append('|').append(f.negrita()).append('|').append(f.cursiva()).append('|')
                .append(String.format("%06X", f.color().getRGB() & 0xFFFFFF)).append('|')
                .append(f.antes()).append('|').append(f.despues()).append('\n'));
        docx.getProperties().getCustomProperties().addProperty(PROPIEDAD_ESTILOS, codigo.toString());

        XWPFStyles definiciones = docx.createStyles();
        EstilosPropios.nuevos(doc).forEach((nombre, f) -> {
            CTStyle definicion = CTStyle.Factory.newInstance();
            definicion.setType(STStyleType.PARAGRAPH);
            definicion.setStyleId(idDeEstiloPropio(nombre));
            definicion.addNewName().setVal(nombre);
            definicion.setCustomStyle(Boolean.TRUE);
            definicion.addNewQFormat();
            var espacio = definicion.addNewPPr().addNewSpacing();
            espacio.setBefore(BigInteger.valueOf(Math.round(f.antes() * TWIPS_POR_PUNTO)));
            espacio.setAfter(BigInteger.valueOf(Math.round(f.despues() * TWIPS_POR_PUNTO)));
            var letra = definicion.addNewRPr();
            if (f.fuente() != null) {
                var fuentes = letra.addNewRFonts();
                fuentes.setAscii(f.fuente());
                fuentes.setHAnsi(f.fuente());
            }
            if (f.negrita()) {
                letra.addNewB();
            }
            if (f.cursiva()) {
                letra.addNewI();
            }
            letra.addNewColor().setVal(String.format("%06X", f.color().getRGB() & 0xFFFFFF));
            letra.addNewSz().setVal(BigInteger.valueOf(f.tamanio() * 2L));
            definiciones.addStyle(new XWPFStyle(definicion, definiciones));
        });
    }

    /** Los estilos guardados por este programa en el .docx (vacío si no hay). */
    private static java.util.Map<String, EstilosPropios.Formato> leerEstilosPropios(XWPFDocument docx) {
        java.util.Map<String, EstilosPropios.Formato> estilos = new java.util.LinkedHashMap<>();
        var personalizadas = docx.getProperties().getCustomProperties();
        if (!personalizadas.contains(PROPIEDAD_ESTILOS)) {
            return estilos;
        }
        String codigo = personalizadas.getProperty(PROPIEDAD_ESTILOS).getLpwstr();
        for (String linea : codigo == null ? new String[0] : codigo.split("\n")) {
            String[] c = linea.split(java.util.regex.Pattern.quote("|"), -1);
            if (c.length < 8) {
                continue;
            }
            try {
                estilos.put(decodificar(c[0]), new EstilosPropios.Formato(
                        c[1].isEmpty() ? null : decodificar(c[1]), Integer.parseInt(c[2]),
                        Boolean.parseBoolean(c[3]), Boolean.parseBoolean(c[4]), new Color(Integer.parseInt(c[5], 16)),
                        Float.parseFloat(c[6]), Float.parseFloat(c[7])));
            } catch (IllegalArgumentException e) {
                // línea dañada: ese estilo se pierde
            }
        }
        return estilos;
    }

    /** Nombre del estilo nuevo de un párrafo (de los que guardó este programa), o null. */
    private static String nombreDeEstiloPropio(XWPFDocument docx, XWPFParagraph parrafo, StyledDocument doc) {
        String id = parrafo.getStyleID();
        if (id == null || docx.getStyles() == null) {
            return null;
        }
        XWPFStyle definicion = docx.getStyles().getStyle(id);
        String nombre = definicion == null ? null : definicion.getName();
        return nombre != null && EstilosPropios.deSiempre(nombre) == null
                && EstilosPropios.formato(doc, nombre) != null ? nombre : null;
    }

    /** Id de Word de un estilo nuevo: su nombre sin espacios ni signos ("Cita importante" → "CitaImportante"). */
    private static String idDeEstiloPropio(String nombre) {
        StringBuilder id = new StringBuilder();
        boolean mayuscula = true;
        for (char c : nombre.toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                id.append(mayuscula ? Character.toUpperCase(c) : c);
                mayuscula = false;
            } else {
                mayuscula = true;
            }
        }
        return "Propio" + id;
    }

    private static String codificar(String texto) {
        return java.net.URLEncoder.encode(texto, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String decodificar(String texto) {
        return java.net.URLDecoder.decode(texto, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String idDeEstilo(Estilo estilo) {
        return "Heading" + estilo.nivel();
    }

    private static void escribirEncabezadoPie(EncabezadoPie encabezadoPie, DisenoPagina diseno, XWPFDocument docx) {
        escribirEncabezadoYPie(docx, HeaderFooterType.DEFAULT, encabezadoPie.encabezado(), encabezadoPie.pie(),
                encabezadoPie.numeracion(), diseno, false);
        if (encabezadoPie.primera() != null) { // Word marca la sección con "primera página diferente"
            escribirEncabezadoYPie(docx, HeaderFooterType.FIRST, encabezadoPie.primera().encabezado(),
                    encabezadoPie.primera().pie(), EncabezadoPie.Numeracion.NINGUNA, diseno, true);
        }
        if (encabezadoPie.pares() != null) {
            docx.setEvenAndOddHeadings(true);
            escribirEncabezadoYPie(docx, HeaderFooterType.EVEN, encabezadoPie.pares().encabezado(),
                    encabezadoPie.pares().pie(), encabezadoPie.numeracion(), diseno, true);
        }
    }

    /**
     * @param siempre si se crean aunque estén vacíos (en la primera hoja y en
     *                las pares, vacío quiere decir "sin encabezado", no "como las demás")
     */
    private static void escribirEncabezadoYPie(XWPFDocument docx, HeaderFooterType tipo, String textoEncabezado,
                                               String textoPie, EncabezadoPie.Numeracion numeracion,
                                               DisenoPagina diseno, boolean siempre) {
        if (!textoEncabezado.isEmpty() || siempre) {
            XWPFHeader encabezado = docx.createHeader(tipo);
            XWPFParagraph p = encabezado.createParagraph();
            p.setAlignment(ParagraphAlignment.CENTER);
            if (!textoEncabezado.isEmpty()) {
                p.createRun().setText(textoEncabezado);
            }
        }
        if (textoPie.isEmpty() && numeracion == EncabezadoPie.Numeracion.NINGUNA && !siempre) {
            return;
        }
        XWPFFooter pie = docx.createFooter(tipo);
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

    /** Nota al pie de Word: el texto va en footnotes.xml y en el párrafo queda la llamada (Word pone el número). */
    private static void agregarNota(XWPFParagraph parrafo, String texto, AttributeSet letra) {
        XWPFDocument docx = parrafo.getDocument();
        org.apache.poi.xwpf.usermodel.XWPFFootnote nota = docx.createFootnote();
        XWPFParagraph p = nota.createParagraph();
        nota.ensureFootnoteRef(p);
        XWPFRun run = p.createRun();
        run.setText(" " + texto);
        run.setFontSize(10);
        if (letra.isDefined(StyleConstants.FontFamily)) {
            run.setFontFamily(StyleConstants.getFontFamily(letra));
        }

        XWPFRun llamada = parrafo.createRun();
        aplicarFormato(llamada, letra, "");
        llamada.getCTR().removeT(0);
        llamada.setVerticalAlignment("superscript");
        llamada.getCTR().addNewFootnoteReference().setId(nota.getId());
    }

    /** Texto de la nota al pie {@code id} del .docx (sin el número), o null si no está. */
    private static String textoDeNota(XWPFDocument docx, java.math.BigInteger id) {
        org.apache.poi.xwpf.usermodel.XWPFFootnote nota = docx.getFootnoteByID(id.intValue());
        if (nota == null) {
            return null;
        }
        StringBuilder texto = new StringBuilder();
        for (XWPFParagraph p : nota.getParagraphs()) {
            for (XWPFRun run : p.getRuns()) {
                texto.append(textoDe(run));
            }
            texto.append(' ');
        }
        return texto.toString().replaceAll("\s+", " ").strip();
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
