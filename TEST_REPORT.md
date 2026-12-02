# TEST_REPORT

**結論：沒有任何 JUnit／Instrumented／UI 測試被執行過。** 下表只有「靜態檢查」是實際執行並通過的；其餘測試**已撰寫但未執行**（環境沒有編譯器、Gradle、Android SDK、裝置，且無網路）。**「未執行」不等於通過。**

## 已實際執行
| 項目 | 結果 |
|------|------|
| `scripts/static_checks.py`（XML、字串對應、男女服裝資料庫完整性、引擎引用的層級都存在、括號平衡、無硬編碼中文） | **PASS（0 problems）** — 詳細內容見 `BUILD_REPORT.md` |
| Python 移植版引擎核對（讀取真實 `SeedData.kt`，驗證測試預期值：文件第八節六種組合、−10～40°C 雙性別單調保暖、下身／外套／風／濕度／UV／雨邊界） | **ALL EXPECTATIONS HOLD**。⚠️ 這只是檢查「我寫的測試預期有沒有算錯」，**不是**執行 JUnit，也不能證明 Kotlin 版本沒有 bug |

## 已撰寫、未執行
共 **94 個 JVM 單元測試**、**14 個儀器測試**。

| 類別 | 測試檔（數量） | 涵蓋重點 | 狀態 |
|------|----------------|----------|------|
| Unit：溫度區間 | `TempBandTest`（3） | 個人體感右閉區間（8／12／16／20／24／28／32 與其上 0.01）、−40…60°C 以 0.01 掃描無空隙且單調、共 8 個區間 | **未執行** |
| Unit：時段切換 | `PeriodPlannerTest`（8） | 17:59／18:00／23:59／00:00、晚上模式首項為今天晚上、無重疊、地點時區≠手機時區、DST 11/13 小時、跨午夜 | **未執行** |
| Unit：聚合 | `PeriodAggregatorTest`（9） | 邊界小時只算一次、無資料→NONE、部分涵蓋、機率取最大、雨勢由逐時 mm、3 小時累積換算為 mm/h、無雨量來源不產生強度、夜間無 UV、雷雨保留 | **未執行** |
| Unit：穿衣規則（新演算法） | `OutfitEngineTest`（37） | 個人體感＝體感＋偏移、男女同一套門檻、極寒依個人最低溫（怕冷體感 10°C 觸發、怕熱體感 8°C 不觸發）、**17–29°C 範例六種組合都沒有長袖**、上衣依最高溫／下身與外套依最低溫、ΔT=8 邊界、下身邊界、短褲替代、外套表、裙裝絕不是預設、怕冷者永遠不比正常／怕熱穿得少、降雨機率表、雨不加保暖層、逐時雨量決定鞋與外層、無雨量來源不虛構強度並列為缺口、雷雨、風速邊界（左閉）、3 m/s 不改任何東西、防風外套、濕度（右閉）與排汗優先、UV 只加防曬且夜間無、高溫與 UV 分離、官方警示、缺資料清單、插畫只畫穿著物 | **未執行** |
| Unit：API Mapping（CWA） | `CwaMapperTest`（9） | 3 小時時段、缺值 `-`→null、無定量雨量、天氣文字→統一狀態、7 天高低溫、UV 視窗、時間戳含時區。**樣本為依官方文件手寫的合成 JSON，非真實回應** | **未執行** |
| Unit：API Mapping（Open-Meteo） | `OpenMeteoMapperTest`（8） | unix 時間、前一小時降雨位移、null 保留、每日日期用 utc_offset、WMO 代碼、風向、能力旗標、錯誤處理。**樣本為合成 JSON** | **未執行** |
| Unit：30 分鐘自動更新 | `RefreshPolicyTest`（5） | 無紀錄、29:59 不更新、30:00 更新、>30 更新 | **未執行** |
| Unit：語系判斷 | `LocaleUtilTest`（3） | zh-TW／HK／MO／Hant→繁中；zh-CN／SG／Hans／其他→英文 | **未執行** |
| Unit：其他 | `CwaGeographyTest`（4）、`SeedDataTest`（4）、`SerializationTest`（1）、`RefreshCoordinatorTest`（3） | 資料集 ID 規律、台灣範圍判斷、男女服裝資料庫齊全且裙裝只在替代欄、JSON 往返、同鍵請求合併、失敗不污染 | **未執行** |
| Repository Test | `WeatherRepositoryAndroidTest`（5，instrumented） | 失敗保留舊資料與舊時間、來源互不覆蓋、級聯刪除、鄉鎮寫回 | **未執行** |
| Room Test | `SeedAndSettingsAndroidTest`（2，instrumented） | Seed 筆數（以 `SeedData` 為準）冪等、DataStore 跨實例保存與預設值 | **未執行** |
| 語系測試 | `LocaleResourceAndroidTest`（2，instrumented） | 驗證資源限定詞：zh-TW／HK／MO／Hant→繁中，zh-CN／SG／Hans／ja／ko／fr／en→英文 | **未執行** |
| UI Test | `HomeControlsUiTest`（5，instrumented） | 點來源名稱、Loading 圈只在忙碌時出現、選擇來源回報、偏好與風格獨立、缺值圖表與說明文字 | **未執行** |

## 無法／尚未測試的項目
| 項目 | 原因 |
|------|------|
| 深色模式即時跟隨／固定淺深色 | 需裝置；尚無自動化測試，需手動 |
| Room Migration 1→2（舊版 beta 使用者升級） | 需要 `schemas/1.json` 與 `MigrationTestHelper`，尚無測試，SQL 手寫且從未執行；建議升級前先在已安裝舊版的手機上實測 |
| 下拉重新整理手勢與「即將更新天氣」提示 | 需裝置手動 |
| Loading 不閃爍（資料庫→網路銜接） | 邏輯以單一 state update 實作，但沒有測試，需手動／加 ViewModel 測試 |
| 男生／女生插畫外觀、衣物與文字是否相符 | 需目視；程式保證同源（同一份衣物 ID），但**插畫從未被渲染過** |
| CWA 真實回應、官方警特報 | 沒有授權碼與網路；警特報未實作 |
| Open-Meteo 中文搜尋、GPS 真機 | 需網路／裝置 |
| 主題對比、無障礙（TalkBack） | 未測試 |
| 效能、記憶體、電量 | 未測試 |

## 如何執行
```sh
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest    # 需模擬器／真機
```
執行後請把結果更新到本檔。**在此之前，請勿把本專案視為已通過測試。**
