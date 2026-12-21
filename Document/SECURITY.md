# 安全性政策（Security Policy）

## 支援版本

| 版本 | 是否提供安全性更新 |
| --- | --- |
| `V1.0.x` | 是 |

## 通報安全性漏洞

**請勿**在公開 GitHub Issue、Discussion 或 Pull Request 中直接張貼安全性漏洞細節、帳號密碼、校務系統 Session Key 或可重現攻擊的個資內容。

請優先透過以下方式私下通報：

1. 使用本儲存庫的 **GitHub Private Vulnerability Reporting**（位於 `Security` 分頁 → `Report a vulnerability`）。
2. 若私密通報尚未啟用，請先開立不包含任何敏感資訊的簡短 Issue，請求維護者建立私密聯繫管道。

## 範圍與原則

- 本 App 為純本機端運作之非官方校務查詢工具，不會將您的學號、密碼或成績傳送至任何開發者自架伺服器。
- 敏感憑證僅以 Android Keystore AES-256 加密儲存於裝置本機。
- App 更新檢查僅匿名存取公開儲存庫 `https://github.com/419728/CampusFlow-Public`，無需設定 GitHub Token。
- 請勿在測試漏洞時對任何學校官方伺服器進行高頻率請求或未經授權的滲透測試。
