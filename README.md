# CampusFlow-Public（學伴 CampusFlow · Android）

> 以 **Kotlin** 與 **Jetpack Compose** 打造的原生 Android 校園生活與成績查詢工具，整合成績檢視、課表與行事曆、背景排程提醒、桌面小工具與校務系統同步。

[![License: GPL v2](https://img.shields.io/badge/License-GPL%20v2-blue.svg)](LICENSE)
![Version](https://img.shields.io/badge/Version-V1.0.0-informational)
![Android](https://img.shields.io/badge/Android-7.0%2B-green)

---

## 注意

這裡發布的所有版本僅經過基本驗證，可能仍存在未發現的問題。

> [!WARNING]
> 目前支援的學校中，僅「**臺中一中**」經過實際驗證能夠正常使用，其他學校選項可能會發生不可預期的錯誤。歡迎貢獻者在去識別化前提下協助測試回報。

---

## 核心功能

### 1. 成績查詢與分析
* **多維度成績檢視**：支援段考成績與學期成績查詢，搭配科目詳情面板快速檢視單科細節。
* **視覺化分析與匯出**：提供成績趨勢分析、組距分布檢視、單科排名分析與通知單匯出（PDF / CSV）功能。

### 2. 課表、行事曆與每日總覽
* **今日總覽與課表**：集中呈現當日重點與完整課表，並可透過學術與行程樞紐頁快速切換。
* **行事曆與節日整合**：支援 iCal 訂閱格式解析、背景自動同步與臺灣節日資訊。

### 3. 獎懲紀錄與校務系統串接
* **校務資料同步**：存取並快取成績、課表、獎懲與缺曠紀錄等校園資料。
* **登入與驗證輔助**：支援驗證碼 OCR 辨識輔助、Google 密碼管理員自動填入與生物辨識解鎖。

### 4. 背景排程與通知提醒
* **自動背景檢查與同步**：利用 WorkManager 定期檢查成績更新並同步訂閱行事曆。
* **課程與行程提醒**：支援行事曆事件提醒與晨間課程提醒，並留存完整的連線稽核日誌。

### 5. 桌面小工具
* **主畫面快速查看**：內建**今日課表**、**待辦清單**與**近期成績與行事曆**三款桌面 Widget。

### 6. 安全性、隱私與流量控制
* **本機加密儲存**：帳號與密碼透過 Android Keystore AES-256 加密保存於裝置本機。
* **公開無 Token 更新**：直接透過公開儲存庫 [`419728/CampusFlow-Public`](https://github.com/419728/CampusFlow-Public) 檢查新版本、同步使用說明與下載原始碼封存檔，無需任何 GitHub Token。
* **連線範圍限制**：正常運作僅會連線至所選學校之校務系統、GitHub（檢查公開更新與說明）與使用者設定的 iCal 行事曆網址。

---

## 下載與建置

### 直接下載 APK
請至本儲存庫的 **[Releases](https://github.com/419728/CampusFlow-Public/releases)** 分頁下載已簽章的 APK。
> **最低系統需求**：Android 7.0（API 24）以上版本。

### 本機建置
```bash
git clone https://github.com/419728/CampusFlow-Public.git
cd CampusFlow-Public
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

### GitHub Actions 自動建置 Draft Release
本專案已提供 `.github/workflows/build.yml` 自動建置流程。於儲存庫設定以下 4 個 Actions Secrets，並於 **Settings → Actions → General → Workflow permissions** 開啟 **Read and write permissions**：

* `KEYSTORE_BASE64`：Release 簽章金鑰（`.jks` / `.pkcs12`）的 Base64 編碼
* `KEYSTORE_PASSWORD`：Keystore 密碼
* `KEY_ALIAS`：金鑰別名（工作流會自動映射至建置設定所需的別名）
* `KEY_PASSWORD`：金鑰密碼

推送至 `main`／`master`、推送 `V*`／`v*` 標籤或手動觸發後，工作流會自動編譯並驗證簽章 APK、產生 `.sha256` 校驗檔，並自動建立或更新對應版本的 **Draft Release（草稿）**（保留既有的更新說明文字，且不會覆蓋已正式發布的標籤）。確認與潤飾更新說明後，手動點擊 **Publish release** 即可發布給 App 內更新器使用。

---

## 公開版說明（V1.0.0）

* 包名重置為 `com.aistudio.campusflow_public.kxvp`，版本號重置為 `V1.0.0`（`versionCode = 1`）。
* 全面移除 GitHub Token 驗證與輸入流程，改為直連公開儲存庫。
* 移除四校原始校徽點陣圖，改為原創通用幾何向量徽章。
* 清除開發階段偵錯附件並補齊 GPL-2.0-only 開源授權與治理文件。

---

## 開源授權與致謝

本專案以 **GNU General Public License v2.0 only（`GPL-2.0-only`）** 授權條款釋出，版權所有 `Copyright (C) 2026 419728`。完整授權條款請參閱 [`LICENSE`](LICENSE)，版權與改寫聲明請參閱 [`NOTICE`](NOTICE)，第三方套件與字型授權清單請參閱 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。

* 特別致謝 **[tobiichi3227/TNFSH-Scoreboard](https://github.com/tobiichi3227/TNFSH-Scoreboard)**（`GPL-2.0`）：本專案之校務系統 API 串接模組（登入端點、驗證碼 `src` 欄位與首頁 `userInfo` 解析流程）參考並以 Kotlin/OkHttp 改寫自該專案。

---

## 貢獻與安全回報

* 歡迎參閱 [`CONTRIBUTING.md`](CONTRIBUTING.md) 了解回報問題與提交 Pull Request 的方式。
* 若發現安全性漏洞，請參閱 [`SECURITY.md`](SECURITY.md) 私下通報。

---

## 注意事項

1. **非官方工具聲明**：本專案為個人開發與學習研究之校園資訊整合工具，**並非**任何學校或校務系統開發單位之官方應用程式，亦與相關校務系統供應商無任何隸屬、背書或合作關係。
2. **資料正確性與即時性**：App 內顯示之成績、課表、操行紀錄、行事曆、節日資訊及各項統計分析，皆依賴校務系統回傳內容或本地資料解析。由於維護、網路狀態、資料格式變動或快取等因素，結果可能存在延遲或誤差，**所有資料均應以學校官方系統公告或教務／學務處正式紀錄為準**。
3. **帳號與資訊安全**：請妥善保管個人帳號、密碼與裝置安全。正常情況下本 App 僅對校務系統執行讀取操作，不會修改任何校務紀錄。
4. **使用規範與法律責任**：使用本工具時請遵守所屬學校之資訊系統使用規範、網路管理辦法及相關法令，切勿用於未經授權存取或高頻率請求造成伺服器負擔。
5. **無擔保聲明（AS-IS）**：本軟體依 GPL-2.0 以「現狀（AS IS）」提供，不負任何明示或默示擔保責任。
