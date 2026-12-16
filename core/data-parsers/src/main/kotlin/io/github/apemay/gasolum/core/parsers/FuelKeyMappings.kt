/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import java.text.Normalizer

/** Normalizes source keys: lowercase, no accents, no "€", single spaces. */
internal fun normalizeKey(raw: String): String {
    val withoutAccents = Normalizer.normalize(raw, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return withoutAccents
        .lowercase()
        .replace("€", "e")
        .replace(Regex("\\s+"), " ")
        .trim()
}

/** Spain: `Precio ...` fields of the MITECO JSON. */
object SpainFuelKeys {
    private val byField: Map<String, FuelType> = mapOf(
        "Precio Gasolina 95 E5" to FuelType.GASOLINE_95_E5,
        "Precio Gasolina 95 E10" to FuelType.GASOLINE_95_E10,
        "Precio Gasolina 95 E85" to FuelType.GASOLINE_95_E85,
        "Precio Gasolina 95 E25" to FuelType.GASOLINE_95_E25,
        "Precio Gasolina 98 E10" to FuelType.GASOLINE_98_E10,
        "Precio Gasolina Renovable" to FuelType.GASOLINE_RENEWABLE,
        "Precio Diesel Renovable" to FuelType.DIESEL_RENEWABLE,
        "Precio Gasolina 95 E5 Premium" to FuelType.GASOLINE_95_PREMIUM,
        "Precio Gasolina 98 E5" to FuelType.GASOLINE_98,
        "Precio Gasoleo A" to FuelType.DIESEL_A,
        "Precio Gasoleo Premium" to FuelType.DIESEL_PREMIUM,
        "Precio Gasoleo B" to FuelType.DIESEL_B,
        "Precio Gasoleo C" to FuelType.DIESEL_C,
        "Precio Gases licuados del petróleo" to FuelType.LPG,
        "Precio Gas Natural Comprimido" to FuelType.CNG,
        "Precio Gas Natural Licuado" to FuelType.LNG,
        "Precio Biogas Natural Comprimido" to FuelType.BIOGAS_CNG,
        "Precio Biogas Natural Licuado" to FuelType.BIOGAS_LNG,
        "Precio Hidrogeno" to FuelType.HYDROGEN,
        "Precio Adblue" to FuelType.ADBLUE,
        "Precio Biodiesel" to FuelType.BIODIESEL,
        "Precio Bioetanol" to FuelType.BIOETHANOL,
    ).mapKeys { (key, _) -> normalizeKey(key) }

    fun fuelFor(jsonField: String): FuelType? = byField[normalizeKey(jsonField)]
}

/** France: `id` (and `nom`) attribute of `<prix>` in the Roulez-Éco XML. */
object FranceFuelIds {
    private val byId: Map<Int, FuelType> = mapOf(
        1 to FuelType.DIESEL_A,
        2 to FuelType.GASOLINE_95_E5,
        3 to FuelType.GASOLINE_95_E85,
        4 to FuelType.LPG,
        5 to FuelType.GASOLINE_95_E10,
        6 to FuelType.GASOLINE_98,
    )

    private val byName: Map<String, FuelType> = mapOf(
        "gazole" to FuelType.DIESEL_A,
        "sp95" to FuelType.GASOLINE_95_E5,
        "sp98" to FuelType.GASOLINE_98,
        "e10" to FuelType.GASOLINE_95_E10,
        "e85" to FuelType.GASOLINE_95_E85,
        "gplc" to FuelType.LPG,
    )

    fun fuelFor(id: Int): FuelType? = byId[id]

    fun fuelFor(name: String): FuelType? = byName[normalizeKey(name)]
}

/** Portugal: fuel name and the unit each one implies. */
object PortugalFuelNames {
    private val byName: Map<String, Pair<FuelType, PriceUnit>> = mapOf(
        "gasolina simples 95" to (FuelType.GASOLINE_95_E5 to PriceUnit.LITRE),
        "gasolina especial 95" to (FuelType.GASOLINE_95_PREMIUM to PriceUnit.LITRE),
        "gasolina 98" to (FuelType.GASOLINE_98 to PriceUnit.LITRE),
        "gasolina especial 98" to (FuelType.GASOLINE_98 to PriceUnit.LITRE),
        "gasoleo simples" to (FuelType.DIESEL_A to PriceUnit.LITRE),
        "gasoleo especial" to (FuelType.DIESEL_PREMIUM to PriceUnit.LITRE),
        "gasoleo colorido" to (FuelType.DIESEL_B to PriceUnit.LITRE),
        "gasoleo de aquecimento" to (FuelType.DIESEL_C to PriceUnit.LITRE),
        "gpl auto" to (FuelType.LPG to PriceUnit.LITRE),
        "gnl (gas natural liquefeito) - e/kg" to (FuelType.LNG to PriceUnit.KILOGRAM),
        "gnc (gas natural comprimido) - e/kg" to (FuelType.CNG to PriceUnit.KILOGRAM),
        "gnc (gas natural comprimido) - e/m3" to (FuelType.CNG_M3 to PriceUnit.CUBIC_METRE),
        "biodiesel b15" to (FuelType.BIODIESEL to PriceUnit.LITRE),
    )

    fun fuelFor(name: String): Pair<FuelType, PriceUnit>? = byName[normalizeKey(name)]
}
