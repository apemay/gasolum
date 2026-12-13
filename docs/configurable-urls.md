# Source URLs for fuel prices (advanced settings)

Each country has a default URL that works today. In **Advanced settings** the
user will be able to replace it if an agency changes the endpoint or if they
want to point to a mirror of their own.

## Rules

- Empty or blank field → **the default URL is used**.
- Only **`https://`** URLs are accepted (never `http`).
- The app validates the scheme when saving and shows the error without touching
  the previous value.
- URLs are stored per country and can be reset one by one.

## Placeholders

| Placeholder | Country | Meaning | Example |
|---|---|---|---|
| `{provinceId}` | Spain | MITECO numeric province id | `.../FiltroProvincia/{provinceId}` |
| `{page}` | Portugal | Page number (starts at 1) | `...?pagina={page}` |
| `{pageSize}` | Portugal | Rows per page (1–50,000) | `...?qtdPorPagina={pageSize}` |

If the custom URL does **not** contain placeholders, it is used as is. That is
useful to point to a full national dump or to a static file.

## Default values

```
ES  https://energia.serviciosmin.gob.es/ServiciosRESTCarburantes/PreciosCarburantes/EstacionesTerrestres/FiltroProvincia/{provinceId}
FR  https://donnees.roulez-eco.fr/opendata/instantane
PT  https://precoscombustiveis.dgeg.gov.pt/api/PrecoComb/PesquisarPostos?qtdPorPagina={pageSize}&pagina={page}
```

They are implemented in `PriceEndpoints` (`:core:data-parsers`) and covered by
tests: default value, override with and without placeholders, rejection of `http`
and of non-numeric province ids.

## Why

- Spain already changed domain once (`sedeaplicaciones.minetur.gob.es` →
  `energia.serviciosmin.gob.es`): if it happens again, the user can fix it
  without waiting for an app update.
- Portugal is an internal API with no contract: a mirror or an alternative dump
  must be pluggable.
- It also avoids F-Droid's `TetheredNet` anti-feature: the service is not
  immutably hard-wired.
