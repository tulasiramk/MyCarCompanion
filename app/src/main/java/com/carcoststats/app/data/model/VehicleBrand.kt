package com.carcoststats.app.data.model

/**
 * A car manufacturer, worked out from the vehicle's name (e.g. "Hyundai Creta", "My Swift").
 * [drawable] is the suffix of the bundled logo (res/drawable-nodpi/brand_<drawable>.png);
 * [colorHex] and [letters] draw the fallback badge when a logo is missing.
 */
data class VehicleBrand(val key: String, val display: String, val drawable: String, val colorHex: Long, val letters: String)

object VehicleBrands {
    private fun b(key: String, display: String, color: Long, letters: String = display.take(1), drawable: String = key) =
        VehicleBrand(key, display, drawable, color, letters)

    private val brands = listOf(
        b("maruti", "Maruti Suzuki", 0xFF1D4ED8, "MS", drawable = "suzuki"),
        b("suzuki", "Suzuki", 0xFFE30613),
        b("hyundai", "Hyundai", 0xFF002C5F),
        b("tata", "Tata", 0xFF1F4E9C),
        b("mahindra", "Mahindra", 0xFFC8102E),
        b("honda", "Honda", 0xFFCC0000),
        b("toyota", "Toyota", 0xFFEB0A1E),
        b("kia", "Kia", 0xFF05141F),
        b("mg", "MG", 0xFFB5121B, "MG"),
        b("skoda", "Skoda", 0xFF4BA82E, "Š"),
        b("volkswagen", "Volkswagen", 0xFF001E50, "VW"),
        b("renault", "Renault", 0xFFEFDF00),
        b("nissan", "Nissan", 0xFFC3002F),
        b("ford", "Ford", 0xFF003478),
        b("jeep", "Jeep", 0xFF3B4A2F),
        b("citroen", "Citroen", 0xFFDA291C, "C"),
        b("bmw", "BMW", 0xFF0066B1, "BMW"),
        b("mercedes", "Mercedes-Benz", 0xFF222222, "MB"),
        b("audi", "Audi", 0xFFBB0A30),
        b("volvo", "Volvo", 0xFF003057),
        b("lexus", "Lexus", 0xFF1A1A1A),
        b("land_rover", "Land Rover", 0xFF005A2B, "LR"),
        b("jaguar", "Jaguar", 0xFF1A1A1A, "J"),
        b("mini", "Mini", 0xFF1A1A1A),
        b("porsche", "Porsche", 0xFF9B1C1C),
        b("tesla", "Tesla", 0xFFCC0000, "T"),
        b("byd", "BYD", 0xFFB5121B, "BYD"),
        b("isuzu", "Isuzu", 0xFFC8102E),
        b("force", "Force", 0xFF1D4ED8),
        b("datsun", "Datsun", 0xFF1D4ED8),
        b("fiat", "Fiat", 0xFF9B1C1C),
        b("chevrolet", "Chevrolet", 0xFFC9A227, "C"),
        b("mitsubishi", "Mitsubishi", 0xFFE60012),
        b("subaru", "Subaru", 0xFF0D3B87),
        b("mazda", "Mazda", 0xFF1A1A1A),
        b("peugeot", "Peugeot", 0xFF0B3D91)
    ).associateBy { it.key }

    /** Words that name the make directly (checked first) and well-known model names (checked second). */
    private val makeWords: Map<String, String> = mapOf(
        "maruti" to "maruti", "suzuki" to "suzuki", "hyundai" to "hyundai", "tata" to "tata",
        "mahindra" to "mahindra", "honda" to "honda", "toyota" to "toyota", "kia" to "kia", "mg" to "mg",
        "morris" to "mg", "skoda" to "skoda", "volkswagen" to "volkswagen", "vw" to "volkswagen",
        "renault" to "renault", "nissan" to "nissan", "ford" to "ford", "jeep" to "jeep", "citroen" to "citroen",
        "citroën" to "citroen", "bmw" to "bmw", "mercedes" to "mercedes", "benz" to "mercedes", "audi" to "audi",
        "volvo" to "volvo", "lexus" to "lexus", "jaguar" to "jaguar", "mini" to "mini", "porsche" to "porsche",
        "tesla" to "tesla", "byd" to "byd", "isuzu" to "isuzu", "force" to "force", "datsun" to "datsun",
        "fiat" to "fiat", "chevrolet" to "chevrolet", "chevy" to "chevrolet", "mitsubishi" to "mitsubishi",
        "subaru" to "subaru", "mazda" to "mazda", "peugeot" to "peugeot"
    )

    private val modelWords: Map<String, String> = buildMap {
        listOf("swift", "baleno", "dzire", "brezza", "ertiga", "alto", "wagonr", "wagon r", "fronx", "celerio", "ignis",
            "ciaz", "s-presso", "spresso", "eeco", "grand vitara", "xl6", "jimny", "invicto", "omni", "gypsy").forEach { put(it, "maruti") }
        listOf("creta", "venue", "i20", "i10", "verna", "alcazar", "exter", "aura", "santro", "tucson", "ioniq",
            "elantra", "xcent", "eon").forEach { put(it, "hyundai") }
        listOf("nexon", "punch", "harrier", "safari", "tiago", "tigor", "altroz", "curvv", "indica", "indigo",
            "sumo", "nano", "hexa", "zest").forEach { put(it, "tata") }
        listOf("thar", "scorpio", "xuv", "xuv300", "xuv400", "xuv500", "xuv700", "bolero", "marazzo", "kuv100",
            "tuv300", "alturas", "xylo", "be 6", "xev 9e").forEach { put(it, "mahindra") }
        listOf("city", "amaze", "elevate", "civic", "jazz", "wr-v", "wrv", "brio", "accord", "cr-v", "crv").forEach { put(it, "honda") }
        listOf("innova", "fortuner", "etios", "glanza", "hyryder", "camry", "corolla", "yaris", "urban cruiser",
            "hilux", "rumion", "vellfire", "land cruiser", "crysta").forEach { put(it, "toyota") }
        listOf("seltos", "sonet", "carens", "carnival", "sportage", "ev6").forEach { put(it, "kia") }
        listOf("hector", "astor", "gloster", "zs ev", "comet", "windsor").forEach { put(it, "mg") }
        listOf("kushaq", "slavia", "octavia", "superb", "kodiaq", "rapid", "kylaq").forEach { put(it, "skoda") }
        listOf("virtus", "taigun", "polo", "vento", "tiguan", "passat").forEach { put(it, "volkswagen") }
        listOf("kwid", "triber", "kiger", "duster", "captur").forEach { put(it, "renault") }
        listOf("magnite", "kicks", "terrano", "micra", "sunny").forEach { put(it, "nissan") }
        listOf("ecosport", "endeavour", "figo", "aspire", "freestyle", "mustang").forEach { put(it, "ford") }
        listOf("compass", "wrangler", "meridian").forEach { put(it, "jeep") }
        listOf("c3", "c5 aircross", "basalt").forEach { put(it, "citroen") }
        listOf("range rover", "defender", "discovery", "evoque", "freelander").forEach { put(it, "land_rover") }
        listOf("d-max", "dmax", "mu-x").forEach { put(it, "isuzu") }
        listOf("gurkha", "traveller").forEach { put(it, "force") }
        listOf("pajero", "lancer", "outlander").forEach { put(it, "mitsubishi") }
    }

    private fun padded(name: String): String =
        " " + name.lowercase().replace(Regex("[^\\p{L}\\p{N}\\- ]"), " ").replace(Regex("\\s+"), " ").trim() + " "

    /** The make a vehicle name refers to, or null when nothing recognisable is in it. */
    fun fromName(name: String): VehicleBrand? {
        if (name.isBlank()) return null
        val text = padded(name)
        // "Land Rover" / "Range Rover" first, then a make word, then a model name
        if (text.contains(" land rover ") || text.contains(" range rover ")) return brands["land_rover"]
        val words = text.trim().split(' ', '-')
        words.firstNotNullOfOrNull { makeWords[it] }?.let { return brands[it] }
        modelWords.entries
            .filter { (model, _) -> text.contains(" $model ") }
            .maxByOrNull { it.key.length }
            ?.let { return brands[it.value] }
        return null
    }

    /** The brand for a vehicle: the chosen [make] first, then whatever the [name] reveals. */
    fun resolve(make: String, name: String): VehicleBrand? {
        if (make.isNotBlank()) {
            val m = make.trim()
            brands.values.firstOrNull { it.display.equals(m, true) || it.key.equals(m, true) }?.let { return it }
            fromName(m)?.let { return it }
        }
        return fromName(name)
    }

    /** Brands offered in a picker, alphabetically. */
    val all: List<VehicleBrand> get() = brands.values.sortedBy { it.display }
}
