# 貢獻指南（Contributing）

感謝您對 **CampusFlow-Public** 的關注與貢獻！本專案採用 **GPL-2.0-only** 授權，歡迎回報問題、提出功能建議或提交 Pull Request。

## 回報問題（Issues）

提交 Bug 回報前，請先確認：

1. 已搜尋現有 Issue，避免重複回報。
2. 附上 App 版本號（例如 `V1.0.0`）、Android 版本、裝置型號與重現步驟。
3. **切勿張貼任何敏感資料**，包含：真實學號、密碼、Session Key、驗證碼原始圖、個人成績／課表截圖、簽章金鑰或私人 Token。

## 提交修改（Pull Requests）

1. Fork 本儲存庫並從 `main` 建立功能分支（例如 `fix/timetable-parser` 或 `feat/export-filter`）。
2. 確保程式碼符合 Kotlin / Jetpack Compose 風格，並避免引入未經確認的第三方追蹤或背景網路連線。
3. 執行本機編譯與測試確認無錯誤：
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
4. 提交清晰的 Commit 訊息與 PR 說明；若新增第三方函式庫或素材，請同步更新 `THIRD_PARTY_NOTICES.md` 並確認其授權與 **GPL-2.0-only** 相容。

## 授權同意

提交至本專案的任何貢獻，皆視為您同意該內容以本專案之 **GNU General Public License v2.0 only（`GPL-2.0-only`）** 授權條款釋出。

## 學校相容性回報

目前專案僅在「臺中一中」環境完成實測驗證。若您來自其他採用相同校務系統的學校並願意協助測試，歡迎透過 Issue 提供**已去識別化**的 HTML / JSON 結構差異（請務必移除所有個人姓名、學號、班級座號與分數）。
