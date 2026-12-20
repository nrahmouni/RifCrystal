package com.example.domain

/** Permanent specimens are available even in vaults created before the collection. */
object Museum {
    private fun stone(key: String, name: String, formula: String, system: CrystalSystem,
                      hardness: Float, index: Float, body: Long, light: Long) =
        PhoneticCrystallizer.crystallize(name, fixedId = "museum_$key").copy(
            mineralName = name, formula = formula, crystalSystem = system,
            mohsHardness = hardness, refractiveIndex = index,
            primaryAccentArgb = body, secondaryAccentArgb = light, createdAtMs = 0L
        )

    val collection = listOf(
        stone("amethyst", "Amatista", "SiO₂", CrystalSystem.TRIGONAL, 7f, 1.55f, 0xFFAA31DA, 0xFFFFB9DF),
        stone("quartz", "Cristal de roca", "SiO₂", CrystalSystem.TRIGONAL, 7f, 1.55f, 0xFFC5D9EA, 0xFFFFF1D9),
        stone("citrine", "Citrino", "SiO₂", CrystalSystem.TRIGONAL, 7f, 1.55f, 0xFFFF9117, 0xFFFFE498),
        stone("beryl", "Aguamarina", "Be₃Al₂Si₆O₁₈", CrystalSystem.HEXAGONAL, 7.8f, 1.58f, 0xFF23BFC6, 0xFFCAFFE3),
        stone("fluorite", "Fluorita", "CaF₂", CrystalSystem.CUBIC, 4f, 1.434f, 0xFF12C86B, 0xFFAB86CA),
        stone("bismuth", "Bismuto", "Bi", CrystalSystem.TRIGONAL, 2.25f, 1.9f, 0xFFB874DB, 0xFFFFBA66)
    )
}
