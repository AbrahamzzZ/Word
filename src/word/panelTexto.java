package word;

import java.awt.Color;
import javax.swing.JTextPane;
/**
 *
 * @author Abraham Farfan
 */
public class panelTexto extends JTextPane {
    private JTextPane panelTexto;
    /**
     * Constructor de la clase panelTexto.
     */
    public panelTexto() {
        initComponents();
    }
    /**
     * Metodo que crea el JTextArea
     */
    public void initComponents() {
        panelTexto = new JTextPane();
        panelTexto.setBounds(160,160,0,160);   
        panelTexto.setBackground(Color.WHITE);
    }

    public JTextPane getPanelTexto() {
	return panelTexto;
    }
    public void setPanelTexto(JTextPane panelTexto) {
	this.panelTexto = panelTexto;
    }
}
