package word;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.StringTokenizer;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.applet.AudioClip;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import static javax.swing.WindowConstants.DISPOSE_ON_CLOSE;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Document;
//import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.rtf.RTFEditorKit;
//import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
/**
 *
 * @author Abraham Farfan
 */
public class menu extends JMenuBar{
    private JPanel contentPane;
    private JMenuBar menuBar;
    private JMenu archivo,edicion,fuente,word,musica,ayuda;
    private JMenuItem nuevo,limpiar,abrir,guardar,sobreescribir,buscar,reemplazar,minuscula,mayuscula,mayusculaCadaPalabra,generarWord,exportarWord,reproducir,acercaDe;
    private File archivoActual;
    private JScrollPane barras;
    private panelTexto txtpanel;
    private VtnContenedora vtn;
    /**
     * Metodo de la clase menu
     * @param ventana
     * @param vtn 
     */
    public menu(panelTexto ventana, VtnContenedora vtn){
        this.txtpanel = ventana;
        this.vtn = vtn;
        initComponents(ventana);
   }
    /**
     * Metodo que crea el menu
     * @param ventana 
     */
    private void initComponents(panelTexto ventana){
        setLayout(new BorderLayout());
        contentPane = new JPanel();
        menuBar = new JMenuBar();
        menuBar.setBackground(Color.WHITE);
        
        archivo = new JMenu("Archivo");
        archivo.setForeground(Color.BLACK);
        menuBar.add(archivo);
        contentPane.add(menuBar);

        nuevo = new JMenuItem("Nuevo",new ImageIcon(getClass().getResource("NuevaHoja.png")));
        nuevo.setBackground(Color.WHITE); // Cambia el fondo a negro
        nuevo.setForeground(Color.BLACK); // Cambia el color de letra a blanco
        nuevo.setToolTipText("Permite mostra una nueva hoja");
        archivo.add(nuevo);
        archivo.addSeparator();

        limpiar = new JMenuItem("Limpiar",new ImageIcon(getClass().getResource("limpiarHoja.png")));
        limpiar.setBackground(Color.WHITE);
        limpiar.setForeground(Color.BLACK);
        limpiar.setToolTipText("Borra el contenido del JTextPane");
        archivo.add(limpiar);
        archivo.addSeparator();
        
        abrir = new JMenuItem("Abrir",new ImageIcon(getClass().getResource("abrirArchivo.png")));
        abrir.setBackground(Color.WHITE); // Cambia el fondo a negro
        abrir.setForeground(Color.BLACK); // Cambia el color de letra a blanco
        abrir.setToolTipText("Permite abrir un archivo mediante en JFileChooser");
        archivo.add(abrir);
        archivo.addSeparator();

        guardar = new JMenuItem("Guardar",new ImageIcon(getClass().getResource("guardarArchivo.png")));
        guardar.setBackground(Color.WHITE); // Cambia el fondo a negro
        guardar.setForeground(Color.BLACK); // Cambia el color de letra a blanco
        guardar.setToolTipText("Permite guardar un archivo");
        archivo.add(guardar);
        archivo.addSeparator();

        sobreescribir = new JMenuItem("Sobreescribir",new ImageIcon(getClass().getResource("sobreescrituraArchivo.png")));
        sobreescribir.setBackground(Color.WHITE); // Cambia el fondo a negro
        sobreescribir.setForeground(Color.BLACK); // Cambia el color de letra a blanco
        sobreescribir.setToolTipText("Permite sobreescribir el nombre del archivo");
        archivo.add(sobreescribir);
        
        edicion = new JMenu("Edicion");
        edicion.setForeground(Color.BLACK);
        menuBar.add(edicion);
        
        buscar = new JMenuItem("Buscar", new ImageIcon(getClass().getResource("buscarPalabra.png")));
        buscar.setBackground(Color.WHITE);
        buscar.setForeground(Color.BLACK);
        buscar.setToolTipText("Permite buscar una palabra en el JTextPane");
        edicion.add(buscar);
        edicion.addSeparator();
        
        reemplazar = new JMenuItem("Reemplazar", new ImageIcon(getClass().getResource("reemplazarPalabra.png")));
        reemplazar.setBackground(Color.WHITE);
        reemplazar.setForeground(Color.BLACK);
        reemplazar.setToolTipText("Permite reemplazar una palabra por otra");
        edicion.add(reemplazar);
        
        fuente = new JMenu("Fuente");
        fuente.setForeground(Color.BLACK);
        menuBar.add(fuente);
        
        minuscula = new JMenuItem("Miniscula", new ImageIcon(getClass().getResource("minusculas.png")));
        minuscula.setBackground(Color.WHITE);
        minuscula.setForeground(Color.BLACK);
        minuscula.setToolTipText("Pone el texto en minuscula");
        fuente.add(minuscula);
        fuente.addSeparator();
        
        mayuscula = new JMenuItem("Mayuscula", new ImageIcon (getClass().getResource("mayusculas.png")));
        mayuscula.setBackground(Color.WHITE);
        mayuscula.setForeground(Color.BLACK);
        mayuscula.setToolTipText("Pone el texto en MAYUSCULA");
        fuente.add(mayuscula);
        fuente.addSeparator();
        
        mayusculaCadaPalabra = new JMenuItem("Mayuscula en cada palabra", new ImageIcon(getClass().getResource("mayusculaPrimeraLetra.png")));
        mayusculaCadaPalabra.setBackground(Color.WHITE);
        mayusculaCadaPalabra.setForeground(Color.BLACK);
        mayusculaCadaPalabra.setToolTipText("Pone el texto en MAYUSCULA en Cada Palabra");
        fuente.add(mayusculaCadaPalabra);
        
        word  = new JMenu("Word");
        word.setForeground(Color.BLACK);
        menuBar.add(word);
        
        generarWord = new JMenuItem("Generar word", new ImageIcon(getClass().getResource("importar.png")));
        generarWord.setForeground(Color.BLACK);
        generarWord.setBackground(Color.WHITE);
        generarWord.setToolTipText("Genera un word apartir de lo que esta escrito en el JTextPane");
        word.add(generarWord);
        word.addSeparator();
        
        exportarWord = new JMenuItem("Exportar word", new ImageIcon(getClass().getResource("exportar.png")));
        exportarWord.setForeground(Color.BLACK);
        exportarWord.setBackground(Color.WHITE);
        exportarWord.setToolTipText("Genera un word apartir de lo que esta escrito en el JTextPane");
        word.add(exportarWord);
        
        musica = new JMenu("Musica");
        musica.setForeground(Color.BLACK);
        menuBar.add(musica);
        
        reproducir = new JMenuItem("Reproducir");
        reproducir.setForeground(Color.BLACK);
        reproducir.setBackground(Color.WHITE);
        reproducir.setToolTipText("Mientras escribes en el programa puedes escuchar musica :)");
        musica.add(reproducir);
        
        ayuda = new JMenu("Ayuda");
        ayuda.setForeground(Color.BLACK);
        menuBar.add(ayuda);

        
        acercaDe = new JMenuItem("Acerca de...",new ImageIcon(getClass().getResource("informacionPrograma.png")));
        acercaDe.setBackground(Color.WHITE); // Cambia el fondo a negro
        acercaDe.setForeground(Color.BLACK); // Cambia el color de letra a blanco
        acercaDe.setToolTipText("Permite dar una informacion del programa");
        ayuda.add(acercaDe);
        
        nuevo.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                nuevaVentana();
            }
        });
        
        limpiar.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
               ventana.getPanelTexto().setText("");
            }
        });
        
        abrir.addActionListener(new ActionListener(){
            @Override
            public void actionPerformed(ActionEvent e) {
                JFileChooser choose = new JFileChooser();
                choose.setDialogTitle("Seleccionar archivo de texto");
                int opcion = choose.showOpenDialog(ventana);
                if(opcion == JFileChooser.APPROVE_OPTION) {
                    File archivo = choose.getSelectedFile();
                    try {
                        FileInputStream fis = new FileInputStream(archivo);
                        RTFEditorKit rtfKit  =new RTFEditorKit();
                        StyledDocument doc = (StyledDocument) rtfKit.createDefaultDocument();
                        rtfKit.read(fis, doc, 0);
                        ventana.getPanelTexto().setStyledDocument(doc);
                        fis.close();
                        archivoActual= archivo;
                        JOptionPane.showMessageDialog(ventana, "Archivo abierto con éxito.");
                    }catch(IOException | BadLocationException ex) {
                        ex.printStackTrace();
                        JOptionPane.showMessageDialog(ventana, "Error al abrir el archivo.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
	});
        
        guardar.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                 // Añadimos el código para guardar el archivo
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("Guardar como");
                int seleccion = fileChooser.showSaveDialog(menu.this);
                if (seleccion == JFileChooser.APPROVE_OPTION) {
                    // Si seleccionamos un archivo, intentamos guardarlo
                    File file = fileChooser.getSelectedFile();
                    try {
                        FileWriter writer = new FileWriter(file);
                        writer.write(txtpanel.getPanelTexto().getText());
                        writer.close();
                        // Actualizamos el estado del archivo guardado
                        vtn.setArchivoGuardado(true); // Asignamos true a la variable
                        // Mostramos un mensaje de confirmación
                        JOptionPane.showMessageDialog(menu.this, "El archivo se ha guardado correctamente.", "Información", JOptionPane.INFORMATION_MESSAGE);
                    } catch (IOException ex) {
                        ex.printStackTrace();
                        // Mostramos un mensaje de error
                        JOptionPane.showMessageDialog(menu.this, "No se ha podido guardar el archivo.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
                /*if(archivoActual == null) {
                    JFileChooser chooser = new JFileChooser();
                    int opcion = chooser.showSaveDialog(ventana);
                    if(opcion == JFileChooser.APPROVE_OPTION) {
                            archivoActual = chooser.getSelectedFile();
                    }else {
                            return;
                    }
             }try {
                     StyledDocument doc = ventana.getPanelTexto().getStyledDocument();
                     RTFEditorKit kit = new RTFEditorKit();
                     FileOutputStream fos = new FileOutputStream(archivoActual);
                     kit.write(fos, doc, doc.getStartPosition().getOffset(), doc.getLength());
                     fos.close();
                     JOptionPane.showMessageDialog(ventana, "Archivo guardado con éxito.");
             }catch(IOException | BadLocationException ex) {
                     ex.printStackTrace();
                     JOptionPane.showMessageDialog(ventana, "Error al guardar el archivo.", "Error", JOptionPane.ERROR_MESSAGE);
             }*/
            }
	});
        
        sobreescribir.addActionListener(new ActionListener(){
            @Override
            public void actionPerformed(ActionEvent e){
                JFileChooser chooser = new JFileChooser();
                int option = chooser.showOpenDialog(null);
                if (option == JFileChooser.APPROVE_OPTION) {
                    File selectedFile = chooser.getSelectedFile();
                    String newName = JOptionPane.showInputDialog(null, "Ingrese el nuevo nombre:", selectedFile.getName());
                    if (newName != null && !newName.trim().isEmpty()) {
                        String parentDirectory = selectedFile.getParent();
                        File renamedFile = new File(parentDirectory, newName);
                        // Renombra el archivo
                        if (selectedFile.renameTo(renamedFile)) {
                            JOptionPane.showMessageDialog(ventana, "Archivo renombrado con éxito");
                        } else {
                            JOptionPane.showMessageDialog(ventana, "Error al renombrar el archivo");
                        }
                    } else {
                        JOptionPane.showMessageDialog(ventana, "Nombre no válido");
                    }
                }
            }
        });
        
        buscar.addActionListener(new ActionListener(){
            @Override
            public void actionPerformed(ActionEvent e){                
                buscarPalabra();
            }            
        });
        
        reemplazar.addActionListener(new ActionListener(){
            @Override
            public void actionPerformed(ActionEvent e){
                String buscarPalabra = JOptionPane.showInputDialog(vtn, "Ingrese la palabra o letra a buscar");
                if (buscarPalabra != null && !buscarPalabra.isEmpty()) {
                    String reemplazarPalabra = JOptionPane.showInputDialog(vtn, "Ingrese la palabra o letra para reemplazarla por " + buscarPalabra);
                    if (reemplazarPalabra != null) {
                        String contenido = txtpanel.getPanelTexto().getText();
                        String contenidoReemplazado = contenido.replace(buscarPalabra, reemplazarPalabra);
                        if (!contenidoReemplazado.equals(contenido)) {
                            txtpanel.getPanelTexto().setText(contenidoReemplazado);
                        } else {
                            JOptionPane.showMessageDialog(vtn, "No se puede reemplazar porque no se encontró la palabra en el JTextPane.", "Palabra no encontrada", JOptionPane.WARNING_MESSAGE);
                        }
                    }
                }
            }
        });
        
        minuscula.addActionListener(new ActionListener (){
            @Override
            public void actionPerformed(ActionEvent e){
                String text = txtpanel.getPanelTexto().getText();
                txtpanel.getPanelTexto().setText(text.toLowerCase());  
            }
        });
        
        mayuscula.addActionListener(new ActionListener (){
            @Override
            public void actionPerformed(ActionEvent e){
                String text = txtpanel.getPanelTexto().getText();
                txtpanel.getPanelTexto().setText(text.toUpperCase()); 
            }
        });
        
        mayusculaCadaPalabra.addActionListener(new ActionListener (){
            @Override
            public void actionPerformed(ActionEvent e){               
                JTextPane textPane = txtpanel.getPanelTexto();
                StyledDocument doc = textPane.getStyledDocument();
                String text = textPane.getText();
                StringTokenizer tokenizer = new StringTokenizer(text);
                StringBuilder result = new StringBuilder();
                int startPosition = 0;

                while (tokenizer.hasMoreTokens()) {
                    String word = tokenizer.nextToken();
                    if (word.length() > 0) {
                        int wordStart = startPosition;
                        int wordEnd = wordStart + word.length();
                        AttributeSet wordAttributes = doc.getCharacterElement(wordStart).getAttributes();
                        boolean isBold = StyleConstants.isBold(wordAttributes);
                        boolean isItalic = StyleConstants.isItalic(wordAttributes);
                        Color textColor = StyleConstants.getForeground(wordAttributes);

                        result.append(Character.toUpperCase(word.charAt(0)));
                        result.append(word.substring(1).toLowerCase());

                        // Recreate the attribute set and apply styles to the specific word
                        SimpleAttributeSet style = new SimpleAttributeSet();
                        StyleConstants.setBold(style, isBold);
                        StyleConstants.setItalic(style, isItalic);
                        StyleConstants.setForeground(style, textColor);

                        try {
                            doc.setCharacterAttributes(wordStart, word.length(), style, false);
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                    }
                    if (tokenizer.hasMoreTokens()) {
                        result.append(" ");
                        startPosition += word.length() + 1;
                    }
                }
                textPane.setText(result.toString());
            }
        });
               
        generarWord.addActionListener(new ActionListener(){
            public void actionPerformed(ActionEvent e){
                generarWord();                
            }
        });
        
        exportarWord.addActionListener(new ActionListener(){
            public void actionPerformed(ActionEvent e){
                JFileChooser fileChooser = new JFileChooser();
                int opcion = fileChooser.showOpenDialog(menu.this);
                if (opcion == JFileChooser.APPROVE_OPTION) {
                    File selectedFile = fileChooser.getSelectedFile();
                    try {
                        FileInputStream fis = new FileInputStream(selectedFile);
                        XWPFDocument document = new XWPFDocument(fis);
                        StringBuilder content = new StringBuilder();
                        for (XWPFParagraph paragraph : document.getParagraphs()) {
                            content.append(paragraph.getText()).append("\n");
                        }
                        txtpanel.getPanelTexto().setText(content.toString());
                        fis.close();
                        JOptionPane.showMessageDialog(menu.this, "El contenido del archivo Word fue cargado exitosamente en el JTextPane.", "Información", JOptionPane.INFORMATION_MESSAGE);
                    } catch (IOException ex) {
                        ex.printStackTrace();
                        JOptionPane.showMessageDialog(menu.this, "Error al cargar el contenido del archivo Word.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        });
        
        reproducir.addActionListener(new ActionListener(){
            public void actionPerformed(ActionEvent e){
                AudioClip Sound;
                Sound = java.applet.Applet.newAudioClip(getClass().getResource("/word/LaQuemona.wav"));
                Sound.play();
            }
        });
        
        acercaDe.addActionListener(new ActionListener(){
            public void actionPerformed(ActionEvent e){    
                String[]options={"Informacion del programa","Mostrar autores","Salir"};
                int opciones = JOptionPane.showOptionDialog(null,"Desea ver la informacion de los autores?","Informacion sobre los autores",JOptionPane.YES_NO_CANCEL_OPTION,JOptionPane.QUESTION_MESSAGE,null,options,options[0]);
                if(opciones==0){
                    mostrarInformacionDelPrograma();
                }else
                    if(opciones==1){
                       mostrarAutores();
                }
            }           
        });      
    }    
    /**
     * Metodo que busca la palabra en el JTextPane
     */
    public void buscarPalabra(){
        eliminarResaltado();
        String palabra = JOptionPane.showInputDialog(menu.this, "Ingresa la palabra o letra a buscar", "Buscar", JOptionPane.QUESTION_MESSAGE);
        if (palabra != null && !palabra.isEmpty()) {
            try {
                Document doc = txtpanel.getPanelTexto().getDocument();
                String texto = doc.getText(0, doc.getLength());
                int contador = 0;
                int indice =texto.indexOf(palabra);
                while (indice != -1) {
                    contador++;
                    resaltarPalabra(indice, palabra.length());
                    indice = texto.indexOf(palabra, indice + palabra.length());
                }
                if (contador > 0) {
                    JOptionPane pane = new JOptionPane("La palabra o letra '" + palabra + "' aparece " + contador + " veces.",  JOptionPane.INFORMATION_MESSAGE, JOptionPane.DEFAULT_OPTION);                           
                    JDialog dialog = pane.createDialog(menu.this, "Resultados de la búsqueda");
                    dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
                    pane.addPropertyChangeListener(new PropertyChangeListener() {
                        @Override
                        public void propertyChange(PropertyChangeEvent e) {
                            String prop = e.getPropertyName();
                            if (dialog.isVisible() && (e.getSource() == pane) && (prop.equals(JOptionPane.VALUE_PROPERTY))) {
                                int value = ((Integer)pane.getValue()).intValue();
                                if (value == JOptionPane.CLOSED_OPTION || value == JOptionPane.OK_OPTION) {
                                    dialog.dispose();
                                }
                            }
                        }
                    });
                    dialog.setVisible(true);  
                } else {
                    JOptionPane.showMessageDialog(menu.this, "La palabra o letra '" + palabra + "' no se ha encontrado.", "Información", JOptionPane.INFORMATION_MESSAGE);                           
                }
            } catch (BadLocationException ex) {
                ex.printStackTrace();               
            }
            eliminarResaltado();
        }    
    }
    /**
     * Metodo que crea una nueva ventana
     */
    public void nuevaVentana(){
        txtpanel = new panelTexto();
        JFrame ventana = new JFrame();
        ventana.setTitle("Word");
        ventana.setSize(1200,700);
        ventana.setLocationRelativeTo(null);
        ventana.setDefaultCloseOperation(DISPOSE_ON_CLOSE);        
        ventana.addWindowListener(new WindowAdapter(){
            public void windowClosing(WindowEvent e){    
                VtnContenedora hoja = new VtnContenedora();
                hoja.salida();         
            }
        });    
        contentPane = new JPanel(new BorderLayout());
        ventana.setContentPane(contentPane);    
        barras = new JScrollPane();
        contentPane.add(barras, BorderLayout.CENTER);
        barras.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        barras.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
        barras.setViewportView(txtpanel.getPanelTexto());       
        barras.setBorder(BorderFactory.createEmptyBorder(60,60,0,60)); 
        contentPane.add(new menu(txtpanel,vtn).getMenuBar(),BorderLayout.NORTH);
	contentPane.add(new barraTarea(txtpanel).getBarraTarea(),BorderLayout.SOUTH);
        ventana.setVisible(true);
    }
    /**
     * Metodo que resalta de color rojo la palabra buscada
     * @param inicio
     * @param longitud 
     */
    public void resaltarPalabra(int inicio, int longitud) {
        try {
            DefaultHighlighter highlighter = (DefaultHighlighter) txtpanel.getPanelTexto().getHighlighter();
            highlighter.setDrawsLayeredHighlights(false);
            highlighter.addHighlight(inicio, inicio + longitud, new DefaultHighlighter.DefaultHighlightPainter(Color.RED));
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }   
    /**
     * Metodo que eliminar el resaltado despues de buscar la palabra
     */
    public void eliminarResaltado(){
        Highlighter highlighter = txtpanel.getPanelTexto().getHighlighter();
        Highlighter.Highlight[] highlights = highlighter.getHighlights();
        for (Highlighter.Highlight h : highlights) {
            highlighter.removeHighlight(h);
        }
    }
    /**
     * Metodo que genera un word
     */
    private void generarWord() {
        XWPFDocument document = new XWPFDocument();
        XWPFParagraph paragraph = document.createParagraph();
        XWPFRun run = paragraph.createRun();
        run.setText(txtpanel.getPanelTexto().getText());
        try {
            FileOutputStream outputStream = new FileOutputStream("Archivo-Word.docx");
            document.write(outputStream);
            outputStream.close();
            JOptionPane.showMessageDialog(null, "Se ha generado un arhivo word", "Informacion", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Se produjo un error al generar el archivo de Word.", "Error", JOptionPane.ERROR_MESSAGE);
        }  
    }
    /**
     * Metodo que muestra la informacion del programa 
     */
    public void mostrarInformacionDelPrograma(){
        JOptionPane.showMessageDialog(null,"Este programa fue creado con la finalidad de poner en practicar todo lo que hemos visto durante este segundo parcial. \nEstructura de datos lineales \n -Lista \n -Pila \n -Cola \nEstructura de datos no lineales \n -Arbol \n -Grafos \nEl metodo calendario final(); utiliza una lista doblemente enlazada para representar los meses y los días. Esta estructura de datos ayuda a mantener un flujo más \ncoherente en la organización del calendario. Cada nodo de mes contiene un nodo de día que representa los días del mes. \nTambien usa la estructura Pila en el metodo mayo3() para manejar la edición y guardado de las celdas. ","Informacion sobre el programa",JOptionPane.INFORMATION_MESSAGE);
    }
    /**
     * Metodo que muestra la informacion de los autores
     */
    public void mostrarAutores(){
        JOptionPane.showMessageDialog(null,"Creado por: Abraham Andres Farfan Sanchez\n Curso: Software 3-2\n Materia: Estructura de datos\n\n Creado por: Jordan Alexis Contreras Suarez\n Curso: Software 3-2\n Materia: Estructura de datos", "Informacion sobre los autores", JOptionPane.INFORMATION_MESSAGE);
    }
    public JMenuItem getNuevo() {
        return nuevo;
    }
    public void setNuevo(JMenuItem nuevo) {
        this.nuevo = nuevo;
    }
    public JMenuItem getAbrir() {
        return abrir;
    }
    public void setAbrir(JMenuItem abrir) {
        this.abrir = abrir;
    }
    public JMenuItem getSobreescribir() {
        return sobreescribir;
    }
    public void setSobreescribir(JMenuItem sobreescribir) {
        this.sobreescribir = sobreescribir;
    }
    public JMenuBar getMenuBar() {
        return menuBar;
    }
    public void setMenuBar(JMenuBar menuBar) {
        this.menuBar = menuBar;
    }
    public JMenuItem getAcercaDe() {
        return acercaDe;
    }
    public void setAcercaDe(JMenuItem acercaDe) {
        this.acercaDe = acercaDe;
    }
    public JMenu getAyuda() {
        return ayuda;
    }
    public void setAyuda(JMenu ayuda) {
        this.ayuda = ayuda;
    }	

}
