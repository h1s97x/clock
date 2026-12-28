package com.zenkit.clock.worldclock

data class CityOption(
    val zoneId: String,
    val name: String,
    val pinyin: String = "",
)

/**
 * Curated Chinese city list backed by IANA time zones. Shared by the picker and display names.
 */
object CityCatalog {
    val cities: List<CityOption> = listOf(
        CityOption("Asia/Shanghai", "北京", "beijing"),
        CityOption("Asia/Hong_Kong", "香港", "xianggang"),
        CityOption("Asia/Taipei", "台北", "taibei"),
        CityOption("Asia/Tokyo", "东京", "dongjing"),
        CityOption("Asia/Seoul", "首尔", "shouer"),
        CityOption("Asia/Singapore", "新加坡", "xinjiapo"),
        CityOption("Asia/Bangkok", "曼谷", "mangu"),
        CityOption("Asia/Jakarta", "雅加达", "yajiada"),
        CityOption("Asia/Kolkata", "新德里", "xindeli"),
        CityOption("Asia/Dubai", "迪拜", "dibai"),
        CityOption("Europe/Istanbul", "伊斯坦布尔", "yisitanbuer"),
        CityOption("Europe/Moscow", "莫斯科", "mosike"),
        CityOption("Europe/Berlin", "柏林", "bolin"),
        CityOption("Europe/Paris", "巴黎", "bali"),
        CityOption("Europe/London", "伦敦", "lundun"),
        CityOption("Europe/Rome", "罗马", "luoma"),
        CityOption("Europe/Madrid", "马德里", "madeli"),
        CityOption("Africa/Cairo", "开罗", "kailuo"),
        CityOption("Africa/Johannesburg", "约翰内斯堡", "yuehannesibao"),
        CityOption("America/New_York", "纽约", "niuyue"),
        CityOption("America/Chicago", "芝加哥", "zhijiage"),
        CityOption("America/Los_Angeles", "洛杉矶", "luoshanji"),
        CityOption("America/Toronto", "多伦多", "duolunduo"),
        CityOption("America/Mexico_City", "墨西哥城", "moxigecheng"),
        CityOption("America/Sao_Paulo", "圣保罗", "shengbaoluo"),
        CityOption("Pacific/Honolulu", "檀香山", "tanxiangshan"),
        CityOption("Australia/Sydney", "悉尼", "xini"),
        CityOption("Australia/Melbourne", "墨尔本", "moerben"),
        CityOption("Pacific/Auckland", "奥克兰", "aokelan"),
    )

    private val byZoneId: Map<String, CityOption> = cities.associateBy { it.zoneId }

    fun find(zoneId: String): CityOption? = byZoneId[zoneId]

    fun displayName(zoneId: String): String =
        byZoneId[zoneId]?.name ?: zoneId.substringAfterLast('/').replace('_', ' ')

    fun search(query: String, excludeZoneIds: Set<String> = emptySet()): List<CityOption> {
        val keyword = query.trim().lowercase()
        return cities.filter { city ->
            city.zoneId !in excludeZoneIds && (
                keyword.isEmpty() ||
                    city.name.lowercase().contains(keyword) ||
                    city.zoneId.lowercase().contains(keyword) ||
                    city.pinyin.contains(keyword)
                )
        }
    }
}
