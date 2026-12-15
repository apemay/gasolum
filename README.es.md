<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Precios oficiales de carburante y desvíos reales calculados en el móvil para España, Francia y Portugal.**

Android nativo · software libre (GPLv3) · sin anuncios, rastreadores ni servidores propios.

**Español** · [**English**](README.md)

[![Última versión](https://img.shields.io/github/v/release/apemay/gasolum?include_prereleases&style=for-the-badge)](https://github.com/apemay/gasolum/releases/latest)
[![Licencia GPLv3](https://img.shields.io/badge/licencia-GPLv3-2E7D32?style=for-the-badge)](LICENSE)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)

[![Descargar APK](https://img.shields.io/badge/Descargar-APK-2E7D32?style=for-the-badge&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-apemay-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/apemay)
[![GitHub Sponsors](https://img.shields.io/badge/GitHub-Sponsors-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/apemay)
[![Estrellas en GitHub](https://img.shields.io/github/stars/apemay/gasolum?style=for-the-badge&label=Estrellas%20en%20GitHub&logo=github&logoColor=white)](https://github.com/apemay/gasolum/stargazers)

</div>

---

## Por qué Gasolum

- **Desvío real, no una línea recta.** Calcula el tiempo y los kilómetros extra de salir de la ruta, repostar y continuar. BRouter se ejecuta en el móvil; no se usa ningún servidor de rutas.
- **Precios oficiales.** España (MITECO), Francia (Roulez-Éco) y Portugal (DGEG), descargados directamente por el teléfono.
- **Privacidad primero.** Sin cuentas, publicidad, analíticas, rastreadores ni servidores del proyecto. Tu ubicación no sale del dispositivo.
- **Offline donde importa.** Descarga regiones de mapa para buscar direcciones; las rutas y los desvíos se calculan en local.
- **Nativa y ligera.** Kotlin, Jetpack Compose, Material 3, MapLibre y BRouter. Android 8 o superior.

## Países disponibles

Gasolum cubre actualmente España, Francia y Portugal.

<div align="center">
  <img src="docs/assets/countries-map.png" alt="Mapa de Europa con España, Francia y Portugal destacados" width="520" /><br/>
  <sub>Mapa: Natural Earth (dominio público).</sub>
</div>

## El cálculo de rutas es local

El cálculo de rutas no usa ningún servidor público ni privado. Gasolum incluye BRouter y lo ejecuta en el propio dispositivo. Los segmentos locales de routing se descargan cuando hacen falta; a partir de ahí, las rutas y los desvíos se calculan offline. El origen, el destino y la ruta no salen del teléfono.

Las teselas del mapa, la descarga de precios y la búsqueda online opcional son funciones distintas; se explican en [Privacidad](#privacidad).

## Capturas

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

## Descarga

1. Abre la **[última versión](https://github.com/apemay/gasolum/releases/latest)**.
2. Descarga `gasolum-<versión>.apk` en tu móvil Android.
3. Ábrelo y permite la instalación desde fuentes desconocidas si Android lo solicita.
4. Opcionalmente, comprueba el `SHA-256` publicado con la release.

F-Droid e IzzyOnDroid están previstos después de la primera versión pública.

## Privacidad

Gasolum no tiene cuentas, anuncios, analíticas ni servidores propios.

- **Ubicación**: solo se usa para mostrar gasolineras cercanas y centrar el mapa. No se envía al proyecto.
- **Precios**: se descargan directamente de las fuentes oficiales indicadas.
- **Routing**: se calcula en local con BRouter. Ningún servidor público ni privado recibe el origen, el destino ni la ruta. Los segmentos locales de routing se descargan aparte.
- **Mapas**: OpenFreeMap (teselas vectoriales) o Esri World Imagery en modo satélite.
- **Búsqueda online**: es opcional y usa Photon. Se puede desactivar en Ajustes; la búsqueda offline funciona con regiones descargadas.
- **Copias de ajustes**: son archivos JSON creados y restaurados localmente mediante el selector de archivos de Android. El proyecto nunca las recibe.

## Apoyar el proyecto

Gasolum es software libre. Si te ayuda a ahorrar en la carretera, puedes apoyar su mantenimiento:

- [**Ko-fi**](https://ko-fi.com/apemay)
- [**GitHub Sponsors**](https://github.com/sponsors/apemay)
- [**Dale una estrella al repositorio en GitHub**](https://github.com/apemay/gasolum/stargazers)
- Comparte la app, informa de fallos o contribuye al código y a las traducciones.

## Compilar

Requisitos: JDK 21 y Android SDK 36.

```sh
./gradlew test
./gradlew lint
./gradlew :app:assembleDebug
```

La release firmada necesita un `keystore.properties` local; sin él, la build queda sin firmar. Consulta [`docs/publishing.md`](docs/publishing.md).

## Proyecto

- [`AGENTS.md`](AGENTS.md) — arquitectura, convenciones y roadmap
- [`docs/`](docs/) — decisiones, notas de routing y publicación
- [`LICENSE`](LICENSE) — GNU GPL v3.0

Gasolum no está afiliado a MITECO, Roulez-Éco, DGEG, OpenStreetMap, OpenFreeMap, MapLibre, BRouter ni Photon.
