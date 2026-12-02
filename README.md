# 看天氣穿衣服 / What to Wear（Android）

依《Weather Outfit Rule Engine v1.0》演算法告訴你「現在該穿什麼」的 Android APP：四個時段穿搭卡（含人物插畫）、未來七天溫度／降雨三線圖、全球地點、CWA／Open-Meteo 雙資料來源、淺色／深色、繁中／英文。

> ## ⚠️ 請先讀：這份專案「從未被編譯過」
> 專案是在**沒有 JDK 編譯器、Gradle、Android SDK、網路**的環境中撰寫的。**沒有 APK、沒有任何 Gradle／JUnit 執行結果。**
> 已實際執行的只有 `scripts/static_checks.py`（XML／字串／Seed／括號平衡）。預期首次編譯會有少量錯誤需要修正，請見 `BUILD_REPORT.md`、`TEST_REPORT.md` 與 `TECHNICAL_SPECIFICATION.md` 第 0 章。

## 功能
四時段穿搭（白天／晚上模式）、怕冷／正常／怕熱、男生／女生風格、極寒「全副武裝」、雨／雷／風／UV／高溫提醒、下拉更新＋30 分鐘自動更新、點來源名稱切換資料來源、全球城市搜尋（最多收藏 10 個）、GPS 單次定位、七日圖表（雙 Y 軸）。

## 技術架構
Kotlin 2.2.21、Jetpack Compose（Material 3）、MVVM＋Repository、Room 2.8.4（KSP）、DataStore、Coroutines／Flow、Retrofit 2.11＋OkHttp 4.12＋kotlinx-serialization。細節與取捨見 `TECHNICAL_SPECIFICATION.md`。

## 開發環境
| 項目 | 需求 |
|------|------|
| Android Studio | 能開啟 AGP 8.13 的版本（較新版也可，會建議升級 AGP；升級路徑見規格書 1.1） |
| JDK | 17（Android Studio 內建 JBR 即可） |
| Android SDK | Platform 36、Build-Tools（由 Studio 自動安裝） |
| Gradle | 8.14.8（由 `gradle-wrapper.properties` 指定） |
| 裝置 | Android 8.0（API 26）以上，直式 |

## Gradle wrapper
`gradle-wrapper.jar` 是二進位檔，離線環境無法產生，**目前不在專案中**。三選一：
1. 用 Android Studio 直接開啟專案（它會依 `gradle/wrapper/gradle-wrapper.properties` 下載 Gradle）。
2. 已安裝 Gradle 8.14.x：`gradle wrapper --gradle-version 8.14.8`，之後用 `./gradlew`。
3. 之後 `gradlew`／`gradlew.bat`（簡化啟動腳本）即可使用。

## CWA 授權碼（中央氣象署）
1. 到 https://opendata.cwa.gov.tw/ 註冊並取得授權碼。
2. 在專案根目錄的 **`local.properties`**（已被 git 忽略）加入：`CWA_API_KEY=CWA-XXXXXXXX-....`
3. 不要把真實金鑰提交到 Git。沒有金鑰時，CWA 來源會顯示「尚未設定授權碼」，可改用 Open-Meteo（不需金鑰）。
4. **安全限制**：APK 內的金鑰可被取出；公開發行請加後端 Proxy 保管金鑰與限流。

## 建置與測試
```sh
./gradlew assembleDebug                 # Debug APK  → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest             # 94 個 JVM 單元測試
./gradlew connectedDebugAndroidTest     # 14 個儀器測試（需模擬器／真機）
./gradlew assembleRelease               # Release APK → app/build/outputs/apk/release/app-release.apk
python3 scripts/static_checks.py        # 不需 SDK 的靜態檢查（已執行過）
```

## Release 簽章
- **有** `keystore.properties`：使用該 keystore 簽署。建立方式：`./scripts/create_keystore.sh`（用 `keytool`，產生被 git 忽略的 `release.jks` 與 `keystore.properties`；此腳本已在撰寫環境實測可執行）。
- **沒有**：release 會**用 debug 金鑰簽署**（建置時會印警告）——只適合自己側載測試。
- **請永久保存 keystore 與密碼**：之後更新 APK 必須用同一把金鑰，否則無法覆蓋安裝。
- 不要把密碼寫進原始碼或提交到 Git。

## 注意事項
- Open-Meteo 免費 API **僅限非商業用途**，並需標示來源（APP 已內建）；公開／商業發行前請確認條款或改用付費方案。
- 地點搜尋使用 Open-Meteo Geocoding（GeoNames 資料）；繁體中文搜尋涵蓋度未驗證。
- 修改繁中字串請編輯 `values-b+zh+Hant/strings.xml`，再執行 `./scripts/sync_locales.sh` 同步到 zh-TW／HK／MO。
- 官方天氣警特報尚未接入（規格書 0.4）。
- 專案結構、規則、API 欄位、驗收對照皆在 `TECHNICAL_SPECIFICATION.md`。

## 授權
- **原始碼**：MIT License。
- **MIT 只涵蓋程式碼，不涵蓋 API 資料。** 資料各有自己的條款：
  - [Open-Meteo](https://open-meteo.com/en/terms)：資料採 CC BY 4.0，**需標示來源**；免費 API **僅限非商業使用**。fork 後若用於商業用途，需自行取得 Open-Meteo 的商業授權。
  - 地點搜尋使用 GeoNames 資料（經由 Open-Meteo Geocoding），需標示來源。
  - 中央氣象署開放資料：請依其網站公告之使用條款。
- 相依套件（AndroidX、Kotlin、Retrofit、OkHttp 等）各自適用其開源授權（多為 Apache-2.0）。
