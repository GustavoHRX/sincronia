<div align="center">

<img src="docs/assets/banner.svg" alt="SincronIA：为 Google 日历和 Google Tasks 打造的真正闹钟，还有习惯、目标和等级。由 Claude 协助构建。" width="100%">

**一款带有真正闹钟的 Android 日程应用，与 Google 日历和 Google Tasks 双向同步。**

[![许可证: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-1565C0)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0277BD)

🌐 [English](README.md) · **中文** · [हिन्दी](README.hi.md) · [Español](README.es.md) · [العربية](README.ar.md) · [Português](README.pt-BR.md)

</div>

---

Google 日历的提醒很容易被忽略：一声通知、一下振动，就过去了。SincronIA 把你的日程和任务变成**真正能叫醒你的闹钟**：在锁屏上全屏显示，即使在静音和"勿扰"模式下也会响铃，并提供"稍后提醒"和"关闭"。你在应用中创建或编辑的一切都会同步回 Google，你在 Google 上的修改也会出现在应用中。

> **注意：** 应用提供**巴西葡萄牙语和英语**两种语言，并跟随手机的语言设置（在 Android 13 及以上版本中，也可以单独为应用选择语言）。欢迎贡献其他语言的翻译！

## 功能

- **三种模式，一触即换：** **日程**（蓝色）、**习惯**（绿色）和**目标**（黄色）。点按或滑动标题即可切换。
- **两种语言：** 巴西葡萄牙语和英语，日期格式也随之变化（"terça-feira, 15 de dezembro" / "Tuesday, December 15"）。
- **今天**页面：问候语、你的等级、逾期任务、全天事项、带"现在"指示线的时间轴，以及今天已完成的任务。
- **日程**以月历显示，每个账号一个彩色圆点；**任务**显示你所有的 Google Tasks 列表（含子任务）。
- **创建、编辑、删除**日程和任务，与 Google 双向同步。最多支持 **3 个 Google 账号**，每个账号有自己的颜色。
- **重要日子：** 把日程标记为重要，那一天就会在日历上出现金色圆环。
- **真正的闹钟**：手机锁屏时全屏显示，使用手机时以带"稍后提醒/关闭"的通知出现，静音模式下也会响铃；重启手机、更新应用或更改时区后闹钟依然有效。
- 一次性关闭**整个重复系列**的闹钟。
- **习惯：** GitHub 风格的月历，完成的习惯越多，当天的颜色越深。完美的一天会有金色圆环，连续的天数会连在一起。
- **目标：** 例如"本月锻炼 12 次"或"阅读 30 次"，可关联一个或多个习惯；按月计算或不设期限。
- **经验值和等级：** 习惯、完美的一天、连续记录、目标和任务都会获得经验值。每 10 级可进行一次**声望**，解锁 11 个视觉主题之一（自然、复古、太空、海洋……），各有专属动画和音效。升级时，屏幕右上角会出现一道主题配色的渐变光晕。
- **每日经验值转盘：** 每天一次，转动转盘获得 0.5x 到 2x 的倍率，或者放弃并累积一点学期奖励。
- **主屏幕小部件**，有两个标签页：今天的日程（可直接完成任务）和今天的习惯（可直接打勾）。
- **离线优先**：修改会进入队列，网络恢复后自动上传。
- 设置：新日程的默认闹钟、稍后提醒时长、闹钟铃声、无时间任务的每日提醒、同步间隔、权限快捷入口，以及不含个人数据的诊断导出。

## 截图

<div align="center">

| **今天** | **日程** | **习惯** |
|:---:|:---:|:---:|
| <img src="docs/assets/screens/en/hoje.png" width="220" alt="今天"> | <img src="docs/assets/screens/en/agenda.png" width="220" alt="日程"> | <img src="docs/assets/screens/en/habitos.png" width="220" alt="习惯"> |
| **目标** | **个人资料和等级** | **每日转盘** |
| <img src="docs/assets/screens/en/metas.png" width="220" alt="目标"> | <img src="docs/assets/screens/en/perfil.png" width="220" alt="个人资料和等级"> | <img src="docs/assets/screens/en/roleta.png" width="220" alt="每日转盘"> |

**葡萄牙语界面:**

<img src="docs/assets/screens/pt-BR/hoje.png" width="160" alt="葡萄牙语界面 1"> <img src="docs/assets/screens/pt-BR/habitos.png" width="160" alt="葡萄牙语界面 2"> <img src="docs/assets/screens/pt-BR/roleta.png" width="160" alt="葡萄牙语界面 3">

<sub>演示模式，使用示例数据。</sub>

</div>

## 隐私

- **没有后端服务器。** 应用直接调用 Google 日历和 Google Tasks 的 API，不存在 SincronIA 服务器。
- 只使用两个授权范围：`calendar.events` 和 `tasks`。没有 API key，也没有 client secret。
- 你的数据保存在手机上（Room + DataStore）。Android 备份已关闭，日志中从不包含令牌、邮箱或日程标题。
- 习惯、目标、经验值和转盘数据**只保存在手机上**，从不上传到 Google。等级与账号的 Google ID 关联，从不与邮箱关联。
- "断开连接"会撤销访问权限、取消闹钟并删除本地数据。

## 即将登陆 Google Play

> 🚀 我们计划在 Google Play 上免费发布 SincronIA，供所有人使用。在此之前，你可以自行构建（见下文）。

## 使用方法

1. 打开应用并**使用 Google 账号登录**，允许访问日历和任务。
2. 当应用请求时，允许**通知**和**全屏闹钟**。如有遗漏，**今天**页面上的横幅会显示快捷入口。
3. 你的日程和任务会显示在**今天**、**日程**和**任务**页面。在"今天"页面下拉即可立即同步。
4. 点击 **+** 创建日程或任务，并选择闹钟响起的时间：开始时或提前几分钟（任务可设置具体时间）。
5. 闹钟响起时，点击**稍后提醒**或**关闭**。在**个人资料**（右上角的头像）中可以修改默认闹钟、稍后提醒时长、铃声和同步间隔。

> 💡 为了让闹钟和同步永不延迟，请在手机设置中将本应用的电池使用设为**不受限制**。

## 自行构建

要求：Android Studio（或 JDK 17+）和 Android SDK（compileSdk 37）。应用支持 Android 8.0（API 26）及以上版本。

```bash
git clone https://github.com/GustavoHRX/sincronia.git
cd sincronia
./gradlew assembleDebug test lint
```

- **演示模式（无需 Google 账号）：** 安装 debug 版本，点击 **"Entrar em modo demonstração"**。应用会自动填充示例日程和任务。
- **使用 Google 登录：** 在 Google Cloud 中创建你自己的 OAuth 客户端（一个使用你的 debug SHA-1 的 *Android* 客户端和一个 *Web* 客户端），启用 Calendar 和 Tasks API，并把 Web 客户端 ID 写入 `local.properties`：

  ```properties
  GOOGLE_WEB_CLIENT_ID=123456789-abc.apps.googleusercontent.com
  ```

  详细步骤见 [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md) 第 3.2 节。使用 `./gradlew signingReport` 获取你的 SHA-1。
- **Release 版本：** 在项目根目录创建 `key.properties`，指向你自己的 keystore（`storeFile`、`storePassword`、`keyAlias`、`keyPassword`）。没有它时，`assembleRelease` 会生成未签名的 APK。

> 切勿提交 `local.properties`、`key.properties`、keystore、`google-services.json` 或 `client_secret*.json`。`.gitignore` 已经屏蔽了这些文件。

## 技术栈

Kotlin · Jetpack Compose + Material 3 · Hilt · Room · DataStore · WorkManager · Retrofit + OkHttp + kotlinx.serialization · Credential Manager + `AuthorizationClient` · `AlarmManager.setAlarmClock()` · Jetpack Glance

```
app/src/main/java/com/sincronia/app/
├── alarm/       闹钟接收器、前台服务、全屏界面、通知
├── core/        登录、数据库（Room）、网络（Google API）、闹钟计算、日志
├── data/        仓库、同步流程（队列 + 下载）、设置、演示数据
├── navigation/  导航
├── ui/          今天、日程、任务、习惯、目标、等级和主题、每日转盘、编辑器、个人资料、引导
└── widget/      主屏幕小部件（Glance）
```

## 文档（葡萄牙语）

| 文件 | 内容 |
|---|---|
| [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md) | 完整规格：架构、同步规则、闹钟 |
| [`docs/DECISOES.md`](docs/DECISOES.md) | 决策和与规格的偏差，包含日期和原因 |

## 参与贡献

欢迎提交 issue 和 pull request。请参阅 [`CONTRIBUTING.md`](CONTRIBUTING.md)。

## 许可证

[MIT](LICENSE) © GustavoHRX
