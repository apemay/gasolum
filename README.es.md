<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Precios oficiales de carburante y desvíos reales calculados en el móvil en el sur de Europa.**

La app oficial Gasolum es y seguirá siendo gratuita, sin anuncios, pagos ni solicitud de donaciones.

Android nativo · código abierto (GPLv3) · sin anuncios, sin rastreadores, sin servidores propios.

**Español** · [**English**](README.md)

[![Descargar APK](https://img.shields.io/badge/Descargar-APK-2E7D32?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)

[![Última versión](https://img.shields.io/github/v/release/apemay/gasolum?include_prereleases&style=flat-square)](https://github.com/apemay/gasolum/releases/latest)
[![Licencia GPLv3](https://img.shields.io/badge/licencia-GPLv3-2E7D32?style=flat-square)](LICENSE)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)


</div>

---

## ¿Por qué Gasolum? *(Sí, otra app de precios de carburante)*

Hay decenas de apps de precios de carburante en Android. La mayoría comparte los mismos problemas: **anuncios a pantalla completa cuando tienes prisa**, **SDK de rastreo** y **distancias «en línea recta»** que te mandan a dar un desvío de 15 minutos para ahorrar dos céntimos por litro.

**Gasolum se creó para solucionarlo:**

- **Desvíos reales, no mentiras en línea recta.** Una gasolinera a 300 metros al otro lado de la mediana de una autovía puede costarte 10 minutos. Gasolum calcula el tiempo y la distancia extra reales de salir de tu ruta, repostar y volver a ella directamente en tu móvil. Las rutas se calculan en local con BRouter, así que, una vez cacheados los segmentos necesarios, el cálculo de rutas y desvíos funciona sin conexión.
- **Sin anuncios, cuentas ni rastreo.** Abre la app, consulta el precio y conduce. Cero telemetría, cero analíticas y ningún servidor propio que recoja tus rutas o tu ubicación.
- **Pensada para viajes transfronterizos.** Un mapa unificado con precios oficiales de **España, Francia, Portugal, Italia, Eslovenia y Croacia**; no necesitas instalar otra app local cada vez que cruzas una frontera.
- **Rutas sin conexión, calculadas en local.** Las rutas y los desvíos se calculan en local con BRouter una vez cacheados en el dispositivo los segmentos de carretera necesarios. La búsqueda de municipios y gasolineras funciona sin conexión; la de calles requiere el índice opcional de calles sin conexión. Las teselas del mapa y los precios oficiales actualizados siguen necesitando conexión.
- **Opciones de ruta a tu medida.** Evita peajes, autopistas, autovías, caminos sin asfaltar y ferris. Son preferencias fuertes y se aplican a la ruta base y a todos los desvíos, no a la lista de gasolineras.
- **Nativa, rápida y de código abierto.** Escrita desde cero en Kotlin y Jetpack Compose (Material 3) con MapLibre. Licencia **GPLv3**.

## Países disponibles

Precios de carburante en directo descargados directamente de fuentes oficiales, sin servidores intermediarios:

<div align="center">
  <img src="docs/assets/countries-map.png" alt="Mapa de Europa con España, Francia, Portugal, Italia, Eslovenia y Croacia destacados" width="680" /><br/>
  <sub>Mapa: Natural Earth (dominio público).</sub>

<br/>

| País | Fuente oficial de datos | Estado |
| :--- | :--- | :---: |
| 🇪🇸 **España** | MITECO (Geoportal Gasolineras) | ✅ Soportado |
| 🇫🇷 **Francia** | Roulez-Éco (prix-carburants.gouv.fr) | ✅ Soportado |
| 🇵🇹 **Portugal** | DGEG (Preços dos Combustíveis) | ✅ Soportado |
| 🇮🇹 **Italia** | MIMIT (Osservaprezzi Carburanti) | ✅ Soportado |
| 🇸🇮 **Eslovenia** | Goriva.si / Ministerio de Medio Ambiente | ✅ Soportado |
| 🇭🇷 **Croacia** | MZOE (Ministarstvo gospodarstva) | ✅ Soportado |

</div>

**¿Por qué estos 6 países?** Gasolum no tiene servidores propios y nunca te pide claves API personales, así que solo integra portales oficiales con acceso abierto y directo desde tu móvil. Países como Alemania (que requiere una clave personal de TankerKönig) o Reino Unido (que requiere credenciales OAuth y una IP británica) quedan fuera para mantener la app sin servidores y privada, mientras que la mayoría de los demás simplemente carecen de una fuente oficial de datos abiertos. Las fuentes europeas adicionales revisadas en 2026 están documentadas en [`docs/country-expansion.md`](docs/country-expansion.md). La disponibilidad de las fuentes se vigila con un [healthcheck diario](docs/healthcheck.md) que envía un correo al responsable tras dos días consecutivos de fallo.


## Más funciones incluidas

- **Vehículos y repostajes:** Gestiona varios vehículos (consumo, capacidad del depósito y repostaje habitual), registra tus repostajes y consulta el ahorro estimado frente al precio medio local.
- **Descuentos de carburante personalizados:** Crea reglas locales por marca o por una gasolinera concreta. Usa importes fijos en €/L o porcentajes, todos los combustibles o una selección y una excepción o exclusión por estación. Los precios finales se usan en el mapa, la lista, la ruta y los repostajes.
- **Tour guiado inicial:** Un recorrido de cuatro pasos explica los controles principales en el primer uso; puedes repetirlo desde **Ajustes → Acerca de → Guía rápida**.
- **Datos y privacidad en un solo lugar:** Ajustes reúne permisos, controles de datos en línea y sin conexión, consultas a OpenStreetMap, descargas de mapas y rutas, copias de seguridad y gestión de caché.
- **Colores de precio inteligentes:** Destaca las gasolineras baratas y caras usando la escala propia de cada país o una escala unificada al cruzar fronteras.
- **Precios opcionales en el mapa:** Muestra el precio final del combustible principal como un bocadillo compacto unido a cada pin, con descuentos incluidos. Desactivado por defecto.
- **Intercambio de ruta y navegador:** Invierte origen y destino con un toque y elige qué aplicación de navegación instalada abre una gasolinera.
- **Vista previa del desvío:** Al abrir una gasolinera en una ruta se muestran la ruta base y el desvío: los tramos compartidos usan el degradado verde, el tramo evitado es gris y el nuevo desvío es azul. Al cerrar la ficha, la gasolinera sigue seleccionada en el mapa, con un contorno en el pin y símbolos de bifurcación y reencuentro.
- **Historial de precios:** Gráfica de 30 días para gasolineras españolas y archivo público opcional de respaldo para España, Francia e Italia cuando falla una fuente oficial.
- **Servicios de OpenStreetMap (opcional):** Consulta si una estación tiene aseos, tienda, lavado, aire, agua o acceso para autocaravanas (desactivado por defecto; más detalles en [Privacidad](#privacidad)).

## Capturas de pantalla

<div align="center">
<table>
<tr>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/1_mapa.png" alt="Mapa y gasolineras cercanas" width="240" /></td>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/2_lista.png" alt="Listado de gasolineras" width="240" /></td>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/3_ficha.png" alt="Ficha de gasolinera" width="240" /></td>
<td><img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/4_ruta.png" alt="Desvíos en ruta" width="240" /></td>
</tr>
</table>
</div>

## Archivo de precios de respaldo

Gasolum descarga normalmente los precios directamente de las fuentes oficiales.
Como red de seguridad opcional, la app puede usar una rama pública de solo
datos de este repositorio cuando una fuente oficial falla o devuelve una
respuesta vacía.

El archivo contiene únicamente instantáneas de estaciones y precios de fuentes
cuyos términos permiten redistribuirlos: MITECO (España, CC BY 4.0), Roulez-Éco
(Francia, Licence Ouverte 2.0) y MIMIT (Italia, IODL 2.0). No sustituye a las
fuentes oficiales. La rama de datos tiene su propio README con fuentes,
licencias y atribución.

Portugal, Eslovenia y Croacia **no** están incluidos todavía en el archivo
público: sus términos no permiten claramente la redistribución, así que la app
sigue descargándolos directamente de sus portales oficiales. Podrán añadirse
cuando se confirmen los términos. Esto afecta solo al archivo opcional, no a las
conexiones oficiales en directo.



Los pines del mapa y la ficha de la gasolinera pueden mostrar el logotipo de la
marca en lugar del icono genérico de surtidor. Los logotipos van incluidos en la
app; Gasolum no descarga logotipos ni llama a ningún servicio de logotipos en
tiempo de ejecución. Solo se incluyen logotipos con una licencia documentada de
dominio público, CC0, CC BY 3.0 o CC BY-SA 4.0. La atribución y los enlaces de
licencia aparecen en la pantalla Acerca de la app y en BRAND_LOGOS.md. Las marcas
sin logotipo conservan el icono genérico. Puedes desactivar todos los logos de
marca en **Ajustes → Mapa → Mostrar logos de marcas** para usar solo el icono
genérico.

Los nombres y logotipos de marca son propiedad de sus titulares y se muestran
solo para identificar la marca de la estación; su uso no implica respaldo. Las
fuentes, licencias y el procedimiento para retirarlos están en
[BRAND_LOGOS.md](BRAND_LOGOS.md).


## Privacidad

Gasolum no tiene cuentas, anuncios, rastreadores ni servidores propios. Todo se queda en tu dispositivo:

- **Ubicación:** solo se usa para centrar el mapa y encontrar gasolineras cercanas; nunca se envía a ningún sitio.
- **Rutas y desvíos:** se calculan 100 % en local con **BRouter** una vez descargados los segmentos de navegación. Tus rutas nunca salen del móvil.
- **Red:** se usa estrictamente para descargar precios oficiales, teselas de mapa (OpenFreeMap con esquema OpenMapTiles / Esri satélite), búsquedas opcionales de direcciones con Photon, el archivo opcional de respaldo de precios en GitHub y —solo si se activa— consultas de servicios de OpenStreetMap mediante Overpass. Estos servicios reciben tu IP y, en el caso de Overpass, las coordenadas de la gasolinera; las consultas opcionales se pueden desactivar en Ajustes. Los logotipos de marca van incluidos en la app; no generan peticiones de red.
- **Copias de seguridad:** archivos JSON exportados e importados localmente mediante el selector de archivos de Android. Incluyen ajustes, favoritos, estado de navegación, vehículos, historial de repostajes y reglas de descuento.


## Instalación

### Descarga
Consigue el APK firmado en **[GitHub Releases](https://github.com/apemay/gasolum/releases/latest)** (con sumas de verificación `SHA-256`) o sigue las actualizaciones con **[Obtainium](https://obtainium.imranr.dev)**. El envío a IzzyOnDroid está preparado para la 1.1.0. F-Droid exige seis meses de desarrollo público; consulta [`docs/publishing.md`](docs/publishing.md) para los plazos y la lista de inclusión.

### Compilar desde el código
Requiere **JDK 21** y **Android SDK 36**.

```sh
./gradlew :app:assembleDebug
```

Consulta [`docs/publishing.md`](docs/publishing.md) para las compilaciones firmadas de lanzamiento, y [`AGENTS.md`](AGENTS.md) o [`docs/`](docs/) para la arquitectura del proyecto.


## Contribuir

¡Las contribuciones y las sugerencias son bienvenidas!

- **Errores y solicitudes de nuevas funciones:** abre una incidencia en **[GitHub Issues](https://github.com/apemay/gasolum/issues)**.
- **Fuentes oficiales:** informa de fuentes caídas o propón portales gubernamentales abiertos para nuevos países mediante una incidencia.
- **Traducciones:** la interfaz ya está disponible en 7 idiomas: English, Español, Français, Hrvatski, Italiano, Português y Slovenščina. Ayuda a mejorar las traducciones existentes o a añadir más abriendo una incidencia.



## Licencia

Gasolum es software libre con licencia **[GNU GPL v3.0](LICENSE)**. El nombre y el logotipo están cubiertos por la [política de marca](TRADEMARK.md). Los logotipos de marcas de terceros se documentan en [BRAND_LOGOS.md](BRAND_LOGOS.md).

---

<sub>Gasolum es un proyecto independiente de código abierto y no está afiliado con ningún organismo oficial, marca de carburante, proveedor de datos ni servicio externo de mapas o rutas mencionado.</sub>
