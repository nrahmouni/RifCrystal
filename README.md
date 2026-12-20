# Phonolith · Génesis

Instrumento de cristales para Android. Cada frase determina una forma, un color y varios modos acústicos. La bóveda se guarda en el dispositivo.

## Cristal de la palma 2.5

Escanea la mano o elige una foto, revisa los trazos y añade tu nacimiento. Pulsa **Dar vida a mi cristal**. Las cinco puntas se inclinan según la dirección de cada dedo respecto a la muñeca. Hasta tres pliegues largos se representan con vetas doradas sobre las facetas. Si no se detecta ninguno, puedes repetir la captura o crear la pieza sin esas vetas.

Guarda tu QR anterior antes de reemplazar una pieza. Se siguen admitiendo los códigos GN2, que conservan la forma anterior. Los nuevos códigos GN3 incluyen cinco direcciones y hasta tres curvas simplificadas de siete puntos. Estos datos se pueden leer con el código. Mantenlo en privado.

## Vista de la palma

En la Bóveda Celestial encontrarás seis minerales, incluido el nuevo cristal de roca.

![Colección de minerales 2.2](docs/Palma-2.2.jpg)

En **Crear con la cámara**, muestra la palma abierta con luz lateral suave durante al menos 3,2 segundos. La lectura necesita siete muestras válidas como mínimo. Si la mano se aparta, vuelve a empezar. También puedes usar una foto de la galería.

**Tu palma** muestra la fotografía encuadrada desde la muñeca hasta los dedos. Los trazos dorados siguen pliegues largos detectados entre la muñeca y el nacimiento de los dedos. Pulsa **Original** para comprobarlos y **Ampliar** para ver el detalle. En **Editar** puedes tocar un trazo para borrarlo o dibujar con el dedo sobre un pliegue. **Restablecer** recupera los trazos automáticos. Pulsa **Listo** para volver a la vista completa. Las vetas doradas se crean a partir de los trazos seleccionados, con un máximo de tres. Desliza horizontalmente para inclinar la foto sobre una malla curva. La inclinación es un efecto visual. La detección depende de la luz y el enfoque y puede omitir líneas débiles o marcar sombras. Si faltan trazos, vuelve a leer la mano con luz lateral suave.

Las imágenes y el mapa de pliegues se procesan en memoria. La receta conserva las proporciones, cuatro medidas de contraste y el patrón simplificado de la mano. El código de recuperación reconstruye la pieza sin incluir la fotografía ni la malla de la palma.

## Minerales 2.1

Abre la Bóveda Celestial y elige una de las cinco piezas permanentes. En el estudio puedes girarla, tocar sus facetas y cortarla. Las piezas conservan su forma mineral durante las etapas de evolución. La colección está incluida en la app y funciona sin conexión.

![Amatista, citrino, aguamarina, fluorita y bismuto](docs/Minerales.jpg)

[Ver las piezas en movimiento](docs/Minerales.mp4) · Render de las mallas y los shaders del estudio con iluminación fija sobre fondo negro.

## Génesis 2.0

Elige una imagen de la palma, usa la cámara o explora como invitado. La receta personal se guarda en el teléfono con Android Keystore. **Guarda el QR de Mi cristal en privado**. Contiene los datos para reconstruir el cristal natal, incluida la información natal, y puede usarlo cualquier persona que tenga una copia. No recupera la bóveda de frases. En el móvil nuevo elige Recuperar y selecciona la imagen del QR.

Para escuchar la partitura pulsa ▶. Abre los ajustes del reproductor para elegir modo original o vivo, auriculares, temporizador y ciudad opcional. Open-Meteo recibe las coordenadas de la ciudad elegida para el clima. El cielo natal se calcula localmente y la lectura de la mano es artística. El botón de reproducción usa el servicio de Android para continuar con la pantalla apagada.

## Primera sesión

1. En **Santuario**, toca el cristal para escuchar su tono. Desliza para girarlo mientras suena o pellizca para acercarlo. Un doble toque despierta toda la serie de armónicos.
2. Prueba **Frotar** para sostener el sonido. Con **Fracturar**, traza una línea que atraviese el centro. Puedes tocar hasta ocho fragmentos y volver a unirlos con **Recocer**.
3. Pulsa **Respirar · 1 min** sobre una pieza entera para seguir seis ciclos de luz y sonido. Puedes salir en cualquier momento. El botón de estrellas cambia el cielo y permite compartir una captura sin los controles.
4. Usa **Cristalizar frase** y combina dos piezas en **Forja**. En **Bóveda**, cambia a **Constelación** para explorar su parentesco.

## Desarrollo

Se necesita un JDK 21, la plataforma Android 37.0 y Build Tools 36.0.0. Para la configuración de depuración de AI Studio, usa tu archivo local `debug.keystore` en la raíz o genera uno en un clon nuevo.

```sh
keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
./gradlew testDebugUnitTest assembleDebug
```

Para una versión firmada, configura `KEYSTORE_PATH`, `STORE_PASSWORD` y `KEY_PASSWORD` en el entorno con una clave de alias `upload`. Ejecuta `./gradlew -PphonolithPreview=true assembleRelease` para instalarla con el sufijo de paquete `.respira` y una bóveda independiente. Las actualizaciones del mismo paquete requieren la misma firma. Mantén las claves fuera del repositorio.

## Renderizado

La Cámara usa OpenGL ES y geometría generada en Kotlin. Las miniaturas proyectan una versión reducida de la malla. La fractura proyecta el trazo sobre las mallas cerradas, interpola las caras exteriores y triangula los contornos de corte por separado. Los reflejos y las inclusiones son aproximaciones visuales. La frecuencia y la dureza son parámetros del instrumento.


## Créditos

Audio HRTF de Bill Gardner y Keith Martin, MIT Media Laboratory (1994), serie compacta KEMAR. Catálogo estelar d3-celestial de Olaf Frohn. Astronomy Engine de Don Cross. Ciudades de GeoNames y meteorología de Open-Meteo bajo CC BY 4.0. Landmarks de Google MediaPipe. Véase [créditos y licencias](app/src/main/assets/credits.txt).
