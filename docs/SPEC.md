# Especificación de Cabo Lume

## Pantalla

Página lisa con sombra tramada y, encima, la tarjeta. El buscador con los favoritos, los detalles y los
ajustes ocupan la pantalla entera.

- **Barra**: «Guardar» (estrella de la ciudad), «Favoritos» y «Ajustes», sobre la tarjeta. Reserva 48 dp de
  alto; en horizontal va en la esquina si cabe al lado.
- **Días**: tira de hasta 16 días entre la barra y la tarjeta, con cielo, máxima y mínima; reserva 68 dp. Su
  primer botón abre «Próximos días». Si a la escena le quedaran menos de 190 filas (móviles cortos), la
  tira se quita y el día pasa a ser un botón de la barra, que en una fila deja los otros sin texto.
- **Cabecera**: ciudad y estado del cielo a la izquierda; temperatura en píxeles a la derecha. Una
  flecha junto a la ciudad indica que se puede tocar.
- **Escena**: costa con acantilado, faro, casa, islotes, velero, dunas y valla de cuerda.
- **Frailecillo**: en la duna, entre el velero y la valla, con un consejo en un bocadillo a su derecha.
- **Reproducir**: botón ▶ sobre la duna de la izquierda.
- **Panel**: 24 barras, cursor con icono y hora, y eje con 0, 6, 12 y 18 h. Debajo del eje, la
  antigüedad de los datos guardados, y al pie sensación, humedad, probabilidad de lluvia y viento de la hora
  elegida. Tocar esa fila abre los detalles.
- **Cita**: «Datos de Open-Meteo» y «CC BY 4.0», con enlaces, bajo la tarjeta. Reserva 48 dp de alto;
  en horizontal (solo tabletas) va en la esquina, sin quitar alto a la tarjeta. Al final de los resultados del buscador, «Lugares de GeoNames».

### Rejilla

- La celda es un número entero de píxeles, el que deja la tarjeta más cerca de 200 columnas
  (entre 180 y 224). Escena, dígitos, barras, cursor y página comparten ese tamaño de celda.
- Margen exterior de 12 dp y ancho máximo de 560 dp.
- Alto: lo disponible, hasta 1,89 veces el ancho. En vertical se
  alarga el cielo y el mar para no dejar media pantalla vacía.
- El panel ocupa 106 filas. El horizonte está al 64 % de la altura de la escena.
- El texto normal es liso. La escala de fuente se limita a 1,3
  en la tarjeta y la cita; el buscador usa la del sistema.
- El nombre de la ciudad va de 24 a 20 sp en una línea y, si no cabe, de 20 a 16 sp en dos, sin partir
  palabras. Solo se corta con «…» lo que no cabe a 16 sp. El hueco es el que deja la temperatura más
  ancha del día, para que el tamaño no cambie al recorrer las horas.

### Interacción

- Tocar o arrastrar en cualquier punto del panel mueve el cursor. Al soltar, va a la hora
  más cercana y se queda ahí. Vibración corta al cambiar de hora.
- El sol o la luna siguen el dedo de forma continua; hora, temperatura y paleta cambian por horas.
- Al abrir la app o volver a ella, el cursor va a la hora actual de la ciudad. Si el usuario lo mueve,
  se queda donde lo deja hasta que sale de la app o lo devuelve a la hora actual; si no, avanza con el reloj.
  Girar la tableta no lo mueve.
- Sobre la hora actual, el cursor dice «Ahora · 9:43», con la hora de la ciudad al minuto. No lo dice si el
  pronóstico es de otro día.
- Elegir un día cambia paisaje, barras y detalles. Los días que no son hoy se abren a las 14 h; si el usuario ha
  movido el cursor, se queda en su hora, para comparar. Al volver a la app se vuelve a hoy.
- TalkBack: la cabecera es un solo botón («cambiar de ciudad») y las barras son un control deslizante de
  24 pasos. La carga, los errores y la antigüedad se anuncian al aparecer; el paso de los minutos, no.

### Frailecillo y consejo

La postura es la de la hora elegida (`PuffinPose`). Manda la primera que se cumpla:

| Postura | Cuándo |
|---|---|
| A cubierto, en su madriguera | Tormenta |
| Paraguas | Lluvia, también de noche |
| Dormido | Noche |
| Abrigo | Sensación de menos de 8 °C, o nieve |
| Reposo | Resto |

El consejo es uno por día (`advice`): cuenta desde la hora actual o, si el día no es hoy, desde las 8 h. Al mover
el cursor sigue siendo el mismo, pero lo que es para ahora mismo pasa a decir la hora. Un pronóstico de un día pasado
no lleva consejo. Manda el primero que se cumpla:

1. Tormenta, nieve o lluvia, con su primera hora. La nieve y la lluvia, solo con un 30 % de probabilidad o más.
2. Calor: alguna hora de 8 a 20 h con sensación de 33 °C o más.
3. Abrigo: sensación media de menos de 8 °C.
4. Mejor hora para salir, de 8 a 20 h: la más cercana a 20 °C de sensación, con menos viento y sin sol fuerte. Si
   esperar no compensa, «Buen momento para salir».
5. Pasadas las 20 h, chaqueta con menos de 18 °C y, si no, ropa ligera.

- El dibujo mide lo mismo en celdas en cualquier escena; si se redujera, no se le vería la cara.
- Tiene un color propio (`ScenePalette.accent`, naranja), que no usa nada más en la escena.
- El bocadillo crece hacia arriba y nunca llega al pie del faro.

### Reproducir el día

▶ recorre las 24 horas en unos 15 segundos, sin vibrar, y vuelve a donde estaba el cursor. Pulsar ■ lo para en esa hora.
También acaba al tocar las barras, elegir otro día o ciudad, o salir de la app.

### Datos y estados

`WeatherViewModel` llama a `CityWeatherRepository.getForecast()` al mostrarse la app, al volver a ella y
al cambiar de ciudad. Con la app abierta repite la llamada cada minuto: así se actualiza la antigüedad, y el
repositorio solo descarga si los datos han caducado (30 minutos o cambio de día) o faltan. Si la descarga
falla, se reintenta al minuto. En segundo plano no se inicia nada; solo termina la carga que ya estuviera
en curso.

| Estado | Cabecera | Panel |
|---|---|---|
| Carga | Ciudad y «Cargando…», sin temperatura | «Consultando el tiempo…» |
| Listo | Ciudad, cielo y temperatura | Barras |
| Error sin datos guardados | Ciudad y «Sin datos» | Motivo y botón «Reintentar» |

- Sin pronóstico, el fondo es un cielo despejado a la hora actual, con salida a las 7 y puesta a las 19.
- Datos guardados: «Datos de hace 12 min»; «Sin actualizar · datos de hace 2 h» si tocaba refrescar y
  ha fallado; «datos del 24 dic» si el pronóstico no es de hoy. Con menos de 1 minuto no hay aviso.
- El cielo de un día es la tormenta, la nieve o la lluvia si duran dos horas o más (la lluvia, solo si pasa de 1 mm
  o del 40 %), y si no el más repetido de 8 a 20 h. La probabilidad es la mayor del día.
- Desde el octavo día la previsión se marca como «orientativa».
- Un refresco fallido nunca quita un pronóstico que ya está en pantalla.
- Cada carga cancela la anterior, así que una respuesta tardía de otra ciudad se descarta.
- «Sin conexión» se muestra con cualquier `IOException`, también si el servidor tarda demasiado.

### Buscador

- Busca desde dos letras, 350 ms después de la última pulsación. Un texto nuevo cancela la búsqueda
  anterior.
- Cada resultado lleva región y país. Hay mensajes para «sin resultados» y «sin conexión», este último
  con «Reintentar».
- Mientras está abierto, la escena no se dibuja.
- Sin texto muestra los favoritos, con la hora, la temperatura y el cielo de ahora en cada ciudad. Se piden
  todos en una sola consulta al abrir la lista y no se guardan: sin conexión solo se ve la hora.
- La estrella de cada fila añade o quita. Desde «Favoritos» no se abre el teclado; desde la ciudad, sí.

### Mi ubicación

Botón sobre los favoritos. Pide el permiso de ubicación aproximada solo al tocarlo, busca una vez (o usa la de hace menos de 10 minutos) y elige ese sitio
como ciudad; no sigue al móvil. Las coordenadas se redondean a centésimas (~1 km) antes de enviarlas y guardarlas. El
nombre lo da el `Geocoder` del sistema; si no responde, queda «Mi ubicación». Hay mensajes para permiso
denegado, ubicación apagada y fallo. Si no hay una posición nueva, es un fallo: nunca se usa una más antigua.

### Detalles

Datos de la hora elegida (sensación, humedad, rocío, lluvia, viento, rachas, UV, presión, visibilidad y
nubosidad), del día (máxima, mínima, sol, horas de luz y luna) y del lugar (hora local, altitud y
coordenadas). Lo que Open-Meteo no da sale como «–». La luna se calcula con el ciclo medio (`Moon`): puede
desviarse unas horas.

Las 24 barras son un dibujo: si el reloj se salta una hora, se rellena; si la repite, queda la primera. La máxima, la
mínima, la lluvia y el cielo del día salen de sus 23, 24 o 25 horas reales. Open-Meteo da en cada hora lo que
llovió en la anterior, así que la lluvia del día va de la lectura de la 1:00 a la de las 0:00 del día siguiente. Su
total diario (`precipitation_sum`) suma de 0:00 a 23:00 y puede no coincidir.

### Widget

La costa con la ciudad elegida en la app, la temperatura, el cielo y las 24 barras. Todos los widgets
muestran la misma ciudad. Por defecto, 4×2 celdas; se puede cambiar de tamaño.

- Tocar el paisaje abre la app. Tocar una barra enseña su hora durante un minuto o algo más y luego vuelve
  a «Ahora».
- Hasta 4 imágenes que pasa un `ViewFlipper`: de noche, una vuelta del faro; de día, el oleaje de ida y vuelta.
  Con el paisaje parado en los ajustes, una sola.
- Pinta lo que hay guardado y, si tiene más de 30 minutos, pide otro pronóstico con `JobScheduler`, que
  espera a que haya red. Se repinta al salir de la app y en cada hora en punto de la ciudad, sin despertar el
  móvil: Android puede retrasarlo unos 15 minutos.
- Lleva el frailecillo y su consejo. Si los textos no dejan sitio, se quita el bocadillo y, en los más pequeños,
  también el frailecillo.
- Con datos de 3 horas o más dice de cuándo son. Sin datos: «Consultando el tiempo…», «Sin datos» o, si no hay red,
  «Sin conexión ni datos guardados».
- Está hecho con `RemoteViews`, sin Glance: todo es una imagen propia y no hace falta otra dependencia.
- Android rechaza cada widget cuyas imágenes ocupen más de 1,5 pantallas y no dice de cuál: en un móvil con dos
  resoluciones puede ser la que no está en uso. `WidgetPictures` toma la menor y deja un 10 % libre. Según el tamaño, 4, 3,
  2 o 1 imágenes y, si ni una cabe, una con menos tonos (RGB 565). Si aun así Android la rechaza, prueba con menos.
- Las imágenes miden siempre lo mismo que el widget: nada las escala y los píxeles quedan nítidos.
- Un fallo del widget se anota en el log (`CaboLumeWidget`) y no cierra la app ni afecta a los demás widgets.

### Idiomas

Inglés (`values/`, por defecto) y español (`values-es/`). Los móviles en catalán, gallego, euskera o
asturiano ven el español: Gradle copia los textos al compilar. `R.string.language` decide el formato de
números y fechas, y el idioma de los nombres de las ciudades nuevas; las ya guardadas no cambian.

### Ajustes

Mientras el usuario no los cambia, las unidades son las del país del móvil (°F y mph en Estados Unidos, mph
en el Reino Unido) y el reloj, el del sistema. Con mph, la visibilidad va en millas.

Temperatura (°C, °F), viento (km/h, m/s, mph, nudos), reloj (24 o 12 h), paisaje animado y vibración. Se
guardan en el mismo DataStore que la ciudad. Con el paisaje parado, la escena solo se redibuja al cambiar la
hora o el clima. `Formats` hace las conversiones, siempre desde el valor con decimales.

## Escenas

La fase depende de la hora y de la salida y puesta del sol del pronóstico.

| Fase | Desde | Hasta | Horas con los datos falsos |
|---|---|---|---|
| Amanecer | salida − 1 h | salida + 1,5 h | 6, 7, 8 |
| Día | fin del amanecer | puesta − 1,5 h | 9 a 18 |
| Atardecer | puesta − 1,5 h | puesta + 0,75 h | 19, 20 |
| Noche | resto | | 21 a 5 |

Animaciones: reflejo del astro, oleaje, espuma, velero, gaviotas, nubes, hierba, estrellas y haz
del faro (solo de noche, un giro cada 7 s). La lámpara se enciende en toda fase que no sea día.

Nublado, niebla, lluvia, tormenta y nieve tienen paleta y luz propias en cada fase: las del amanecer y el
atardecer son las de día teñidas y, al atardecer, con las ventanas encendidas. Solo la niebla deja ver el sol o
la luna, con menos luz. «Nubes y claros» añade cúmulos grandes al cielo despejado.

La luna tiene la fase del día (`Moon.cycle`) y, cuanto más fina, menos alumbra el cielo y el mar. En el
hemisferio sur se ve al revés.

- Nieve de día: nubes oscuras para que se vean los copos y el faro no necesite un cerco. La casa tiene las
  ventanas apagadas y el suelo limpio alrededor, para no confundirse con la nieve.
- Bajo los textos, los copos y las gotas ganan fuerza cada uno a una altura, sin línea de corte.

## Paletas

Tonos de 0 (tinta) a 4 (brillo). Los intermedios se obtienen con Bayer 4×4.

| Fase | Tinta | Sombra | Medio | Claro | Brillo | Página | Sombra de página |
|---|---|---|---|---|---|---|---|
| Amanecer | `2B2A4C` | `74375A` | `B04157` | `F6A07C` | `FFEBC6` | `F3C9A9` | `E3A48C` |
| Día | `0E3548` | `115578` | `1672A6` | `7CCAD2` | `FEF5DC` | `EAE2C2` | `C3CBB8` |
| Atardecer | `2A1623` | `66202C` | `AB342B` | `F2933B` | `FFE09A` | `EFB470` | `D78F56` |
| Noche | `081328` | `1A385E` | `336690` | `74AABF` | `F8E7B6` | `182E48` | `0E1F35` |
| Nublado, día | `17303D` | `2F4F60` | `4F7183` | `A3BDC2` | `F6F1DF` | `CFD3C8` | `AEB8B2` |
| Nublado, noche | `0B1422` | `1D3146` | `3B566C` | `83A0AE` | `EDE3C6` | `1F2F40` | `131F2E` |
| Niebla, día | `2C3A40` | `4A5D62` | `607375` | `B9C4BD` | `FBF6E6` | `DAD9CB` | `BCC1B6` |
| Niebla, noche | `121A24` | `2A3843` | `485A64` | `94A5A8` | `EFE8D2` | `2B3842` | `1C2630` |
| Lluvia, día | `10222C` | `24424F` | `3B6370` | `86AAA9` | `EEE8CD` | `9DB0A8` | `7D948F` |
| Lluvia, noche | `07111C` | `142C3D` | `2A4B5E` | `6C92A0` | `E6E0C4` | `142531` | `0B1722` |
| Tormenta, día | `14162A` | `2B2F4C` | `474C70` | `9498B0` | `FFF1B8` | `8E92A6` | `6F7390` |
| Tormenta, noche | `080817` | `1B1B38` | `35355C` | `7F82A6` | `FBE9A8` | `191A30` | `0E0E20` |
| Nieve, día | `22384F` | `41607D` | `54748F` | `BFD6E3` | `FBFBF6` | `E3EAEC` | `C2D0D8` |
| Nieve, noche | `0E1830` | `243A5C` | `40608A` | `9DB9D6` | `F7F6EE` | `26395A` | `17243D` |
| Nublado, amanecer | `1F2E43` | `49465E` | `745F72` | `CBAFA0` | `F9EFD6` | `E0CEB9` | `C8AEA0` |
| Nublado, atardecer | `1B212C` | `3D3442` | `674D53` | `B4936C` | `FAEAC2` | `C5AB87` | `AC8F72` |
| Niebla, amanecer | `2C3544` | `575160` | `78646C` | `D1B6A4` | `FCF3DC` | `E4D3BE` | `CBB6A6` |
| Niebla, atardecer | `262830` | `4A3F46` | `6B5251` | `B99A74` | `FCEECC` | `C8B190` | `B0977B` |
| Lluvia, amanecer | `182436` | `3C3F52` | `5F5968` | `B2A697` | `F3E9CB` | `BFBAA8` | `A59A8E` |
| Lluvia, atardecer | `161A24` | `34303B` | `56494E` | `9F8D6A` | `F4E5BC` | `AA9C7E` | `918068` |
| Tormenta, amanecer | `1B1C34` | `413150` | `674968` | `BA9B9C` | `FFEFBC` | `B5A8A7` | `9C868E` |
| Tormenta, atardecer | `181323` | `382539` | `5D3C4E` | `A6846E` | `FFEBAE` | `A28E7D` | `8A7068` |
| Nieve, amanecer | `25344E` | `505473` | `6E657F` | `D3C2BD` | `FCF6E8` | `E9DED3` | `CEC0BC` |
| Nieve, atardecer | `20283A` | `434358` | `615563` | `BAA58E` | `FCF3DA` | `CCBBA5` | `B2A191` |

El texto cumple un contraste de 4,5:1 sobre su fondo; lo comprueba `ScenePaletteTest`.

## Transiciones

- **Paleta**: barrido tramado de 420 ms desde el cursor, continuo entre tarjeta y página. Salta al
  cambiar la fase, el clima o ambos, y mientras dura se dibujan las dos escenas. Si llega otro
  cambio a mitad, el barrido en curso acaba al doble de velocidad y luego empieza el siguiente.
  Las barras y el texto cambian con un fundido de color.
- **Temperatura**: cuentakilómetros. Al subir, el dígito entra por abajo; al bajar, por arriba.
- **Icono**: cambio tramado de 220 ms. Si llega otro a mitad, espera a que acabe.

## Motor

- `SceneRenderer`: entra `SceneInput` (hora, tiempo, aspecto actual y anterior, y barrido) y sale un
  `PixelBuffer`. Sin Android ni Compose. Misma entrada, mismo resultado.
- `SceneLook` es el aspecto: fase, clima y postura del frailecillo. Las dos primeras deciden la paleta (`ScenePalette`) y la luz (`SceneStyle`).
- `SceneGeometry` guarda las medidas del paisaje (faro, casa, islotes y velero) y el haz del faro. Las
  capas las leen de ahí; ninguna las repite.
- La escena son capas (`SceneLayer`) que pintan de atrás adelante en un `SceneCanvas`: cielo,
  estrellas, astro y nubes sueltas, **nubes cerradas**, **rayos**, gaviotas, tierra lejana, mar,
  **ondas de lluvia**, islotes, **niebla lejana**, acantilado, casa, faro, **nieve cuajada**, velero,
  **niebla cercana**, dunas, **lluvia o nieve cayendo** y frailecillo. En negrita, las del clima.
- `LookTransition` encadena los cambios de aspecto.
- `SceneAnimator` ejecuta el bucle en `Dispatchers.Default` cada 66 ms (~15 fps) mientras la
  actividad está al menos en `STARTED`. Con el paisaje parado, espera sin hacer nada a que algo cambie. La página solo se redibuja cuando cambia la paleta.
- `PixelSurface` alterna tres bitmaps para no escribir en el que está en pantalla.
- Cielo, tierra lejana, acantilado y mar guardan su último dibujo y lo reutilizan mientras no cambie nada de lo que
  dependen. El haz del faro se suma encima del cielo guardado.
- El mar, lo más caro, tiene su propio reloj (`SceneInput.seaSeconds`): `SceneAnimator` lo mueve en fotogramas alternos
  (~7,5 veces por segundo) y el resto de la escena sigue a ~15 fps. Frente a moverlo siempre, en esos fotogramas cambia
  de media un 1,5 % de sus celdas.
- Cada fotograma repinta la ventana entera. Los textos y las formas que no cambian con la escena llevan `KEPT_AS_IMAGE`,
  que los guarda como imagen.
- El desplazamiento de los dígitos y el cursor va a la frecuencia de la pantalla.

## Decisiones menores

- Madrid hasta que se elige otra ciudad. «Cabo Lume» es también la ciudad inventada de los datos falsos, que
  solo se usan en los tests.
- El sol recorre la mitad izquierda para no quedar tras el acantilado ni los dígitos.
- La luna se dibuja delante de las nubes: una nube oscura encima parecía un mordisco.
- El sol y la luna no suben por encima del título: en tarjetas cortas lo tapaban (`textBottom`).
- Los textos con sitio justo usan `fixedLine`. En algunos móviles el espacio viene de otra fuente y
  Android agranda esas líneas aunque se fije `lineHeight`: «Sáb 26» bajaba y su temperatura se cortaba.
- `LetterFont` arregla la causa en toda la app desde Android 12: si el espacio y las letras vienen de fuentes distintas,
  pone delante la de las letras. `fixedLine` sigue para versiones anteriores.
- Compose 1.13 obliga a compilar con el SDK 37.1 o posterior; se usa 37.2.
- Los móviles (menos de 600 dp de ancho mínimo) van siempre en vertical. Las tabletas giran: en
  horizontal la tarjeta se centra y se reduce.

## Rendimiento

Arrastre rápido (8 arrastres de 700 ms entre las 22 h y las 5 h, ida y vuelta) en release, AVD
`Pixel_10_Pro`, medido el 2026-12-23 con `gfxinfo`. Tres repeticiones, cerrando la app entre ellas.

| Medida | Hilo de interfaz, mediana (p90) | Fotograma, percentil 50 (p90) | Tarde |
|---|---|---|---|
| Referencia, AVD anterior | 10 ms (27) | 40 ms (73) | 39 % |
| AVD nuevo, 1 | 1,3 ms (1,8) | 19 ms (21) | 0 % |
| AVD nuevo, 2 | 1,0 ms (1,5) | 17 ms (17) | 0 % |
| AVD nuevo, 3 | 0,9 ms (1,4) | 17 ms (18) | 0 % |

- AVD nuevo: 6144 MB de RAM (5,8 GiB visibles en Android), 4 núcleos, GPU `host` y
  CPU acelerada con WHPX. Arranque en frío.
- AVD anterior: 3072 MB en uso (el `config.ini` pedía 2048), 4 núcleos y la misma GPU en `host`.
  La referencia se tomó justo después de compilar, sin esperar a que bajara la carga.
- No se ha separado cuánto aporta la RAM, el arranque en frío y la espera. La app no ha cambiado.
- En reposo, con la escena a ~15 fps, `gfxinfo` marca tarde casi el 100 % de los fotogramas
  (149 de 149 y 148 de 149 en 10 s), con percentil 50 de 17 ms; el criterio `legacy` da 3–6 %.
  No es trabajo de más: el hilo de interfaz tarda 0,2 ms de mediana (p90 0,3). El emulador avisa de
  que la GPU ha terminado unos 16 ms después de entregar el fotograma, tanto en reposo como al
  arrastrar. Con fotogramas sueltos a ~15 fps el plazo es de 16,7 ms y se pasa por ~1 ms; con
  fotogramas seguidos, al arrastrar, es de 33,3 ms y sobra. No se corrige nada en la app. Falta
  comprobar que no ocurre en un móvil real.
- Con las paletas del clima (tres repeticiones de 8 arrastres, que cruzan lluvia, tormenta y niebla):
  0,9 ms de mediana en el hilo de interfaz (p90 1,5–1,6) y 0 % de fotogramas tarde.
- Con datos reales (Tokio, 2026-12-23, tres repeticiones de 8 arrastres en release): 1,0–1,1 ms de
  mediana en el hilo de interfaz (p90 1,8–2,1) y 1 fotograma tarde de 1055.
- Tras los retoques visuales (Tokio despejado, 2026-12-24, tres repeticiones de 8 arrastres en release):
  1,2–1,5 ms de mediana en el hilo de interfaz (p90 2,2–2,6) y 0 fotogramas tarde de 1038.
- Con el frailecillo (Madrid, 2026-12-24, cuatro pares de 8 arrastres alternando con la v0.4.0): ese día el AVD iba más
  lento y no se repitió el 0 % ni con la v0.4.0. Las dos salen parecidas: 8,9 ms de media de las medianas en el hilo de
  interfaz (11,3 la v0.4.0) y 17 % de fotogramas tarde (16 %). No se ha encontrado qué frenaba el AVD.

### Móvil real

v0.5.1 publicada (APK de release, `versionCode` 7), instalada de cero el 2026-12-24 en un móvil con
Android 16, pantalla 1440×3216 a 120 Hz, densidad 640 (360 dp de ancho) y escala de letra 1,0. Madrid con datos reales,
móvil enchufado y batería entre 34,4 y 35,4 °C.

| Arranque en frío (`am start -W`, 5 veces) | Mediana | Intervalo |
|---|---|---|
| Tal como queda instalada (`verify`) | 269 ms | 262–383 ms |
| Compilada con `speed` | 235 ms | 232–253 ms |

El primer arranque tras instalar, aún sin datos guardados, tardó 802 ms. Todo lo que sigue es con `speed`.

| Arrastre (8 de 700 ms, app cerrada entre repeticiones) | Hilo de interfaz, mediana (p90) | Fotograma, percentil 50 (p90) | Tarde |
|---|---|---|---|
| 1 | 4,3 ms (5,9) | 14 ms (19) | 0 de 1568 |
| 2 | 3,6 ms (5,5) | 12 ms (15) | 0 de 1516 |
| 3 | 3,4 ms (5,6) | 12 ms (15) | 0 de 1506 |

- El hilo de interfaz sale de los últimos 120 fotogramas de cada repetición (`framestats`); el resto, del resumen de `gfxinfo`.
- CPU en reposo, con la app a la vista y la escena animada (tres ventanas de 60 s, `/proc/<pid>/stat`): 38,3, 39,5 y
  40,4 % de un núcleo (el móvil tiene 8). En una muestra de `top`, el hilo que más gasta es `DefaultDispatch`, donde se
  dibuja la escena (26 %), y después `RenderThread` (7 %).
- CPU en segundo plano (tres ventanas de 60 s): 0,10, 0,00 y 0,02 %. Sin servicios, trabajos ni alarmas (no hay widget puesto).
- Memoria en primer plano: 39 MiB de PSS (187 MiB de RSS), con 4,6 MiB de gráficos. En segundo plano: 20 MiB de PSS y
  5 MiB en swap (163 MiB de RSS). Una medida de cada.
- Sin medir: batería gastada y widget.

#### CPU en reposo, v0.5.1 y v0.5.2

Mismo móvil y día, Madrid de noche y despejado. Dos copias de release con `speed`, alternadas en 4 rondas de 12 s, con el
tiempo en cada frecuencia de `/proc/<pid>/task/*/time_in_state`.

| Medida (media) | v0.5.1 | v0.5.2 | Cambio |
|---|---|---|---|
| Tiempo de un núcleo | 36,0 % (30,8–38,5) | 20,9 % (19,5–22,2) | −42 % |
| Ciclos por segundo | 333 millones | 144 millones | −57 % |
| Hilo de la escena | 15,4 % | 10,1 % | −34 % |
| `RenderThread` | 12,0 % | 5,3 % | −56 % |

- El tiempo baja menos que los ciclos porque, con menos trabajo, Android baja la frecuencia (de 930 a 690 MHz de media).
  No se ha llegado a la mitad en tiempo de núcleo.
- La escena, fijada a los núcleos pequeños: de 36,5 a 6,9 ms por fotograma en noche despejada, de 38,0 a 12,4 con lluvia
  y de 41,5 a 15,4 con niebla, sin contar aún el reloj del mar.
- 636 fotogramas de todos los climas, idénticos píxel a píxel a los de la v0.5.1 con el mar al mismo reloj.
- Cadencia: un fotograma cada 66,7 ms de media. En reposo, el total de fotogramas de `gfxinfo` sale doble.
- Arrastre: 0 fotogramas tarde y percentil 50 (p90) de 12 ms (14) en las dos. Memoria: ~1 MiB más de PSS.

#### Capturas

Pantalla principal (ahora, 5 h, 22 h, reproduciendo y otro día), detalles, próximos días, ajustes y favoritos vacío.
No se ha cortado ningún texto.

- **Interlineado agrandado** (corregido en la v0.5.2 con `LetterFont`): la fuente principal de este móvil es un paquete de
  emojis, sin letras ni espacio. Android saca las letras de Roboto y el espacio de Noto Sans Myanmar, casi el doble de
  alta, y agranda las líneas con espacios aunque se fije `lineHeight`. Revisado en el bocadillo, detalles, próximos días,
  ajustes y favoritos vacío.
- **Buscador con texto** (v0.5.2): resultados, nombre con espacio, sin resultados, borrar, final de la lista y elegir una
  ciudad. Sin fallos.

- **Widget** (corregido en la v0.5.3): la v0.5.1 se cerraba al pintarlo. El móvil usa 1440×3216, pero Android cuenta con
  1080×2412: el tope es de 15 629 760 bytes y cuatro imágenes de 1248×792 ocupan 15 814 656.
  Comprobado en el móvil al mínimo, mediano y máximo, sin errores en el log. Al máximo solo cabe una imagen
  (10 662 912 bytes) y el widget se queda fijo, sin animación.

No se han mirado la ubicación, sin conexión ni el paisaje con lluvia o nieve.

## Fases

1. **Escena con datos falsos** (hecha): lo descrito arriba.
2. **Clima en la escena** (hecha): paletas, transición, nubes, niebla, lluvia, tormenta y nieve.
3. **Datos reales** (hecha, con ubicación y 16 días): Open-Meteo con Ktor, caché con DataStore, buscador de
   ciudades, carga y errores.
4. **Widget** (hecha), con `RemoteViews`.
5. **Lanzamiento**: nombre, clave de firma propia, repositorio público y promoción.
