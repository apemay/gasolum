/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.branding

import androidx.annotation.DrawableRes
import io.github.apemay.gasolum.R
import java.text.Normalizer
import java.util.Locale

/**
 * A logo that Gasolum may display for a station brand. The images are bundled
 * with the app and their separate licences are listed in BRAND_LOGOS.md.
 */
data class BrandLogo(
    val slug: String,
    val name: String,
    @DrawableRes val drawableRes: Int,
    @DrawableRes val pinDrawableRes: Int = drawableRes,
    val aliases: Set<String>,
) {
    /** Stable MapLibre image id; must not collide with the generic pin images. */
    val imageId: String get() = "brand-logo-$slug"

    /** Image id used by the wider price-pill layout. */
    val priceImageId: String get() = "brand-logo-price-$slug"
}

/**
 * Curated brand-to-logo registry. Only brands with a logo that we have
 * verified and that can be redistributed under a free licence are included;
 * unknown brands silently fall back to the generic station icon. No runtime
 * download, scraping or per-brand API is used.
 */
object BrandLogos {
    private val COMBINING_MARKS = Regex("\\p{M}+")
    private val NON_ALPHANUMERIC = Regex("[^A-Z0-9]+")
    private val MULTIPLE_SPACES = Regex("\\s+")

    private val logos = listOf(
        BrandLogo(
            slug = "repsol",
            name = "Repsol",
            drawableRes = R.drawable.logo_repsol,
            pinDrawableRes = R.drawable.logo_repsol_pin,
            aliases = aliases("REPSOL", "REPSOL BUTANO", "CAMPSA"),
        ),
        BrandLogo(
            slug = "moeve",
            name = "Moeve",
            drawableRes = R.drawable.logo_moeve,
            aliases = aliases("MOEVE", "CEPSA"),
        ),
        BrandLogo(
            slug = "galp",
            name = "Galp",
            drawableRes = R.drawable.logo_galp,
            aliases = aliases("GALP"),
        ),
        BrandLogo(
            slug = "shell",
            name = "Shell",
            drawableRes = R.drawable.logo_shell,
            pinDrawableRes = R.drawable.logo_shell_pin,
            aliases = aliases("SHELL"),
        ),
        BrandLogo(
            slug = "q8",
            name = "Q8",
            drawableRes = R.drawable.logo_q8,
            pinDrawableRes = R.drawable.logo_q8_pin,
            aliases = aliases("Q8"),
        ),
        BrandLogo(
            slug = "esso",
            name = "Esso",
            drawableRes = R.drawable.logo_esso,
            aliases = aliases("ESSO"),
        ),
        BrandLogo(
            slug = "ip",
            name = "IP",
            drawableRes = R.drawable.logo_ip,
            aliases = aliases("IP", "API-IP", "API IP", "API"),
        ),
        BrandLogo(
            slug = "plenergy",
            name = "Plenergy",
            drawableRes = R.drawable.logo_plenergy,
            aliases = aliases("PLENERGY"),
        ),
        BrandLogo(
            slug = "carrefour",
            name = "Carrefour",
            drawableRes = R.drawable.logo_carrefour,
            aliases = aliases("CARREFOUR"),
        ),
        BrandLogo(
            slug = "intermarche",
            name = "Intermarché",
            drawableRes = R.drawable.logo_intermarche,
            aliases = aliases("INTERMARCHE", "INTERMARCHÉ"),
        ),
        BrandLogo(
            slug = "auchan",
            name = "Auchan",
            drawableRes = R.drawable.logo_auchan,
            aliases = aliases("AUCHAN"),
        ),
        BrandLogo(
            slug = "leclerc",
            name = "E.Leclerc",
            drawableRes = R.drawable.logo_leclerc,
            aliases = aliases("LECLERC", "E.LECLERC", "E. LECLERC"),
        ),
        BrandLogo(
            slug = "jet",
            name = "JET",
            drawableRes = R.drawable.logo_jet,
            aliases = aliases("JET"),
        ),
        BrandLogo(
            slug = "petronor",
            name = "Petronor",
            drawableRes = R.drawable.logo_petronor,
            aliases = aliases("PETRONOR"),
        ),
        BrandLogo(
            slug = "ballenoil",
            name = "Ballenoil",
            drawableRes = R.drawable.logo_ballenoil,
            aliases = aliases("BALLENOIL"),
        ),
        BrandLogo(
            slug = "petroprix",
            name = "Petroprix",
            drawableRes = R.drawable.logo_petroprix,
            aliases = aliases("PETROPRIX"),
        ),
        BrandLogo(
            slug = "avia",
            name = "Avia",
            drawableRes = R.drawable.logo_avia,
            aliases = aliases("AVIA"),
        ),
        BrandLogo(
            slug = "bonarea",
            name = "BonÀrea",
            drawableRes = R.drawable.logo_bonarea,
            aliases = aliases("BONAREA", "BON AREA", "BONAREA AGRUPA"),
        ),
        BrandLogo(
            slug = "alcampo",
            name = "Alcampo",
            drawableRes = R.drawable.logo_alcampo,
            aliases = aliases("ALCAMPO"),
        ),
        BrandLogo(
            slug = "eroski",
            name = "Eroski",
            drawableRes = R.drawable.logo_eroski,
            aliases = aliases("EROSKI"),
        ),
        BrandLogo(
            slug = "alves",
            name = "Alves Bandeira",
            drawableRes = R.drawable.logo_alves,
            aliases = aliases("ALVES BANDEIRA", "ALVESBANDEIRA"),
        ),
        BrandLogo(
            slug = "oz",
            name = "OZ Energia",
            drawableRes = R.drawable.logo_oz,
            aliases = aliases("OZ ENERGIA", "OZENERGIA"),
        ),
        BrandLogo(
            slug = "pingo",
            name = "Pingo Doce",
            drawableRes = R.drawable.logo_pingo,
            aliases = aliases("PINGO DOCE", "PINGODOCE"),
        ),
        BrandLogo(
            slug = "eni",
            name = "Eni",
            drawableRes = R.drawable.logo_eni,
            aliases = aliases("ENI", "AGIP ENI", "AGIP ENI SPA"),
        ),
        BrandLogo(
            slug = "agip",
            name = "Agip",
            drawableRes = R.drawable.logo_agip,
            aliases = aliases("AGIP"),
        ),
        BrandLogo(
            slug = "ina",
            name = "INA",
            drawableRes = R.drawable.logo_ina,
            aliases = aliases("INA"),
        ),
        BrandLogo(
            slug = "petrol",
            name = "Petrol",
            drawableRes = R.drawable.logo_petrol,
            aliases = aliases("PETROL"),
        ),
        BrandLogo(
            slug = "agla",
            name = "AGLA",
            drawableRes = R.drawable.logo_agla,
            aliases = aliases("AGLA"),
        ),
        BrandLogo(
            slug = "meroil",
            name = "Meroil",
            drawableRes = R.drawable.logo_meroil,
            aliases = aliases("MEROIL"),
        ),
    )

    val all: List<BrandLogo> = logos

    private val byAlias: Map<String, BrandLogo> = buildMap {
        logos.forEach { logo ->
            logo.aliases.forEach { alias -> put(alias, logo) }
        }
    }

    /** Returns the logo for a station brand, or null when no safe asset exists. */
    fun forBrand(brand: String?): BrandLogo? {
        val normalized = normalize(brand) ?: return null
        return byAlias[normalized]
    }

    /** Uppercase, accent-free, punctuation-free form used for alias matching. */
    internal fun normalize(value: String?): String? {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .uppercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC, " ")
            .trim()
            .replace(MULTIPLE_SPACES, " ")
            .takeIf { it.isNotEmpty() }
    }

    private fun aliases(vararg values: String): Set<String> =
        values.mapNotNull(::normalize).toSet()

}
