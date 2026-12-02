# FogMap 组件与材料来源

更新日期：2026-11-28。本文件记录当前使用的组件、开发工具和课程材料来源；具体版本以仓库依赖声明及锁文件为准。各组件的许可证与版权声明以对应上游版本随附的 LICENSE／NOTICE 为准，本文件不重新授权课程材料或第三方组件。

## 应用与构建组件

直接依赖声明见 [版本目录](gradle/libs.versions.toml) 和 [app 构建配置](app/build.gradle.kts)。

| 组件／上游项目 | 当前版本 | 用途 |
| --- | --- | --- |
| AndroidX AppCompat | 1.7.1 | 原生页面兼容支持 |
| Material Components for Android | 1.13.0 | Material Views 组件与主题 |
| AndroidX ConstraintLayout／RecyclerView | 2.2.1／1.4.0 | 布局与列表 |
| AndroidX Navigation／Lifecycle | 2.9.5／2.9.4 | 导航、页面状态与生命周期 |
| AndroidX Room | 2.8.5 | 本机数据库及编译期处理 |
| Firebase Android BoM | 34.19.0 | 管理 Auth 与 Firestore SDK 版本；实际兼容说明见 README |
| Google Gson | 2.13.2 | JSON 序列化 |
| Android desugar_jdk_libs | 2.1.5 | 旧 Android API 上的 Java 库兼容 |
| Android Gradle Plugin／Gradle Wrapper | 8.13.2／8.13 | Android 构建 |
| Google Services Gradle plugin | 4.6.0 | Android Firebase 客户端配置接入 |

Android SDK 的 PdfRenderer、Canvas 等由 Android 平台提供。传递依赖由上述组件解析，未在这里逐项重复；本清单不是完整的传递依赖许可证汇编。

## 测试与辅助工具

JUnit 4.13.2、AndroidX Test Runner 1.7.0、Test JUnit 1.3.0、Espresso 3.7.0 用于测试，不属于应用功能模块。后端规则测试使用 `@firebase/rules-unit-testing` 6.0.0 与 Firebase JavaScript SDK 13.4.0，见 [backend/package.json](backend/package.json) 和 [锁文件](backend/package-lock.json)。

Firebase CLI 的复现版本为 15.37.0，操作说明见 [backend/README.md](backend/README.md)。Python 辅助脚本使用 PyMuPDF 读取、校验 PDF，该工具不打包进 APK，正常 Android 构建也不需要运行它。

## 课程材料

课程 PDF 来自用户提供的 XJTLU CAN201／AIP304 课件和 Module Handbook。原始文件保留在 `content/courses/*/raw/`，按团队协作需要纳入当前私有仓库；App 仅打包 manifest 与 materials 实际引用的审核文件。文件存在或已被打包不代表整门课程知识内容已整理完成，实际覆盖和来源冲突见 [课程资料管理](content/README.md)。

当前打包来源如下；具体原文件名、PDF 路径、页数、哈希与修订号分别记录在 [CAN201 materials](content/courses/CAN201/data/materials.json) 和 [AIP304 materials](content/courses/AIP304/data/materials.json)。

| 课程 | 原始文件名 | App 中的 PDF |
| --- | --- | --- |
| CAN201 | `CAN201-Lecture 3_v2025.pdf` | `pdf/lecture-03.pdf` |
| CAN201 | `CAN201 - Lecture 4_v2025.pdf` | `pdf/lecture-04.pdf` |
| CAN201 | `CAN201 - Lecture 5.pdf` | `pdf/lecture-05.pdf` |
| CAN201 | `CAN201_A_202526_SEM1_Module_Handbook.pdf` | `pdf/handbook.pdf` |
| AIP304 | `AIP304_2026_Lecture_1.pdf` | `pdf/lecture-01.pdf` |
| AIP304 | `AIP304_2026_Lecture_2.pdf` | `pdf/lecture-02.pdf` |
| AIP304 | `AIP304_2026_Lecture_3.pdf` | `pdf/lecture-03.pdf` |
| AIP304 | `AIP304_Machine_Learning_Module_Handbook.pdf` | `pdf/handbook.pdf` |

知识点解释、例子与关系是应用中的整理内容，具体依据保留在节点／关系的来源字段中；团队整理或推导不能表述为教师原话。课程材料的权利归属不因进入本仓库而改变，当前未记录其公开再分发授权。

AIP304 后续接入 Lecture 4、5、6、8A、8B、10、11、12。原始文件名、App 内路径、版本和页数以 [AIP304 materials](content/courses/AIP304/data/materials.json) 为准。

## 界面图形

现有图标与背景使用 [drawable](app/src/main/res/drawable) 下的 XML 矢量或形状资源。当前仓库未逐项记录图标的外部来源，不能仅凭文件形式确认原创或上游授权；如确认采用第三方图形，需按实际来源补充对应出处及声明。后续新增图片、字体或图标时在此补充来源信息。

## Phosphor title icons

Duotone title icons adapted from https://github.com/phosphor-icons/core (assets/duotone), downloaded 2026-12-01. Copyright (c) 2023 Phosphor Icons, MIT License; full license in licenses/phosphor/LICENSE. SVG paths converted to Android VectorDrawable with the FogMap blue palette and original translucent fills. Icons: network, brain, notebook, chats-circle, calendar-dots, book-open, gear-six, user-circle, chat-circle-text, arrow-counter-clockwise.

## XJTLU campus background

Central Building photograph from the [Xi’an Jiaotong-Liverpool University website](https://www.xjtlu.edu.cn/en/). [Original image](https://www.xjtlu.edu.cn/wp-content/uploads/2026/04/central-building.jpg). The app crops and tints the photo at display time.

Courses header panorama from [Our Campus, Xi’an Jiaotong-Liverpool University](https://www.xjtlu.edu.cn/en/campus-life/our-campus). [Original photo](https://www.xjtlu.edu.cn/wp-content/uploads/2024/02/38b85313480da8ea981c4aca59ce0f3e-scaled.jpg). The App crops the photograph and adds a fade at display time.
