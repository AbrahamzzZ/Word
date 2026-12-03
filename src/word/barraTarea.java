package word;

import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.JToolBar;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
/**
 *
 * @author Abraham Farfan
 */
public class barraTarea extends JToolBar{
    private panelTexto pnlTexto;
    private JToolBar barraTarea;	
    private JButton btnNegrita,btnItalica,btnSubrayado,btnResalto;
    private JPanel pnlColor;
    private JComboBox<String> parrafoAlineacion;
    private boolean isHighlighted = false;
    private Highlighter.HighlightPainter redPainter = new DefaultHighlighter.DefaultHighlightPainter(Color.RED);
    /**
     * Metodo de la clase barraTarea
     * @param pnlTexto del JTextArea
     */
    public barraTarea(panelTexto pnlTexto){
        this.pnlTexto=pnlTexto;
        initComponents();
    }
    /**
     * Metodo de la creacion de la barra de tarea
     */
    public void initComponents(){
        barraTarea = new JToolBar();
        barraTarea.setBackground(Color.BLACK);
        
        btnNegrita = new JButton("Negrita", new ImageIcon(getClass().getResource("negrita.png")));
        btnNegrita.setBackground(Color.WHITE);
        barraTarea.add(btnNegrita);
        btnNegrita.setToolTipText("Resalta datos relevantes en el texto seguido con el fin de que se localice rápidamente la información.");
    
        btnItalica = new JButton("Italica", new ImageIcon(getClass().getResource("Italica.png")));
        btnItalica.setBackground(Color.WHITE);
        barraTarea.add(btnItalica);
        btnItalica.setToolTipText("Aplica el formato cursiva al texto.");
        
        btnSubrayado = new JButton("Subrayado", new ImageIcon(getClass().getResource("Subrayado.png")));
        btnSubrayado.setBackground(Color.WHITE);
        barraTarea.add(btnSubrayado);
        btnSubrayado.setToolTipText("Consiste en destacar mediantes trazos las ideas fundamentales presentes en el texto.");
        
        btnResalto = new JButton("Resalto de Texto", new ImageIcon(getClass().getResource("Resalto.png")));
        btnResalto.setBackground(Color.WHITE);
        barraTarea.add(btnResalto);
        btnResalto.setToolTipText("Aplica resalto de texto al texto seleccionado.");
        
        pnlColor = new JPanel(new GridLayout(1,11));
        Color[] colores = {Color.WHITE, Color.GREEN, Color.RED, Color.BLUE, Color.YELLOW, Color.BLACK, Color.PINK, Color.GRAY, Color.ORANGE, Color.MAGENTA, Color.CYAN};
        for(int i =0; i<colores.length;i++) {
            JButton btnColor = new JButton();
            final Color colorSelecionado = colores[i];
            btnColor.setBackground(colorSelecionado);
            String colorNombre = getColorName(colorSelecionado);
            btnColor.setToolTipText("Permite cambiar el tipo de color a "+colorNombre);
            pnlColor.add(btnColor);
            btnColor.addActionListener(new ActionListener(){
                public void actionPerformed(ActionEvent e) {
                    JTextPane textPane = pnlTexto.getPanelTexto();
                    StyledDocument doc = textPane.getStyledDocument();
                    int inicio = textPane.getSelectionStart();
                    int fin = textPane.getSelectionEnd();
                    Style style = doc.addStyle("colorSelecionado", null);
                    StyleConstants.setForeground(style, colorSelecionado);
                    doc.setCharacterAttributes(inicio, fin - inicio, style, false);		
                }
            });
        }
        barraTarea.add(pnlColor);    
        
        String[] fuente = {"Calibri", "Arial", "Verdana", "Consolas" ,"Century Gothic", "Times New Roman", "Tahoma","Georgia"};
        JComboBox<String> Fuentes = new JComboBox<String>(fuente);
        barraTarea.add(Fuentes);
        Fuentes.setToolTipText("Aumente o disminuye el tamaño del texto.");
        String[] tamanio = {"8","9","10","11","12","14","16","18","20","22","24","26","28","30","100"};
        JComboBox<String> tamanioLetra = new JComboBox<String>(tamanio);
        barraTarea.add(tamanioLetra);       
        tamanioLetra.setToolTipText("Cambia el tipo de letra del texto.");
                
        parrafoAlineacion = new JComboBox<>(new String[]{"Alineado a la izquierda", "Centrar", "Alineado a la derecha", "Justificar"});
        parrafoAlineacion.setToolTipText("Permite ajustar la alineacion del parrafo");
        parrafoAlineacion.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                String seleccion = (String) parrafoAlineacion.getSelectedItem();
                int alineacion = StyleConstants.ALIGN_LEFT; // Alineado a la izquierda por defecto
                if (seleccion.equals("Alineado a la derecha")) {
                    alineacion = StyleConstants.ALIGN_RIGHT;
                } else if (seleccion.equals("Centrar")) {
                    alineacion = StyleConstants.ALIGN_CENTER;
                } else if (seleccion.equals("Justificar")) {
                    alineacion = StyleConstants.ALIGN_JUSTIFIED;
                }
                cambiarAlineacionTexto(alineacion);
            }
        });
        barraTarea.add(parrafoAlineacion);

        btnNegrita.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                JTextPane textPane = pnlTexto.getPanelTexto();
                StyledDocument doc = textPane.getStyledDocument();
                int inicio = textPane.getSelectionStart();
                int fin = textPane.getSelectionEnd();
                if (inicio != fin) { // Solo aplicar negrita si hay texto seleccionado
                    boolean isBold = StyleConstants.isBold(doc.getCharacterElement(inicio).getAttributes());
                    SimpleAttributeSet style = new SimpleAttributeSet();
                    StyleConstants.setBold(style, !isBold);
                    doc.setCharacterAttributes(inicio, fin - inicio, style, false);
                }
            }
        });
        
        btnItalica.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                JTextPane textPane = pnlTexto.getPanelTexto();
                StyledDocument doc = textPane.getStyledDocument();
                int inicio = textPane.getSelectionStart();
                int fin = textPane.getSelectionEnd();
                if (inicio != fin) { // Solo aplicar itálica si hay texto seleccionado
                    boolean isItalic = StyleConstants.isItalic(doc.getCharacterElement(inicio).getAttributes());
                    SimpleAttributeSet style = new SimpleAttributeSet();
                    StyleConstants.setItalic(style, !isItalic);
                    doc.setCharacterAttributes(inicio, fin - inicio, style, false);
                }
            }
        });

        btnSubrayado.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                JTextPane textPane = pnlTexto.getPanelTexto();
                StyledDocument doc = textPane.getStyledDocument();
                int inicio = textPane.getSelectionStart();
                int fin = textPane.getSelectionEnd();
                if (inicio != fin) { // Solo aplicar subrayado si hay texto seleccionado
                    boolean isUnderline = StyleConstants.isUnderline(doc.getCharacterElement(inicio).getAttributes());
                    SimpleAttributeSet style = new SimpleAttributeSet();
                    StyleConstants.setUnderline(style, !isUnderline);
                    doc.setCharacterAttributes(inicio, fin - inicio, style, false);
                }
            }
        });
        
        btnResalto.addActionListener(new ActionListener(){
            public void actionPerformed(ActionEvent e){                
                    if (!isHighlighted) {
                    try {
                        int start = pnlTexto.getPanelTexto().getSelectionStart();
                        int end = pnlTexto.getPanelTexto().getSelectionEnd();
                        pnlTexto.getPanelTexto().getHighlighter().addHighlight(start, end, redPainter);
                        isHighlighted = true;
                    } catch (BadLocationException ex) {
                        ex.printStackTrace();
                    }
                } else {
                    Highlighter highlighter = pnlTexto.getPanelTexto().getHighlighter();
                    Highlighter.Highlight[] highlights = highlighter.getHighlights();
                    for (int i = 0; i < highlights.length; i++) {
                        if (highlights[i].getPainter() instanceof DefaultHighlighter.DefaultHighlightPainter) {
                            highlighter.removeHighlight(highlights[i]);
                        }
                    }
                    isHighlighted = false;
                }
            }
        });
        
        Fuentes.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                String fuenteSeleccionada = (String) Fuentes.getSelectedItem();
                Font nuevaFuente = new Font(fuenteSeleccionada, Font.PLAIN,0);
                JTextPane textPane = pnlTexto.getPanelTexto();
                StyledDocument doc = textPane.getStyledDocument();
                int inicio = textPane.getSelectionStart();
                int fin = textPane.getSelectionEnd();
                Style style  = doc.addStyle("fuentesSelecionada", null);
                StyleConstants.setFontFamily(style, fuenteSeleccionada);
                doc.setCharacterAttributes(inicio, fin - inicio, style, false);
            }
        });

        tamanioLetra.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                String tamanioSeleccionado = (String) tamanioLetra.getSelectedItem();
                Font nuevaFuente = new Font(pnlTexto.getPanelTexto().getFont().getFamily(), Font.PLAIN, Integer.parseInt(tamanioSeleccionado));
                JTextPane textPane = pnlTexto.getPanelTexto();
                StyledDocument doc = textPane.getStyledDocument();
                int inicio = textPane.getSelectionStart();
                int fin = textPane.getSelectionEnd();
                Style style = doc.addStyle("tamanioSelecionado", null);
                StyleConstants.setFontSize(style, Integer.parseInt(tamanioSeleccionado));
                doc.setCharacterAttributes(inicio, fin - inicio, style, false);
            }
        });
    }
    /**
     * Metodo que cambia la alieacion del texto en el JTextPane
     * @param alineacion 
     */
    private void cambiarAlineacionTexto(int alineacion) {
        JTextPane textPane = pnlTexto.getPanelTexto();
        StyledDocument doc = textPane.getStyledDocument();
        int inicio = textPane.getSelectionStart();
        int fin = textPane.getSelectionEnd();
        Style style = doc.addStyle("alineacionSeleccionada", null);
        StyleConstants.setAlignment(style, alineacion);
        doc.setParagraphAttributes(inicio, fin - inicio, style, false);
    }
    /**
     * Metodo que me da los nombres de los colores
     * @param color
     * @return 
     */
    private String getColorName(Color color) {
        if (color.equals(Color.WHITE)) return "Blanco";
        if (color.equals(Color.GREEN)) return "Verde";
        if (color.equals(Color.RED)) return "Rojo";
        if (color.equals(Color.BLUE)) return "Azul";
        if (color.equals(Color.YELLOW)) return "Amarillo";
        if (color.equals(Color.BLACK)) return "Negro";
        if (color.equals(Color.PINK)) return "Rosa";
        if (color.equals(Color.GRAY)) return "Gris";
        if (color.equals(Color.ORANGE)) return "Naranja";
        if (color.equals(Color.MAGENTA)) return "Magenta";
        if (color.equals(Color.CYAN)) return "Cyan";
        return "Desconocido";
    }
    
    public JToolBar getBarraTarea() {
	return barraTarea;
    }
    public void setBarraTarea(JToolBar barraTarea) {
	this.barraTarea = barraTarea;
    }
}