package app.weatheroutfit.data.remote.cwa

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class CwaCounty(
    val key: String,
    val nameZh: String,
    /** F-D0047 dataset for "next 3 days, 3-hourly" townships of this county. */
    val threeDayId: String,
    /** F-D0047 dataset for "next 7 days, 12-hourly" townships of this county. */
    val weekId: String,
    val lat: Double,
    val lon: Double
)

object CwaGeography {
    /**
     * Dataset IDs verified against the go-cwb constants table (F-D0047-001...087: odd = 3-day, even = 7-day)
     * and CWA/data.gov.tw pages for 007 (Taoyuan 1-week), 075 (Taichung 1-week), 087 (Kinmen 1-week).
     * Centroids are APPROXIMATE and only used to pick candidate counties; the township is then chosen by
     * the township coordinates returned by CWA itself.
     */
    val counties: List<CwaCounty> = listOf(
        CwaCounty("yilan", "宜蘭縣", "F-D0047-001", "F-D0047-003", 24.70, 121.74),
        CwaCounty("taoyuan", "桃園市", "F-D0047-005", "F-D0047-007", 24.95, 121.20),
        CwaCounty("hsinchu_county", "新竹縣", "F-D0047-009", "F-D0047-011", 24.65, 121.10),
        CwaCounty("miaoli", "苗栗縣", "F-D0047-013", "F-D0047-015", 24.50, 120.85),
        CwaCounty("changhua", "彰化縣", "F-D0047-017", "F-D0047-019", 24.05, 120.50),
        CwaCounty("nantou", "南投縣", "F-D0047-021", "F-D0047-023", 23.85, 120.95),
        CwaCounty("yunlin", "雲林縣", "F-D0047-025", "F-D0047-027", 23.72, 120.43),
        CwaCounty("chiayi_county", "嘉義縣", "F-D0047-029", "F-D0047-031", 23.45, 120.55),
        CwaCounty("pingtung", "屏東縣", "F-D0047-033", "F-D0047-035", 22.55, 120.55),
        CwaCounty("taitung", "臺東縣", "F-D0047-037", "F-D0047-039", 22.95, 121.15),
        CwaCounty("hualien", "花蓮縣", "F-D0047-041", "F-D0047-043", 23.80, 121.45),
        CwaCounty("penghu", "澎湖縣", "F-D0047-045", "F-D0047-047", 23.57, 119.58),
        CwaCounty("keelung", "基隆市", "F-D0047-049", "F-D0047-051", 25.13, 121.74),
        CwaCounty("hsinchu_city", "新竹市", "F-D0047-053", "F-D0047-055", 24.80, 120.97),
        CwaCounty("chiayi_city", "嘉義市", "F-D0047-057", "F-D0047-059", 23.48, 120.45),
        CwaCounty("taipei", "臺北市", "F-D0047-061", "F-D0047-063", 25.07, 121.55),
        CwaCounty("kaohsiung", "高雄市", "F-D0047-065", "F-D0047-067", 22.85, 120.60),
        CwaCounty("new_taipei", "新北市", "F-D0047-069", "F-D0047-071", 25.00, 121.60),
        CwaCounty("taichung", "臺中市", "F-D0047-073", "F-D0047-075", 24.20, 120.85),
        CwaCounty("tainan", "臺南市", "F-D0047-077", "F-D0047-079", 23.15, 120.30),
        CwaCounty("lienchiang", "連江縣", "F-D0047-081", "F-D0047-083", 26.15, 119.95),
        CwaCounty("kinmen", "金門縣", "F-D0047-085", "F-D0047-087", 24.45, 118.35)
    )

    fun byKey(key: String?): CwaCounty? = counties.firstOrNull { it.key == key }

    /** Coarse bounding boxes: Taiwan + Penghu, Kinmen, Matsu. A cheap pre-check before any network call. */
    fun isLikelyTaiwan(lat: Double, lon: Double): Boolean =
        (lat in 21.7..25.4 && lon in 119.3..122.1) ||
            (lat in 24.3..24.6 && lon in 118.1..118.6) ||
            (lat in 25.9..26.4 && lon in 119.9..120.6)

    fun candidateCounties(lat: Double, lon: Double, n: Int = 3): List<CwaCounty> =
        counties.sortedBy { distanceKm(lat, lon, it.lat, it.lon) }.take(n)

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
