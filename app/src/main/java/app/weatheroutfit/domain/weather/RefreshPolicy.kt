package app.weatheroutfit.domain.weather

import app.weatheroutfit.core.AppConfig

object RefreshPolicy {
    /**
     * Auto refresh rule: refresh when there is no successful update yet, or the LAST SUCCESSFUL update is at
     * least WEATHER_AUTO_REFRESH_INTERVAL_MS old (>= so exactly 30:00 refreshes). A failed attempt never counts,
     * because only successful writes move lastSuccessMs. Manual pull-to-refresh bypasses this rule entirely.
     */
    fun shouldAutoRefresh(lastSuccessMs: Long?, nowMs: Long): Boolean =
        lastSuccessMs == null || nowMs - lastSuccessMs >= AppConfig.WEATHER_AUTO_REFRESH_INTERVAL_MS
}
