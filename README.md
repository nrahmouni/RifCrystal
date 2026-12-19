# Phonolith · Respira

Instrumento de cristales para Android. Cada frase determina una forma, un color y varios modos acústicos. La bóveda se guarda en el dispositivo.

## Primera sesión

1. En **Cámara**, toca el cristal para escuchar su tono. Desliza para girarlo mientras suena o pellizca para acercarlo. Un doble toque despierta toda la serie de armónicos.
2. Prueba **Frotar** para sostener el sonido. Con **Fracturar**, traza una línea que atraviese el centro. Puedes tocar hasta cuatro fragmentos y volver a unirlos con **Recocer**.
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

La Cámara usa OpenGL ES y geometría generada en Kotlin. Las miniaturas proyectan una versión reducida de la malla. La fractura construye sólidos con relieve a partir de los polígonos de corte del motor acústico. Los reflejos y las inclusiones son aproximaciones visuales. La frecuencia y la dureza son parámetros del instrumento.
