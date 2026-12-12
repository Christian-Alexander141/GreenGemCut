package org.greengemcut.materials

/** Materials by id, variety and alias (e.g. `amethyst` → quartz, variety amethyst). Lookups ignore case. */
class MaterialDatabase(
    val materials: List<Material>,
) {
    private val byName: Map<String, MaterialChoice> =
        buildMap {
            for (material in materials) put(material.id.lowercase(), MaterialChoice(material))
            for (material in materials) {
                for (variety in material.varieties) putIfAbsent(variety.id.lowercase(), MaterialChoice(material, variety))
            }
            for (material in materials) {
                for (alias in material.aliases) putIfAbsent(alias.lowercase(), MaterialChoice(material))
            }
        }

    fun find(name: String): Material? = resolve(name)?.material

    /** The material and, for a variety's name, the variety. */
    fun resolve(name: String): MaterialChoice? = byName[name.lowercase()]

    /** Ids, varieties and aliases, for error messages and code completion. */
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

        /** Reads a material file; throws [IllegalArgumentException] with a message in the current UI language on invalid content. */
        fun parse(json: String): List<Material> {
            val root = Json.parse(json) as? Map<*, *> ?: throw IllegalArgumentException(MaterialsTexts.get("materials.root"))
            val schemaVersion = (root["schemaVersion"] as? Double)?.toInt()
            require(schemaVersion == 1) { MaterialsTexts.get("materials.schema", root["schemaVersion"]?.toString()) }
            val entries = root["materials"] as? List<*> ?: throw IllegalArgumentException(MaterialsTexts.get("materials.list"))
            return entries.map { entry ->
                readMaterial(
                    entry as? Map<*, *> ?: throw IllegalArgumentException(MaterialsTexts.get("materials.object")),
                )
            }
        }

        private fun readMaterial(map: Map<*, *>): Material {
            val id = map.string("id")

            fun field(name: String) = MaterialsTexts.get("materials.field", id, name)
            val names =
                map["name"] as? Map<*, *> ?: throw IllegalArgumentException(MaterialsTexts.get("materials.fieldMissing", field("name")))
            val ri =
                map["refractiveIndex"] as? Map<*, *>
                    ?: throw IllegalArgumentException(MaterialsTexts.get("materials.fieldMissing", field("refractiveIndex")))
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
                varieties =
                    (map["varieties"] as? List<*>)?.map { entry ->
                        readVariety(
                            entry as? Map<*, *>
                                ?: throw IllegalArgumentException(MaterialsTexts.get("materials.objectExpected", field("varieties"))),
                            id,
                        )
                    } ?: emptyList(),
                color = (map["color"] as? String)?.let { color(it, field("color")) },
            )
        }

        private fun readVariety(
            map: Map<*, *>,
            materialId: String,
        ): Variety {
            val id = map.string("id")
            val field = MaterialsTexts.get("materials.varietyField", materialId, id)
            val names =
                map["name"] as? Map<*, *> ?: throw IllegalArgumentException(MaterialsTexts.get("materials.varietyNameMissing", field))
            return Variety(
                id = id,
                nameDe = names.string("de"),
                nameEn = names.string("en"),
                color = (map["color"] as? String)?.let { color(it, MaterialsTexts.get("materials.colorField", field)) },
            )
        }

        private fun color(
            text: String,
            field: String,
        ): BodyColor =
            try {
                BodyColor.parse(text)
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException(MaterialsTexts.get("materials.colorError", field, e.message), e)
            }

        private fun Map<*, *>.string(key: String): String =
            this[key] as? String ?: throw IllegalArgumentException(MaterialsTexts.get("materials.fieldText", key))

        private fun Map<*, *>.number(key: String): Double =
            this[key] as? Double ?: throw IllegalArgumentException(MaterialsTexts.get("materials.fieldNumber", key))

        private inline fun <reified E : Enum<E>> Map<*, *>.enum(key: String): E {
            val value = string(key)
            return enumValues<E>().firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    MaterialsTexts.get("materials.enumValue", key, value, enumValues<E>().joinToString { it.name.lowercase() }),
                )
        }
    }
}
