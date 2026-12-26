# Distribuir VibraLibre como APK

## Compatibilidad del teléfono de Lucas

El código de modelo V2430 corresponde al vivo Y04. Las fichas públicas del equipo lo identifican con Android 14; VibraLibre declara `minSdk = 26` (Android 8.0), por lo que el sistema operativo del Y04 está dentro del rango mínimo declarado. La instalación debe confirmarse en el dispositivo real.

## Crear una clave de firma (solo una vez)

Desde la raíz del proyecto, genera una clave privada:

```bash
keytool -genkeypair -v \
  -keystore vibralibre-release.jks \
  -keyalg RSA -keysize 2048 \
  -validity 10000 \
  -alias vibralibre
```

Guarda la contraseña y respalda el archivo `vibralibre-release.jks` en un lugar seguro. Esta clave será necesaria para firmar futuras actualizaciones de VibraLibre. Si se pierde, no se podrá actualizar la instalación existente con una APK firmada con otra clave.

Crea en la raíz del proyecto un archivo local llamado `keystore.properties`:

```properties
storeFile=vibralibre-release.jks
storePassword=TU_CLAVE_DEL_KEYSTORE
keyAlias=vibralibre
keyPassword=TU_CLAVE_DEL_ALIAS
```

El archivo `keystore.properties` y los archivos `.jks`/ `.keystore` están excluidos de Git. No los compartas ni los subas al repositorio.

## Compilar el APK firmado

```bash
./gradlew clean testDebugUnitTest assembleRelease
```

Con `keystore.properties` configurado correctamente, el APK firmado queda en:

`app/build/outputs/apk/release/app-release.apk`

Comprueba la firma:

```bash
$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -n 1)/apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

Si el comando informa que la verificación fue exitosa, ya puedes compartir ese APK. No compartas el keystore ni sus contraseñas.

## Instalación y distribución

1. Envía `app-release.apk` a Lucas por un medio confiable, por ejemplo Drive o WhatsApp.
2. En el vivo Y04, abre el APK descargado.
3. Si Android lo solicita, permite temporalmente instalar aplicaciones desde la aplicación usada para abrir el archivo.
4. Confirma la instalación y abre VibraLibre.
5. Concede el permiso de acceso a audio cuando la aplicación lo solicite para leer la biblioteca local.

Lucas podrá compartir el mismo APK con otras personas. Para futuras versiones, todas deben firmarse con la misma clave privada.

## Importante sobre instalaciones existentes

Una APK de distribución firmada con esta clave no reemplaza automáticamente una versión instalada desde Android Studio con la clave de depuración. En un teléfono que ya tenga la versión debug, Android puede rechazar la actualización por diferencia de firma. No desinstales la versión actual sin respaldar antes los datos locales; para probar la versión release por primera vez, es preferible instalarla en un teléfono limpio, como el de Lucas.

## Antes de publicar datos de aportes

La sección de aportes voluntarios debe mostrar únicamente datos bancarios confirmados por el titular. No se deben incluir RUT, número de cuenta ni contraseñas en el repositorio público sin autorización expresa.
