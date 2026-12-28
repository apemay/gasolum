<div align="center">

<img src="docs/assets/gasolum-icon.png" alt="Gasolum" width="112" />

# Gasolum

**Precios oficiales de carburante y desvíos reales por carretera en el sur de Europa, calculados directamente en tu móvil.**

La aplicación oficial Gasolum es y seguirá siendo gratuita: sin anuncios ni pagos.

Android nativo · Código abierto (GPLv3) · Sin anuncios, sin rastreadores, sin servidores propios.

**Español** · [**English**](README.md)

[![Descargar APK](https://img.shields.io/badge/Descargar-APK-2E7D32?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)

[![Última versión](https://img.shields.io/github/v/release/apemay/gasolum?include_prereleases&style=flat-square)](https://github.com/apemay/gasolum/releases/latest)
[![Licencia GPLv3](https://img.shields.io/badge/licencia-GPLv3-2E7D32?style=flat-square)](LICENSE)
[![Android 8+](https://img.shields.io/badge/Android-8%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/apemay/gasolum/releases/latest)


</div>

---

## ¿Por qué Gasolum? *(Sí, otra aplicación de gasolineras)*

Hay decenas de aplicaciones de precios de carburante en Android, y casi todas comparten los mismos problemas: anuncios a pantalla completa cuando tienes prisa, rastreadores ocultos y distancias «en línea recta» que te hacen dar un rodeo de 15 minutos para ahorrar dos céntimos por litro.

Gasolum nació para solucionarlo:

- **Desvíos reales, sin trampas en línea recta.** Una gasolinera a 300 metros al otro lado de una autovía puede costarte 10 minutos de rodeo. Gasolum calcula el tiempo y la distancia extra reales de salir de tu ruta, repostar y volver a ella.
- **Cálculo 100 % local y sin conexión.** Tanto las rutas como los desvíos se calculan en tu teléfono mediante BRouter. Una vez descargados los segmentos de carretera de tu zona, funciona sin internet. La búsqueda de municipios y estaciones también funciona sin conexión; la de calles requiere descargar el índice opcional. Las teselas del mapa y los precios oficiales actualizados siguen necesitando conexión.
- **Sin anuncios, cuentas ni rastreo.** Abre la aplicación, mira el precio y conduce. Cero telemetría, cero analíticas y ningún servidor propio recopilando tus trayectos o tu ubicación.
- **Pensada para cruzar fronteras.** Un único mapa con precios oficiales de España, Francia, Portugal, Italia, Eslovenia y Croacia, sin tener que cambiar de aplicación al viajar.
- **Rutas a tu medida.** Evita peajes, autopistas, autovías, caminos sin asfaltar o ferris según tus preferencias (se aplican tanto a la ruta base como a todos los desvíos).
- **Caché inteligente de rutas.** Tu última ruta y sus desvíos se guardan en local para restaurarse al instante al volver a abrir la aplicación, recalculándose solo si cambias algún parámetro, los segmentos cacheados o los datos de precios.
- **Nativa, ligera y abierta.** Desarrollada desde cero en Kotlin y Jetpack Compose (Material 3) con MapLibre bajo licencia GPLv3.

## Países disponibles

Precios descargados directamente desde portales gubernamentales abiertos, sin intermediarios:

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

**¿Por qué estos 6 países?** Como Gasolum no tiene servidores propios ni te pide claves API personales, solo integra fuentes oficiales de acceso público directo. Países como Alemania (que exige clave personal de TankerKönig) o Reino Unido (que requiere credenciales OAuth e IP británica) quedan fuera para mantener la aplicación privada y sin configuración técnica, mientras que otros países europeos aún no publican datos abiertos. Las fuentes europeas adicionales revisadas en 2026 están documentadas en [`docs/country-expansion.md`](docs/country-expansion.md). El estado de los portales se comprueba automáticamente cada día para detectar caídas de servicio; consulta el [healthcheck](docs/healthcheck.md).

## Funciones principales

### Ahorro, vehículos y descuentos

- **Vehículos y repostajes:** Configura varios vehículos, registra tus cargas y calcula tu ahorro real frente a la mediana de tu zona, ruta o país.
- **Descuentos personalizados:** Crea reglas por marca o gasolinera (€/L o %) que se aplican directamente en el mapa, las listas y los cálculos de ruta.
- **Historial de precios:** Gráfica de evolución de los últimos 30 días para estaciones en España.

### Mapa y navegación

- **Vista clara del desvío:** Distingue al instante la ruta compartida (verde), el tramo evitado (gris) y el desvío (azul) con iconos direccionales.
- **Precios y colores inteligentes:** Muestra opcionalmente el precio neto junto al logo en cada pin y adapta la escala de colores por país o al cruzar fronteras.
- **Filtro rápido de precio máximo:** Oculta al instante con un deslizador las estaciones que superen el precio que marques.
- **Navegación flexible:** Invierte origen y destino con un toque y abre la gasolinera elegida en tu navegador GPS habitual.

### Datos, copias y privacidad

- **Frescura de precios verificable:** Consulta cuándo se actualizaron los datos de cada estación y revisa el estado de cada fuente en *Ajustes → Estado de fuentes*.
- **Copias de seguridad locales:** Exporta e importa vehículos, favoritos, historial, descuentos y ajustes en JSON, incluso al configurar la aplicación por primera vez.
- **Servicios de OpenStreetMap (opcional):** Comprueba si una estación dispone de aseos, tienda, lavado, aire, agua o acceso para autocaravanas.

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

## Archivo público de respaldo y logotipos

### Archivo de precios de respaldo

Por defecto, Gasolum descarga los precios directamente desde las fuentes oficiales. Como red de seguridad opcional, puede consultar una rama pública de solo datos en este repositorio si algún portal oficial falla o devuelve una respuesta vacía.

Este respaldo se actualiza cada 12 horas mediante GitHub Actions y contiene únicamente instantáneas de fuentes cuya licencia permite la redistribución: **MITECO** (España, CC BY 4.0), **Roulez-Éco** (Francia, Licence Ouverte 2.0) y **MIMIT** (Italia, IODL 2.0). No sustituye a las fuentes oficiales. Portugal, Eslovenia y Croacia no están incluidos todavía porque sus términos no autorizan claramente la redistribución, por lo que siempre se descargan directo de sus webs oficiales.

### Logotipos de marcas

Los pines del mapa y las fichas pueden mostrar el logotipo de cada cadena en lugar del icono genérico de surtidor. Todos los logos van empaquetados dentro de la aplicación (no se descargan de internet ni generan peticiones de red) y cuentan con licencia verificada de dominio público, CC0, CC BY 3.0 o CC BY-SA 4.0, detalladas en [BRAND_LOGOS.md](BRAND_LOGOS.md) y en *Acerca de la aplicación*. Puedes desactivarlos en **Ajustes → Mapa → Mostrar logos de marcas**.

Los nombres y logotipos pertenecen a sus respectivos titulares y se utilizan únicamente para identificar cada estación, sin que ello implique afiliación ni patrocinio alguno.

## Privacidad

Gasolum no tiene cuentas, anuncios, rastreadores ni servidores propios. Todo se queda en tu dispositivo:

- **Ubicación:** Se usa exclusivamente para centrar el mapa y buscar estaciones cercanas; nunca sale de tu dispositivo.
- **Rutas y desvíos:** Se calculan íntegramente en local con BRouter una vez descargados los segmentos de navegación.
- **Conexiones de red:** Se limitan a descargar precios oficiales, teselas de mapa (*OpenFreeMap* con esquema *OpenMapTiles* / *Esri* satélite), búsquedas opcionales de direcciones (*Photon*), el respaldo opcional de precios en GitHub y, solo si se activa, consultas de servicios mediante *Overpass* (OpenStreetMap).
- **Copias de seguridad:** Se guardan y restauran como archivos JSON locales mediante el selector nativo de Android.

## Instalación y contribución

### Descarga

Consigue el APK firmado en [GitHub Releases](https://github.com/apemay/gasolum/releases/latest) (con sumas de verificación SHA-256) o sigue las actualizaciones con [Obtainium](https://obtainium.imranr.dev). F-Droid y otras tiendas podrían llegar en el futuro; consulta [`docs/publishing.md`](docs/publishing.md).

### Compilar desde el código

Requiere JDK 21 y Android SDK 36 (`./gradlew :app:assembleDebug`). Consulta [`docs/publishing.md`](docs/publishing.md) para compilaciones firmadas, y [`AGENTS.md`](AGENTS.md) o [`docs/`](docs/) para la arquitectura del proyecto.

### Contribuir

¡Las contribuciones y sugerencias son bienvenidas!

- **Errores y mejoras:** Abre un *issue* en [GitHub Issues](https://github.com/apemay/gasolum/issues).
- **Fuentes oficiales:** Informa de portales caídos o propón nuevas fuentes gubernamentales abiertas abriendo un *issue*.
- **Traducciones:** La interfaz está disponible en 7 idiomas (*English, Español, Français, Hrvatski, Italiano, Português y Slovenščina*). Ayuda a mejorarlas o añadir más mediante un *issue*.

## Licencia

Gasolum es software libre publicado bajo licencia **GNU GPL v3.0**. El nombre y el logotipo están cubiertos por la [política de marca](TRADEMARK.md), y los logotipos de terceros se documentan en [BRAND_LOGOS.md](BRAND_LOGOS.md).

---

<sub>Gasolum es un proyecto independiente de código abierto y no está afiliado con ningún organismo oficial, marca de carburante, proveedor de datos ni servicio externo de mapas o rutas mencionado.</sub>
