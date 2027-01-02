# 學伴 CampusFlow · Android

學伴是一款以 Kotlin 和 Jetpack Compose 開發的 Android 校園工具，協助學生在手機上查看校務資料、管理課表與行程，並收到提醒。

[![License: GPL-2.0-only](https://img.shields.io/badge/License-GPL--2.0--only-blue.svg)](LICENSE)
![Version](https://img.shields.io/badge/Version-V2.0.0-informational)
![Android](https://img.shields.io/badge/Android-7.0%2B-green)

## 主要功能

- **查看成績**：查詢段考與學期成績、查看趨勢和排名，並匯出成績資料或通知單（PDF / CSV）。
- **整理每天行程**：查看今日課表、瀏覽行事曆，或訂閱 iCal 行事曆；也可查看臺灣節日資訊。
- **查看校務紀錄**：同步成績、獎懲與缺曠等資料，方便集中查閱。
- **接收提醒**：在背景檢查成績更新，並提醒即將開始的課程或行事曆事件。
- **使用桌面小工具**：不必開啟 App，也能快速查看今日課表、待辦事項、近期成績或行事曆。
- **切換介面主題**：保留原有的「Miuix 液體玻璃」主題，並新增獨立打造的「**Google Material 3**」介面（支援 Android 12+ Material You 動態色彩），可在「設定 → 外觀與主題」自由切換。

## 使用前請留意

> [!WARNING]
> 目前只有「**臺中一中**」經過實際測試；其他學校雖列於支援選項中，仍可能無法正常使用。若願意協助測試，請先移除所有個人資料再回報。可參閱[學校相容性清單](https://github.com/419728/CampusFlow-Public/blob/main/Document/compatibility.md)。

- 需要 Android 7.0（API 24）或更新版本。
- App 會將帳號與密碼加密保存在裝置上；請妥善保管帳號、密碼與裝置。
- App 正常情況下只會讀取校務資料，不會修改校務紀錄。請遵守學校資訊系統規範，避免未經授權的存取或過度請求。
- 顯示的資料可能因校務系統、網路或資料更新而延遲或有誤；請以學校官方公告及正式紀錄為準。
- 這是個人開發的非官方工具，與學校、教育機關及校務系統供應商皆無隸屬、背書或合作關係。

## 下載

前往[版本發佈頁面（Releases）](https://github.com/419728/CampusFlow-Public/releases)下載 APK。

## 從原始碼建置

先安裝 Git、Android Studio 與 Android SDK，再執行：

```bash
git clone https://github.com/419728/CampusFlow-Public.git
cd CampusFlow-Public
./gradlew assembleDebug
```

若要執行單元測試：

```bash
./gradlew testDebugUnitTest
```

## 隱私與網路連線

帳號與密碼使用 Android Keystore 的 AES-256 加密後儲存在本機。App 會連線至你選擇的學校校務系統、GitHub（檢查公開版本與說明），以及你自行設定的 iCal 行事曆網址；App 會使用 WorkManager 在背景執行排程檢查與同步。

## 開源授權與致謝

本專案依 **GNU General Public License v2.0 only（`GPL-2.0-only`）** 授權。簡單來說，你可以使用、修改及再散布本專案，但散布時須遵守 GPL v2 的條款。本專案不提供任何明示或默示的擔保。授權全文請見 [`LICENSE`](LICENSE)；本專案採用 v2 only 的聲明及來源致謝請見 [`NOTICE`](NOTICE)。

- 校務系統 API 串接部分參考並以 Kotlin / OkHttp 改寫自 [tobiichi3227/TNFSH-Scoreboard](https://github.com/tobiichi3227/TNFSH-Scoreboard)，其授權為 GPL v2。
- 原始介面主題與液體玻璃（Liquid Glass）導航列／按鈕元件採用 [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)（`top.yukonga.miuix.kmp`，Apache License 2.0）。
- **Google Material 3** 獨立介面主題依據 Google 官方 [Material Design 3（Material You）](https://m3.material.io/) 設計規範，並使用 Google 發布之 [Jetpack Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)（`androidx.compose.material3:material3`，原始碼位於 [AndroidX](https://cs.android.com/androidx/platform/frameworks/support/+/androidx-main:compose/material3/)，Apache License 2.0）從頭建置，不依賴原有 Miuix 主題。
- 第三方套件、字型與素材的授權資訊請見 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。

## 貢獻與安全回報

- 回報問題或提交修改前，請閱讀[貢獻指南](CONTRIBUTING.md)，並避免提供學號、密碼、成績等個人資料。
- 若發現安全漏洞，請依照 [`SECURITY.md`](Document/SECURITY.md) 的方式私下通報。

## 使用聲明
1. **非官方工具聲明**：本專案為個人開發與學習研究之校園資訊整合工具，**並非**任何學校或校務系統開發單位之官方應用程式，亦與相關校務系統供應商無任何隸屬、背書或合作關係。
2. **資料正確性與即時性**：App 內顯示之成績、課表、操行紀錄、行事曆、節日資訊及各項統計分析，皆依賴校務系統回傳內容或本地資料解析。由於維護、網路狀態、資料格式變動或快取等因素，結果可能存在延遲或誤差，**所有資料均應以學校官方系統公告或教務／學務處正式紀錄為準**。
3. **帳號與資訊安全**：請妥善保管個人帳號、密碼與裝置安全。正常情況下本 App 僅對校務系統執行讀取操作，不會修改任何校務紀錄。
4. **使用規範與法律責任**：使用本工具時請遵守所屬學校之資訊系統使用規範、網路管理辦法及相關法令，切勿用於未經授權存取或高頻率請求造成伺服器負擔。
5. **無擔保聲明（AS-IS）**：本軟體依 GPL-2.0 以「現狀（AS IS）」提供，不負任何明示或默示擔保責任。
