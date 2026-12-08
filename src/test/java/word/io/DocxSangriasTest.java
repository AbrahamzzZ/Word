package word.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.TabSet;
import javax.swing.text.TabStop;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;

/** Las sangrías y tabulaciones que se cambian con la regla, en .docx. */
class DocxSangriasTest {

    private static byte[] escribir(StyledDocument doc) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        FormatoDocx.escribir(doc, salida);
        return salida.toByteArray();
    }

    private static DefaultStyledDocument documento() throws Exception {
        DefaultStyledDocument doc = new DefaultStyledDocument();
        doc.insertString(0, "Sangría de primera línea\nFrancesa\nCon tabulaciones\tuno\tdos", null);
        SimpleAttributeSet primera = new SimpleAttributeSet();
        StyleConstants.setFirstLineIndent(primera, 36);
        StyleConstants.setRightIndent(primera, 18);
        doc.setParagraphAttributes(0, 1, primera, false);

        SimpleAttributeSet francesa = new SimpleAttributeSet();
        StyleConstants.setLeftIndent(francesa, 36);
        StyleConstants.setFirstLineIndent(francesa, -18);
        doc.setParagraphAttributes(26, 1, francesa, false);

        SimpleAttributeSet tabs = new SimpleAttributeSet();
        StyleConstants.setLeftIndent(tabs, 10);
        StyleConstants.setTabSet(tabs, new TabSet(new TabStop[] {
                new TabStop(100, TabStop.ALIGN_LEFT, TabStop.LEAD_NONE),
                new TabStop(250, TabStop.ALIGN_RIGHT, TabStop.LEAD_DOTS)}));
        doc.setParagraphAttributes(36, 1, tabs, false);
        return doc;
    }

    @Test
    void lasSangriasYTabulacionesSeConservan() throws Exception {
        StyledDocument leido = FormatoDocx.leer(new ByteArrayInputStream(escribir(documento())));
        AttributeSet primera = leido.getParagraphElement(0).getAttributes();
        assertEquals(36f, StyleConstants.getFirstLineIndent(primera), 0.1f);
        assertEquals(18f, StyleConstants.getRightIndent(primera), 0.1f);
        assertNull(StyleConstants.getTabSet(primera));

        AttributeSet francesa = leido.getParagraphElement(26).getAttributes();
        assertEquals(36f, StyleConstants.getLeftIndent(francesa), 0.1f);
        assertEquals(-18f, StyleConstants.getFirstLineIndent(francesa), 0.1f);

        TabSet tabs = StyleConstants.getTabSet(leido.getParagraphElement(36).getAttributes());
        assertEquals(2, tabs.getTabCount());
        assertEquals(100f, tabs.getTab(0).getPosition(), 0.1f);
        assertEquals(TabStop.ALIGN_RIGHT, tabs.getTab(1).getAlignment());
        assertEquals(TabStop.LEAD_DOTS, tabs.getTab(1).getLeader());
    }

    /** En Word las tabulaciones se miden desde el margen; en Swing, desde la sangría. */
    @Test
    void enWordLasTabulacionesSeMidenDesdeElMargen() throws Exception {
        try (XWPFDocument docx = new XWPFDocument(new ByteArrayInputStream(escribir(documento())))) {
            XWPFParagraph conTabs = docx.getParagraphs().get(2);
            Object pos = conTabs.getCTP().getPPr().getTabs().getTabArray(0).getPos();
            assertEquals(110 * 20, ((Number) pos).intValue());
            assertEquals(18 * 20, docx.getParagraphs().get(1).getIndentationHanging());
        }
    }
}
