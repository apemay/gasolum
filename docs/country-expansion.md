# Additional country review

This note records the 2026 review of possible additions to Gasolum. The current
six markets all use **EUR**, have station-level official data that the app can
download directly, and have licences compatible with the app's public
redistribution.

## Criteria

A new country must provide:

1. a station-level public API (or official structured feed) reachable from a
   phone without a personal API key or account;
2. enough station, location and price data to power the map, list and routing;
3. clear licence terms permitting redistribution in a GPLv3 app;
4. prices in a currency the app can present and compare correctly; and
5. a language we are prepared to add to the interface.

## Reviewed sources

| Country / area | Source and finding | Currency / language | Decision |
|---|---|---|---|
| Austria | E-Control's Spritpreisrechner FAQ says price information may be published only through its website and passed only to ARBÖ/ÖAMTC; there is no approved API or terms for third-party use. | EUR / German | Excluded: not licensed for this use. |
| Andorra | Govern d'Andorra publishes weekly regulated fuel prices, not a station-level API or station locations. | EUR / Catalan | Excluded: no station API. |
| Cyprus | Consumer Protection Service fuel-price observatory has an official XML/API route, but access requires an application and the API terms forbid redistribution of the returned data. | EUR / Greek | Not now: approval and redistribution terms. |
| Denmark | From 2026 fuel companies must publish current pump prices per station through public APIs, but these are separate company APIs with no single public aggregator; the terms for third-party reuse are not set. | DKK / Danish | Not now: currency support, multiple APIs, unclear reuse. |
| Moldova | ANRE's eCarburanti public REST endpoint returns all stations and diesel/petrol/LPG prices without authentication. | MDL / Romanian | Technically viable but outside the EU and needs multi-currency support. |
| Iceland | Gasvaktin is a community project with an MIT-licensed codebase; it is not an official government station feed. | ISK / Icelandic | Not now: community data, currency and language. |
| Belgium | Official sources publish national maximum prices, not per-station prices. | EUR / Dutch, French, German | Excluded: no station-level data. |
| Luxembourg | STATEC publishes official maximum prices; the open-data reuse combines them with address/OSM station locations, not official station prices. | EUR / Luxembourgish, French, German | Excluded: no station-level official API. |
| Netherlands | No official station-level API found; ANWB is a commercial source. | EUR / Dutch | Excluded: not official/open. |
| Malta | Fuel prices are nationally fixed; no station-level price API found. | EUR / Maltese, English | Excluded. |
| Ireland | No official station-level API found; community sources are blocked or unauthorised. | EUR / English, Irish | Excluded. |
| Finland, Sweden, Greece | Community/HTML sources remain; no official station-level public API with a suitable licence. | EUR, SEK / Finnish, Swedish, Greek | Excluded for now. |
| Poland, Czechia, Hungary, Bulgaria, Slovakia, Estonia, Latvia, Lithuania | Fuelo-based community coverage is paused or lacks a suitable official licence; Latvia publishes weekly averages only. | EUR/non-EUR / local languages | Excluded for now. |
| Bosnia, North Macedonia, Serbia, Montenegro, Norway | Community/company data, national price lists or retired APIs; no suitable station-level official API. | Local currencies / local languages | Excluded for now. |
| Germany, United Kingdom | Already excluded: mandatory API keys or OAuth/licence restrictions. | EUR/GBP | Excluded. |

## GitHub fallback

The optional `price-archive` branch currently mirrors only sources with clear
redistribution terms: Spain (MITECO), France (Roulez-Éco) and Italy (MIMIT).
None of the reviewed additions has both a public station-level feed and clear
redistribution terms, so no source is added to the archive. Portugal, Slovenia
and Croatia remain live-only for the same reason.

## Possible next step

If the project wants to add **Moldova** (ANRE) or **Denmark** (mandated company
APIs), the prerequisites are:

- a multi-currency price model and currency-specific display;
- a new interface language (Romanian for Moldova; Danish for Denmark);
- for Denmark, an aggregation layer over several company APIs and a clear
  reading of their reuse terms; or
- for Cyprus, an application and written confirmation that the API output may be
  redistributed in a free app.

Without those changes, adding a non-EUR or restricted source would make the
current "all prices are EUR and compared globally" model incorrect.
