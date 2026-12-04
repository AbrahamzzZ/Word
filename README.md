# Word

Procesador de textos básico en Java Swing: formato de texto, buscar/reemplazar,
mayúsculas/minúsculas, listas, imágenes, zoom, impresión/PDF, archivos recientes y archivos `.rtf`, `.docx` y `.txt`
(también arrastrándolos a la ventana).

Además:

- **Páginas:** el documento se reparte en hojas tamaño carta, como en Word; una línea que no cabe pasa a la
  hoja siguiente. La barra de estado muestra "Página X de Y". Si la ventana es angosta, la hoja se achica
  entera, así que el documento tiene las mismas páginas en cualquier pantalla.
- **Pestañas:** cada documento se abre en su pestaña. *Archivo > Nuevo* (Ctrl+N) abre una hoja nueva y
  Ctrl+W (o clic con la rueda del mouse sobre la pestaña) la cierra.
- **Corrector ortográfico:** subraya en rojo las palabras mal escritas mientras se escribe. Con clic derecho
  sobre una de ellas aparecen sugerencias, *Omitir todo* y *Agregar al diccionario*. F7 lleva al siguiente
  error. Se activa o desactiva en el menú *Revisar*.
- **Autoguardado y recuperación:** cada minuto se guarda una copia de los documentos con cambios sin guardar.
  Si el programa se cierra mal (corte de luz, error), la próxima vez ofrece recuperarlos.
- **Modo oscuro:** en *Ver > Modo oscuro*. La hoja sigue siendo blanca, como en Word.

## Requisitos

- Java 17 o superior
- Maven (viene incluido en NetBeans, IntelliJ y la extensión Java de VS Code)

Dependencias (las descarga Maven): Apache POI para `.docx` y FlatLaf para el tema visual (y el modo oscuro).

## Compilar y ejecutar

```bash
mvn package                      # compila, ejecuta los tests y genera el JAR
java -jar target/word-1.0.0.jar  # ejecuta la aplicación
```

También se puede abrir la carpeta directamente en NetBeans/IntelliJ como proyecto Maven.

## Datos del usuario

En `%APPDATA%\WordBasico` (en Linux/macOS, `~/.word-basico`):

- `recuperacion/`: copias del autoguardado. Se borran solas al cerrar el programa normalmente.
- `palabras.txt`: palabras agregadas al diccionario, una por línea.

Las preferencias (archivos recientes, modo oscuro, corrector activado) se guardan con `java.util.prefs`.

## Estructura

```
src/main/java/word/
├── App.java                 Punto de entrada (arranca la UI en el hilo de Swing)
├── documento/               Lógica de edición, sin dependencias de la UI
│   ├── EdicionTexto.java    Buscar, reemplazar, mayúsculas y resaltado conservando el formato
│   ├── Listas.java          Listas con viñetas/numeradas y sangría
│   ├── Imagenes.java        Carga y ajuste de imágenes insertadas
│   ├── Diccionario.java     Lee diccionarios Hunspell (.aff/.dic) y da sugerencias
│   ├── RevisionOrtografica.java  Encuentra las palabras mal escritas de un texto
│   └── Transformacion.java  MAYÚSCULAS / minúsculas / Título
├── io/                      Lectura y escritura de archivos
│   ├── Formato.java         RTF, DOCX, TXT (según la extensión)
│   ├── ServicioArchivos.java
│   ├── ArchivosRecientes.java  Últimos archivos abiertos (guardados en Preferences)
│   ├── Recuperacion.java    Copias del autoguardado y recuperación tras un cierre inesperado
│   └── FormatoDocx.java     Única clase que usa Apache POI
└── ui/                      Interfaz Swing
    ├── VentanaPrincipal.java  Ventana, menús, pestañas y autoguardado
    ├── PanelDocumento.java    Una pestaña: documento, deshacer, archivo y zoom
    ├── BarraFormato.java      Cinta de opciones: Fuente (con Aa para mayúsculas), Párrafo, Insertar, Edición
    ├── PanelHoja.java         Dibuja las hojas centradas con sombra; se adapta al ancho de la ventana
    ├── VistasPaginadas.java   Reparte el texto en páginas (baja a la hoja siguiente lo que no cabe)
    ├── Paginacion.java        Medidas de las páginas
    ├── CorrectorOrtografico.java  Subrayado rojo y menú de sugerencias
    ├── Ortografia.java        Diccionario compartido y palabras agregadas por el usuario
    ├── Tema.java              Tema claro/oscuro y colores de la interfaz
    ├── BotonColor.java        Botón desplegable para elegir color
    ├── WrapLayout.java        Baja a otra fila lo que no cabe (cinta responsive)
    ├── DialogoBuscar.java     Buscar y reemplazar (ventana no modal)
    ├── Impresion.java         Imprimir y exportar a PDF
    ├── BarraEstado.java       Palabras, caracteres, posición del cursor y control de zoom
    ├── EditorKitConZoom.java  Zoom de texto e imágenes sin cambiar el documento
    ├── SoltarArchivos.java    Abrir archivos arrastrándolos al editor
    ├── Splash.java
    ├── Acciones.java
    └── Iconos.java
src/main/resources/word/
├── iconos/                  Íconos
└── diccionario/             Diccionario de español (Ecuador) del proyecto RLA-ES
src/test/java/word/          Tests (JUnit 5)
```

## Créditos

El diccionario de español es del proyecto [RLA-ES](https://github.com/sbosio/rla-es) y se distribuye
bajo triple licencia GPL 3+, LGPL 3+ o MPL 1.1+ (ver `src/main/resources/word/diccionario/LICENCIA.md`).

## Autores

- Abraham Andres Farfan Sanchez