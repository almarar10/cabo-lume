# Cabo Lume

*[Leer en español](README.es.md)*

**The weather, on a pixel art coast.** A lighthouse, a boat and a puffin live through the real day of your
city, hour by hour. Drag your finger over the bars and the sun, the clouds and the rain follow.

<p align="center">
  <img src="docs/media/day.gif" width="302" alt="A whole day in Buenos Aires: rain at night, a red dawn, a storm before noon and an orange sunset">
</p>

## What it does

- **A living landscape.** Seven kinds of weather at dawn, by day, at dusk and by night. The moon shows its real phase.
- **The 24 hours under your finger.** Drag the bars, or press ▶ to watch the whole day go by.
- **A puffin with good advice.** It opens an umbrella, puts on a coat, sleeps or hides from the storm, and tells
  you the best hour to go out.
- **A widget** with the same moving coast. Tap a bar to see that hour.
- **16 days**, favourites, and all the figures: wind, UV, humidity, pressure, visibility…
- In **English and Spanish**, with the units you choose.

![The same coast at dawn, by day, with rain, storm, snow and fog, at sunset and by night](docs/media/weather.png)

<p align="center">
  <img src="docs/media/widget.png" width="480" alt="The widget on the home screen">
</p>

## Install

Download the APK from [Releases](https://github.com/almarar10/cabo-lume/releases/latest) and open it on your
phone. Android will ask you to allow the installation. It needs Android 8.0 or later and takes up less than 2 MB.

## Privacy

No ads, no account, no trackers and no server of ours. The app asks [Open-Meteo](https://open-meteo.com) for the
forecast. It only asks for your approximate location if you tap "Use my location", and rounds it to about
1 km before sending it. The name of that place comes from the geocoder of your phone.

## How it is made

Kotlin and Jetpack Compose. The landscape is not made of images: a small engine draws every pixel, with five
tones per palette and ordered dithering, about 15 times a second. The same hour always gives the same picture, so
it can be tested without a phone.

```shell
./gradlew assembleDebug testDebugUnitTest lintDebug   # build and check
./gradlew exportScenes -PsceneWeather=rain            # scenes as PNG, without a device
```

You need the Android SDK 37.2. The design notes, in Spanish, are in [docs/SPEC.md](docs/SPEC.md).

## Credits and license

Weather data by [Open-Meteo.com](https://open-meteo.com), under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The cities of its search come from
[GeoNames](https://www.geonames.org), under the same licence.

Inspired by the work of [@AadiChowdhury7](https://x.com/AadiChowdhury7).

The code and the art are free under the [GPL-3.0](LICENSE). The libraries inside the APK keep
[their own licences](app/src/main/assets/third-party-licenses.txt).
