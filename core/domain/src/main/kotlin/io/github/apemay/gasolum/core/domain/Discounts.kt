// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import kotlinx.serialization.Serializable

@Serializable
enum class DiscountKind {
    /** Amount subtracted per litre, in thousandths of a euro. */
    FIXED_PER_LITRE,

    /** Percentage stored in hundredths of a percent (8 % = 800). */
    PERCENT,
}

/**
 * A user-created discount. Brand rules match a keyword against the station
 * brand/name; station rules are tied to a stable station key and can either
 * apply their own discount or block every brand rule for that station.
 */
@Serializable
data class DiscountRule(
    val id: String,
    val name: String,
    val kind: DiscountKind,
    val value: Int,
    /** Empty means every fuel. */
    val fuels: List<FuelType> = emptyList(),
    /** Brand keywords, matched case/accent/punctuation-insensitively. */
    val keywords: List<String> = emptyList(),
    /** `ISO:sourceId` for a station-specific override. */
    val stationKey: String? = null,
    val excluded: Boolean = false,
    val enabled: Boolean = true,
) {
    val isStationOverride: Boolean get() = stationKey != null
    val appliesToAllFuels: Boolean get() = fuels.isEmpty()
}

/** The discount selected for a concrete station price. */
data class AppliedDiscount(
    val ruleId: String,
    val name: String,
    val kind: DiscountKind,
    val value: Int,
    val saving: PriceMillesimal,
    /** True when the winning rule is the override for this exact station. */
    val stationOverride: Boolean = false,
)

/** Result of applying one rule to one fuel price. */
data class DiscountApplication(
    val rule: DiscountRule,
    val finalPrice: PriceMillesimal,
    val saving: PriceMillesimal,
)

data class DiscountBrandPreset(
    val name: String,
    val keywords: List<String>,
)

/** Built-in aliases for the common brands in the six supported countries. */
object DiscountBrands {
    val presets: List<DiscountBrandPreset> = listOf(
        DiscountBrandPreset("Repsol", listOf("repsol", "campsa", "petronor")),
        DiscountBrandPreset("Moeve / Cepsa", listOf("moeve", "cepsa")),
        DiscountBrandPreset("Carrefour", listOf("carrefour")),
        DiscountBrandPreset("BP", listOf("bp")),
        DiscountBrandPreset("Galp", listOf("galp")),
        DiscountBrandPreset("Shell", listOf("shell")),
        DiscountBrandPreset("TotalEnergies", listOf("total")),
        DiscountBrandPreset("Plenoil", listOf("plenoil")),
        DiscountBrandPreset("Ballenoil", listOf("ballenoil")),
        DiscountBrandPreset("ENI", listOf("eni", "agip")),
        DiscountBrandPreset("Q8", listOf("q8")),
        DiscountBrandPreset("Petrol", listOf("petrol")),
        DiscountBrandPreset("INA", listOf("ina")),
    )

    fun find(name: String): DiscountBrandPreset? =
        presets.firstOrNull { it.name == name }
}

/**
 * Single source of truth for final fuel prices. Rules are evaluated locally and
 * never modify the official prices stored by the app.
 */
object DiscountEngine {
    const val PERCENT_SCALE = 10_000

    /**
     * Project a station with final prices. When discounts are disabled the
     * station is returned untouched.
     */
    fun applyStation(station: Station, settings: AppSettings): Station {
        if (!settings.discountsEnabled) return station
        val active = settings.discountRules.filter { it.enabled }
        if (active.isEmpty()) return station
        return applyStation(station, active, settings.discountsEnabled)
    }

    fun applyAll(stations: List<Station>, settings: AppSettings): List<Station> {
        if (!settings.discountsEnabled) return stations
        val active = settings.discountRules.filter { it.enabled }
        if (active.isEmpty()) return stations
        return stations.map { applyStation(it, active, true) }
    }

    private fun applyStation(
        station: Station,
        activeRules: List<DiscountRule>,
        enabled: Boolean,
    ): Station {
        if (!enabled || activeRules.isEmpty()) return station
        val key = station.id.country.isoCode + ":" + station.id.sourceId
        val stationRule = activeRules.firstOrNull { it.stationKey == key && !it.excluded }
        val excluded = activeRules.any { it.stationKey == key && it.excluded }
        val brandRules = if (excluded) emptyList() else activeRules.filter { it.stationKey == null }
        if (stationRule == null && brandRules.isEmpty()) return station
        val prices = station.prices.map { price ->
            val application = resolve(station, price, stationRule, brandRules) ?: return@map price
            price.copy(
                price = application.finalPrice,
                appliedDiscount = AppliedDiscount(
                    ruleId = application.rule.id,
                    name = application.rule.name,
                    kind = application.rule.kind,
                    value = application.rule.value,
                    saving = application.saving,
                    stationOverride = application.rule.stationKey != null,
                ),
            )
        }
        return station.copy(prices = prices)
    }

    /**
     * A station-specific rule wins only for the fuels it covers. If it does not
     * cover this fuel, brand rules may still apply. An exclusion blocks all
     * brand rules for every fuel.
     */
    private fun resolve(
        station: Station,
        price: FuelPrice,
        stationRule: DiscountRule?,
        brandRules: List<DiscountRule>,
    ): DiscountApplication? {
        val stationCandidate = stationRule
            ?.takeIf { appliesToFuel(it, price) && canApply(it, price) }
            ?.let { rule -> rule to calculate(price, rule) }
        if (stationCandidate != null) {
            val (rule, final) = stationCandidate
            return final.takeIf { it.value < price.price.value }?.let { application(rule, price, it) }
        }
        val candidates = brandRules
            .asSequence()
            .filter { matchesStation(station, it) }
            .filter { appliesToFuel(it, price) }
            .filter { canApply(it, price) }
            .map { rule -> application(rule, price, calculate(price, rule)) }
            .filter { it.finalPrice.value < price.price.value }
            .toList()
        return candidates.maxByOrNull { it.saving.value }
    }

    private fun application(rule: DiscountRule, price: FuelPrice, final: PriceMillesimal) =
        DiscountApplication(
            rule = rule,
            finalPrice = final,
            saving = PriceMillesimal(price.price.value - final.value),
        )

    private fun appliesToFuel(rule: DiscountRule, price: FuelPrice): Boolean =
        rule.fuels.isEmpty() || price.fuel in rule.fuels

    /** Fixed €/L discounts are only valid for prices published per litre. */
    private fun canApply(rule: DiscountRule, price: FuelPrice): Boolean =
        rule.kind != DiscountKind.FIXED_PER_LITRE || price.unit == PriceUnit.LITRE

    private fun calculate(price: FuelPrice, rule: DiscountRule): PriceMillesimal {
        if (rule.kind == DiscountKind.FIXED_PER_LITRE) {
            if (!canApply(rule, price)) return price.price
            return PriceMillesimal((price.price.value - rule.value).coerceAtLeast(0))
        }
        val basisPoints = rule.value.coerceIn(0, PERCENT_SCALE)
        val factor = BigDecimal(PERCENT_SCALE - basisPoints)
        val final = BigDecimal(price.price.value)
            .multiply(factor)
            .divide(BigDecimal(PERCENT_SCALE), 0, RoundingMode.HALF_UP)
            .toInt()
            .coerceAtLeast(0)
        return PriceMillesimal(final)
    }

    /**
     * Returns an existing keyword when [keywords] overlaps a brand rule. Two
     * patterns overlap when one is contained in the other after normalisation,
     * so "reps", "repsol" and "sol" cannot live in conflicting rules.
     */
    fun keywordConflict(
        keywords: List<String>,
        rules: List<DiscountRule>,
        excludingId: String? = null,
    ): String? {
        val candidates = keywords.map(::normalize).filter { it.isNotBlank() }
        if (candidates.isEmpty()) return null
        for (rule in rules) {
            if (rule.stationKey != null || rule.id == excludingId) continue
            for (existing in rule.keywords) {
                val normalized = normalize(existing)
                if (normalized.isBlank()) continue
                if (candidates.any { it.contains(normalized) || normalized.contains(it) }) {
                    return existing
                }
            }
        }
        return null
    }

    /**
     * Enabled brand rules whose keyword matches a station brand/name. Station
     * overrides are intentionally not included: they are not keyword rules.
     */
    fun matchingBrandRules(
        brand: String,
        name: String?,
        rules: List<DiscountRule>,
    ): List<DiscountRule> {
        val haystack = normalize(brand + " " + name.orEmpty())
        if (haystack.isBlank()) return emptyList()
        return rules.filter { rule ->
            rule.stationKey == null && rule.enabled && rule.keywords.isNotEmpty() &&
                rule.keywords.any { keyword -> containsKeyword(haystack, keyword) }
        }
    }

    private fun matchesStation(station: Station, rule: DiscountRule): Boolean {
        if (rule.keywords.isEmpty()) return false
        val haystack = normalize(station.brand + " " + station.name.orEmpty())
        if (haystack.isBlank()) return false
        return rule.keywords.any { keyword -> containsKeyword(haystack, keyword) }
    }

    private fun containsKeyword(haystack: String, keyword: String): Boolean {
        val needle = normalize(keyword)
        if (needle.isBlank()) return false
        // Short aliases such as BP/Q8/INA must be whole words, never a random
        // fragment inside another brand name.
        if (needle.length <= 3) return Regex("(^| )" + Regex.escape(needle) + "( |$)").containsMatchIn(haystack)
        return haystack.contains(needle)
    }

    private fun normalize(value: String): String {
        val withoutAccents = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return withoutAccents.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}
