# Cabo Lume

*[Read in English](README.md)*

**El tiempo, en una costa de pixel art.** Un faro, un velero y un frailecillo viven el día real de tu ciudad,
hora a hora. Pasa el dedo por las barras y el sol, las nubes y la lluvia te siguen.

<p align="center">
  <img src="docs/media/day.gif" width="302" alt="Un día entero en Buenos Aires: lluvia de noche, amanecer rojo, tormenta antes de mediodía y atardecer naranja">
</p>

## Qué hace

- **Un paisaje vivo.** Siete tipos de tiempo al amanecer, de día, al atardecer y de noche. La luna muestra su fase real.
- **Las 24 horas bajo el dedo.** Arrastra las barras, o pulsa ▶ para ver pasar el día entero.
- **Un frailecillo que da consejos.** Abre el paraguas, se pone el abrigo, duerme o se esconde de la tormenta, y te
  dice la mejor hora para salir.
- **Un widget** con la misma costa en movimiento. Toca una barra para ver esa hora.
- **16 días**, favoritos y todos los datos: viento, UV, humedad, presión, visibilidad…
- En **español e inglés**, con las unidades que elijas.

![La misma costa al amanecer, de día, con lluvia, tormenta, nieve y niebla, al atardecer y de noche](docs/media/weather.png)

<p align="center">
  <img src="docs/media/widget.png" width="480" alt="El widget en la pantalla de inicio">
</p>

## Instalar

Descarga el APK desde [Releases](https://github.com/almarar10/cabo-lume/releases/latest) y ábrelo en el móvil.
Android te pedirá permiso para instalarlo. Necesita Android 8.0 o posterior y ocupa menos de 2 MB.

## Privacidad

Sin anuncios, sin cuenta, sin rastreadores y sin servidor propio. La app pide el pronóstico a
[Open-Meteo](https://open-meteo.com). Solo pide tu ubicación aproximada si tocas «Usar mi ubicación», y la redondea
a 1 km más o menos antes de enviarla. El nombre de ese sitio lo da el geocodificador del móvil.

## Cómo está hecha

Kotlin y Jetpack Compose. El paisaje no son imágenes: un pequeño motor dibuja cada píxel, con cinco tonos por
paleta y tramado ordenado, unas 15 veces por segundo. La misma hora da siempre el mismo dibujo, así que se puede
probar sin un móvil.

```shell
./gradlew assembleDebug testDebugUnitTest lintDebug   # compilar y comprobar
./gradlew exportScenes -PsceneWeather=rain            # escenas en PNG, sin dispositivo
```

Hace falta el SDK de Android 37.2. Las notas de diseño están en [docs/SPEC.md](docs/SPEC.md).

## Créditos y licencia

Datos del tiempo de [Open-Meteo.com](https://open-meteo.com), con licencia
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.es). Las ciudades de su buscador vienen de
[GeoNames](https://www.geonames.org), con la misma licencia.

Inspirada en el trabajo de [@AadiChowdhury7](https://x.com/AadiChowdhury7).

El código y el arte son libres, con licencia [GPL-3.0](LICENSE). Las bibliotecas que van en el APK conservan
[sus licencias](app/src/main/assets/third-party-licenses.txt).
