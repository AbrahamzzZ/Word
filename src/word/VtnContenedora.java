package word;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import static javax.swing.WindowConstants.EXIT_ON_CLOSE;

/**
 *
 * @author Abraham Farfan
 */
public class VtnContenedora extends JFrame{
    private JLabel splashLabel,statusLabel;
    private JPanel contentPane;
    private JScrollPane barras;
    private panelTexto txtpanel;
    private boolean archivoGuardado;
    /**
     * Constructor de la clase VtnContenedora
     */
    public VtnContenedora(){
        super("Word");
        iconoImagen();
        showSplashScreen();
        initComponents(); 
    }
    /**
     * Metodo que une el JMenuBar y el JTextArea
     */
    public void initComponents(){
        txtpanel = new panelTexto();
        setSize(1200,700);
        setLocationRelativeTo(null);
        contentPane = new JPanel(new BorderLayout());
        setContentPane(contentPane);        
        barras = new JScrollPane();
        contentPane.add(barras, BorderLayout.CENTER);
        barras.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        //barras.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
        barras.setViewportView(txtpanel.getPanelTexto());       
        barras.setBorder(BorderFactory.createEmptyBorder(100,100,30,100)); 
        contentPane.add(new menu(txtpanel,this).getMenuBar(),BorderLayout.NORTH);
	contentPane.add(new barraTarea(txtpanel).getBarraTarea(),BorderLayout.SOUTH);        
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE); // Desactivamos el comportamiento por defecto del botón de cerrar
    	addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                salida();
            }
        });
    }
    /**
     * Metodo que presenta el logo del proyecto
     */
    public void showSplashScreen(){
        splashLabel = new JLabel(new ImageIcon(getClass().getResource("Word.png")));
        statusLabel = new JLabel("Cargando.....");
        statusLabel.setFont(new Font("Arial", Font.PLAIN, 25));
        statusLabel.setForeground(Color.BLACK);
        contentPane = new JPanel(new BorderLayout());
        contentPane.add(splashLabel, BorderLayout.CENTER);
        contentPane.add(statusLabel, BorderLayout.SOUTH);       
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().add(contentPane);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        try {
            Thread.sleep(2000);//Tiene una duracion de 2 segundos
        } catch (InterruptedException e) {
                e.printStackTrace();
        }
        getContentPane().remove(contentPane);
        setVisible(false);  
        setVisible(true);      
    }
    /**
     * Metodo que contiene la imagen
     */
    public void iconoImagen(){
        setIconImage(new ImageIcon(getClass().getResource("Word.png")).getImage());
    }
    
    // Añadimos un método para obtener el valor de la variable archivoGuardado
    public boolean getArchivoGuardado() {
        return archivoGuardado;
    }

    // Añadimos un método para asignar el valor de la variable archivoGuardado
    public void setArchivoGuardado(boolean valor) {
        archivoGuardado = valor;
    }
    /**
     * Metodo que muestra un mensaje dependiendo si guardo el arhivo antes de salir
     */
    public void salida(){
       // Comprobamos si el archivo ha sido guardado o no
        if (!getArchivoGuardado()) { // Usamos el método getArchivoGuardado() para obtener el valor de la variable
            // Mostramos un JOptionPane para preguntar si queremos salir o no sin guardar el archivo
            int opcion = JOptionPane.showConfirmDialog(VtnContenedora.this, "¿Estás seguro de que quieres salir sin guardar el archivo?", "Confirmar salida", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (opcion == JOptionPane.YES_OPTION) {
                // Si elegimos la opción de sí, cerramos la ventana
                dispose();
            } else {
                // Si elegimos la opción de no, mostramos un JFileChooser para guardar el archivo
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("Guardar como");
                int seleccion = fileChooser.showSaveDialog(VtnContenedora.this);
                if (seleccion == JFileChooser.APPROVE_OPTION) {
                    // Si seleccionamos un archivo, intentamos guardarlo
                    File file = fileChooser.getSelectedFile();
                    try {
                        FileWriter writer = new FileWriter(file);
                        writer.write(txtpanel.getPanelTexto().getText());
                        writer.close();
                        // Actualizamos el estado del archivo guardado
                        setArchivoGuardado(true); // Asignamos true a la variable
                        // Mostramos un mensaje de confirmación
                        JOptionPane.showMessageDialog(VtnContenedora.this, "El archivo se ha guardado correctamente y gracias por usar el programa :)", "Información", JOptionPane.INFORMATION_MESSAGE);
                        // Cerramos la ventana
                        dispose();
                    } catch (IOException ex) {
                        ex.printStackTrace();
                        // Mostramos un mensaje de error
                        JOptionPane.showMessageDialog(VtnContenedora.this, "No se ha podido guardar el archivo.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }   
        }else {
            // Si el archivo ya ha sido guardado, mostramos un JOptionPane para preguntar si queremos salir o no del programa
            int opcion = JOptionPane.showConfirmDialog(VtnContenedora.this, "¿Estás seguro de que quieres salir?", "Confirmar salida", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (opcion == JOptionPane.YES_OPTION) {
                JOptionPane.showMessageDialog(null,"Gracias por usar el programa que tenga un buen dia :)","Cierre del programa", JOptionPane.INFORMATION_MESSAGE);                  
                // Si elegimos la opción de sí, cerramos la ventana
                dispose();
            }
        }                     
    }
}
