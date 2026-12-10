package org.greengemcut.materials

/** Materials by id and alias (e.g. `amethyst` → quartz). Lookups ignore case. */
class MaterialDatabase(
    val materials: List<Material>,
) {
    private val byName: Map<String, Material> =
        buildMap {
            for (material in materials) {
                put(material.id.lowercase(), material)
                for (alias in material.aliases) putIfAbsent(alias.lowercase(), material)
            }
        }

    fun find(name: String): Material? = byName[name.lowercase()]

    /** Ids and aliases, for error messages and code completion. */
    val names: List<String> get() = byName.keys.sorted()

    /** Returns a database containing these materials plus [others]; [others] win on equal ids. */
    fun plus(others: List<Material>): MaterialDatabase {
        val overridden = others.map { it.id.lowercase() }.toSet()
        return MaterialDatabase(materials.filter { it.id.lowercase() !in overridden } + others)
    }

    companion object {
        /** The materials shipped with GreenGemCut. */
        val builtIn: MaterialDatabase by lazy {
            val text =
                MaterialDatabase::class.java
                    .getResourceAsStream("/org/greengemcut/materials/materials.json")
                    ?.use { it.readBytes().decodeToString() }
                    ?: error("materials.json fehlt im Klassenpfad")
            MaterialDatabase(parse(text))
        }

        /** Reads a material file; throws [IllegalArgumentException] with a German message on invalid content. */
        fun parse(json: String): List<Material> {
            val root = Json.parse(json) as? Map<*, *> ?: throw IllegalArgumentException("Materialdatei: JSON-Objekt erwartet")
            val schemaVersion = (root["schemaVersion"] as? Double)?.toInt()
            require(schemaVersion == 1) { "Materialdatei: schemaVersion 1 erwartet, gefunden: ${root["schemaVersion"]}" }
            val entries = root["materials"] as? List<*> ?: throw IllegalArgumentException("Materialdatei: Liste 'materials' fehlt")
            return entries.map { entry ->
                readMaterial(
                    entry as? Map<*, *> ?: throw IllegalArgumentException("Materialdatei: Objekt erwartet"),
                )
            }
        }

        private fun readMaterial(map: Map<*, *>): Material {
            val id = map.string("id")

            fun field(name: String) = "Material '$id': Feld '$name'"
            val names = map["name"] as? Map<*, *> ?: throw IllegalArgumentException("${field("name")} fehlt")
            val ri = map["refractiveIndex"] as? Map<*, *> ?: throw IllegalArgumentException("${field("refractiveIndex")} fehlt")
            return Material(
                id = id,
                nameDe = names.string("de"),
                nameEn = names.string("en"),
                aliases = (map["aliases"] as? List<*>)?.map { it.toString() } ?: emptyList(),
                refractiveIndex = ValueRange(ri.number("min"), ri.number("max")),
                birefringence = map.number("birefringence"),
                dispersion = map.number("dispersion"),
                hardnessMohs = map.number("hardnessMohs"),
                density = map.number("density"),
                cleavage = map.enum<Cleavage>("cleavage"),
                opticCharacter = map.enum<OpticCharacter>("opticCharacter"),
            )
        }

        private fun Map<*, *>.string(key: String): String =
            this[key] as? String ?: throw IllegalArgumentException("Feld '$key' fehlt oder ist kein Text")

        private fun Map<*, *>.number(key: String): Double =
            this[key] as? Double ?: throw IllegalArgumentException("Feld '$key' fehlt oder ist keine Zahl")

        private inline fun <reified E : Enum<E>> Map<*, *>.enum(key: String): E {
            val value = string(key)
            return enumValues<E>().firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    "Feld '$key': unbekannter Wert '$value', erlaubt: ${enumValues<E>().joinToString { it.name.lowercase() }}",
                )
        }
    }
}
