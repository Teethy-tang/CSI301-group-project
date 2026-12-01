# FogMap Android

CSI301 原生 Android 学习应用。Java + XML Views，单 `app` 模块。访客可使用课程、三级图谱、搜索和内置 PDF；个人理解、学习记录和个人日程按 Firebase UID 分区保存在本机；只有明确发布的快照与工单写入 Firestore。

首版主要流程已实现并完成工程、真实 Firebase 两设备共享和系统提醒验证。课程内容仍是明确标注范围的真实样例，完整课程及学校实体设备验收不冒充完成。实际验证及剩余事项见 [verification/STATUS.md](verification/STATUS.md)。产品依据保留在 `reference/`，数据约定在 `content/DATA_CONTRACT.md`。

2026-11-27 界面整理：Courses 首页仅保留两门课程入口；进入课程先看分组基本信息和课程日程，再进入图谱学习。Schedule 支持课程与事项类别组合筛选，筛选在旋转和返回后保留；事件卡片分别展示标题、状态、课程、时间和提醒说明。各页面统一卡片、文字层级、间距和可展开的辅助说明。

Course information 使用一个完整卡片，内部包含学期、按人分组的教师信息（各自的 Office hour 与 Office）及 Lecture／Lab / Tutorial 安排；Course schedule 单独成卡。课程、Lecture 和知识点局部图均提供全屏入口，保留缩放、平移、列表跳转与返回位置；全屏期间隐藏底部导航。

首次加入项目请先看 [新成员从零运行与协作指南](docs/新成员从零运行与协作指南.md)：包含克隆、Android Studio 配置、模拟器/实体手机运行、测试和任务分支/PR 流程。

## 构建

使用 JDK 17、Android SDK Platform 36、Build Tools 36.0.0。根目录就是 Android Studio 工程根目录。Gradle Wrapper 8.13 和 AGP 8.13.2 已包含，应用标识 `edu.xjtlu.csi301.fogmap`，最低 API 26。

1. 安装上述 SDK/JDK，在 Android Studio 打开此目录。
2. 在本机 `local.properties` 设置 SDK，例如 `sdk.dir=D\:/Android/Sdk`；此文件不进 Git。
3. PowerShell 中将 `JAVA_HOME` 指向 JDK 17，然后执行：

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

APK：`app/build/outputs/apk/debug/app-debug.apk`。接入设备或启动模拟器后：

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

缺少 `app/google-services.json` 时仍可构建并使用访客学习流程；界面会明确显示云端未配置，注册和私人功能不会使用假登录。完整账号流程须完成下述配置。不要向工程添加管理员密钥或私人密码。

## Firebase

当前项目为 `fogmap-7f21f`，Android 应用包名如上。Email/Password 已启用，Firestore Standard 默认数据库已在 `asia-east2` 创建，Spark 免费方案。2026-11-26 已部署仓库规则及 13 个 Ready 索引，初始化 7 条原年份课程事件，并完成 API 33/36 两设备真实注册登录、共享及权限检查。当前工作区已取得客户端配置。

`app/google-services.json` 已随当前私有仓库提供。协作者克隆后可直接使用现有 Firebase 项目，在 App 内注册自己的测试账号，无需另外下载配置、另建项目或取得管理员权限。该文件只含客户端项目/应用标识等配置，不是服务账号私钥或用户密码；Firebase 允许将此类配置随代码保存，访问权限由认证和服务端规则控制。[官方说明](https://firebase.google.com/docs/projects/api-keys)。Google Services 插件仅在该文件存在时应用。

后端部署和权限测试见 [backend/README.md](backend/README.md)。App 不使用 Analytics，不云同步私人图谱、草稿、学习状态或私人事项；关闭 Android 云备份与设备转移备份。

## 内容与依赖

`content/bundles.json` 是唯一打包入口。Gradle 只复制各 manifest 列出的数据文件和 materials 实际引用的审核 PDF；`raw/` 原始课件与 Handbook 已纳入私有仓库，便于协作整理；它们不进入 APK，也不作为运行时文件依赖。

CAN201 的 Lecture Map 覆盖全部 12 节，完整 Knowledge Map 含 105 个核心节点和 139 条关系。AIP304 仍为 Lectures 1–3 样例，含 24 个节点。两门课程共打包 17 份引用 PDF。课件包含更多例题与细节，独立人工内容复核仍待完成。CAN201 的历史日期保留原年；AIP304 当前有效学期待确认，两个版本均不自动启用课程提醒。

```powershell
python -m pip install PyMuPDF
python tools/validate_content.py
```

应用构建读取 `content/courses/*/data/` 中的 JSON 和实际引用的 `pdf/`。`tools/prepare_reviewed_content.py` 用于重建初始样例，会重写两门课的数据包与打包清单，并非日常增量更新命令；手工扩充数据后直接运行可能覆盖修改。内容维护入口与校验方法见 [课程资料管理](content/README.md)。正常构建不需要 raw 文件或 Python，不可批量自动将未审核原课件加入 APK。

直接依赖版本在 `gradle/libs.versions.toml` 锁定。组件与课程材料来源见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。Material/AndroidX 提供原生 UI、导航和状态；Room 提供本机数据库；Firebase Auth/Firestore 提供真实认证和公共数据；Gson 用于版本化 JSON；desugar_jdk_libs 2.1.5 为 API 26 提供所用 Java 集合/时间 API。

实际兼容调整：BoM 35.2.0 中 Auth 25.0.0 的 Kotlin 2.4 元数据使 AGP 8.13.2 的 D8/Lint 报错。改为 BoM **34.19.0**（Auth 24.2.0、Firestore 26.6.0）后完整编译、单元测试与 Lint 已通过；服务和产品行为不变。[Firebase 版本说明](https://firebase.google.com/support/release-notes/android#bom_v34-19-0)、[Android 编译器兼容说明](https://developer.android.com/build/kotlin-support)。

## 测试边界

`app/src/test/` 验证搜索、图谱复制、发布白名单、事件合并、建议和前台计时。`app/src/androidTest/` 验证实际 PDF 导航、Room、编辑器、账号隔离及调度。默认设备测试跳过需要本地后端的测试。

仅在测试 APK 中，显式参数 `emulatorBackend=true` 才会连接开发机的 Firebase Auth/Firestore 模拟器。此路径不进入正式 App 的登录逻辑。Debug 构建只对 `10.0.2.2`、`127.0.0.1` 和 `localhost` 放行本机测试 HTTP，Release 仍全面禁止明文流量。

```powershell
# 先按 backend/README.md 启动两个 Firebase 模拟器
.\gradlew.bat connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.emulatorBackend=true'
```

本地模拟器账号/共享通过不代表真实 Firebase 项目或真实跨设备验收通过。相关结果分开记录。

2026-11-26 已通过 11 项 Firestore 规则测试、API 33/36 各 6 项基础设备测试，以及真实云端共享、权限和 API 36 重启提醒等检查。2026-11-27 最近一次单元测试为 13 项通过，并完成相关界面、全屏图谱和筛选回归。最新样式调整后构建、Lint 与相关 API 36 设备测试通过，未重复单元、云端及独立源码构建。独立源码重建使用已有 SDK/Gradle 缓存，最近记录对应教师信息与全屏图谱阶段；具体日期、范围与未实测边界见 [验证状态](verification/STATUS.md)。

## 协作背景

截至 2026-11-28，项目已具备可运行的主要流程，接下来是在现有基础上补充、复核课程内容，并根据实际使用改进图谱和页面体验。完整课程内容尚未交付，当前已验证范围以 [验证状态](verification/STATUS.md) 为准。项目已建立 [GitHub 私有仓库](https://github.com/Teethy-tang/CSI301-group-project)，默认分支为 `main`。团队尚未确定人员分工或其他分支策略，本说明不预设职责，也不要求采用固定的 `dev` 分支。

开始修改前，可先阅读本 README 与验证状态，再按需要查看产品说明、数据约定或后端说明。沟通一下准备调整的范围、可能影响的共用文件及验证结果即可；具体任务、分支和合并方式由实际协作需要决定，贡献记录依据真实工作。

在保持数据格式和现有接口的情况下，补充课程知识、改进图谱布局和调整 UI 通常无需重建 Firebase 或底层架构。涉及稳定 ID、持久化字段、公开字段或权限规则的变化，会影响已有引用、私人数据或共享行为，需要同步考虑兼容性与相应验证。课程内容来源与知识依赖含义，和图谱的显示位置，是不同层面的修改。

使用同一 Firebase 客户端配置的各个 Git 分支会连接同一个云端项目；切换、合并或回退代码不会自动部署或回退云端规则和事件数据。GitHub 仓库访问权限也不等于 Firebase 控制台权限。普通本机开发不需要共享 CLI 登录会话或管理员凭据，详细接入说明见 [backend/README.md](backend/README.md)。

## 交付与生命周期复现

`dist/FogMap-debug.apk` 可安装；`dist/FogMap-source.zip` 包含可重建源码、审核 PDF/JSON、Wrapper、规则、索引、测试与说明。当前交付源码包显式包含该项目的 Android 客户端 `google-services.json`，不包含 CLI 登录会话、管理员密钥、私人密码、raw、AVD 或缓存。当前 Git 仓库也包含客户端配置；打包脚本仍只有在显式传入 `--include-client-config` 时才把它放入源码 ZIP，并始终排除 raw。客户端 API key 不授予管理员权限，数据访问由已部署的规则约束。

```powershell
python tools/package_source.py --include-client-config
# 在已经用 LiveBackendTest 建立验证账号的专用模拟器上：
.\tools\verify_device_lifecycle.ps1 -Device emulator-5558 -RunId verification-YOUR-ID -Role reader -Adb adb
```

生命周期脚本会重启指定模拟器、临时撤销/恢复通知权限，最终退出测试账号。需先安装最新 app 与 androidTest APK；不使用个人账号。单设备的显式测试示例：

```powershell
adb -s emulator-5558 shell am instrument -w -r -e class edu.xjtlu.csi301.fogmap.LiveCommunityUiTest -e cloudBackend true -e transportOffline true -e runId verification-YOUR-ID edu.xjtlu.csi301.fogmap.test/edu.xjtlu.csi301.fogmap.FogMapTestRunner
```

该网络用例仅操作指定模拟器的 Wi-Fi/移动数据，结束时恢复；不会修改主机网络。真实服务验收账号创建顺序见后端说明。源码 ZIP 的哈希和 APK 哈希在 `dist/SHA256.json`。`dist/` 是打包时的快照；修改工作区文档不会自动更新现有 ZIP，本次文档整理未重新打包。
