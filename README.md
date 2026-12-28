# Roleplay Studio for Android

[简体中文](#简体中文) · [繁體中文](#繁體中文) · [English](#english)

## 简体中文

Roleplay Studio 的独立 Android 原生客户端，使用 Kotlin 和 Jetpack Compose 实现。支持 Android 8.0（API 26）及以上版本，在手机和平板上根据可用宽度显示单栏或双栏布局。

### 功能

- 两个角色轮流逐句生成对话，角色 A 先开口，随后按 A → B 顺序继续。
- 兼容 OpenAI Chat Completions 和 Anthropic Messages 接口。
- 初始化时设置一个 **六位数 PIN**；每次冷启动应用都需要输入 PIN。没有用户名和密码，也没有网络账号。
- 可配置 API 端点、模型和 API Key。对于本机或私有网段的模型端点，例如 `http://127.0.0.1:11434/v1`，API Key 可以留空。
- 可通过接口读取模型列表，也可手动填写模型名称。
- 每个角色可添加 1–10 份 `.md` / `.txt` 设定文件；既可以从系统文件选择器导入，也可以在应用内直接输入文本创建设定文件。
- 支持暂停、停止和断点续写；应用进程被关闭时，生成中的对话会标记为暂停，并保留已有进度。
- 支持长期记忆摘要、上下文窗口、创意度、单条回复上限等高级设置。
- 导出 Markdown、TXT 和 JSON，使用系统文件保存界面写入用户选择的位置。
- 界面提供简体中文、繁體中文、English、Español、Français、Deutsch、Português、Русский、日本語、한국어、العربية、हिन्दी 共 12 种语言；语言跟随系统或 Android 的按应用语言设置（PIN 登录页固定为英文）。
- 不包含 Google Play 服务、广告、统计 SDK 或第三方账号服务。

### PIN 与本地数据

- PIN 使用 PBKDF2-HMAC-SHA256（随机盐，120,000 次迭代）保存，不保存明文。
- API Key 使用 Android Keystore 中的 AES-GCM 密钥加密后写入应用私有目录。
- 对话和配置保存在应用内部存储中，`allowBackup` 已关闭。
- PIN 是设备本地的应用锁，不是服务器账号。每次应用进程冷启动都需要输入 PIN。
- 没有找回 PIN 的网络流程；如果忘记 PIN，只能清除应用数据后重新初始化。
- 为了兼容本地模型服务，应用允许明文 HTTP 端点；连接公网服务时应使用 HTTPS 端点。

### 网络与隐私

- 应用代码不包含任何硬编码的 API 服务地址，也不会访问广告、统计、崩溃上报或自动更新服务器。
- 所有 HTTP 请求只发往用户在设置中填写的 API 端点主机；「获取模型」使用同一主机派生出的 `/models` 地址。
- 应用不跟随 HTTP 重定向。如果端点返回 3xx，应用会显示错误并要求用户把端点改为最终地址，避免连接用户未填写的服务器。
- DNS 解析、系统代理和 VPN 属于操作系统网络设置，由用户控制。
- APK 只声明 `INTERNET` 这一个普通权限（以及 AndroidX 自动生成的动态接收器权限）；没有存储、位置、相机等额外权限。文件选择通过系统文档选择器完成，不需要存储权限。

### 构建

需要 JDK 17、Android SDK Platform 35 以及 Android SDK Build-Tools。项目使用 Gradle Wrapper，Gradle 版本为 8.9。

设置 SDK 路径（任选其一）：

```bash
export ANDROID_HOME=/path/to/android-sdk
```

或者在项目根目录的 `local.properties` 中写入：

```properties
sdk.dir=/path/to/android-sdk
```

构建调试 APK：

```bash
./gradlew :app:assembleDebug
```

APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

运行 JVM 单元测试：

```bash
./gradlew :app:testDebugUnitTest
```

构建未签名的 release APK：

```bash
./gradlew :app:assembleRelease
```

`app/build.gradle.kts` 的 `android` 块中包含 F-Droid 扫描器要求的设置：

```kotlin
    dependenciesInfo {
        // Disable dependency metadata in APK Signing Block.
        // F-Droid scanner rejects extra signing blocks, so this must be off.
        includeInApk = false
    }
```

调试构建使用本地 debug 签名；release 构建默认不附加签名配置，适合由 F-Droid 或发布者自行签名。

### F-Droid / Fastlane 元数据

`fastlane/metadata/android/en-US/` 按 F-Droid 的 Fastlane 布局提供应用商店信息：

- `short_description.txt`：80 字符以内的简短描述；
- `full_description.txt`：应用完整介绍；
- `images/icon.png`：512×512 应用图标；
- `images/phoneScreenshots/`：5 张 1080×1920 手机截图；
- `changelogs/1.txt`：对应当前 `versionCode = 1` 的更新说明。

以后增加 `versionCode` 时，在 `changelogs/` 中新增 `<versionCode>.txt` 即可。元数据不依赖其他项目或仓库。

### 在设备上测试

安装：

```bash
adb -s <device-serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

如果模型服务运行在开发机上，而设备通过 `127.0.0.1` 访问它，需要建立 ADB reverse：

```bash
adb -s <device-serial> reverse tcp:11434 tcp:11434
```

然后启动应用，完成初始化：

1. 设置并确认一个六位数 PIN。
2. API 兼容格式选择 `OpenAI Chat Completions`。
3. API 端点填写 `http://127.0.0.1:11434/v1`。
4. API Key 留空（本机端点允许留空）。
5. 点击「获取模型」，选择本地模型（例如 `qwen3:4b`）。
6. 为角色 A 和角色 B 各自创建设定文件；文件选择器不可用时，可使用「新建设定文件」直接输入文本。
7. 完成初始化，进入工作台并开始对话。

部分使用自定义媒体提供者的环境（包括本次测试使用的 Waydroid Android 13 环境）可能拒绝文件选择器返回的 URI，应用会显示读取错误。此时可使用角色编辑区域中的「新建设定文件」创建 `.md` / `.txt` 设定文件。在标准 Android 设备上应优先使用系统文件选择器导入现有文件。

#### 本地模型说明

带推理阶段的本地模型（例如 Qwen3）会先消耗一部分输出 token 进行推理。应用的单条回复上限默认值为 4096，以兼容这类模型；可在「高级设置」中调整，范围为 64–8192。

#### 可选的 Mock 模型服务

仓库还提供了一个无第三方依赖的 Node.js mock 服务，用于做确定性的接口和生成流程测试：

```bash
MOCK_DELAY_MS=350 node tools/mock-model-server.mjs
adb -s <device-serial> reverse tcp:38081 tcp:38081
```

端点填写 `http://127.0.0.1:38081/v1`，API Key 可填任意非空测试字符串。该服务同时支持 OpenAI 和 Anthropic 两种请求格式。

### 验证记录

- JVM 单元测试：8/8 通过，覆盖端点规范化、本地端点判断、PIN 校验、模型回复清理和提示词构造。
- `:app:assembleDebug` 与 `:app:assembleRelease` 构建通过。
- 在 Android 13（API 33，x86_64 Waydroid）设备上通过 `adb` 截图和模拟点击验证：
  - 六位数 PIN 初始化、错误 PIN 拒绝、正确 PIN 进入工作台；
  - 冷启动后要求 PIN，重启后已保存的剧本仍然存在；
  - 在 API Key 留空的情况下，使用 `http://127.0.0.1:11434/v1` 获取模型并运行 `qwen3:4b` 对话；
  - 暂停、继续、停止、删除对话、Markdown 导出；
  - 设置中修改 PIN，旧 PIN 失效、新 PIN 可登录；
  - 修改接口设置，以及使用本地端点重新获取模型列表。

### 许可证

本项目以 **GNU Affero General Public License v3.0 only**（AGPL-3.0-only）授权。完整条款见 [LICENSE](LICENSE)。

本项目是一个独立的 Android 客户端实现，参考了 Roleplay Studio 网页版的提示词、生成流程、导出结构和视觉语言。

---

## 繁體中文

Roleplay Studio 的獨立 Android 原生用戶端，使用 Kotlin 和 Jetpack Compose 實作。支援 Android 8.0（API 26）以上版本，在手機和平板上依可用寬度顯示單欄或雙欄版面。

### 功能

- 兩個角色輪流逐句產生對話，角色 A 先開口，接著依 A → B 順序繼續。
- 相容於 OpenAI Chat Completions 與 Anthropic Messages 介面。
- 初始化時設定一個 **六位數 PIN**；每次冷啟動應用程式都需要輸入 PIN。沒有使用者名稱和密碼，也沒有網路帳號。
- 可設定 API 端點、模型和 API Key。對於本機或私有網段的模型端點，例如 `http://127.0.0.1:11434/v1`，API Key 可以留空。
- 可透過介面讀取模型列表，也可手動填寫模型名稱。
- 每個角色可加入 1–10 份 `.md` / `.txt` 設定檔；既可以從系統檔案選擇器匯入，也可以在應用程式內直接輸入文字建立設定檔。
- 支援暫停、停止和中斷點續寫；應用程式行程關閉時，產生中的對話會標記為暫停，並保留既有進度。
- 支援長期記憶摘要、上下文視窗、創意度、單條回覆上限等進階設定。
- 匯出 Markdown、TXT 和 JSON，使用系統檔案儲存介面寫入使用者選擇的位置。
- 介面提供簡體中文、繁體中文、English、Español、Français、Deutsch、Português、Русский、日本語、한국어、العربية、हिन्दी 共 12 種語言；語言跟隨系統或 Android 的按應用程式語言設定（PIN 登入頁固定為英文）。
- 不包含 Google Play 服務、廣告、統計 SDK 或第三方帳號服務。

### PIN 與本機資料

- PIN 使用 PBKDF2-HMAC-SHA256（隨機鹽，120,000 次迭代）儲存，不儲存明文。
- API Key 使用 Android Keystore 中的 AES-GCM 金鑰加密後寫入應用程式私有目錄。
- 對話和設定儲存在應用程式內部儲存空間，`allowBackup` 已關閉。
- PIN 是裝置本機的應用程式鎖，不是伺服器帳號。每次應用程式行程冷啟動都需要輸入 PIN。
- 沒有找回 PIN 的網路流程；如果忘記 PIN，只能清除應用程式資料後重新初始化。
- 為了相容本機模型服務，應用程式允許明文 HTTP 端點；連線公網服務時應使用 HTTPS 端點。

### 網路與隱私

- 應用程式程式碼不包含任何硬編碼的 API 服務位址，也不會存取廣告、統計、崩潰回報或自動更新伺服器。
- 所有 HTTP 請求只會送往使用者在設定中填寫的 API 端點主機；「取得模型」使用同一主機衍生出的 `/models` 位址。
- 應用程式不跟隨 HTTP 重新導向。如果端點傳回 3xx，應用程式會顯示錯誤並要求使用者把端點改為最終位址，避免連線到使用者未填寫的伺服器。
- DNS 解析、系統代理和 VPN 屬於作業系統網路設定，由使用者控制。
- APK 只宣告 `INTERNET` 這一個一般權限（以及 AndroidX 自動產生的動態接收器權限）；沒有儲存、位置、相機等額外權限。檔案選擇透過系統文件選擇器完成，不需要儲存權限。

### 建構

需要 JDK 17、Android SDK Platform 35 以及 Android SDK Build-Tools。專案使用 Gradle Wrapper，Gradle 版本為 8.9。

設定 SDK 路徑（任選其一）：

```bash
export ANDROID_HOME=/path/to/android-sdk
```

或者在專案根目錄的 `local.properties` 中寫入：

```properties
sdk.dir=/path/to/android-sdk
```

建構偵錯 APK：

```bash
./gradlew :app:assembleDebug
```

APK 輸出路徑：

```text
app/build/outputs/apk/debug/app-debug.apk
```

執行 JVM 單元測試：

```bash
./gradlew :app:testDebugUnitTest
```

建構未簽章的 release APK：

```bash
./gradlew :app:assembleRelease
```

`app/build.gradle.kts` 的 `android` 區塊中包含 F-Droid 掃描器要求的設定：

```kotlin
    dependenciesInfo {
        // Disable dependency metadata in APK Signing Block.
        // F-Droid scanner rejects extra signing blocks, so this must be off.
        includeInApk = false
    }
```

偵錯建構使用本機 debug 簽章；release 建構預設不附加簽章設定，適合由 F-Droid 或發布者自行簽章。

### F-Droid / Fastlane 中繼資料

`fastlane/metadata/android/en-US/` 依 F-Droid 的 Fastlane 版面提供應用程式商店資訊：

- `short_description.txt`：80 字元以內的簡短描述；
- `full_description.txt`：應用程式完整介紹；
- `images/icon.png`：512×512 應用程式圖示；
- `images/phoneScreenshots/`：5 張 1080×1920 手機截圖；
- `changelogs/1.txt`：對應目前 `versionCode = 1` 的更新說明。

之後增加 `versionCode` 時，在 `changelogs/` 中新增 `<versionCode>.txt` 即可。中繼資料不依賴其他專案或倉庫。

### 在裝置上測試

安裝：

```bash
adb -s <device-serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

如果模型服務執行在開發機上，而裝置透過 `127.0.0.1` 存取它，需要建立 ADB reverse：

```bash
adb -s <device-serial> reverse tcp:11434 tcp:11434
```

然後啟動應用程式，完成初始化：

1. 設定並確認六位數 PIN。
2. API 相容格式選擇 `OpenAI Chat Completions`。
3. API 端點填寫 `http://127.0.0.1:11434/v1`。
4. API Key 留空（本機端點允許留空）。
5. 點擊「取得模型」，選擇本機模型（例如 `qwen3:4b`）。
6. 為角色 A 和角色 B 各自建立設定檔；檔案選擇器無法使用時，可使用「新建設定檔」直接輸入文字。
7. 完成初始化，進入工作台並開始對話。

部分使用自訂媒體提供者的環境（包括本次測試使用的 Waydroid Android 13 環境）可能拒絕檔案選擇器回傳的 URI，應用程式會顯示讀取錯誤。此時可使用角色編輯區域中的「新建設定檔」建立 `.md` / `.txt` 設定檔。在標準 Android 裝置上應優先使用系統檔案選擇器匯入既有檔案。

#### 本機模型說明

帶推理階段的本機模型（例如 Qwen3）會先消耗一部分輸出 token 進行推理。應用程式的單條回覆上限預設值為 4096，以相容這類模型；可在「進階設定」中調整，範圍為 64–8192。

#### 可選的 Mock 模型服務

倉庫還提供一個沒有第三方相依的 Node.js mock 服務，用於做確定性的介面和產生流程測試：

```bash
MOCK_DELAY_MS=350 node tools/mock-model-server.mjs
adb -s <device-serial> reverse tcp:38081 tcp:38081
```

端點填寫 `http://127.0.0.1:38081/v1`，API Key 可填任意非空測試字串。該服務同時支援 OpenAI 和 Anthropic 兩種請求格式。

### 驗證記錄

- JVM 單元測試：8/8 通過，涵蓋端點正規化、本機端點判斷、PIN 驗證、模型回覆清理和提示詞構造。
- `:app:assembleDebug` 與 `:app:assembleRelease` 建構通過。
- 在 Android 13（API 33，x86_64 Waydroid）裝置上透過 `adb` 截圖和模擬點擊驗證：
  - 六位數 PIN 初始化、錯誤 PIN 拒絕、正確 PIN 進入工作台；
  - 冷啟動後要求 PIN，重新啟動後已儲存的劇本仍然存在；
  - 在 API Key 留空的情況下，使用 `http://127.0.0.1:11434/v1` 取得模型並執行 `qwen3:4b` 對話；
  - 暫停、繼續、停止、刪除對話、Markdown 匯出；
  - 設定中修改 PIN，舊 PIN 失效、新 PIN 可登入；
  - 修改介面設定，以及使用本機端點重新取得模型列表。

### 授權

本專案以 **GNU Affero General Public License v3.0 only**（AGPL-3.0-only）授權。完整條款見 [LICENSE](LICENSE)。

本專案是一個獨立的 Android 用戶端實作，參考了 Roleplay Studio 網頁版的提示詞、產生流程、匯出結構和視覺語言。

---

## English

An independent native Android client for Roleplay Studio, built with Kotlin and Jetpack Compose. It supports Android 8.0 (API 26) and newer, and shows a single-pane or two-pane layout on phones and tablets depending on the available width.

### Features

- Two characters generate dialogue line by line, with character A speaking first and the turns continuing in A → B order.
- Compatible with OpenAI Chat Completions and Anthropic Messages APIs.
- Setup sets a **six-digit PIN**; every cold start asks for the PIN. There is no username, password, or online account.
- The API endpoint, model, and API Key are configurable. Local or private-network endpoints such as `http://127.0.0.1:11434/v1` may leave the API Key blank.
- Models can be listed from the API or entered manually.
- Each character can have 1–10 `.md` / `.txt` setting files, imported through the system file picker or created in the app by entering text.
- Supports pause, stop, and resume; if the app process is closed, an in-progress conversation is marked paused and its progress is kept.
- Advanced settings include long-term memory summary, context window, temperature, and max reply tokens.
- Exports Markdown, TXT, and JSON through the system save dialog to a user-chosen location.
- The UI is available in 12 languages: Simplified Chinese, Traditional Chinese, English, Español, Français, Deutsch, Português, Русский, 日本語, 한국어, العربية, and हिन्दी. The language follows the system or Android's per-app language setting (the PIN login page is English).
- No Google Play services, ads, analytics SDKs, or third-party account services.

### PIN and local data

- The PIN is stored with PBKDF2-HMAC-SHA256 (random salt, 120,000 iterations); no plaintext is kept.
- The API Key is encrypted with an Android Keystore AES-GCM key before being written to app-private storage.
- Conversations and settings live in the app's internal storage; `allowBackup` is disabled.
- The PIN is a device-local app lock, not a server account. Every cold start requires the PIN.
- There is no network flow for recovering a forgotten PIN; the only option is to clear the app data and set it up again.
- Cleartext HTTP endpoints are allowed for local model servers; use HTTPS when connecting to public services.

### Network and privacy

- The app code contains no hardcoded API service URLs and does not contact ad, analytics, crash-reporting, or auto-update servers.
- All HTTP requests go only to the API endpoint host the user entered in settings; "Fetch models" derives its `/models` URL from the same host.
- The app does not follow HTTP redirects. If an endpoint returns 3xx, the app shows an error and asks the user to set the endpoint to the final URL, so it never connects to a server the user did not enter.
- DNS resolution, system proxies, and VPNs are operating-system network settings controlled by the user.
- The APK declares only the `INTERNET` normal permission (plus AndroidX's auto-generated dynamic receiver permission); there are no storage, location, or camera permissions. File picking uses the system document picker and needs no storage permission.

### Building

Requires JDK 17, Android SDK Platform 35, and Android SDK Build-Tools. The project uses the Gradle Wrapper with Gradle 8.9.

Set the SDK path using either option:

```bash
export ANDROID_HOME=/path/to/android-sdk
```

or write to `local.properties` in the project root:

```properties
sdk.dir=/path/to/android-sdk
```

Build a debug APK:

```bash
./gradlew :app:assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Run JVM unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

Build an unsigned release APK:

```bash
./gradlew :app:assembleRelease
```

The `android` block of `app/build.gradle.kts` includes the setting required by the F-Droid scanner:

```kotlin
    dependenciesInfo {
        // Disable dependency metadata in APK Signing Block.
        // F-Droid scanner rejects extra signing blocks, so this must be off.
        includeInApk = false
    }
```

Debug builds use the local debug signing key; release builds have no signing config by default, leaving signing to F-Droid or the distributor.

### F-Droid / Fastlane metadata

`fastlane/metadata/android/en-US/` provides store listing information in the F-Droid Fastlane layout:

- `short_description.txt`: short description under 80 characters;
- `full_description.txt`: full app description;
- `images/icon.png`: 512×512 app icon;
- `images/phoneScreenshots/`: five 1080×1920 phone screenshots;
- `changelogs/1.txt`: release notes for the current `versionCode = 1`.

When the `versionCode` is increased later, add `<versionCode>.txt` under `changelogs/`. The metadata does not depend on any other project or repository.

### Testing on a device

Install:

```bash
adb -s <device-serial> install -r app/build/outputs/apk/debug/app-debug.apk
```

If the model server runs on the development machine and the device reaches it through `127.0.0.1`, set up ADB reverse:

```bash
adb -s <device-serial> reverse tcp:11434 tcp:11434
```

Then launch the app and complete setup:

1. Set and confirm a six-digit PIN.
2. Choose `OpenAI Chat Completions` as the API format.
3. Enter `http://127.0.0.1:11434/v1` as the API endpoint.
4. Leave the API Key blank (local endpoints allow this).
5. Choose "Fetch models" and pick a local model such as `qwen3:4b`.
6. Create a setting file for character A and character B; if the file picker is unavailable, use "New setting file" to enter text directly.
7. Complete setup, open the studio, and start a conversation.

Some environments with a custom media provider (including the Waydroid Android 13 environment used for testing) may reject the URI returned by the file picker, and the app shows a read error. In that case, use "New setting file" in the character editor to create `.md` / `.txt` files. On standard Android devices, prefer the system file picker for importing existing files.

#### Local models

Local models with a reasoning stage (such as Qwen3) consume some output tokens for reasoning first. The app's default max reply tokens is 4096 for compatibility with those models; it can be adjusted under "Advanced settings" from 64 to 8192.

#### Optional mock model server

The repository also includes a dependency-free Node.js mock server for deterministic API and generation tests:

```bash
MOCK_DELAY_MS=350 node tools/mock-model-server.mjs
adb -s <device-serial> reverse tcp:38081 tcp:38081
```

Use `http://127.0.0.1:38081/v1` as the endpoint and any non-empty test string as the API Key. The server supports both OpenAI and Anthropic request formats.

### Verification record

- JVM unit tests: 8/8 passing, covering endpoint normalization, local-endpoint detection, PIN validation, model reply cleaning, and prompt construction.
- `:app:assembleDebug` and `:app:assembleRelease` builds pass.
- Verified on an Android 13 (API 33, x86_64 Waydroid) device using `adb` screenshots and simulated taps:
  - six-digit PIN setup, wrong PIN rejection, and correct PIN entering the studio;
  - a cold start requires the PIN, and saved conversations survive a device restart;
  - fetching a model and running a `qwen3:4b` conversation through `http://127.0.0.1:11434/v1` with a blank API Key;
  - pause, continue, stop, conversation deletion, and Markdown export;
  - changing the PIN in settings makes the old PIN fail and the new PIN accepted;
  - editing API settings and refetching models with a local endpoint.

### License

This project is licensed under the **GNU Affero General Public License v3.0 only** (AGPL-3.0-only). See [LICENSE](LICENSE) for the full text.

This is an independent Android client implementation that references the Roleplay Studio web edition for its prompts, generation flow, export structure, and visual language.
