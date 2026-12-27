# Roleplay Studio for Android

Roleplay Studio 的独立 Android 原生客户端仓库，使用 Kotlin 和 Jetpack Compose 实现。支持 Android 8.0（API 26）及以上版本，在手机和平板上根据可用宽度显示单栏或双栏布局。

## 功能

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

## PIN 与本地数据

- PIN 使用 PBKDF2-HMAC-SHA256（随机盐，120,000 次迭代）保存，不保存明文。
- API Key 使用 Android Keystore 中的 AES-GCM 密钥加密后写入应用私有目录。
- 对话和配置保存在应用内部存储中，`allowBackup` 已关闭。
- PIN 是设备本地的应用锁，不是服务器账号。每次应用进程冷启动都需要输入 PIN。
- 没有找回 PIN 的网络流程；如果忘记 PIN，只能清除应用数据后重新初始化。
- 为了兼容本地模型服务，应用允许明文 HTTP 端点；连接公网服务时应使用 HTTPS 端点。

## 构建

需要 JDK 17、Android SDK Platform 35 以及 Android SDK Build-Tools。项目使用 Gradle Wrapper，Gradle 版本为 8.9。

设置 SDK 路径（任选其一）：

```bash
export ANDROID_HOME=/path/to/android-sdk
```

或者在 `android/local.properties` 中写入：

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

## F-Droid / Fastlane 元数据

`fastlane/metadata/android/en-US/` 按 F-Droid 的 Fastlane 布局提供应用商店信息：

- `short_description.txt`：80 字符以内的简短描述；
- `full_description.txt`：应用完整介绍；
- `images/icon.png`：512×512 应用图标；
- `images/phoneScreenshots/`：5 张 1080×1920 手机截图；
- `changelogs/1.txt`：对应当前 `versionCode = 1` 的更新说明。

以后增加 `versionCode` 时，在 `changelogs/` 中新增 `<versionCode>.txt` 即可。元数据不依赖其他项目或仓库。

## 在设备上测试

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

### 本地模型说明

带推理阶段的本地模型（例如 Qwen3）会先消耗一部分输出 token 进行推理。应用的单条回复上限默认值为 4096，以兼容这类模型；可在「高级设置」中调整，范围为 64–8192。

### 可选的 Mock 模型服务

仓库还提供了一个无第三方依赖的 Node.js mock 服务，用于做确定性的接口和生成流程测试：

```bash
MOCK_DELAY_MS=350 node tools/mock-model-server.mjs
adb -s <device-serial> reverse tcp:38081 tcp:38081
```

端点填写 `http://127.0.0.1:38081/v1`，API Key 可填任意非空测试字符串。该服务同时支持 OpenAI 和 Anthropic 两种请求格式。

## 验证记录

- JVM 单元测试：8/8 通过，覆盖端点规范化、本地端点判断、PIN 校验、模型回复清理和提示词构造。
- `:app:assembleDebug` 与 `:app:assembleRelease` 构建通过。
- 在 Android 13（API 33，x86_64 Waydroid）设备上通过 `adb` 截图和模拟点击验证：
  - 六位数 PIN 初始化、错误 PIN 拒绝、正确 PIN 进入工作台；
  - 冷启动后要求 PIN，重启后已保存的剧本仍然存在；
  - 在 API Key 留空的情况下，使用 `http://127.0.0.1:11434/v1` 获取模型并运行 `qwen3:4b` 对话；
  - 暂停、继续、停止、删除对话、Markdown 导出；
  - 设置中修改 PIN，旧 PIN 失效、新 PIN 可登录；
  - 修改接口设置，以及使用本地端点重新获取模型列表。

## 许可证

本项目以 **GNU Affero General Public License v3.0 only**（AGPL-3.0-only）授权。完整条款见 [LICENSE](LICENSE)。

本项目是一个独立的 Android 客户端实现，参考了 Roleplay Studio 网页版的提示词、生成流程、导出结构和视觉语言。
