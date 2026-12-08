# Word

Procesador de textos básico en Java Swing: formato de texto, buscar/reemplazar,
mayúsculas/minúsculas, listas, imágenes, zoom, impresión/PDF, archivos recientes y archivos `.rtf`, `.docx` y `.txt`
(también arrastrándolos a la ventana).

Además:

- **Páginas:** el documento se reparte en hojas, como en Word; una línea que no cabe pasa a la
  hoja siguiente. La barra de estado muestra "Página X de Y". Si la ventana es angosta, la hoja se achica
  entera, así que el documento tiene las mismas páginas en cualquier pantalla.
- **Saltos de página:** Ctrl+Enter (o *Insertar > Salto de página* en la cinta) hace que lo que sigue empiece en
  una hoja nueva. En pantalla se ve una línea punteada "Salto de página"; Retroceso al comienzo de la hoja
  nueva lo quita.
- **Encabezado y pie de página:** texto arriba y abajo de cada hoja, y número de página ("1", "Página 1" o
  "Página 1 de 5"), desde *Página > Encabezado y pie*.
- **Tamaño de hoja y márgenes:** carta, A4, oficio o legal, vertical u horizontal, y los cuatro márgenes en cm
  (*Página > Tamaño y márgenes* o *Archivo > Configurar página...*). Se leen y se guardan en `.docx`.
- **Panel de navegación:** *Ver > Panel de navegación* muestra los títulos al costado; un clic lleva a esa
  sección y queda marcado el título de la sección donde está el cursor.
- **Tabla de contenido:** *Insertar > Tabla de contenido* pone los títulos con su número de página y puntos
  hasta el número. Si ya hay una, la actualiza. Ctrl+clic en una entrada lleva a ese título.
- **Vínculos:** Ctrl+K (o *Insertar > Vínculo*) convierte el texto en un enlace a una página web o a un correo;
  Ctrl+clic lo abre. Se conservan en `.docx`.
- **Tachado, subíndice y superíndice** (grupo *Fuente*), y **Copiar formato** con la brocha: toma el formato
  del texto donde está el cursor y lo aplica al próximo texto que se seleccione (Ctrl+Shift+C / Ctrl+Shift+V).
- **Ajustar imágenes con el mouse:** clic sobre una imagen para seleccionarla y arrastrar el cuadrito de la
  esquina para agrandarla o achicarla sin deformarla. Se guarda la imagen original, así que no pierde calidad.
- **Estilos:** Normal, Título 1, Título 2 y Título 3 (grupo *Estilos* de la cinta). Enter al final de un título
  sigue con texto Normal. En `.docx` se guardan como títulos de Word (aparecen en su panel de navegación).
- **Interlineado y espacio entre párrafos:** 1,0 / 1,15 / 1,5 / 2,0 / 2,5 / 3,0, y agregar o quitar espacio
  antes y después del párrafo (botón de interlineado del grupo *Párrafo*).
- **Impresión fiel:** se imprimen (y se exportan a PDF) exactamente las mismas hojas que se ven en pantalla,
  con su encabezado y pie, sin importar el zoom.
- **Pestañas:** cada documento se abre en su pestaña. *Archivo > Nuevo* (Ctrl+N) abre una hoja nueva y
  Ctrl+W (o clic con la rueda del mouse sobre la pestaña) la cierra.
- **Corrector ortográfico:** subraya en rojo las palabras mal escritas mientras se escribe. Con clic derecho
  sobre una de ellas aparecen sugerencias, *Omitir todo* y *Agregar al diccionario*. F7 lleva al siguiente
  error. Se activa o desactiva en el menú *Revisar*.
- **Autoguardado y recuperación:** cada minuto se guarda una copia de los documentos con cambios sin guardar.
  Si el programa se cierra mal (corte de luz, error), la próxima vez ofrece recuperarlos.
- **Modo oscuro:** en *Ver > Modo oscuro*. La hoja sigue siendo blanca, como en Word.
- **Tablas:** *Insertar > Tabla* muestra una cuadrícula para elegir filas y columnas (o *Insertar tabla...* para
  más de 10 x 8). Se escribe en cada celda (Tab pasa a la siguiente; Tab en la última agrega una fila) con el
  formato de la cinta. Arrastrando sobre las celdas (o con Mayús+clic) se eligen varias. Con el cursor en una
  tabla aparece el grupo *Tabla* (y el menú del clic derecho): insertar y eliminar filas o columnas, combinar y
  dividir celdas, sombreado, bordes y distribuir columnas. Los bordes entre columnas se arrastran para cambiar
  su ancho. Las tablas se leen y se guardan en `.docx`; en `.txt` y `.rtf` quedan como texto separado por
  tabulaciones.
- **Vista previa de impresión:** *Archivo > Vista previa de impresión* (Ctrl+F2) muestra las hojas como saldrán
  impresas, con zoom (página completa, ancho de página o porcentaje) y botones para imprimir o exportar a PDF.
- **Regla:** sobre la hoja, en centímetros (*Ver > Regla*). Sus triángulos cambian la sangría de primera línea,
  la francesa y la derecha del párrafo (o de los párrafos elegidos); el cuadrito mueve las dos sangrías
  izquierdas juntas. Un clic en la regla pone una tabulación, que se arrastra para moverla o fuera de la regla
  para quitarla. Las sangrías y tabulaciones se guardan en `.docx`.
- **Imágenes:** con una imagen elegida aparece el grupo *Imagen*: alinearla a la izquierda, al centro o a la
  derecha, y *Pie de foto*, que agrega debajo "Figura N." en cursiva para escribir la descripción.
- **Buscar:** además de *Coincidir mayúsculas y minúsculas*, *Solo palabras completas* ("sol" no encuentra
  "soldado"). *Edición > Ir a la página...* (Ctrl+G) lleva al comienzo de una hoja.
- **Notas al pie:** *Insertar > Nota al pie* (Ctrl+Alt+F) pone un número elevado donde está el cursor y la nota
  abajo de esa hoja, con una rayita encima. Se numeran solas (al agregar o borrar una, las demás se
  renumeran). Doble clic en el número para cambiarla o borrarla; al pasar el mouse se ve su texto. En `.docx`
  se guardan como notas al pie de Word.
- **Títulos numerados:** *1.1 Numerar títulos* (grupo *Estilos*) numera Título 1, 2 y 3 como "1.", "1.1",
  "1.1.1". Los números se calculan solos y también aparecen en la tabla de contenido. En `.docx` se guardan
  como lista multinivel de Word.
- **Estilos propios:** *Más estilos... > Modificar estilos...* cambia la letra, el tamaño, la negrita, la
  cursiva, el color y el espacio de Normal y de los títulos; se actualizan los párrafos con ese estilo, sin
  pisar lo que se cambió a mano. *Crear estilo con este formato...* guarda el formato del párrafo como un
  estilo nuevo, que después se aplica desde el mismo menú. Se guardan en el `.docx`.
- **Bordes y sombreado de párrafo:** botón de bordes del grupo *Párrafo*: cuadro alrededor del párrafo, línea
  debajo, color de fondo e *Insertar línea horizontal*.
- **Encabezado distinto en la primera hoja y en las pares:** en *Página > Encabezado y pie*. La primera hoja
  (una portada) puede llevar otros textos y no lleva número.
- **Autocorrección al escribir** (*Revisar > Autocorrección al escribir*): mayúscula al empezar una oración,
  comillas “tipográficas”, `--` → —, `->` → →, `(c)` → ©, y listas automáticas al escribir "1. " o "- ".
  Ctrl+Z deshace cada corrección.
- **Símbolos, fecha y hora:** *Insertar > Símbolo* abre una ventana con símbolos comunes, flechas, letras
  griegas y signos matemáticos; *Insertar > Fecha y hora* ofrece varios formatos en español.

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

El formato `.docx` guarda todo. El `.rtf` no guarda tablas (quedan como texto), imágenes, saltos de página, interlineado, encabezado y pie,
vínculos ni el tamaño de hoja y los márgenes:
al guardar en `.rtf` o `.txt` un documento que los tiene, el programa avisa qué se perdería y sugiere `.docx`.

## Datos del usuario

En `%APPDATA%\WordBasico` (en Linux/macOS, `~/.word-basico`):

- `recuperacion/`: copias del autoguardado. Se borran solas al cerrar el programa normalmente.
- `palabras.txt`: palabras agregadas al diccionario, una por línea.

Las preferencias (archivos recientes, modo oscuro, corrector activado, panel de navegación, regla) se guardan con
`java.util.prefs`.

```

## Créditos

El diccionario de español es del proyecto [RLA-ES](https://github.com/sbosio/rla-es) y se distribuye
bajo triple licencia GPL 3+, LGPL 3+ o MPL 1.1+ (ver `src/main/resources/word/diccionario/LICENCIA.md`).