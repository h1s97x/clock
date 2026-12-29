package com.zenkit.clock.worldclock

import java.time.ZoneId

data class CityOption(
    val zoneId: String,
    val name: String,
    val pinyin: String = "",
) {
    /** Upper-case pinyin initial used for the A–Z section headers. */
    val group: String
        get() = groupLetterOf(pinyin.ifBlank { name })

    private companion object {
        fun groupLetterOf(text: String): String {
            val first = text.trim().firstOrNull()?.uppercaseChar() ?: return "#"
            return if (first in 'A'..'Z') first.toString() else "#"
        }
    }
}

data class CityGroup(
    val letter: String,
    val cities: List<CityOption>,
)

/**
 * City / time-zone catalog built from the full system IANA tzdb (`ZoneId.getAvailableZoneIds()`),
 * paired with a curated Simplified Chinese city-name mapping. Zones without a mapping fall back to
 * a readable English city / region name derived from the zone id. Every entry is sorted and grouped
 * by pinyin initial (A–Z, others under `#`).
 */
object CityCatalog {
    private val MAPPED: List<CityOption> = listOf(
        // Asia
        CityOption("Asia/Shanghai", "北京", "beijing"),
        CityOption("Asia/Chongqing", "重庆", "chongqing"),
        CityOption("Asia/Harbin", "哈尔滨", "haerbin"),
        CityOption("Asia/Urumqi", "乌鲁木齐", "wulumuqi"),
        CityOption("Asia/Hong_Kong", "香港", "xianggang"),
        CityOption("Asia/Macau", "澳门", "aomen"),
        CityOption("Asia/Taipei", "台北", "taibei"),
        CityOption("Asia/Tokyo", "东京", "dongjing"),
        CityOption("Asia/Seoul", "首尔", "shouer"),
        CityOption("Asia/Pyongyang", "平壤", "pingrang"),
        CityOption("Asia/Singapore", "新加坡", "xinjiapo"),
        CityOption("Asia/Bangkok", "曼谷", "mangu"),
        CityOption("Asia/Jakarta", "雅加达", "yajiada"),
        CityOption("Asia/Kuala_Lumpur", "吉隆坡", "jilongpo"),
        CityOption("Asia/Manila", "马尼拉", "manila"),
        CityOption("Asia/Ho_Chi_Minh", "胡志明市", "huzhimingshi"),
        CityOption("Asia/Hanoi", "河内", "henei"),
        CityOption("Asia/Phnom_Penh", "金边", "jinbian"),
        CityOption("Asia/Vientiane", "万象", "wanxiang"),
        CityOption("Asia/Yangon", "仰光", "yangguang"),
        CityOption("Asia/Dhaka", "达卡", "daka"),
        CityOption("Asia/Kolkata", "新德里", "xindeli"),
        CityOption("Asia/Calcutta", "加尔各答", "jiaergeda"),
        CityOption("Asia/Colombo", "科伦坡", "kelunpo"),
        CityOption("Asia/Kathmandu", "加德满都", "jiademandu"),
        CityOption("Asia/Karachi", "卡拉奇", "kalaqi"),
        CityOption("Asia/Dubai", "迪拜", "dibai"),
        CityOption("Asia/Muscat", "马斯喀特", "masikate"),
        CityOption("Asia/Riyadh", "利雅得", "liyade"),
        CityOption("Asia/Qatar", "多哈", "duoha"),
        CityOption("Asia/Tehran", "德黑兰", "deheilan"),
        CityOption("Asia/Baghdad", "巴格达", "bageda"),
        CityOption("Asia/Jerusalem", "耶路撒冷", "yelusaleng"),
        CityOption("Asia/Beirut", "贝鲁特", "beilute"),
        CityOption("Asia/Amman", "安曼", "anman"),
        CityOption("Asia/Kuwait", "科威特城", "keweitecheng"),
        CityOption("Asia/Tbilisi", "第比利斯", "dibilisi"),
        CityOption("Asia/Yerevan", "埃里温", "ailiwen"),
        CityOption("Asia/Baku", "巴库", "baku"),
        CityOption("Asia/Istanbul", "伊斯坦布尔", "yisitanbuer"),
        CityOption("Asia/Almaty", "阿拉木图", "alamutu"),
        CityOption("Asia/Tashkent", "塔什干", "tashigan"),
        CityOption("Asia/Bishkek", "比什凯克", "bishikaike"),
        CityOption("Asia/Kabul", "喀布尔", "kabuer"),
        CityOption("Asia/Novosibirsk", "新西伯利亚", "xinxiboliya"),
        CityOption("Asia/Yekaterinburg", "叶卡捷琳堡", "yekajielinbao"),
        CityOption("Asia/Vladivostok", "符拉迪沃斯托克", "fuladiwosituoke"),
        CityOption("Asia/Irkutsk", "伊尔库茨克", "yierkucike"),
        CityOption("Asia/Krasnoyarsk", "克拉斯诺亚尔斯克", "kelasinuoyaersike"),
        CityOption("Asia/Omsk", "鄂木斯克", "emusike"),
        CityOption("Asia/Kamchatka", "堪察加", "kanchajia"),
        CityOption("Asia/Magadan", "马加丹", "majiadan"),
        CityOption("Asia/Sakhalin", "萨哈林", "sahalin"),
        CityOption("Asia/Oral", "乌拉尔斯克", "wulaersike"),
        CityOption("Asia/Aqtobe", "阿克托别", "aketuobie"),
        CityOption("Asia/Aden", "亚丁", "yading"),
        CityOption("Asia/Damascus", "大马士革", "damashige"),
        CityOption("Asia/Nicosia", "尼科西亚", "nikexiya"),
        CityOption("Asia/Chita", "赤塔", "chita"),
        CityOption("Asia/Yakutsk", "雅库茨克", "yakucike"),
        // Europe
        CityOption("Europe/Moscow", "莫斯科", "mosike"),
        CityOption("Europe/London", "伦敦", "lundun"),
        CityOption("Europe/Dublin", "都柏林", "dubolin"),
        CityOption("Europe/Lisbon", "里斯本", "lisiben"),
        CityOption("Europe/Madrid", "马德里", "madeli"),
        CityOption("Europe/Paris", "巴黎", "bali"),
        CityOption("Europe/Berlin", "柏林", "bolin"),
        CityOption("Europe/Rome", "罗马", "luoma"),
        CityOption("Europe/Amsterdam", "阿姆斯特丹", "amusitedan"),
        CityOption("Europe/Brussels", "布鲁塞尔", "bulusaier"),
        CityOption("Europe/Zurich", "苏黎世", "sulishi"),
        CityOption("Europe/Vienna", "维也纳", "weiyena"),
        CityOption("Europe/Prague", "布拉格", "bulage"),
        CityOption("Europe/Warsaw", "华沙", "huasha"),
        CityOption("Europe/Budapest", "布达佩斯", "budapeisi"),
        CityOption("Europe/Athens", "雅典", "yadian"),
        CityOption("Europe/Bucharest", "布加勒斯特", "bujialesite"),
        CityOption("Europe/Sofia", "索菲亚", "suofeiya"),
        CityOption("Europe/Belgrade", "贝尔格莱德", "beiergelaide"),
        CityOption("Europe/Zagreb", "萨格勒布", "sagelebu"),
        CityOption("Europe/Ljubljana", "卢布尔雅那", "lubueeryana"),
        CityOption("Europe/Sarajevo", "萨拉热窝", "salarewo"),
        CityOption("Europe/Skopje", "斯科普里", "sikepuli"),
        CityOption("Europe/Tirane", "地拉那", "dilana"),
        CityOption("Europe/Kyiv", "基辅", "jifu"),
        CityOption("Europe/Kiev", "基辅", "jifu"),
        CityOption("Europe/Minsk", "明斯克", "mingsike"),
        CityOption("Europe/Riga", "里加", "lijia"),
        CityOption("Europe/Tallinn", "塔林", "talin"),
        CityOption("Europe/Vilnius", "维尔纽斯", "weierniusi"),
        CityOption("Europe/Helsinki", "赫尔辛基", "heerxinji"),
        CityOption("Europe/Stockholm", "斯德哥尔摩", "sidegeermo"),
        CityOption("Europe/Oslo", "奥斯陆", "aosilu"),
        CityOption("Europe/Copenhagen", "哥本哈根", "gebenhagen"),
        CityOption("Europe/Reykjavik", "雷克雅未克", "leikeyaweike"),
        CityOption("Europe/Luxembourg", "卢森堡", "lusenbao"),
        CityOption("Europe/Monaco", "摩纳哥", "monage"),
        CityOption("Europe/Malta", "马耳他", "maerta"),
        CityOption("Europe/Andorra", "安道尔", "andaoer"),
        CityOption("Europe/Gibraltar", "直布罗陀", "zhibuluotuo"),
        CityOption("Europe/Jersey", "泽西岛", "zexidao"),
        CityOption("Europe/Isle_of_Man", "马恩岛", "maendao"),
        CityOption("Europe/Guernsey", "根西岛", "genxidao"),
        CityOption("Europe/Faroe", "法罗群岛", "faluoqundao"),
        CityOption("Europe/San_Marino", "圣马力诺", "shengmalinuo"),
        CityOption("Europe/Vaduz", "瓦杜兹", "waduzi"),
        CityOption("Europe/Mariehamn", "玛丽港", "maligang"),
        CityOption("Atlantic/Azores", "亚速尔群岛", "yasuerqundao"),
        CityOption("Atlantic/Madeira", "马德拉", "madela"),
        CityOption("Atlantic/Canary", "加那利群岛", "jianaliqundao"),
        CityOption("Atlantic/Reykjavik", "雷克雅未克", "leikeyaweike"),
        // Africa
        CityOption("Africa/Cairo", "开罗", "kailuo"),
        CityOption("Africa/Johannesburg", "约翰内斯堡", "yuehannesibao"),
        CityOption("Africa/Nairobi", "内罗毕", "neiluobi"),
        CityOption("Africa/Lagos", "拉各斯", "lagesi"),
        CityOption("Africa/Accra", "阿克拉", "akela"),
        CityOption("Africa/Casablanca", "卡萨布兰卡", "kasabulanka"),
        CityOption("Africa/Algiers", "阿尔及尔", "aerjier"),
        CityOption("Africa/Tunis", "突尼斯", "tunisi"),
        CityOption("Africa/Tripoli", "的黎波里", "deliboli"),
        CityOption("Africa/Khartoum", "喀土穆", "katumu"),
        CityOption("Africa/Addis_Ababa", "亚的斯亚贝巴", "yadisiyabeiba"),
        CityOption("Africa/Dar_es_Salaam", "达累斯萨拉姆", "daleisisalamu"),
        CityOption("Africa/Kinshasa", "金沙萨", "jinshasa"),
        CityOption("Africa/Luanda", "罗安达", "luoanda"),
        CityOption("Africa/Windhoek", "温得和克", "wendeheke"),
        CityOption("Africa/Harare", "哈拉雷", "halalei"),
        CityOption("Africa/Maputo", "马普托", "maputuo"),
        CityOption("Africa/Lusaka", "卢萨卡", "lusaka"),
        CityOption("Africa/Mogadishu", "摩加迪沙", "mojiadisha"),
        CityOption("Africa/Dakar", "达喀尔", "dakaer"),
        CityOption("Africa/Abidjan", "阿比让", "abirang"),
        CityOption("Africa/Bamako", "巴马科", "bamake"),
        CityOption("Africa/Niamey", "尼亚美", "niyamei"),
        CityOption("Africa/Nouakchott", "努瓦克肖特", "nuwakexiaote"),
        CityOption("Africa/Monrovia", "蒙罗维亚", "mengluoweiya"),
        CityOption("Africa/Freetown", "弗里敦", "fulidun"),
        CityOption("Africa/Conakry", "科纳克里", "kenakeli"),
        CityOption("Africa/Bissau", "比绍", "bishao"),
        CityOption("Africa/Banjul", "班珠尔", "banzhuer"),
        CityOption("Africa/Lome", "洛美", "luomei"),
        CityOption("Africa/Porto-Novo", "波多诺伏", "boduonuofu"),
        CityOption("Africa/Douala", "杜阿拉", "duala"),
        CityOption("Africa/Libreville", "利伯维尔", "liboweier"),
        CityOption("Africa/Brazzaville", "布拉柴维尔", "bulachaiweier"),
        CityOption("Africa/Bangui", "班吉", "banji"),
        CityOption("Africa/Ndjamena", "恩贾梅纳", "enjiameina"),
        CityOption("Africa/Juba", "朱巴", "zhuba"),
        CityOption("Africa/Kigali", "基加利", "jijiali"),
        CityOption("Africa/Bujumbura", "布琼布拉", "buqiongbula"),
        CityOption("Africa/Gaborone", "哈博罗内", "haboluonei"),
        CityOption("Africa/Maseru", "马塞卢", "masailu"),
        CityOption("Africa/Mbabane", "姆巴巴内", "mubabanai"),
        CityOption("Africa/Antananarivo", "塔那那利佛", "tananalifo"),
        CityOption("Africa/Port_Louis", "路易港", "luyigang"),
        CityOption("Africa/Victoria", "维多利亚", "weiduoliya"),
        CityOption("Indian/Mauritius", "路易港", "luyigang"),
        CityOption("Indian/Reunion", "圣但尼", "shengdanni"),
        CityOption("Indian/Maldives", "马累", "malei"),
        CityOption("Indian/Mahe", "维多利亚", "weiduoliya"),
        // Americas
        CityOption("America/New_York", "纽约", "niuyue"),
        CityOption("America/Chicago", "芝加哥", "zhijiage"),
        CityOption("America/Denver", "丹佛", "danfo"),
        CityOption("America/Los_Angeles", "洛杉矶", "luoshanji"),
        CityOption("America/Phoenix", "菲尼克斯", "feinikesi"),
        CityOption("America/Anchorage", "安克雷奇", "ankeleiqi"),
        CityOption("America/Adak", "阿达克", "adake"),
        CityOption("Pacific/Honolulu", "檀香山", "tanxiangshan"),
        CityOption("America/Toronto", "多伦多", "duolunduo"),
        CityOption("America/Vancouver", "温哥华", "wengehua"),
        CityOption("America/Montreal", "蒙特利尔", "mengtelier"),
        CityOption("America/Edmonton", "埃德蒙顿", "aidemengdun"),
        CityOption("America/Winnipeg", "温尼伯", "wennibo"),
        CityOption("America/Halifax", "哈利法克斯", "halifax"),
        CityOption("America/St_Johns", "圣约翰斯", "shengyuehansi"),
        CityOption("America/Mexico_City", "墨西哥城", "moxigecheng"),
        CityOption("America/Tijuana", "蒂华纳", "tihuana"),
        CityOption("America/Monterrey", "蒙特雷", "mengtelei"),
        CityOption("America/Havana", "哈瓦那", "hawana"),
        CityOption("America/Nassau", "拿骚", "nasao"),
        CityOption("America/Jamaica", "金斯敦", "jinsidun"),
        CityOption("America/Santo_Domingo", "圣多明各", "shengduomingge"),
        CityOption("America/Puerto_Rico", "圣胡安", "shenghuan"),
        CityOption("America/Port_of_Spain", "西班牙港", "xibanyagang"),
        CityOption("America/Caracas", "加拉加斯", "jialajiasi"),
        CityOption("America/Bogota", "波哥大", "bogeda"),
        CityOption("America/Lima", "利马", "lima"),
        CityOption("America/Guayaquil", "基多", "jidu"),
        CityOption("America/La_Paz", "拉巴斯", "labasi"),
        CityOption("America/Santiago", "圣地亚哥", "shengdiyage"),
        CityOption("America/Argentina/Buenos_Aires", "布宜诺斯艾利斯", "buyinuosiailisi"),
        CityOption("America/Sao_Paulo", "圣保罗", "shengbaoluo"),
        CityOption("America/Montevideo", "蒙得维的亚", "mengdeweideya"),
        CityOption("America/Asuncion", "亚松森", "yasongsen"),
        CityOption("America/Panama", "巴拿马城", "banamacheng"),
        CityOption("America/Costa_Rica", "圣何塞", "shenghesai"),
        CityOption("America/Guatemala", "危地马拉城", "weidimalacheng"),
        CityOption("America/Tegucigalpa", "特古西加尔巴", "teguxijiaerba"),
        CityOption("America/Managua", "马那瓜", "managua"),
        CityOption("America/El_Salvador", "圣萨尔瓦多", "shengsaerwaduo"),
        CityOption("America/Belize", "贝尔莫潘", "beiermopan"),
        CityOption("America/Curacao", "库拉索", "kulasuo"),
        CityOption("America/Paramaribo", "帕拉马里博", "palamalibo"),
        CityOption("America/Cayenne", "卡宴", "kayan"),
        CityOption("America/Guyana", "乔治敦", "qiaozhidun"),
        // Oceania
        CityOption("Australia/Sydney", "悉尼", "xini"),
        CityOption("Australia/Melbourne", "墨尔本", "moerben"),
        CityOption("Australia/Brisbane", "布里斯班", "bulisiban"),
        CityOption("Australia/Perth", "珀斯", "posi"),
        CityOption("Australia/Adelaide", "阿德莱德", "adelaide"),
        CityOption("Australia/Darwin", "达尔文", "daerwen"),
        CityOption("Australia/Hobart", "霍巴特", "huobate"),
        CityOption("Pacific/Auckland", "奥克兰", "aokelan"),
        CityOption("Pacific/Fiji", "苏瓦", "suwa"),
        CityOption("Pacific/Port_Moresby", "莫尔兹比港", "moerzibigang"),
        CityOption("Pacific/Noumea", "努美阿", "numeia"),
        CityOption("Pacific/Tahiti", "帕皮提", "papiti"),
        CityOption("Pacific/Apia", "阿皮亚", "apiya"),
        CityOption("Pacific/Tongatapu", "努库阿洛法", "nukualuofa"),
        CityOption("Pacific/Majuro", "马朱罗", "mazhuluo"),
        CityOption("Pacific/Tarawa", "塔拉瓦", "talawa"),
        // Other
        CityOption("Atlantic/Bermuda", "百慕大", "baimuda"),
        CityOption("America/Nuuk", "努克", "nuke"),
        CityOption("Atlantic/Cape_Verde", "佛得角", "fodejiao"),
    ).distinctBy { it.zoneId }

    private val byZoneId: Map<String, CityOption> = MAPPED.associateBy { it.zoneId }

    /** All system IANA zones, each with a Chinese name (or readable fallback), sorted A–Z by pinyin. */
    val cities: List<CityOption> by lazy {
        val mappedById = byZoneId
        ZoneId.getAvailableZoneIds()
            .map { id ->
                mappedById[id] ?: run {
                    val fallback = id.substringAfterLast('/').replace('_', ' ')
                    CityOption(id, fallback, fallback.lowercase())
                }
            }
            .sortedWith(compareBy<CityOption> { it.group == "#" }.thenBy { it.group }.thenBy { it.pinyin }.thenBy { it.zoneId })
    }

    private val groups: List<CityGroup> by lazy {
        cities.groupBy { it.group }
            .entries
            .sortedWith(compareBy<Map.Entry<String, List<CityOption>>> { it.key == "#" }.thenBy { it.key })
            .map { (letter, list) -> CityGroup(letter, list) }
    }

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
                    city.pinyin.contains(keyword) ||
                    city.pinyin.take(1) == keyword.take(1) && initialsOf(city.pinyin).startsWith(keyword)
                )
        }
    }

    /** A–Z grouped sections (optionally filtered by [query]) for the picker lists. */
    fun grouped(query: String, excludeZoneIds: Set<String> = emptySet()): List<CityGroup> {
        val matched = search(query, excludeZoneIds)
        if (matched.isEmpty()) return emptyList()
        val byLetter = matched.groupBy { it.group }
        return groups.mapNotNull { group ->
            val items = byLetter[group.letter] ?: return@mapNotNull null
            CityGroup(group.letter, items)
        }
    }

    private fun initialsOf(pinyin: String): String = pinyin
        .split(Regex("[\\s_-]+"))
        .filter { it.isNotEmpty() }
        .joinToString("") { it.take(1) }
}
