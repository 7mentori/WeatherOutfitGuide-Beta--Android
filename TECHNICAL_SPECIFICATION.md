# 看天氣穿衣服 — 技術規格書（Technical Specification v1.0）

> 對應需求文件：Complete Development Specification v1.1　｜　撰寫日期：2026-11-30　｜　平台：Android（Kotlin／Jetpack Compose）
>
> **查證標記**：✅ = 本次開發期間已用官方文件／網頁查證；⚠️ = 依官方文件撰寫但**未經實際 API 回應驗證**；❓ = 依慣例／記憶選用，**首次 Gradle Sync 時須確認**。
> 本文件不隱藏不確定性：第 0 章列出所有與需求不符或尚未驗證之處。

---

## 0. 重要聲明：交付現況與已知偏差

| # | 項目 | 現況 |
|---|------|------|
| 0.1 | **APK／Gradle 建置／測試** | **未執行。** 撰寫環境只有 JRE 21（無 `javac`、Gradle、Kotlin 編譯器、Android SDK）且**完全沒有網路**（DNS 無法解析 Google／Maven）。因此**沒有 Release APK**、沒有任何 Gradle 或 JUnit 執行結果。細節見 `BUILD_REPORT.md`、`TEST_REPORT.md`。 |
| 0.2 | `gradle-wrapper.jar` | 二進位檔無法離線產生，**不存在**。已提供 `gradle-wrapper.properties`（Gradle 8.14.8）與 `gradlew`／`gradlew.bat` 啟動腳本；首次用 `gradle wrapper --gradle-version 8.14.8` 補齊，或直接用 Android Studio 開啟（IDE 會依 properties 下載 Gradle）。 |
| 0.3 | CWA 實際 JSON | ⚠️ 欄位鍵名取自 CWA 官方產品說明文件（2026/01/06 修訂版）。**沒有 API 授權碼，未能取得真實回應**；解析器以鍵名（非中文 ElementName）辨識，並對缺值（`-`）保守處理。單元測試使用依文件**手寫的合成樣本**，只能證明映射邏輯，不能證明真實回應格式。 |
| 0.4 | CWA 官方天氣警特報 | **未實作。** 警特報屬 `W-C0033` 系列（CAP 格式），本次未能確認 JSON 結構，依「不可憑印象寫欄位」原則不實作。Domain 的 `WeatherAlert` 與規則引擎（大雨／雷雨／強風／低溫／高溫提示）已完成並有單元測試，只是目前**兩個 Provider 都不產生官方警示**。雷雨提醒目前只來自「預報天氣現象含雷」。需求 24.5「官方雷雨警示必須顯示安全提醒」因此**僅部分滿足**。 |
| 0.5 | 雨勢分級 | 採需求文件的初始表（>0–2.5／>2.5–7.5／>7.5 mm/h）。**未能查證 CWA 的逐時雨勢分級**；門檻集中於 `AppConfig`，可調。 |
| 0.6 | Open-Meteo 中文搜尋 | ❓ Geocoding API 文件說明 `language` 會回傳「可用時」的翻譯名稱；中文（含繁體）涵蓋度**未驗證**，繁中介面送 `language=zh`，結果可能是簡體字或原文。英文介面送 `en`，不會出現中文。 |
| 0.7 | 資料表 | `TemperatureProfiles`、`ClothingRules`、`WeatherSources` 以**程式內不可變設定**實作（見 6.1），未建 Room Table。 |
| 0.8 | Release 簽章 | 有 `keystore.properties` 時用正式 keystore；**沒有時用 debug 金鑰簽 release**，僅適合本機側載測試（見 README）。 |
| 0.10 | **首次實際建置（使用者端，Gradle 8.13、`assembleDebug`）** | 設定階段與相依解析成功（沒有 `Could not resolve`），**第一個失敗點**是 `:app:checkDebugAarMetadata`：Compose BOM 版本選錯（見 1.1），已改為 2026.03.01。**在此之後的建置與測試結果仍未知**，預期還會有編譯錯誤。 |
| 0.11 | **穿衣演算法已替換** | 原需求「依時段最低體感溫度」在寬溫差時段會過度保暖（使用者回報：白天 17–29° 卻推薦長袖）。已整個改為《Weather Outfit Rule Engine v1.0》：個人體感、上衣依最高溫、外套依最低溫、ΔT ≥ 8 可穿脫。細節與文件矛盾的處理見 4.6。**舊的 8.01／26.5 邊界規則作廢。** |
| 0.9 | 規格表直譯 | 溫度表中「怕冷：薄長褲／正常：長褲」直譯自需求文件，三種體質的**保暖順序在少數級距並非嚴格遞增**（例如 24–26°C 怕冷＝薄長褲、正常＝長褲）。三種結果保證互不相同（腳本與單元測試驗證）。 |

---

## 第 1 章 產品概述

**定位**：打開 APP 只看主畫面，就知道現在天氣、未來七天趨勢、會不會下雨，以及接下來四個時段穿什麼。穿搭由**本機 Room 資料庫＋固定規則引擎**產生，不需要 AI 服務。

**核心功能**：GPS／全球地點、CWA＋Open-Meteo 雙資料來源、怕冷／正常／怕熱、男生／女生風格、四時段穿搭卡（含人物插畫）、七日三線圖、淺色／深色／跟隨系統、繁中／英文。

**開發原則**：UI 不呼叫 API；規則不寫在 Composable；Provider Adapter 隔離來源差異；不補造資料（缺值就是 `null`）；一次更新只由單一來源提供。

### 1.1 技術選型與版本

| 項目 | 版本 | 狀態與理由 |
|------|------|-----------|
| minSdk | 26（Android 8.0） | `java.time` 原生可用，免 desugar；採用 adaptive icon。 |
| compileSdk／targetSdk | 36 | ❓ AGP 8.13 支援 API 36。 |
| JDK | 17（建置）；Gradle 可在 JDK 21 上執行 | Android Studio 內建 JBR 即可。 |
| Android Gradle Plugin | **8.13.0** | ✅ 官方文件顯示 AGP 9.x 已是最新線（9.5.0，2026-10）。**刻意選 8.13**：AGP 9 要求改用內建 Kotlin（不能再套 `kotlin-android`）並搭配 Gradle 9.x，而本專案在無法建置的環境完成，不願疊加遷移風險。升級路徑：改用 AGP 9 內建 Kotlin、Gradle 9.x、移除 `kotlin-android`。 |
| Gradle | **8.14.8** | ✅ 官方 release notes 存在此版本；滿足 AGP 8.13 的最低 Gradle（8.13）。 |
| Kotlin | **2.2.21** | ✅ 該版本存在（亦見於他專案的相依元資料）。Compose Compiler 由 `org.jetbrains.kotlin.plugin.compose` 與 Kotlin 同版號。 |
| KSP | **2.3.3** | ✅ 在公開相依元資料中與 Kotlin 2.2.21、Room 2.8.4 同時出現；KSP 2.3.x 起版號已與 Kotlin 脫鉤。 |
| Compose BOM | **2026.03.01** | ✅ 依官方「BOM to library version mapping」頁（2026-11-18 更新）：對應 Compose UI／Foundation／Runtime **1.10.6**、Material3 **1.4.0**。**修正紀錄**：初版誤選 2026.09.00（對應 Compose 1.12.1，未核對對照表），使用者端第一次建置在 `:app:checkDebugAarMetadata` 失敗——Compose 1.12.x 要求 compileSdk 37 與 AGP 9.1.0 以上，與本專案的 AGP 8.13／compileSdk 36 不相容。⚠️ 1.10.6 是否不要求 AGP 9.x，官方對照表沒寫，仍須以建置結果為準；若再出現同類錯誤，解法是遷移到 AGP 9.x（見上列 AGP 說明）。 |
| Room | **2.8.4**（KSP） | ✅ 目前 2.x 穩定線；Room 3.0（`androidx.room3`）已發布但屬破壞性遷移，**不採用**。 |
| DataStore Preferences | 1.1.7 | ❓ |
| Lifecycle／Activity／Core | 2.9.4／1.11.0／1.17.0 | ❓ |
| Retrofit／OkHttp | 2.11.0／4.12.0 | ❓ 選用長期穩定、必然存在的版本，Retrofit 內建 `converter-kotlinx-serialization`。 |
| kotlinx-serialization／coroutines | 1.9.0／1.10.2 | ❓ |
| Navigation Compose | **不使用** | 單一主畫面＋地點頁以狀態切換即可，避免多餘相依。 |
| 定位 | `androidx.core` 的 `LocationManagerCompat` | 不引入 Play Services；只要 `ACCESS_COARSE_LOCATION`。 |

> ❓ 項目的處置：所有版本集中在 `gradle/libs.versions.toml`。首次 Sync 若有任何版本解析失敗，只需改該檔一處。

---

## 第 2 章 需求規格

### 2.1 功能列表（對應實作）

| 功能 | 實作位置 |
|------|----------|
| 來源名稱＋最後成功更新時間＋轉圈 | `ui/components/Controls.kt: SourceHeader` |
| 來源切換視窗（點選即關閉並開始抓取） | `WeatherSourceDialog`、`HomeViewModel.onSelectSource` |
| 下拉更新、「即將更新天氣」提示 | `HomeScreen`（`PullToRefreshBox`、`PullHint`） |
| 30 分鐘自動更新 | `domain/weather/RefreshPolicy`、`AppConfig.WEATHER_AUTO_REFRESH_INTERVAL_MS` |
| 四時段規劃 | `domain/time/PeriodPlanner` |
| 穿衣引擎 | `domain/outfit/OutfitEngine`、`TempBand` |
| 人物插畫／天氣圖示 | `ui/components/OutfitIllustration`、`WeatherIcons` |
| 七日圖表 | `ui/components/ForecastChart` |
| 地點搜尋／收藏／GPS | `ui/location/*`、`data/repository/LocationRepository`、`data/location/GpsLocator` |
| 主題／語系 | `ui/theme/Theme.kt`、`res/values*` |

### 2.2 更新規則（重點）

1. **更新時間**＝快取寫入成功的時間（與資料同一個 DB Transaction 寫入），不是請求開始時間。
2. 自動更新判斷：`now - lastSuccess ≥ 30 分鐘` 或從未成功；以 (locationId, sourceId) 為鍵；失敗不會移動 `lastSuccess`。
3. 下拉＝強制更新，無視 30 分鐘。
4. 同鍵請求合併（`RefreshCoordinator`）：同地點＋同來源同時只會有一個請求，其餘等待同一結果。
5. 更新失敗：不清資料、不改來源標示、不改更新時間，顯示錯誤橫幅（可重試）。
6. **來源切換**：`activeSource` 只在新來源**成功取得並寫入快取之後**才寫入 DataStore；畫面標示的來源永遠取自「畫面上資料的 `snapshot.source`」，不是使用者剛點的來源。

### 2.3 四時段（地點當地時間，左閉右開）

| 模式 | 條件 | 順序 |
|------|------|------|
| 白天 | 00:00–17:59 | 今天白天 → 今天晚上 → 明天早上 → 明天晚上 |
| 晚上 | 18:00–23:59 | 今天晚上 → 明天白天 → 明天晚上 → 後天早上 |

時間範圍：白天 06:00–18:00、晚上 18:00–隔日 06:00、早上 06:00–12:00（皆 `[start, end)`）。以 `ZoneId` 與 `LocalDateTime.atZone` 建窗，DST 當天窗長會是 11／13 小時（單元測試涵蓋）。資料時間戳一律存 epoch millis。

---

## 第 3 章 UI／UX

```
┌──────────────────────────────────────────┐
│ 天氣來源：中央氣象署 CWA(底線,可點)  ◌  ≡ │  ← 來源＋轉圈(資料庫讀取/網路更新) ＋ 設定
│ 更新於 11月30日 09:32                     │  ← 最後「成功」更新(地點時區)
│  ─ ─ 下拉時出現：「即將更新天氣」 ─ ─      │
│ ┌ 目前地點 ─────────────────────────────┐ │
│ │ 📍臺北市(可點→地點頁)  ☁ 21°  體感 20° │ │
│ └───────────────────────────────────────┘ │
│ 穿衣偏好  [🥶怕冷][🙂正常][🥵怕熱]        │
│ 穿搭風格  [男生][女生]                    │
│ ┌ 今天白天 11/30 06:00–18:00     ☁ ─────┐ │
│ │ [人物插畫]  穿搭建議：短袖＋長褲＋…    │ │
│ │             氣溫 18–22° 體感 17–21°    │ │
│ │ 降雨機率 70%（時段最高）·建議攜帶雨具   │ │
│ │ [提醒條：…]                            │ │
│ └───────────────────────────────────────┘ │
│  （共四張卡）                              │
│ ┌ 未來七天 ─────────────────────────────┐ │
│ │ °C│   橘實線=最高 藍實線=最低 綠虛線=降雨│%│ │
│ │   一 二 三 四 五 六 日  + 每日天氣圖示   │ │
│ └───────────────────────────────────────┘ │
│ 資料來源／免責聲明                         │
└──────────────────────────────────────────┘
```

- 第一次無快取：骨架（Skeleton）；有快取：先顯示舊資料再背景更新，整頁不會變空白。
- 無資料時段顯示「此時段預報資料不足」；部分涵蓋顯示「預報僅涵蓋此時段的一部分」。
- 圖表缺值：折線中斷，不以 0 取代、不插值，並顯示說明；日期欄位下方有天氣向量圖示，雨天另有雨傘圖示。
- 色彩語意（亮／暗相同語意）：最高溫橘、最低溫藍、降雨機率綠。**不使用 Dynamic Color**，以免破壞圖表辨識度。
- 插畫與圖示皆為 Compose Canvas 向量，淺色／深色皆可辨識；圖示有 `contentDescription`。

---

## 第 4 章 穿衣判斷引擎（Weather Outfit Rule Engine v1.0）

依使用者提供的《Weather_Outfit_Rule_Engine_v1.0》實作。引擎是**純 Kotlin、確定性**的函式：同樣輸入永遠得到同樣輸出；男生／女生**共用同一套溫度演算法**，只有「服裝資料庫」不同。

### 4.1 執行順序

| 步驟 | 內容 |
|------|------|
| 1 | 官方警報（目前 Provider 不產生，見 0.4）：顯示警示提醒，可強制雨具／防風 |
| 2 | **個人體感** `T_personal = 體感溫度 + P`，P：怕冷 −2、正常 0、怕熱 +2；取時段的 **最低／最高** → `pMin`、`pMax`，`ΔT = pMax − pMin` |
| 3 | **極寒**：`pMin ≤ 8` → 全副武裝（保暖內層＋毛衣＋羽絨外套＋刷毛長褲＋保暖鞋襪＋圍巾手套毛帽，插畫用雪人）。**判斷依據是個人體感**：怕冷者體感 10°C 就會觸發，怕熱者體感 8°C 不會 |
| 4 | **上衣依 `pMax` 的區間** |
| 5 | **下身依 `pMin`**（> 24°C 時再看 `pMax` 決定長褲或短褲） |
| 6 | **外套依 `pMin` 與 `ΔT`**：`ΔT ≥ 8` → 可穿脫穿搭，外套改為「攜帶」 |
| 7 | 風（只加防風層與提醒）、濕度（只給材質建議） |
| 8 | 降雨（機率表＋逐時雨量）、紫外線（只加防曬） |
| 9 | 套用男／女服裝資料庫 |
| 10 | 輸出：穿著／攜帶／可選攜帶／下身替代／防曬／降雨／推導依據（個人體感範圍、體質偏移、ΔT）／缺少的資料 |

### 4.2 溫度區間（右閉，無縫；設定在 `AppConfig.BAND_UPPER_BOUNDS_C`）

| 個人體感 T | 區間 | 上衣（依 pMax） | 外套（依 pMin） |
|-----------|------|----------------|----------------|
| T ≤ 8 | 極寒 | 發熱衣＋厚毛衣 | 羽絨外套（穿著） |
| 8 < T ≤ 12 | 寒冷 | 長袖＋毛衣（女：長袖＋針織衫） | 厚外套（ΔT<8 穿著，否則攜帶） |
| 12 < T ≤ 16 | 偏冷 | 長袖 | 男：薄外套／女：針織外套（ΔT<8 穿著，否則攜帶） |
| 16 < T ≤ 20 | 微涼 | 薄長袖 | 薄外套（攜帶） |
| 20 < T ≤ 24 | 舒適 | 短袖 | 無；ΔT≥8 時列為「可選攜帶」薄外套 |
| 24 < T ≤ 28 | 溫暖 | 輕薄短袖 | 無 |
| 28 < T ≤ 32 | 炎熱 | 排汗短袖 | 無 |
| T > 32 | 酷熱 | 超輕薄透氣上衣 | 無 |

下身（依 `pMin`）：≤ 8 刷毛保暖長褲；≤ 12 厚長褲；≤ 18 一般長褲；≤ 24 輕薄長褲；> 24 且 `pMax` ≤ 28 輕薄長褲、否則短褲。輕薄長褲搭配 `pMax > 28` 時，「短褲」列為替代。鞋：預設休閒鞋；極寒保暖鞋襪；中雨以上防水鞋取代。

### 4.3 男女服裝資料庫（`outfit_options`）

`(slot, level, presentation) → 衣物 ID`，共 27 組 × 男女 ＝ 54 列。**女生裙裝與褲襪只出現在 `ALT_BOTTOM`（「下身也可選」），絕不是預設**，極寒時不提供裙裝。

### 4.4 修正規則

| 類別 | 規則 |
|------|------|
| 風（取時段風速最大值，含陣風） | 左閉：[3,5) 輕風；[5,8) 中等；[8,10) 強風；≥ 10 大風；陣風 ≥ 13.9 m/s 至少視為強風。中等風：`pMin` ≤ 20 → 防風外套取代薄外套；強風／大風：`pMin` ≤ 24 → 防風外套（無外套則加入攜帶）；> 24°C 只給提醒。**風不改變溫度** |
| 濕度（右閉） | ≤ 60 不提醒；(60,75] 建議透氣；(75,85] 建議排汗快乾；> 85 避免厚重。`pMax` ≥ 24 且 RH ≥ 75 → 優先排汗快乾，短袖類上衣換成排汗短袖。**濕度不改變溫度** |
| 降雨機率 | < 20 不需；20–39 可選折疊傘；40–59 建議帶傘；60–79 傘＋防水外層；80–100 必須準備雨具 |
| 降雨強度（僅限有逐時雨量的來源） | 小雨：傘＋鞋選不易吸水；中雨：傘＋防水鞋；大雨：傘＋防水外套＋防水鞋。**強度優先於機率表的提示**；沒有雨量資料就不推測，並列為資料缺口 |
| 雷雨／強風／大雨 | 加「鞋底止滑」提醒；雷雨加雷電安全提醒 |
| 紫外線 | 3–5 防曬乳；6–7 ＋帽子＋太陽眼鏡；8–10、≥ 11 再加強並建議防曬衣物。**夜間不顯示**；太冷時不加遮陽帽／防曬衣。**UV 不改變保暖** |
| 高溫 | 體感最高 ≥ 30：補水提醒（與 UV 分開）；`pMax` > 32：加強防曬 |
| 雨 | **雨不增加保暖層**（測試驗證：有雨與無雨的「穿著」完全相同） |

### 4.5 資料缺口（`DataGap`）

體感缺失（改用氣溫）、濕度、風速、降雨機率、紫外線（日間）、降雨量（機率 ≥ 20% 且來源無雨量）。卡片會列出「缺少資料：…」，不會補造數字。

### 4.6 文件內部不一致與我的處理（請確認）

| # | 文件內容 | 處理 |
|---|---------|------|
| 1 | 第八節範例：一般人上衣「輕薄短袖」。但最高個人體感 29°C 依自己的區間表屬「炎熱」(28–32)，應為排汗短袖 | 依第九節正式規格 → **排汗短袖**（仍是短袖，差別只在材質） |
| 2 | 第八節範例：怕熱者沒提外套。但 `pMin` = 19 依外套表（16–20）應「建議攜帶薄外套」 | 依正式規格 → **會列出攜帶薄外套** |
| 3 | 第八節範例：怕冷者「薄長袖或輕薄短袖」。`pMax` = 27 依表屬溫暖 → 輕薄短袖 | 取**輕薄短袖** |
| 4 | 區間邊界寫法（「8～12」「8 < T ≤ 12」並存）；風速區間在邊界重疊 | 溫度、濕度採右閉；風速因最後一級是「≥ 10」，採左閉 |
| 5 | 風速寫「平均風速」，但一個時段由多個時槽組成 | 取時槽風速的**最大值**（偏保守），陣風另判 |
| 6 | 極寒原需求以「實際體感 ≤ 8」觸發、不分體質；新文件改為個人體感 | 依新文件 |
| 7 | 文件對「穿 vs. 帶」只用「穿或攜帶」形容 | 寒冷／偏冷：ΔT < 8 穿著、ΔT ≥ 8 攜帶；微涼：攜帶；舒適：ΔT ≥ 8 才「可選」。插畫只畫穿著的衣物＋帽子／太陽眼鏡／雨傘 |
| 8 | 上衣依 `pMax`、外套依 `pMin` 會產生「短袖＋攜帶厚外套」（例：10–26°C） | 這是文件的可穿脫設計；卡片會顯示「溫差大」說明 |
| 9 | 文件的涼鞋、無袖未出現在任何規則 | 衣物保留在資料庫但目前不會被推薦 |

## 第 5 章 天氣資料來源

### 5.1 CWA（預設，僅台灣）

| 項目 | 內容 | 狀態 |
|------|------|------|
| Endpoint | `GET https://opendata.cwa.gov.tw/api/v1/rest/datastore/{datasetId}` | ✅ |
| 授權 | 查詢參數 `Authorization=<key>`（需自行申請） | ✅ |
| 篩選參數 | `LocationName`（縣市資料集中為鄉鎮名）、`format=JSON` | ⚠️ |
| 3 天逐 3 小時 | `F-D0047-001,005,009,…,085`（各縣市，奇數序） | ✅ 規律＋樣本（007/075/087）核對 |
| 7 天逐 12 小時 | `F-D0047-003,007,011,…,087`（各縣市，偶數序） | ✅ |
| 全臺資料集 | `-089`（3 天）、`-091`（7 天）為**縣市層級**；`-093` 為全部鄉鎮。**不使用**（粒度不是鄉鎮／太大） | ✅/⚠️ |
| 3 天資料欄位 | `Temperature, ApparentTemperature, RelativeHumidity, WindSpeed, WindDirection, BeaufortScale, ProbabilityOfPrecipitation(3h), Weather, WeatherCode, DewPoint, ComfortIndex…` | ✅（官方產品說明文件 `data_catalog/1-1-1.pdf`） |
| 7 天資料欄位 | `MaxTemperature, MinTemperature, MaxApparentTemperature, MinApparentTemperature, ProbabilityOfPrecipitation(12h), UVIndex, UVExposureLevel, Weather, WeatherCode …` | ✅ |
| 結構 | `records.Locations[].Location[].WeatherElement[].Time[]`，`Time` 含 `DataTime` 或 `StartTime/EndTime`，`ElementValue` 為鍵值物件陣列；缺值為 `"-"` | ⚠️ |
| 發布頻率 | 每日 4 次（約 05:30／11:30／17:30／23:30，以官方文件為準） | ✅ |
| **定量降雨量** | **沒有**（只有降雨機率） | ✅ |
| 降雨機率期間 | 3 小時（3 天內）；12 小時降雨機率官方註明僅 3 天內 → **第 4–7 天為缺值，圖表呈現缺口** | ✅ |
| UV | 只在 7 天 12 小時資料，為**白天區間值**；APP 把它掛到該區間內的 3 小時時段，並標示「白天最高」；夜間不顯示 | ✅ |
| 國外地點 | **不支援** → `UnsupportedLocation`，引導切換 Open-Meteo，不偷換來源 | ✅ |
| 天氣代碼表 | `Weather_Icon.pdf`（官方）。**實作以官方天氣文字為主、代碼為輔**（文字含「雷」「雪」「雨」「霧」等關鍵字），避免我對代碼表的記憶出錯 | ✅/⚠️ |

**鄉鎮解析**：以 22 個縣市近似質心挑最近 3 個候選縣市 → 並行抓其 3 天資料集 → 以 CWA 回傳的鄉鎮經緯度找最近鄉鎮；距離 > 20 km 視為不在涵蓋範圍。結果（縣市＋鄉鎮）寫回 `saved_locations`，之後只用 `LocationName` 篩選抓單一鄉鎮。（避免嘉義市／嘉義縣、新竹市／新竹縣等飛地被質心誤判。）

**金鑰**：`local.properties` 的 `CWA_API_KEY` → `BuildConfig.CWA_API_KEY`。空白時 CWA 回報「未設定授權碼」，不會用假 Key。**誠實限制**：APK 內的金鑰可被反編譯取出，不是秘密；公開發行應加簡易後端 Proxy 保管金鑰與限流。目前以「不需伺服器即可運作」為優先。

### 5.2 Open-Meteo（全球）

| 項目 | 內容 | 狀態 |
|------|------|------|
| Forecast | `GET https://api.open-meteo.com/v1/forecast` | ✅ |
| Hourly | `temperature_2m, apparent_temperature, relative_humidity_2m, precipitation_probability, precipitation, weather_code, wind_speed_10m, wind_gusts_10m, wind_direction_10m, uv_index` | ✅ |
| Daily | `weather_code, temperature_2m_max, temperature_2m_min, precipitation_probability_max` | ✅ |
| Current | `temperature_2m, apparent_temperature, relative_humidity_2m, weather_code, wind_speed_10m` | ✅ |
| 參數 | `timezone=auto`、`forecast_days=8`、`timeformat=unixtime`、`wind_speed_unit=ms` | ✅ |
| 時間語意 | `unixtime` 為 UTC instant，DST 安全；文件指出回傳 `utc_offset_seconds` 在請求時固定、範圍內 DST 變化被忽略，建議用 unixtime 並在 App 以回傳 `timezone` 轉換。**每日**時間戳需用 `utc_offset_seconds` 格式化才是當地日期（`OpenMeteoMapper` 已照做） | ✅ |
| **降雨量語意** | `precipitation` 與 `precipitation_probability` 為**前一小時**的值 → 第 *i+1* 筆對應時段 *[t_i, t_i+1h)*（`OpenMeteoMapper` 已位移，最後一格為未知而非 0） | ✅ |
| 授權 | CC BY 4.0，需標示來源（UI 已加「Weather data by Open-Meteo.com」連結）；免費 API **僅限非商業**，並有每分鐘／每小時／每日呼叫上限（撰寫時查得 600／5,000／10,000，**以 `https://open-meteo.com/en/terms` 為準**）。公開或商業發行需改用付費方案 | ✅ |

### 5.3 Geocoding

`GET https://geocoding-api.open-meteo.com/v1/search?name=&count=10&language=&format=json`（✅）。回傳 `id, name, latitude, longitude, timezone, country_code, country, admin1…`；空欄位省略；`count` 預設 10。APP 以 debounce 400 ms、至少 2 字元、最多 10 筆。中文涵蓋度見 0.6。

### 5.4 兩來源比較與缺漏策略

| 能力 | CWA | Open-Meteo |
|------|-----|------------|
| 範圍 | 台灣鄉鎮 | 全球 |
| 體感溫度 | 有（3 小時） | 有（逐時） |
| 降雨機率 | 3 小時（3 天內）／12 小時 | 逐時＋每日最大 |
| 雨量 | **無** | 有（逐時 mm） |
| UV | 12 小時區間值 | 逐時 |
| 陣風 | 無 | 有 |

缺值一律 `null`，不填 0、不插值；`WeatherSnapshot.capabilities` 標示該來源能力，引擎據此決定能顯示什麼。**不混用來源欄位。**

### 5.5 快取與切換流程
Room `weather_cache`，主鍵 (locationId, sourceId)，payload 為 `WeatherSnapshot` JSON，附 `lastSuccessMs`、涵蓋區間、`schemaVersion`（不符即忽略）。切換來源：關窗→抓新來源→成功才寫快取並更新 `activeSource`→畫面切換；失敗保留舊資料／舊來源／舊時間。重試：IOException 最多 2 次（0.6 s、1.2 s 退避）；HTTP 錯誤不重試；OkHttp connect/read 15 s、整體 30 s；協程取消會一併取消請求。

---

## 第 6 章 資料模型與資料庫

### 6.1 Room（**version 2**，`exportSchema=true`）

| 表 | 欄位（型別／可空） | 鍵／索引 |
|----|--------------------|----------|
| `clothing_items` | id TEXT, category TEXT, nameKey TEXT, warmth INT, breathability INT, minTempC INT, maxTempC INT, windproof BOOL, waterproof BOOL, layerId TEXT | PK id |
| `outfit_options` | id, slot, level, presentation, itemIds（可為空字串） | PK id；UNIQUE(slot, level, presentation) |
| `weather_modifiers` | kind, level, addItemIds, tipKey | PK(kind, level) |
| `saved_locations` | id, name, admin?, country?, countryCode?, latitude REAL, longitude REAL, timeZoneId, isGps BOOL, sortOrder INT, addedAtMs LONG, cwaCountyKey?, cwaTownship? | PK id |
| `weather_cache` | locationId, sourceId, payloadJson, lastSuccessMs LONG, coverageStartMs, coverageEndMs, schemaVersion INT | PK(locationId, sourceId)；FK locationId→saved_locations(id) ON DELETE CASCADE |

**不建 Table 的項目**：`TemperatureProfiles`（三種體質＝列舉＋模板，不是數值參數）、`ClothingRules`（溫度級距＝`TempBand` 純函式，需保證無縫與可單元測試）、`WeatherSources`（兩個固定來源＝列舉，能力由 Provider 與 `SourceCapabilities` 描述）。這三者是不可變的程式設定，放資料庫只會增加不一致風險。

**Seed**：`SeedData`（40 件衣物、54 列男女服裝資料庫、21 修正器），`SeedInitializer.ensureSeeded()` 於 App 啟動時依 `SEED_VERSION` 冪等寫入（失敗 → UI 提示，不崩潰）。**Migration**：`MIGRATION_1_2`（已實作）：刪除 `outfit_templates`、建立 `outfit_options`（SQL 與 Room 產生的定義一致），**不動** `saved_locations`／`weather_cache`；Seed 版本升到 2，啟動時自動重填。此 Migration **尚未用 `MigrationTestHelper` 測過**（需要 `schemas/1.json`，該檔在你本機第一次建置時由 KSP 產生）。使用者資料表不得 destructive；Seed 表可重建。

### 6.2 DataStore
`profile`（預設 NORMAL）、`presentation`（預設 MALE）、`theme`（預設 SYSTEM）、`active_source`（預設 CWA）、`current_location`、`seed_version`。**最後更新時間不放 DataStore**，在 `weather_cache`。

---

## 第 7 章 程式架構

```
app/src/main/java/app/weatheroutfit/
├─ WeatherOutfitApp.kt, MainActivity.kt
├─ core/        AppConfig, AppContainer(手動 DI), NetworkModule, LocaleUtil
├─ domain/
│  ├─ model/    Models, WeatherError
│  ├─ time/     PeriodPlanner
│  ├─ weather/  PeriodAggregator, Advisors(Rain/UV), RefreshPolicy
│  └─ outfit/   TempBand, OutfitModels, OutfitEngine
├─ data/
│  ├─ local/    Entities, Daos, AppDatabase, SettingsStore, seed/(SeedData, SeedInitializer)
│  ├─ remote/   WeatherProvider(+retry/錯誤映射), cwa/(Api,Mapper,Geography,Provider), openmeteo/(Api,Mapper,Provider,GeocodingApi)
│  ├─ repository/ WeatherRepository, LocationRepository, RefreshCoordinator
│  └─ location/ GpsLocator
└─ ui/ theme/, components/(圖示、插畫、圖表、控制項), home/(HomeScreen, HomeViewModel), location/, settings/, UiText
```

| 類別 | 責任 |
|------|------|
| `WeatherProvider`／`CwaProvider`／`OpenMeteoProvider` | 來源 Adapter：抓取→轉成統一 `WeatherSnapshot` |
| `CwaMapper`／`OpenMeteoMapper` | 純函式映射（可單元測試） |
| `WeatherRepository` | 唯一同時接觸 Provider 與快取的地方；Transaction 寫入；`RefreshCoordinator` 防重複 |
| `PeriodPlanner`／`PeriodAggregator` | 時段窗與資料彙整（含涵蓋度） |
| `OutfitEngine` | 純 Kotlin 規則引擎，輸入 `PeriodWeather＋偏好`，輸出 `OutfitAdvice` |
| `HomeViewModel` | 狀態機：資料庫讀取→（銜接）網路更新；單一 `isBusy`，不閃爍；偏好切換只重算不連網 |
| `OutfitIllustration` | 依衣物 ID 疊圖層，文字與插畫同源 |

UI 狀態對應：`Idle／LoadingFromDatabase（loadingFromDb）／AutoRefresh／ManualRefresh／ChangingSource／Error（error）`，以 `loadingDb` 與 `refreshCount＋mode` 表示；離開「讀庫」與進入「更新」在**同一個 state update** 完成。

---

## 第 8 章 多語系與主題

- 預設 `values/` ＝英文；`values-b+zh+Hant/` 為繁中來源檔，另以腳本複製成 `values-zh-rTW/-rHK/-rMO`（確保 zh-TW／zh-HK／zh-MO 皆命中）。簡中（zh-CN／zh-SG／zh-Hans）沒有對應資源 → 落到英文。`res/xml/locales_config.xml` 支援 Android 13+ 系統「App 語言」；**無 APP 內語言按鈕**。
- 所有畫面文字、天氣狀態、衣物名稱（資料庫存字串 Key `clothing_*`，以 `getIdentifier` 取值）、提示、錯誤、無障礙描述皆在字串資源；CWA 原始中文只用於**判斷**天氣類型，不顯示。日期時間以 `DateFormat.getBestDateTimePattern(locale, …)` 在**地點時區**格式化。
- 主題：`ThemeMode`（SYSTEM 預設／LIGHT／DARK）存 DataStore；SYSTEM 用 `isSystemInDarkTheme()` 即時跟隨；LIGHT／DARK 不受系統影響；狀態列／導覽列圖示顏色跟隨 APP 主題。

## 第 9 章 錯誤處理

| 情境 | 處理 |
|------|------|
| 無網路／逾時／HTTP／429／空資料／格式異常 | `WeatherError` 各型別 → 錯誤橫幅（含來源名）＋保留舊資料＋重試 |
| 缺 CWA 金鑰／金鑰無效 | 明確訊息；提供「切換來源」按鈕 |
| 國外地點用 CWA | `UnsupportedLocation`，不偷換來源；地點清單也顯示提示 |
| GPS 無權限／服務關閉／取不到 | 對應訊息，仍可手動搜尋；只在使用者觸發時取一次定位 |
| 搜尋無結果／失敗 | 專屬提示 |
| 資料庫讀取失敗 | 快取解碼失敗視為無快取；Seed 失敗 → 顯示提示、不崩潰 |
| 更新中切換地點／偏好／風格／來源 | 計數式 Loading；同鍵合併；偏好切換不重抓 |
| GPS 位置移動 > 約 3 km | 清除 `gps` 的舊快取與鄉鎮對照，避免舊地資料掛在新地名下 |
| 資料過期 | ≥ 3 小時顯示「資料可能已過期」；始終顯示來源與更新時間 |

## 第 10 章 測試計畫

| 層級 | 內容 | 檔案 |
|------|------|------|
| Unit（JVM，94 個） | 溫度邊界（8.0／8.01／26.5／掃描無空隙）、時段邊界（17:59／18:00／23:59／00:00）、跨時區、DST、聚合不重複計入、CWA／Open-Meteo 映射、30 分鐘規則、規則引擎（體質／風格／雨／UV／風／警示）、語系判斷、Seed 完整性、防重複請求 | `app/src/test` |
| Instrumented（14 個） | Room Seed 冪等、DataStore 持久化、Repository 失敗保留舊資料／來源互不覆蓋／級聯刪除、**語系資源（zh-TW/HK/MO/Hant → 繁中；zh-CN/SG/Hans 等 → 英文）**、Compose UI（來源點擊、Loading 圈、來源選擇、偏好選擇、缺值圖表） | `app/src/androidTest` |
| 靜態檢查 | `scripts/static_checks.py`（XML、字串對應、Seed、括號平衡、無硬編碼中文） | 已實際執行 |
| 手動 | 下拉手勢、深色／淺色即時切換、插畫外觀、真機 GPS、CWA 實際回應 | 需裝置＋金鑰 |

**實際執行狀況見 `TEST_REPORT.md`（目前僅靜態檢查已執行）。**

## 第 11 章 驗收條件對照

| 需求 | 驗證方式 | 狀態 |
|------|---------|------|
| 24.1 Loading／下拉／30 分鐘／失敗保留 | `RefreshPolicyTest`、`RefreshCoordinatorTest`、`WeatherRepositoryAndroidTest`、手動（下拉手勢、無閃爍） | 程式已寫，**未執行** |
| 24.2 來源切換 | `HomeControlsUiTest`、手動（失敗情境需斷網） | **未執行** |
| 24.3 偏好／角色／重啟保留 | `OutfitEngineTest`、`SeedAndSettingsAndroidTest`、手動 | **未執行** |
| 24.4 穿衣判斷 | `TempBandTest`、`OutfitEngineTest` | **未執行** |
| 24.5 雨／UV／雷雨警示 | `OutfitEngineTest`、`PeriodAggregatorTest`；**官方警示未實作（0.4）** | **部分** |
| 24.6 七日圖表 | `HomeControlsUiTest`（缺值）、手動（雙軸／顏色／虛線） | **未執行** |
| 24.7 地點搜尋 | 手動（需網路）；debounce／上限在程式中 | **未執行** |
| 24.8 時段切換 | `PeriodPlannerTest`、`PeriodAggregatorTest` | **未執行** |
| 24.9 語系／主題 | `LocaleResourceAndroidTest`、`LocaleUtilTest`、手動 | **未執行** |
| 24.10 最終建置 | Gradle Sync／assembleDebug／assembleRelease | **未執行（環境無法）** |

## 第 12 章 開發與交付階段

| Stage | 完成度 |
|-------|--------|
| 1 規格研究 | 已完成（含 0 章聲明） |
| 2 專案初始化 | 檔案已建立；**Sync／Debug Build 未驗證** |
| 3 資料庫與設定 | 程式與測試已寫；未執行 |
| 4 天氣 API | 程式與映射測試已寫；**未對真實 API 驗證** |
| 5 穿衣引擎 | 程式與測試已寫；未執行 |
| 6 重新整理機制 | 程式已寫；未執行 |
| 7 主畫面 UI | 程式已寫；**從未渲染過** |
| 8 地點搜尋 | 程式已寫；未執行 |
| 9 來源切換／主題 | 程式已寫；未執行 |
| 10 測試／Release Build | **未執行** |
| 11 文件 | 已完成並誠實記錄 |

**首次在 Android Studio 開啟的建議順序**：Sync → 修版本（若有）→ `./gradlew testDebugUnitTest` → 修編譯錯誤 → `assembleDebug` → 裝置跑 `connectedDebugAndroidTest` → 填 CWA 金鑰實測。**由於這份程式碼從未被編譯器看過，預期會有少量編譯錯誤需要修正。**
