# Brand logos

Gasolum may show a fuel brand's logo inside the white circle of a station pin
and next to the station name. Logos are shown **only to identify the brand of
that station**. They do not imply sponsorship, partnership, endorsement or any
affiliation with the brand owner.

The Gasolum source code is GPL-3.0-only. The logos are **third-party assets**
with their own rights and are not relicensed by the GPL. The files listed below
were selected because their copyright licence permits redistribution and because
their use is limited to nominative identification.

## How logos are obtained and stored

- Logos are **curated at development time**, not downloaded by the app.
- A new logo is only added after checking the source file's licence. The current
  set uses public-domain, CC0, CC BY 3.0 and CC BY-SA 4.0 files from Wikimedia
  Commons and [Simple Icons](https://simpleicons.org/).
- Attribution and licence links for the CC-licensed files are recorded below and
  shown in the app's About screen.
- The unmodified file (or a crop/scaled copy needed to fit the circle/tile) is
  saved as a PNG under
  `app/src/main/res/drawable-nodpi/logo_<brand>.png` (and an optional
  `logo_<brand>_pin.png` for a compact mark) and referenced from
  `BrandLogos`.
- The app performs **no logo network request**, no scraping and no logo API call.
- The setting **Settings → Map → Show brand logos** is on by default. When it is
  off, every pin uses the generic pump icon and station sheets show no logo.
  It does not use the brand websites at runtime. This keeps the APK offline,
  avoids extra network requests and avoids a logo changing without review.
- Source, licence and aliases are recorded in this file. A logo without a
  documented free licence is not bundled; the station keeps the generic pump
  icon and the detail sheet shows no logo.

OpenFuel's public brand catalogue was used only as a research aid to locate some
candidate Wikimedia files. No OpenFuel code, data or assets are copied or
bundled. The implementation is specific to Gasolum.

## Current logo set

| Brand / alias | Mark used | Source | Copyright licence / attribution |
|---|---|---|---|
| Repsol (also Repsol Butano, Campsa) | Full logo; compact symbol in pins | [File:Repsol 2025.svg](https://commons.wikimedia.org/wiki/File:Repsol_2025.svg) | Public domain |
| Moeve (also Cepsa) | Wordmark | [File:Moeve logo.svg](https://commons.wikimedia.org/wiki/File:Moeve_logo.svg) | Public domain |
| Galp | Wordmark | [File:Galp Logo 2024.svg](https://commons.wikimedia.org/wiki/File:Galp_Logo_2024.svg) | Public domain |
| Shell | Red wordmark; compact pecten in pins | [File:Shell 1994 wordmark.svg](https://commons.wikimedia.org/wiki/File:Shell_1994_wordmark.svg); [Simple Icons — shell](https://github.com/simple-icons/simple-icons/blob/develop/icons/shell.svg) | Public domain / CC0 1.0 |
| Q8 | Full logo; compact symbol in pins | [File:Q8 logo.svg](https://commons.wikimedia.org/wiki/File:Q8_logo.svg) | Public domain |
| Esso | Wordmark | [File:Esso textlogo.svg](https://commons.wikimedia.org/wiki/File:Esso_textlogo.svg) | Public domain |
| IP (also Api-Ip / API) | Logo | [File:IP Logo.svg](https://commons.wikimedia.org/wiki/File:IP_Logo.svg) | Public domain |
| Plenergy | Wordmark | [File:Plenergy.png](https://commons.wikimedia.org/wiki/File:Plenergy.png) | Public domain |
| Carrefour | Symbol | [Simple Icons — carrefour](https://github.com/simple-icons/simple-icons/blob/develop/icons/carrefour.svg) | CC0 1.0 |
| Intermarché | Symbol | [Simple Icons — intermarche](https://github.com/simple-icons/simple-icons/blob/develop/icons/intermarche.svg) | CC0 1.0 |
| Auchan | Symbol | [Simple Icons — auchan](https://github.com/simple-icons/simple-icons/blob/develop/icons/auchan.svg) | CC0 1.0 |
| E.Leclerc | Symbol | [Simple Icons — e.leclerc](https://github.com/simple-icons/simple-icons/blob/develop/icons/e.leclerc.svg) | CC0 1.0 |
| JET | Wordmark | [Simple Icons — jet](https://github.com/simple-icons/simple-icons/blob/develop/icons/jet.svg) | CC0 1.0 |
| Petronor | Wordmark | [File:Petronor logo 2024.png](https://commons.wikimedia.org/wiki/File:Petronor_logo_2024.png) | Public domain |
| Ballenoil | Logo | [File:Logo Ballenoil.svg](https://commons.wikimedia.org/wiki/File:Logo_Ballenoil.svg) | CC BY-SA 4.0 — Autopistero20502020 |
| Petroprix | Wordmark | [File:Logo Petroprix.svg](https://commons.wikimedia.org/wiki/File:Logo_Petroprix.svg) | CC BY-SA 4.0 — Autopistero20502020 |
| Avia | Logo | [File:AVIA International logo.svg](https://commons.wikimedia.org/wiki/File:AVIA_International_logo.svg) | Public domain |
| BonÀrea | Wordmark | [File:Logo-bonarea-agrupa.png](https://commons.wikimedia.org/wiki/File:Logo-bonarea-agrupa.png) | Public domain |
| Alcampo | Wordmark | [File:Alcampo.png](https://commons.wikimedia.org/wiki/File:Alcampo.png) | Public domain |
| Eroski | Wordmark | [File:Eroski logo.svg](https://commons.wikimedia.org/wiki/File:Eroski_logo.svg) | Public domain |
| Alves Bandeira | Wordmark | [File:Alves Bandeira logo.png](https://commons.wikimedia.org/wiki/File:Alves_Bandeira_logo.png) | Public domain |
| OZ Energia | Wordmark | [File:OZ Energia Logo.png](https://commons.wikimedia.org/wiki/File:OZ_Energia_Logo.png) | CC BY 3.0 — OZ Energia |
| Pingo Doce | Wordmark | [File:Pingo Doce logo.png](https://commons.wikimedia.org/wiki/File:Pingo_Doce_logo.png) | CC BY-SA 4.0 — 55polo55 |
| Eni (also Agip Eni) | Wordmark | [File:Eni wordmark.svg](https://commons.wikimedia.org/wiki/File:Eni_wordmark.svg) | Public domain |
| Agip | Wordmark | [File:Agip wordmark.svg](https://commons.wikimedia.org/wiki/File:Agip_wordmark.svg) | Public domain |
| INA | Wordmark | [File:Ina logo.svg](https://commons.wikimedia.org/wiki/File:Ina_logo.svg) | Public domain |
| Petrol | Logo | [File:Petrol d.d. logo.png](https://commons.wikimedia.org/wiki/File:Petrol_d.d._logo.png) | CC BY-SA 4.0 — Petrol |
| AGLA | Logo | [File:Logo Agla.svg](https://commons.wikimedia.org/wiki/File:Logo_Agla.svg) | CC BY-SA 4.0 — Autopistero20502020 |
| Meroil | Wordmark | [File:Logo Meroil.png](https://commons.wikimedia.org/wiki/File:Logo_Meroil.png) | Public domain |

Simple Icons' artwork is dedicated to the public domain under CC0 1.0; its
collection metadata is available at
<https://github.com/simple-icons/simple-icons>. The Shell pecten in pins was
recoloured red for contrast. A few logos were trimmed and, for the compact pin
versions, cropped or scaled; no other modifications were made. The CC-licensed
files were scaled to 330 px wide; those adapted copies remain under their
original CC licence. The original source files remain available at the links
above.

## Attribution for CC-licensed logos

The full licence texts are available at:

- CC BY-SA 4.0: <https://creativecommons.org/licenses/by-sa/4.0/>
- CC BY 3.0: <https://creativecommons.org/licenses/by/3.0/>

| Logo | Author credited by the source | Licence |
|---|---|---|
| Ballenoil | Autopistero20502020 | CC BY-SA 4.0 |
| Petroprix | Autopistero20502020 | CC BY-SA 4.0 |
| AGLA | Autopistero20502020 | CC BY-SA 4.0 |
| Petrol | Petrol | CC BY-SA 4.0 |
| Pingo Doce | 55polo55 | CC BY-SA 4.0 |
| OZ Energia | OZ Energia | CC BY 3.0 |

The same attribution and licence summary appears in the app's About screen.
Cepsa data is mapped to the Moeve logo because the company rebranded to Moeve.
Brands not listed here deliberately fall back to the generic station icon.

## Brands not included for legal reasons

Some large networks have no logo on Wikimedia Commons or Simple Icons with a
licence that clearly permits redistribution. They intentionally keep the
generic pin. Examples found during the search include BP, Prio, Tamoil,
Lukoil, DISA, Esclatoil, Freitas and Gaspe. Their brand names still appear as
text, but no logo is bundled.

The French official source does not expose a brand field, so logos cannot be
matched for French stations. The Slovenian source exposes a franchise ID and a
station name but not a brand string; Gasolum maps the known brand prefixes
(Petrol, Shell, MOL, INA, OMV, Maxen and Q8) for identification.

## Trademark notice and removal requests

The names, wordmarks and logos are trademarks or registered trademarks of their
respective owners. Their display in Gasolum is nominative use to identify the
operated station brand. It does not mean that the brand owner endorses,
sponsors or is affiliated with Gasolum.

If you are a brand owner and want a logo removed or changed, open an issue at
<https://github.com/apemay/gasolum/issues> or contact the maintainer through the
repository. The logo can be removed in the next release without affecting the
generic pins, station data or any other feature.

F-Droid and other stores can rebuild the app from the same source: the logo
files are bundled FLOSS assets with the licences above, and the app does not
download logos or use a proprietary logo service.
