package word.documento;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.TabSet;
import javax.swing.text.TabStop;

/**
 * Tabla de contenido automática: una lista de los títulos del documento con
 * la página de cada uno, como en Word.
 * <p>
 * Sus párrafos llevan el atributo {@link #ATRIBUTO} (0 en el título "Tabla
 * de contenido", 1-3 según el nivel en las entradas), así que se puede
 * actualizar más tarde reemplazándolos. Cada entrada es un vínculo al título
 * ("#texto") y termina con una tabulación a la derecha y el número de página.
 */
public final class TablaDeContenido {

    /** Atributo de párrafo: nivel de la entrada (0 = el título de la tabla). */
    public static final String ATRIBUTO = "word.indice";
    public static final String TITULO = "Tabla de contenido";
    /** Sangría por nivel, en puntos. */
    private static final float SANGRIA = 18f;

    /** Un título del documento. */
    public record Entrada(String texto, int nivel, int posicion) {
    }

    private TablaDeContenido() {
    }

    /** Nivel de un párrafo de la tabla, o -1 si no es parte de una tabla de contenido. */
    public static int nivel(AttributeSet parrafo) {
        return parrafo.getAttribute(ATRIBUTO) instanceof Integer n ? n : -1;
    }

    /** Los títulos del documento, en orden (sin contar los de la propia tabla). */
    public static List<Entrada> titulos(StyledDocument doc) {
        List<Entrada> titulos = new ArrayList<>();
        Element raiz = doc.getDefaultRootElement();
        for (int i = 0; i < raiz.getElementCount(); i++) {
            Element parrafo = raiz.getElement(i);
            Estilo estilo = Estilo.de(parrafo.getAttributes());
            if (!estilo.esTitulo() || nivel(parrafo.getAttributes()) >= 0) {
                continue;
            }
            String texto = textoDe(doc, parrafo).strip();
            if (!texto.isEmpty()) {
                titulos.add(new Entrada(texto, estilo.nivel(), parrafo.getStartOffset()));
            }
        }
        return titulos;
    }

    /** Rango {inicio, fin} de la tabla que ya está en el documento, o null si no hay. */
    public static int[] existente(StyledDocument doc) {
        Element raiz = doc.getDefaultRootElement();
        int primero = -1;
        int ultimo = -1;
        for (int i = 0; i < raiz.getElementCount(); i++) {
            boolean es = nivel(raiz.getElement(i).getAttributes()) >= 0;
            if (es && primero < 0) {
                primero = i;
            }
            if (es) {
                ultimo = i;
            } else if (primero >= 0) {
                break; // solo el primer bloque seguido
            }
        }
        if (primero < 0) {
            return null;
        }
        return new int[] {raiz.getElement(primero).getStartOffset(),
                Math.min(raiz.getElement(ultimo).getEndOffset(), doc.getLength())};
    }

    /**
     * Pone la tabla de contenido: reemplaza la que ya hay o, si no hay, la
     * inserta en {@code posicion} (en un párrafo propio).
     *
     * @param paginaDe    número de página (desde 1) del texto en una posición del documento
     * @param anchoTexto  ancho del área de texto, para poner los números en el borde derecho
     * @return dónde empieza la tabla
     */
    public static int actualizar(StyledDocument doc, int posicion, IntUnaryOperator paginaDe, float anchoTexto)
            throws BadLocationException {
        List<Entrada> titulos = titulos(doc);
        // Con los títulos numerados, cada entrada lleva el número delante ("1.2 Alcance").
        List<String> prefijos = new ArrayList<>();
        java.util.Map<Element, String> numeros = NumeracionTitulos.activa(doc)
                ? NumeracionTitulos.numeros(doc) : java.util.Map.of();
        for (Entrada titulo : titulos) {
            String numero = numeros.get(doc.getParagraphElement(titulo.posicion()));
            prefijos.add(numero == null ? "" : numero + " ");
        }
        // La tabla usa la letra de los títulos (si no, quedaría con la letra por defecto del editor).
        javax.swing.text.AttributeSet deTitulo = titulos.isEmpty() ? null
                : doc.getCharacterElement(titulos.get(0).posicion()).getAttributes();
        String familia = deTitulo != null && deTitulo.isDefined(StyleConstants.FontFamily)
                ? StyleConstants.getFontFamily(deTitulo) : null;
        int[] anterior = existente(doc);
        int inicio;
        if (anterior != null) {
            inicio = anterior[0];
            // Se deja el último salto de línea: queda un párrafo vacío donde va la tabla nueva.
            int fin = anterior[1];
            boolean hastaElFinal = fin >= doc.getLength();
            doc.remove(inicio, fin - inicio - (hastaElFinal ? 0 : 1));
        } else {
            Element parrafo = doc.getParagraphElement(posicion);
            inicio = posicion;
            if (posicion > parrafo.getStartOffset()) {
                doc.insertString(posicion, "\n", null);
                inicio++;
            }
            doc.insertString(inicio, "\n", null); // el párrafo de la tabla
        }
        // Ahora en "inicio" hay un párrafo vacío donde se escribe la tabla.
        StringBuilder lineas = new StringBuilder(TITULO);
        for (int i = 0; i < titulos.size(); i++) {
            Entrada titulo = titulos.get(i);
            lineas.append('\n').append(prefijos.get(i)).append(titulo.texto()).append('\t')
                    .append(paginaDe.applyAsInt(titulo.posicion()));
        }
        doc.insertString(inicio, lineas.toString(), null);
        darFormato(doc, inicio, titulos, prefijos, anchoTexto, familia);
        return inicio;
    }

    private static void darFormato(StyledDocument doc, int inicio, List<Entrada> titulos, List<String> prefijos,
                                   float anchoTexto,
                                   String familia) {
        Element raiz = doc.getDefaultRootElement();
        int indice = raiz.getElementIndex(inicio);

        Element encabezado = raiz.getElement(indice);
        SimpleAttributeSet formatoTitulo = new SimpleAttributeSet();
        formatoTitulo.addAttribute(ATRIBUTO, 0);
        StyleConstants.setSpaceBelow(formatoTitulo, 8f);
        // Al reemplazar el formato del párrafo se conserva el estilo base del documento (su letra).
        formatoTitulo.setResolveParent(doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE));
        doc.setParagraphAttributes(encabezado.getStartOffset(), 0, formatoTitulo, true);
        SimpleAttributeSet letraTitulo = Estilo.TITULO_1.formatoDeLetra();
        StyleConstants.setFontSize(letraTitulo, 20);
        if (familia != null) {
            StyleConstants.setFontFamily(letraTitulo, familia);
        }
        doc.setCharacterAttributes(encabezado.getStartOffset(), TITULO.length(), letraTitulo, true);

        for (int i = 0; i < titulos.size(); i++) {
            Entrada titulo = titulos.get(i);
            Element linea = raiz.getElement(indice + 1 + i);
            float sangria = (titulo.nivel() - 1) * SANGRIA;
            SimpleAttributeSet formato = new SimpleAttributeSet();
            formato.addAttribute(ATRIBUTO, titulo.nivel());
            StyleConstants.setLeftIndent(formato, sangria);
            StyleConstants.setSpaceBelow(formato, 4f);
            formato.setResolveParent(doc.getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE));
            // Una tabulación alineada a la derecha, en el borde del texto, para el número.
            StyleConstants.setTabSet(formato, new TabSet(new TabStop[] {
                new TabStop(Math.max(10f, anchoTexto - sangria - 2f), TabStop.ALIGN_RIGHT, TabStop.LEAD_DOTS)}));
            doc.setParagraphAttributes(linea.getStartOffset(), 0, formato, true);

            SimpleAttributeSet letra = new SimpleAttributeSet();
            if (familia != null) {
                StyleConstants.setFontFamily(letra, familia);
            }
            StyleConstants.setBold(letra, titulo.nivel() == 1);
            doc.setCharacterAttributes(linea.getStartOffset(), linea.getEndOffset() - linea.getStartOffset() - 1,
                    letra, true);
            // El texto de la entrada lleva al título (Ctrl+clic), sin verse como vínculo.
            SimpleAttributeSet vinculo = new SimpleAttributeSet();
            vinculo.addAttribute(Vinculos.ATRIBUTO, "#" + titulo.texto());
            int corrido = prefijos.get(i).length();
            doc.setCharacterAttributes(linea.getStartOffset() + corrido, titulo.texto().length(), vinculo, false);
        }
    }

    /** Posición del título al que lleva un vínculo "#texto", o -1 si ya no existe. */
    public static int buscarTitulo(StyledDocument doc, String vinculo) {
        String buscado = vinculo.startsWith("#") ? vinculo.substring(1) : vinculo;
        for (Entrada titulo : titulos(doc)) {
            if (titulo.texto().equals(buscado)) {
                return titulo.posicion();
            }
        }
        return -1;
    }

    private static String textoDe(StyledDocument doc, Element parrafo) {
        int inicio = parrafo.getStartOffset();
        int fin = Math.min(parrafo.getEndOffset(), doc.getLength() + 1) - 1;
        try {
            if (fin <= inicio) {
                return "";
            }
            StringBuilder texto = new StringBuilder(doc.getText(inicio, fin - inicio));
            // Las llamadas de notas al pie no son parte del título.
            for (int i = texto.length() - 1; i >= 0; i--) {
                if (NotasAlPie.textoEn(doc, inicio + i) != null) {
                    texto.deleteCharAt(i);
                }
            }
            return texto.toString();
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }
}
