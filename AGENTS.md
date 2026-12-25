# Cabo Lume

App Android del tiempo en pixel art. Una tarjeta con paisaje animado y 24 barras horarias que se
recorren con el dedo. Diseño en `docs/SPEC.md`.

## Stack

- Kotlin, Jetpack Compose, un módulo (`app`), un ViewModel con StateFlow. minSdk 26, SDK 37.
- AGP trae Kotlin integrado: no añadir el plugin `org.jetbrains.kotlin.android`. La versión de
  Kotlin se fija en `gradle/libs.versions.toml` y se aplica desde el `buildscript` raíz.
- Sin backend, Hilt, Room ni shaders AGSL.
- Datos: Open-Meteo con Ktor y kotlinx.serialization; caché en DataStore.
- Ubicación: aproximada, con `LocationManager` y sin Google Play Services, solo al pedirla.
- Widget con `RemoteViews`, sin Glance.
- Licencia GPL-3.0. Al añadir una biblioteca o cambiar su licencia, actualizar `app/src/main/assets/third-party-licenses.txt`.

## Nombres

- La app se llamaba PixelWeather hasta la v0.3.1. Su `applicationId` es `io.github.almarar10.cabolume` y no
  debe cambiar: para Android sería otra app. El de debug acaba en `.debug` y se instala al lado.
- El paquete de Kotlin y el `namespace` siguen siendo `com.pixelweather.app`. No renombrar `WeatherWidget`
  ni `MainActivity`: el móvil los guarda por su nombre y se perderían los widgets y accesos ya puestos.

## Carpetas (`app/src/main/java/com/pixelweather/app/`)

| Carpeta | Contenido | Puede importar |
|---|---|---|
| `model/` | Datos y reglas puras del tiempo | nada del proyecto |
| `data/` | Repositorios | `model` |
| `scene/` | Motor de píxeles. Kotlin puro, sin `android.*` ni Compose | `model` |
| `scene/landscape/` | Capas del paisaje: cielo, astros, mar, costa, primer plano y frailecillo | `model`, `scene` |
| `scene/clouds/` | Nubes y niebla | `model`, `scene` |
| `scene/precipitation/` | Lluvia, rayos y nieve | `model`, `scene` |
| `ui/` | Compose, ViewModel, bitmaps y bucle de animación | todo |
| `widget/` | Widget de la pantalla de inicio. `WidgetRenderer` es Kotlin puro | todo |

## Reglas

- Código e identificadores en inglés. Textos de la app en inglés (`values/`) y español (`values-es/`): si se
  añade uno, en los dos.
- El render es determinista: misma entrada, mismos píxeles. Sin `Random` sin semilla ni reloj.
- No reservar memoria por fotograma en `scene/`; reutilizar buffers.
- El dibujo de la escena va fuera del hilo principal, a ~15 fps, y se para si la app no se ve.
- El arte es propio. No copiar el paisaje, los textos ni los fotogramas de otros trabajos.
- No versionar los vídeos ni `reference/`.
- No decir que algo funciona sin haberlo ejecutado.

## Trabajo en paralelo

- Cada agente toca solo sus carpetas. Si necesita cambiar un archivo compartido (`SceneRenderer`,
  `SceneLayer`, `SceneStyle`, `ScenePalette`, `model/`, Gradle, manifiesto), para y lo dice.

  | Agente | Carpetas |
  |---|---|
  | Nubes | `scene/clouds/` |
  | Precipitaciones | `scene/precipitation/` |
  | Datos | `data/` |

  Los tests nuevos van en la carpeta equivalente de `app/src/test/`.
- Nadie hace push, salvo al publicar una versión a petición del usuario.
- En un worktree nuevo hay que crear `local.properties` con la ruta del SDK; no se versiona:

  ```powershell
  "sdk.dir=$($env:ANDROID_HOME -replace '\\','/' -replace ':','\:')" | Set-Content local.properties
  ```

  La ruta queda como `C\:/Users/...`: sin escapar los dos puntos, `lintDebug` falla. Si ya falló, lint
  recuerda el error: `.\gradlew.bat :app:lintAnalyzeDebug --rerun`.

### Capas del clima

- Las capas vacías ya están conectadas: basta con rellenar su `draw`. Para añadir más, se combinan
  dentro de `CloudLayers` o `PrecipitationLayers`, sin tocar `SceneRenderer`.
- Las normas están en `SceneLayer.kt`. La que más se olvida: no guardar estado entre llamadas,
  porque en una transición la misma capa dibuja dos climas en cada fotograma. Sí se puede conservar un dibujo, si se
  compara antes todo de lo que depende (como `still` en `SkyLayer`).
- `SceneRendererTest` comprueba en todos los climas la paleta, el determinismo, la zona del nombre
  de la ciudad (tono 2 o más oscuro) y el panel (tinta).
- `SceneReferenceTest` compara el cielo despejado con fotogramas guardados. Si falla, se ha cambiado
  una escena que no debía cambiar: no regenerar el archivo para que pase.

## Comandos (Windows)

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug   # verificación completa
.\gradlew.bat exportScenes "-PsceneHour=15" "-PsceneWeather=rain" "-PsceneTime=0,0.5,1"  # PNG sin emulador
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n io.github.almarar10.cabolume.debug/com.pixelweather.app.MainActivity
```

### Pruebas en el emulador

Recorren la app entera con datos falsos (`JourneyTest`) y buscan textos cortados con varios tamaños de
pantalla, de letra y con una fuente sin espacio, como la de algunos móviles (`LayoutTest`).
No usar `connectedDebugAndroidTest`: desinstala la app y borra sus datos.

```powershell
.\gradlew.bat assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w io.github.almarar10.cabolume.debug.test/androidx.test.runner.AndroidJUnitRunner
```

`WidgetLimitTest` pone widgets reales. Para probarlo como en un móvil con dos resoluciones (la pantalla del AVD a
1080×2412 y densidad 480, y otra mayor en uso): `adb shell wm size 1440x3216` y `adb shell wm density 640`.

### Exportar escenas a PNG

`exportScenes` escribe en `app/build/scene-previews/`, un PNG por combinación, y también los widgets (sin textos). No borra los de antes.
Las opciones admiten listas con comas y van entre comillas, o PowerShell las parte.

| Opción | Valores | Por defecto |
|---|---|---|
| `sceneHour` | 0 a 23, con decimales | `7,13,19,22` |
| `sceneWeather` | nombres de `WeatherCondition` o `all` | `all` |
| `sceneTime` | instante de la animación, en segundos | `13.5` |
| `sceneScale` | píxeles por celda, 1 a 8 | `3` |
| `sceneMoon` | fase de la luna: 0 nueva, 0.5 llena | `0.5` |
| `sceneCold` | `true` pone el abrigo al frailecillo | `false` |

Con `-x testDebugUnitTest` no pasa antes todos los tests y tarda mucho menos.

### Emulador

AVD `Pixel_10_Pro` (1280×2856, densidad 480, API 37). En `~/.android/avd/Pixel_10_Pro.avd/config.ini`:

```ini
hw.ramSize=6144
hw.cpu.ncore=4
hw.gpu.enabled=yes
hw.gpu.mode=host
```

Arranque en frío. No pasar `-gpu`: anula el modo del `config.ini`.

```powershell
& "$env:ANDROID_HOME\emulator\emulator.exe" -avd Pixel_10_Pro -no-snapshot-load -no-snapshot-save -no-audio -no-boot-anim
```

Comprobar dentro de Android (`MemTotal` ~5,8 GiB y la GPU del PC en la línea `GLES:`):

```powershell
adb shell cat /proc/meminfo | Select-String MemTotal
adb shell dumpsys SurfaceFlinger | Select-String "^GLES:"
```

### Clave de firma

- La clave está fuera del repo, y su ruta y contraseña en `keystore.properties`, en la raíz, que Git ignora. No
  versionarlos, ni mostrar ni registrar la contraseña.
- Guardar copia de los dos fuera del PC. Sin ellos no se puede actualizar la app: habría que desinstalarla.
- Con el archivo, `assembleRelease` deja `app-release.apk` firmado; sin él, `app-release-unsigned.apk`.
- Huella SHA-256 del certificado: `20201db709417921e787d6c0cd318de0ed3e6a49a58ca3692648f5c6990faa21`.
- Hasta la v0.3.1 (PixelWeather) se firmaba con una clave de debug.

### Instalar la release

```powershell
.\gradlew.bat assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
adb shell cmd package compile -m speed -f io.github.almarar10.cabolume   # para medir; si no, se mide código sin compilar
```

### Publicar una versión

Solo si el usuario lo pide. Repo `almarar10/cabo-lume`; se sube solo `main`, con el correo noreply de GitHub.

1. En `app/build.gradle.kts`, subir `versionCode` en 1 (nunca repetir ni bajar) y poner el nuevo
   `versionName`. Pasar la verificación completa y las pruebas en el emulador.
2. Hacer el commit **antes** de compilar: el APK guarda dentro la revisión de Git.
3. Con `main` limpia, compilar, comprobar y publicar:

```powershell
$ErrorActionPreference = 'Stop'; $PSNativeCommandUseErrorActionPreference = $true
$v = "1.0.0"   # igual que versionName
if ((git branch --show-current) -ne 'main' -or (git status --porcelain)) { throw "main no está limpia" }
.\gradlew.bat assembleRelease
$bt = "$env:ANDROID_HOME\build-tools\37.0.0"; $apk = "captures\CaboLume-v$v.apk"
New-Item -ItemType Directory -Force captures | Out-Null
Copy-Item app\build\outputs\apk\release\app-release.apk $apk
$cert = & "$bt\apksigner.bat" verify --print-certs $apk | Out-String
if ($cert -notmatch '20201db709417921e787d6c0cd318de0ed3e6a49a58ca3692648f5c6990faa21') { throw "Otra clave: no publicar" }
& "$bt\aapt2.exe" dump badging $apk | Select-String "^package"   # versionCode y versionName nuevos
git push origin main
gh release create "v$v" $apk --repo almarar10/cabo-lume --target (git rev-parse HEAD) --title "Cabo Lume v$v" --notes "Novedades en español"
```

### Medir el arrastre

En este AVD, la hora `h` está en `x = 37 + 6 * (20 + 7 * h)`, `y = 2150`; con otra pantalla
cambia. Hacer antes unos arrastres de calentamiento.

```powershell
adb shell dumpsys gfxinfo io.github.almarar10.cabolume reset
adb shell "input swipe 1081 2150 367 2150 700; input swipe 367 2150 1081 2150 700"   # 22 h a 5 h y vuelta; x4
adb shell dumpsys gfxinfo io.github.almarar10.cabolume framestats
```

- `input swipe` manda un toque cada dos fotogramas y un dedo, uno o más en cada uno. Para probar que el cursor lo
  sigue, mandar unos 125 por segundo con `event mouse x y 0 1` por la consola del emulador (puerto 5554).
- Hilo de interfaz por fotograma: `SyncStart - HandleInputStart` en las filas de `framestats` (ns).
- Cadencia de la escena: grabar con `adb shell screenrecord`, y medir el tiempo entre fotogramas en
  los que cambia la zona del mar. Se espera ~66 ms.
- Referencia en este AVD, 8 arrastres en release: 1 ms de mediana en el hilo de interfaz (p90 1,5)
  y 0 % de fotogramas tarde. Detalle en `docs/SPEC.md`. Debug sin repetir. Sin medir en un móvil real.
- Esperar antes a que la carga de `adb shell cat /proc/loadavg` baje de 2.
- El `reset` va justo antes de los arrastres: en reposo `gfxinfo` marca casi todo como tarde, y no es
  trabajo de la app. Explicación en `docs/SPEC.md`.

## Problemas conocidos

- **«Pixel Launcher / System UI isn't responding» al arrancar el AVD**: es falta de memoria del
  emulador, no la app. Pulsar «Wait» y esperar a que baje `adb shell cat /proc/loadavg`. Mirar las
  capturas: el diálogo las tapa y se traga los toques.
- **`avdmanager list avd` dice que `Pixel_10_Pro` no se puede cargar**: `emulator.exe` lo arranca igual.
- **`resource ... not found` tras mover o renombrar una carpeta de `res/`**: caché incremental
  obsoleta. `.\gradlew.bat :app:mergeDebugResources :app:processDebugResources --rerun-tasks`.
- **Error de `compileSdk` al compilar**: Compose 1.13 exige 37.1 o posterior. Se usa 37.2:
  `sdkmanager "platforms;android-37.2"`.
- **Tirones al arrastrar en debug**: comprobar en release antes de optimizar. No leer la posición
  del cursor durante la composición, solo al dibujar; si no, se recompone la tarjeta en cada toque.
- **`java.lang.System::loadLibrary` con apksigner**: aviso del JDK 25, inofensivo.
