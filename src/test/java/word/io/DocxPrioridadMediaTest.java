package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.swing.Icon;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import word.documento.DisenoPagina;
import word.documento.Estilo;
import word.documento.Imagenes;
import word.documento.TablaDeContenido;
import word.documento.Vinculos;

/** Diseño de página, vínculos, formatos de letra nuevos, tabla de contenido e imágenes en .docx. */
class DocxPrioridadMediaTest {

    @TempDir
    Path carpeta;

    private StyledDocument guardarYAbrir(StyledDocument doc, String nombre) throws Exception {
        Path archivo = carpeta.resolve(nombre);
        ServicioArchivos.guardar(doc, archivo);
        return ServicioArchivos.abrir(archivo);
    }

    private static String texto(StyledDocument doc) throws Exception {
        return doc.getText(0, doc.getLength());
    }

    @Test
    void conservaElTamanioLaOrientacionYLosMargenes() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Texto", null);
        DisenoPagina a4Horizontal = new DisenoPagina(841.9f, 595.3f, 2 * DisenoPagina.CM, 1.5f * DisenoPagina.CM,
                3 * DisenoPagina.CM, 2.5f * DisenoPagina.CM);
        a4Horizontal.aplicarA(doc);

        DisenoPagina leido = DisenoPagina.de(guardarYAbrir(doc, "a4.docx"));

        assertEquals(DisenoPagina.Tamanio.A4, leido.tamanio());
        assertTrue(leido.horizontal());
        assertEquals(a4Horizontal.izquierda(), leido.izquierda(), 0.1f);
        assertEquals(a4Horizontal.abajo(), leido.abajo(), 0.1f);
    }

    @Test
    void sinDisenoPropioQuedaCartaConMargenesDeUnaPulgada() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Texto", null);
        assertEquals(DisenoPagina.PREDETERMINADO, DisenoPagina.de(guardarYAbrir(doc, "carta.docx")));
    }

    @Test
    void conservaLosVinculosEnSuLugar() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Ver la página del proyecto para más datos.", null);
        Vinculos.aplicar(doc, 7, 24, "https://example.com/proyecto");

        StyledDocument leido = guardarYAbrir(doc, "vinculos.docx");

        assertEquals("Ver la página del proyecto para más datos.", texto(leido));
        assertEquals("https://example.com/proyecto", Vinculos.en(leido, 10));
        assertNull(Vinculos.en(leido, 2));
        assertNull(Vinculos.en(leido, 30));
        assertEquals(Vinculos.COLOR, StyleConstants.getForeground(leido.getCharacterElement(10).getAttributes()));
    }

    @Test
    void conservaTachadoSubindiceYSuperindice() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "H2O x2 viejo", null);
        SimpleAttributeSet sub = new SimpleAttributeSet();
        StyleConstants.setSubscript(sub, true);
        doc.setCharacterAttributes(1, 1, sub, false);
        SimpleAttributeSet sup = new SimpleAttributeSet();
        StyleConstants.setSuperscript(sup, true);
        doc.setCharacterAttributes(5, 1, sup, false);
        SimpleAttributeSet tachado = new SimpleAttributeSet();
        StyleConstants.setStrikeThrough(tachado, true);
        doc.setCharacterAttributes(7, 5, tachado, false);

        StyledDocument leido = guardarYAbrir(doc, "letra.docx");

        assertTrue(StyleConstants.isSubscript(leido.getCharacterElement(1).getAttributes()));
        assertFalse(StyleConstants.isSubscript(leido.getCharacterElement(0).getAttributes()));
        assertTrue(StyleConstants.isSuperscript(leido.getCharacterElement(5).getAttributes()));
        assertTrue(StyleConstants.isStrikeThrough(leido.getCharacterElement(8).getAttributes()));
    }

    @Test
    void conservaLaTablaDeContenido() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Intro\nTexto\nDetalle", null);
        Estilo.TITULO_1.aplicar(doc, 0, 0);
        Estilo.TITULO_2.aplicar(doc, 12, 12);
        TablaDeContenido.actualizar(doc, 0, pos -> 1, 600f);

        StyledDocument leido = guardarYAbrir(doc, "indice.docx");

        assertTrue(texto(leido).startsWith("Tabla de contenido\nIntro\t1\nDetalle\t1\nIntro\n"), texto(leido));
        assertEquals(0, TablaDeContenido.nivel(leido.getParagraphElement(0).getAttributes()));
        assertEquals(2, TablaDeContenido.nivel(leido.getParagraphElement(texto(leido).indexOf("Detalle")).getAttributes()));
        assertEquals(2, TablaDeContenido.titulos(leido).size(), "las entradas no cuentan como títulos");
    }

    @Test
    void conservaElTamanioDeLasImagenesSinPerderResolucion() throws Exception {
        BufferedImage grande = new BufferedImage(800, 400, BufferedImage.TYPE_INT_RGB);
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, " ", Imagenes.comoAtributos(new Imagenes.Escalada(grande, 200, 100)));

        StyledDocument leido = guardarYAbrir(doc, "imagen.docx");

        Icon icono = StyleConstants.getIcon(leido.getCharacterElement(0).getAttributes());
        assertEquals(200, icono.getIconWidth());
        assertEquals(100, icono.getIconHeight());
        assertEquals(800, Imagenes.original(icono).getWidth(), "se guarda la imagen original");
    }

    @Test
    void vinculoConColorPropioLoConserva() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "enlace", null);
        Vinculos.aplicar(doc, 0, 6, "https://example.com");
        SimpleAttributeSet rojo = new SimpleAttributeSet();
        StyleConstants.setForeground(rojo, Color.RED);
        doc.setCharacterAttributes(0, 6, rojo, false);
        AttributeSet leido = guardarYAbrir(doc, "rojo.docx").getCharacterElement(1).getAttributes();
        assertEquals(Color.RED, StyleConstants.getForeground(leido));
        assertEquals("https://example.com", Vinculos.direccion(leido));
    }
}
