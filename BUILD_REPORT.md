# BUILD_REPORT

**結論（撰寫環境）：沒有進行任何 Gradle 建置，沒有產生 APK。Release Build 未成功、未嘗試（環境無法）。**

## 使用者端第一次實際建置（2026-11-30，Windows PowerShell，Gradle 8.13）
指令：`gradle.bat assembleDebug`（專案根目錄）。結果：**BUILD FAILED in 1m 53s**（3 個 task 已執行）。

| 階段 | 結果 |
|------|------|
| Gradle 啟動／專案設定（`Configure project :app`） | 成功。AGP 8.13.0、Kotlin 2.2.21、KSP 2.3.3 等**插件已成功解析並套用**；僅印出預期中的「找不到 keystore.properties」警告 |
| 相依套件解析 | 成功（沒有 `Could not resolve`），代表 `libs.versions.toml` 中的版本都真實存在 |
| `:app:checkDebugAarMetadata` | **失敗，22 項問題，全部來自 Compose 1.12.1**：要求 compileSdk 37 以上，且要求 AGP 9.1.0 以上；本專案是 compileSdk 36／AGP 8.13.0 |

**原因與修正**：我選的 Compose BOM `2026.09.00` 對應 Compose 1.12.1（沒有核對官方對照表）。已改為 BOM `2026.03.01`（Compose 1.10.6、Material3 1.4.0，依官方對照表）。修正後**尚未重新建置**，因此後續結果（編譯、測試）仍屬未知。

---
## 撰寫環境（以下為我這邊的狀況）

## 建置環境（實測）
| 項目 | 結果 |
|------|------|
| 日期（UTC） | 2026-11-30 |
| OS | Ubuntu 24.04.5 LTS |
| Java | `openjdk 21.0.13`（**只有 JRE，`javac` 不存在**） |
| Gradle | 不存在 |
| Kotlin 編譯器 | 不存在 |
| Android SDK / `ANDROID_HOME` / `sdkmanager` | 不存在 |
| 網路 | **不可用**（`dl.google.com`、`repo.maven.apache.org`、`services.gradle.org` DNS 皆無法解析；pip／npm 亦無鏡像） |
| `keytool` | 存在（用於測試簽章金鑰腳本） |

結論：即使有原始碼，也無法下載 Gradle、AGP、AndroidX 相依，更沒有 Android SDK 可編譯。這是**環境限制，不是專案問題**，但也代表下表所有「建置」欄位都是「未執行」。

## 預定建置設定（專案中的設定，未經驗證）
| 項目 | 值 |
|------|----|
| JDK | 17 |
| Android Gradle Plugin | 8.13.0 |
| Gradle | 8.14.8 |
| Kotlin／KSP | 2.2.21／2.3.3 |
| compileSdk／targetSdk／minSdk | 36／36／26 |
| Version name／code | 1.0.0／1 |
| Build variant | release（`assembleRelease`） |

## 結果
| 項目 | 結果 |
|------|------|
| Gradle Sync | **未執行** |
| `assembleDebug` | **未執行** |
| `assembleRelease` | **未執行** |
| Release APK 路徑 | **無（未產生）** |
| APK 大小 | 無 |
| APK 簽章狀態 | 無（簽章設定已寫入 `app/build.gradle.kts`，從未執行；`create_keystore.sh` 已實測能產生 PKCS12 keystore） |
| `gradle-wrapper.jar` | **缺少**（二進位，無法離線產生） |

## 實際執行過的指令
```sh
python3 scripts/static_checks.py    # 最終結果：PASS (0 problems)
./scripts/sync_locales.sh           # 同步繁中字串到 zh-TW/HK/MO
scripts/create_keystore.sh          # 在暫存目錄實測，確認可產生 release.jks（已刪除）
java -version / which javac gradle kotlinc / curl 連線測試   # 僅用於確認環境限制
```
`static_checks.py` 驗證：14 個 XML 可解析；196 個字串中英對應且佔位符一致；程式引用的 159 個 `R.string` 全部存在；36 件衣物皆有字串；48 個穿搭模板（8 級距×3 體質×2 風格）齊全、引用的衣物 ID 皆存在、同級距同風格三種體質互不相同；12 個修正器合法；每個可繪製衣物皆有插畫圖層；57 個 Kotlin 檔（含測試）括號平衡；程式碼中沒有 UI 硬編碼中文（僅 CWA 解析表）。**這不是編譯。**

## 撰寫期間發現並修正的問題（沒有編譯器，靠人工審查與腳本）
1. `mkdir` 大括號展開在該 shell 無效 → 建立了錯誤目錄，已清除重建。
2. 靜態檢查腳本的註解剝除順序有誤、CJK 檢查看不到字串常值 → 已修正，檢查才有意義。
3. `GpsLocator`：被動定位提供者不可傳給 `getCurrentLocation` → 改為只用 NETWORK／GPS，被動僅用於 last-known。
4. GPS 位置移動後會把舊地快取掛在新地名下 → 移動超過約 3 km 清除快取與鄉鎮對照。
5. `toWeatherError()` 會吞掉協程取消 → 改為重新拋出 `CancellationException`。
6. 四處 Kotlin 型別推斷不確定（`emptyFlow`、`flow` 元素型別、可變區域變數 smart cast、safe-call 鏈內 smart cast）→ 改為明確寫法。
7. 30 分鐘判斷原為 ViewModel 私有函式 → 抽成 `RefreshPolicy` 以便單元測試。
8. **穿衣演算法整個替換為《Weather Outfit Rule Engine v1.0》**（見規格書第 4 章）；Room 升到 version 2（`outfit_templates` → `outfit_options`，含 `MIGRATION_1_2`），Seed 版本 2。**這次改動同樣沒有被編譯器看過**；只做了靜態檢查與 Python 移植版對照。

## 在一般環境重現與完成
1. 以 Android Studio 開啟專案（或 `gradle wrapper --gradle-version 8.14.8`）。
2. Sync。若有版本無法解析，只改 `gradle/libs.versions.toml`（標 ❓ 的版本，見規格書 1.1）。
3. `./gradlew testDebugUnitTest` → 修正編譯錯誤與失敗測試。
4. `./gradlew assembleDebug` → 裝置安裝。
5. `./scripts/create_keystore.sh` → `./gradlew assembleRelease`。
6. 完成後請**重新填寫本報告**；在那之前，請把本專案視為「完整但未編譯驗證的原始碼」。
