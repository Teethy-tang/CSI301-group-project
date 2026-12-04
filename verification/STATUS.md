# Verification status — 2026-12-05

首版主要流程已实现；以下按各轮实际结果记录，内容覆盖和未实测边界在末尾单列。

## 视觉与交互改版（2026-12-05）

- Courses 延续校园照片页首，在暖底上重新调整标题、课程卡与触控层次。学习页先呈现概念正文、出处和私人批注。课程、个人和社区图谱统一选中、关系与列表操作。私人批注、短表单与日程输入共用 Material 描边样式。
- API 33 的 11 项、API 36 的 20 项合并后设备回归通过，另通过窄屏图谱编辑和最终批注的标准屏与窄屏复验。公开图谱的只读列表、双账号、发布更新和评论使用本地 Firebase。Debug 与测试 APK 构建、22 项单元测试、Lint（0 错误）、两门课 196 个知识点及 PDF 校验通过。
- CAN201 的 DNS 与 PDF 往返、私有批注与 Saved，以及 AIP304 的 Logistic regression → Gradient descent → Lecture 2 物理第 32 页均已实测。六组前后截图、术语和复验范围见[设计与验证记录](fogmap-ui-refresh.md)。

## My Maps 按钮、圆角与空画布（2026-12-04）

- 深色主按钮用白色图标。My Maps 的 New map 连点只建一份草稿，未命名地图显示 Untitled map。列表卡片和普通卡片共用 12 dp 圆角，常规输入框为 16 dp。
- 空个人图谱进入页面即显示蓝色画布。画布内按查看和编辑状态给出简短提示，编辑中的加号在进入编辑后出现。
- Debug 构建、22 项单元测试和 Lint（0 错误）通过。隔离的 API 36 模拟器通过 3 项回归，验证新建连点、空画布与草稿编辑、同页列表圆角、收藏建图、发布预览与私人批注。320 dp 窄屏和 1.3 倍字号下的图谱编辑回归通过。设备验证使用本地 Firebase 模拟器。

## 私人批注与发布草稿回归修复（2026-12-04）

- 按类型清除收藏和学习标记后，私人批注仍可从 Saved 打开。恢复更新草稿并调整公开范围后仍更新同一帖子。确认待处理发布后重新加载当前分享列表，保留刷新入口。
- JDK 17 执行 \`gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline\` 通过。22 项单元测试通过，Lint 0 错误。\`python tools/validate_content.py\` 通过两门课 196 个节点与 PDF 引用校验。
- 本机 Firebase Auth／Firestore 下，\`node --test backend/rules.test.mjs\` 的 20 项规则测试通过。使用 \`emulatorBackend=true\` 在 API 33 跑 2 项针对性设备测试，在独立 API 36 模拟器跑 18 项相关回归，全部通过。设备验收使用本地 Firebase，覆盖批注保留、同帖更新、管理列表刷新、双账号评论及收藏建图和二次分享。此轮没有修改云端配置。

## My Notes 与 Community 按钮精简（2026-12-04）

- Saved 由概念标题打开课程，右侧铅笔进入批注，分享副本从批注窗口进入。图谱铅笔开启编辑，添加节点和连线合并到 `＋`，图谱分享及说明放进页面菜单。参考笔记折叠，衍生节点和移除仅在图谱编辑时显示。
- 社区标题旁保留状态可切换的书签及 `⋮`，复制、反馈、管理、刷新评论进入菜单。评论用铅笔打开输入，回复与展开采用文字操作。图标保持 48 dp 点击区域并提供可访问名称。
- Debug 构建、22 项单元测试与 Lint（0 错误）通过。API 36 和本地 Firebase 的 5 项设备回归通过，320 dp 及 1.3 倍字号下的批注分享和图谱编辑 2 项复验通过。查看过实际界面，未验证实体机或正式 Firebase。

## My Notes 与 Community（2026-12-04）

- 基于 `6560ff7` 在本地分支 `feature/notes-community-ux` 开发。My Notes 的课程工作台默认显示 Saved。课程概念可写设备本地的私人批注，Saved 可直接编辑和预览分享副本。个人图谱只在编辑模式显示添加节点与连线。Community 将刷新和低频操作移至工具栏或菜单，提供公开笔记阅读、收藏、复制改编、评论和折叠回复。未发布草稿从 My shared notes 返回预览。
- Debug APK 与设备测试 APK 构建、22 项单元测试、Lint（0 错误）及两门课的内容和 PDF 引用校验通过。使用 API 36 的隔离模拟器和本地 Firebase Auth/Firestore 验证私人批注与发布预览、收藏建图与多账号复制改编、评论与回复、添加节点和连线及草稿恢复、社区刷新。生产 Firebase 和实体机未验证。
- 默认屏幕的 5 项设备回归全部通过。320 dp 窄屏和 1.3 倍字号下，私人批注和图谱编辑的 2 项用例通过。已抽查 Saved、个人编辑器和 Community 的实际模拟器界面。

## 页面与图谱动效

- 页面切换使用短淡入淡出，课程信息和日程卡片开合时平滑调整高度，图谱按钮缩放及适配整图平滑过渡。拖动和双指缩放直接响应触控，关闭系统动画时立即完成对应操作。
- 离线构建、13 项单元测试与 Lint 通过。API 37 模拟器的 LayoutFlowTest 和 LearningFlowTest 共 7 项通过；临时关闭模拟器动画后，课程卡片和双图谱的 2 项核心用例复测通过，已恢复模拟器设置。

## 完整 Knowledge Map 阅读比例

- 手机全屏打开完整图谱时，首次显示从第一节课开始的阅读比例。新增 Zoom in、Zoom out 和 Fit full map，已保存的全屏视口继续用于恢复。
- 构建、13 项单元测试与 Lint 通过。API 37 模拟器核心双图谱用例通过，验证初始比例、按钮缩放、全图适配、打开知识点与 PDF，已检查实际截图。

## 工具栏账号头像

- 右上角改用圆形账号头像，点击直达 Account and settings。在设置页再次点击时，返回栈不会增加重复页面。
- 构建、13 项单元测试和 Lint 通过。API 37 模拟器通过账号入口与返回用例，并检查了设置页实际截图。

## Lecture Map 放大（2026-12-01）

- 课程内的 Lecture Map 随屏幕高度增大到最多 440dp，普通图谱和全屏图谱都增大圆点与标题并提供放大、缩小按钮。默认适配整张图，保留双指缩放、平移和适配图谱操作。
- 构建、13 项单元测试和 Lint 通过。API 37 的 5 项 LayoutFlowTest 通过，验证普通页和全屏的缩放，以及点击连线、切课及返回。已查看 CAN201 全屏图谱截图。

## CAN201 全 Lecture 范围图谱（2026-12-01）

- CAN201 数据包修订 4，覆盖 Lecture 1–12、105 个核心概念、139 条知识点关系及聚合后的 30 条 Lecture 连线。完整 Knowledge Map 在全屏按 Lecture 分组，概念详情关联课件物理页。课件完整例题与细节可查原文，独立人工内容复核待完成。
- 内容、引用、哈希和前置无环校验通过。核对了原课件代表页、全屏图谱截图和 APK 清单。APK 内含 CAN201 的 12 份课件及 Handbook，两门课程合计 17 份 PDF。
- 离线构建、13 项单元测试和 Lint 通过，Lint 0 错误。API 37 的 LayoutFlowTest 和 LearningFlowTest 共 7 项通过。最终标签调整后复测核心双图谱用例通过，实际打开 Lecture 12 的 IPsec 知识点及物理第 7 页，检查 Lecture 连线详情、切课和返回。

## 课程总览的双图谱（2026-12-01）

- Explore course graph 页面上方显示 Knowledge Map，下方显示 Lecture Map 和可展开的 Lecture 列表。两门课各选 6 个已有知识点，保留已有关系及跳转，两个画布分别保存视口并提供全屏入口。
- 内容校验通过。离线构建、13 项单元测试和 Lint 通过，Lint 0 错误。API 37 的 LayoutFlowTest 和 LearningFlowTest 共 7 项通过，覆盖知识点和 Lecture 点击、两张图的全屏入口、关联详情、切课及搜索／PDF 往返。已核对 CAN201 默认字体下的知识点布局。

## 课程框架图与 Lecture 跳转（2026-12-01）

- 课程主页先显示折叠的 Course information、Course schedule 和 Explore course graph 按钮，点击后进入单独的圆点式 Lecture 总览。已核实的跨 Lecture 知识点关系按 Lecture 对合并为无向线，点击显示原知识点关系及理由。Lecture 页可通过 Switch lecture 打开同一张图并高亮当前 Lecture，切换后可返回上一节；课程资料覆盖范围未扩充。
- `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline` 通过，13 项单元测试通过，Lint 0 错误。API 37 模拟器的 LayoutFlowTest 与 LearningFlowTest 共 7 项通过，包括 CAN201 点线、点圆点、切课返回，以及两门课原有学习流程回归。核对了课程框架图与切课截图。

## 课程信息与日程折叠（2026-12-01）

- 课程主页两张卡片默认折叠，学期与参考日程说明保持可见。标题行可独立展开或收起，页面重建保留状态。
- 使用本机 Android Studio JBR 21 与既有 Gradle 缓存，`assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline` 通过。13 项单元测试通过，Lint 0 错误。
- API 37 模拟器运行 4 项 `LayoutFlowTest` 全部通过，覆盖折叠摘要、独立展开、页面重建、教师信息归属、进入图谱和日程筛选。已查看 CAN201 折叠首屏截图。

## 当前摘要（2026-11-28）

- 最近一次实际单元测试在 2026-11-27，13 项通过。最新样式细化后构建、Lint、API 36 的 4 项 LayoutFlowTest 及小屏大字体教师信息测试通过，该轮未重复单元或云端验证。
- 真实 Firebase 两设备共享、权限及 API 36 重启提醒等验证记录来自 2026-11-26；后续 UI 变更不等于这些检查已全量重跑。
- 最近独立源码重建记录 `archive-build.json` 对应 2026-11-27 的教师信息与全屏图谱阶段，使用已有 SDK/Gradle 缓存；之后样式细化未再做独立源码重建。
- 2026-11-28 用户反馈：已在 Android Studio 上进行几轮简单使用测试，认为基本功能已较完整。这是用户报告的定性反馈，未提供逐项用例或多人试用记录，不计作正式全量验收。
- 本次只校正文档、补充一般协作背景及来源说明，未改应用代码、数据包或云端配置，未运行构建／设备／云端测试，也未重新打包现有 APK／源码 ZIP。

## 初期工程与基础流程验证（2026-11-25–26）

- JDK 17、Gradle Wrapper 8.13、AGP 8.13.2、SDK 36 的 Debug 构建成功。
- BoM 35.2.0 触发 Kotlin 2.4 元数据兼容问题；34.19.0 已通过编译、单元测试、Lint。PDF 复制改为 API 26 可用的缓冲循环。
- 内容校验通过：2 门课程、6 个 Lecture、46 个节点、49 条关系、8 份 PDF、7 个事件；校验哈希、物理页边界、引用、前置无环和历史提醒限制。
- Firestore Emulator 11 项权限测试全部通过；真实数据库规则与 13 个复合索引已部署且 Ready。7 条审核课程事件已初始化，重复执行为 0 写入、7 跳过。
- 现有 API 37 模拟器完成访客 Courses → DNS 搜索 → 知识点 → 关联 PDF 物理页 → Activity 重建 → 返回恢复搜索词。首次启动发现工具栏传入资源 0 崩溃，已修复并复测通过。
- API 33 与 API 36 官方系统镜像安装并通过官方 SHA-1 校验；分别创建独立 FogMap_API33／FogMap_API36 AVD，不清除原有用户 AVD。
- `connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.emulatorBackend=true'` 实际成功：两个版本各 6 项测试，合计 12 项，0 失败、0 跳过。覆盖 CAN201 搜索/PDF往返与 Activity 重建、AIP304 三级入口/横屏/无结果状态、Room 多文档与草稿重开隔离、本地 Auth/Firestore 两账号读写/复制/旧回调、编辑器草稿恢复/保存/放弃、实际 AlarmManager 后台通知及完成后的通知取消。
- 发现并修复首次保存后编辑器仍引用旧缓冲的问题；增加“保存后再次编辑并保存”的断言，两个版本各 3 项相关 UI 测试复测通过。当时 `assembleDebug testDebugUnitTest lintDebug` 通过，10 项单元测试无失败。
- API 33 的 720×1280、320 dpi、字体 140% 组合走通两课程学习测试。人工查看截图后，将 PDF 高度按可用屏幕和字体自适应，使翻页和缩放控件在小屏可见；修正系统栏重复留白及 API 26 导航栏兼容处理。必要截图保存在 `screenshots/`。
- 另一干净源码目录 `assembleDebug testDebugUnitTest lintDebug --offline` 成功：排除 raw、原构建产物、本机配置和 Firebase 配置，使用已安装 SDK 与已有 Gradle 依赖缓存。这证明源码目录独立可重建，不代表全新网络环境重新下载依赖已验证。
- APK 审核含 8 份实际引用的审核 PDF，无原始课件目录；校验值及清单见 `apk-audit.json`。当前 APK 含实际 Firebase 客户端配置；配置文件留在本机且被 Git 忽略。

以上账号均为自动测试生成，不是真实用户试用记录。下面的真实云端结果使用实际 fogmap-7f21f 项目，与本机 Emulator 结果分开记录。


## 真实云端与恢复回归（2026-11-26）

- API 33 作者设备 + API 36 读者设备：8 个 `LiveBackendTest` 分阶段检查通过。实际注册后退出再登录、新账号本机为空；同 ID 发布重试仍为 revision 1；另一设备读取并重映射复制 ID；私人修改不自动更新公开内容，主动更新后原副本不变；作者撤回后公开列表消失而副本保留。
- 真实服务拒绝访客读分享、他人修改、伪造作者及作者解除维护者下架；公开课程事件访客可读。IAM 维护者下架/恢复及工单处理已实际执行，工单仅提交者可读。测试公开分享已撤回，工单已 resolved。
- API 36 `LiveCommunityUiTest` 通过实际页面的预览、发布确认、收藏、复制、取消收藏、撤回。发现 Firebase 空昵称使规则拒绝发布，补充默认昵称及客户端非空校验后复测通过。
- API 36 关闭 Wi-Fi 与移动数据后：两课程搜索、PDF 往返、Activity 重建和私人编辑共 3 项通过；离线发布明确拒绝，恢复网络后服务端确认没有自动创建分享，另 1 项通过。测试后已恢复设备网络。
- `RecoveryUiTest` 2 项通过：用 Executor 屏障让保存跨越 Activity 重建，确认正式 revision 和再次编辑保存正确；主动损坏可重建的 PDF 缓存，确认错误后重试从内置原件恢复到正确物理页。修复不删除私人文档或原始课件。
- 最新 `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` 成功，11 项单元测试通过；覆盖空昵称拒绝与无效公共事件的提前过滤。提醒接收器改为等待异步重建结束后再 finish。

## 重试、系统提醒与交付

- API 36 的发布预览先保存不可变快照和请求 ID，旋转后仍使用原请求。发布按钮通过网络预检后，用 Executor 屏障在网络请求前关闭 Wi-Fi/移动数据；页面显示待确认/重试，重建页面、恢复网络并查询后成功发布。断言该原稿仅有一个发布请求，最终收藏、复制和撤回仍通过。这里没有模拟“服务端已提交但确认包恰好丢失”；该边界由真实同 ID 重试与版本检查覆盖部分风险。
- API 36 实际 `adb reboot` 后，由针对测试 APK 自身的独立 Instrumentation 观察系统通知，未启动/强停被测 App 来伪造调度。通知真实出现，点击打开对应事项；随后确认 Room delivered 记录和未保存草稿恢复，分别通过。截图见 `screenshots/notification-open-event-api36.png`。
- API 36 撤销通知权限后无闹钟且日程可用；重新授权后改期使用 revision 2 的唯一身份、旧身份被取消；取消事件移除调度；退出清理通知并拒绝旧 UID/会话回调，全部通过。API 33/36 正常后台与完成取消的早期测试另见上文。
- 重启验收曾受测试进程强停、模拟器从锁屏启动而被判为 never-used、以及长时间暂停后系统时钟陈旧影响；修正独立观察器、正常前台启动和时钟前置检查后通过。API 33 后续 AVD 无法响应系统命令，最新重启验收使用 API 36，不声称 API 33 同项复测通过。没有清空任何账号数据库或原始材料。
- `tools/verify_device_lifecycle.ps1` 保存上述重启/拒绝/改期取消/退出顺序；只允许专用 emulator 和 verification ID，实际运行参数见 README。工具的复现脚本由同一组已执行命令整理，未另重复整套慢速重启。
- 最终源码 ZIP 已解压到全新目录，包含实际 Android Firebase 客户端配置，`assembleDebug testDebugUnitTest lintDebug --offline` 全部成功（11 项单元测试）；结果见 `archive-build.json`。另一次排除客户端配置的独立源码构建也通过。两次均使用现有 SDK/Gradle 缓存，不代表新网络下的依赖下载被重新验证。
- 最终 API 36 退出账号后的访客两课程流程与损坏 PDF 缓存重试共 3 项再次通过。
- 早期 `live-tail.log` 的工单工具输出字段误打印为 `--apply`，服务端实际状态已由 `reader_withdrawn` 测试断言为 resolved；工具的显示错误已修复，原始日志不篡改。

## 界面整理与筛选回归（2026-11-27）

- Courses 首页仅保留两个课程入口，版本与覆盖说明移入课程信息页。课程先显示基本信息及真实参考日程，点击学习按钮后进入图谱；搜索仍直接可用。没有把参考稿的示例日期、教师或课表导入正式内容。
- 共用卡片、标题、正文、辅助文字、分隔线、按钮与间距已统一；知识点列表分开 Lecture 元信息和解释，图谱操作说明可展开。个人连接、社区正文/预览、反馈与设置同步整理；纯文字分享不再显示空图谱。
- Schedule 增加课程与类别组合筛选（全部、考核、教学、个人），用 SavedStateHandle 保存。事件标题右侧显示带色点的文字状态，课程、时间、提醒说明分别成行。来源状态、个人状态、历史提醒限制保持原语义。
- 设备测试发现课程源异步刷新会重建筛选控件、打断点击，已改为只刷新事件列表。筛选在 Activity 重建及事件详情返回后保留；无结果与重置入口可用。
- 最终 `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` 成功；13 项单元测试全部通过（含新增组合筛选规则），Lint 无错误，仍有非阻断警告。
- API 36 默认屏幕完成 2 项布局/筛选测试；720×1280、320 dpi、140% 字体完成 4 项布局与学习流程测试，均无失败。覆盖课程信息先行、筛选/重建/返回、CAN201 搜索与 PDF 往返、AIP304 横屏搜索。查看实际截图后修正大字体筛选文字断行和搜索提示截断；测试结束恢复屏幕、密度与字体设置。
- 最新 APK 已覆盖安装到 FogMap_API36，未清除本机账号数据。本轮没有重复真实 Firebase 发布、通知重启或 API 33 全套回归；这些能力的历史证据见上文，不能将本轮界面测试当作新的全套验收。
- 截图见 `screenshots/layout-2026-11-27/`；构建和设备原始日志见 `logs/layout-*.log`。源码 ZIP 的最新独立重建结果见 `archive-build.json`。

## 教师信息分组与全屏图谱（2026-11-27）

- 核对 CAN201、AIP304 Handbook 物理第 1 页的表格，逐人保存姓名、Office hour、Office 与来源。CAN201 两位教师各自一张卡，AIP304 一张；保留历史版本/当前适用性及署名冲突提示。Lecture 与 Lab / Tutorial 单列，未确认的时间与教室显示待确认。基本信息字段为 schemaVersion 1 的兼容扩展，包 datasetVersion 为 2，没有改变稳定课程 ID 或私人数据库。
- 课程、Lecture、知识点局部图新增全屏入口；使用同一 GraphView，隐藏底部导航，保留平移、缩放、聚焦与列表跳转，工具栏返回和退出按钮均回原页面。只通过 ID、范围和视口传递状态；Activity 重建及退出全屏保留视口。
- 内容校验通过：2 包、46 节点、49 关系、8 PDF；新增逐人信息与来源检查。`assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` 成功，13 项单元测试通过，Lint 0 错误。
- API 36 默认屏幕 6 项设备测试通过（教师办公室/时间归属、全屏进入/退出/Activity 重建/列表跳转、日程筛选、两课程搜索/PDF/横屏学习流程）。720×1280、320 dpi、140% 字体下 4 项 LayoutFlowTest 通过，并查看教师卡片与全屏图谱截图；结束后恢复设备显示设置。
- 新 APK 覆盖安装保留本机数据；源码包独立重建结果见 `archive-build.json`。本次没有重新验证云端共享及后台提醒。截图在 `screenshots/staff-graph-2026-11-27/`，原始日志在 `logs/staff-graph-*.log`。

## Course information 容器调整（2026-11-27）

- 根据进一步反馈，将学期、逐人教师信息及教学安排合并到同一个 Course information 卡片；教师姓名、各自的 Office hour／Office 按顺序分组，教师之间用分隔线区分，重复的来源提示只显示一次。Course schedule 继续使用独立卡片。无数据格式或业务逻辑改动。
- `assembleDebug assembleDebugAndroidTest lintDebug` 成功；API 36 的 4 项 LayoutFlowTest 最终全部通过，检查了实际截图。首轮教师测试有一次入口等待超时，单独复测通过；教师布局测试改为直接进入目标课程，课程卡片点击导航仍由另一条既有测试覆盖，完整复测通过。
- 本次未重复单元、云端或独立源码目录构建；这些历史结果见前文。当前 APK 与源码 ZIP 已重新打包，安装更新保留本机数据。日志 `logs/course-info-group-*.log`，截图 `screenshots/course-info-group/`。

## 内容与尚未实测的边界

最新视觉细化（2026-11-27）：Course information 卡片标题 21sp 粗体；分组标题 13sp 蓝色 medium；教师姓名 15sp medium；正文 14sp；字段标签及来源备注 12sp。各教师信息使用淡蓝背景、统一内边距，多天 Office hour 明确分行；仍位于同一 Course information 外框，Course schedule 独立展示。仅修改显示样式及对应既有测试的换行匹配。构建与 Lint 成功（0 错误）；API 36 的 4 项 LayoutFlowTest 全部通过，小屏 720×1280 / 320 dpi / 140% 字体的教师信息测试通过，并检查实际截图。证据见 `logs/course-hierarchy-*.log` 和 `screenshots/course-hierarchy/`；本轮未重新运行单元、云端或独立源码构建。

- CAN201 Lecture 3–5 与 AIP304 Lecture 1–3 只有标明覆盖范围的真实内容样例。完整课程整理、独立人工复核、AIP304 编号冲突和两门课当前学期日程仍待核实；历史及未知日期不建立活动提醒。
- 已使用 API 33/36 官方模拟器和真实 Firebase 服务；学校指定实体手机、多人正式试用及密码重置邮件的收件箱投递尚未验证；已有用户简单使用反馈见顶部摘要。
- 各厂商节电/强停限制和精确到网络确认包丢失的故障注入没有穷尽。App 使用非精确提醒并在重新打开时校正，不承诺强停后仍能准时通知。[Android 后台限制](https://developer.android.com/topic/performance/background-optimization)。

开发临时日志存放在忽略的 `tmp/`；关键通过日志的副本在 `verification/logs/`，正式摘要和必要截图保留在本目录。上述验证与文档整理阶段未创建远程仓库或推送，也未制作报告／视频或提交到 LMO；后续仓库建立另记如下。

## GitHub 仓库建立（2026-11-28）

按用户请求建立 [Teethy-tang/CSI301-group-project](https://github.com/Teethy-tang/CSI301-group-project) 私有仓库，以 `main` 保存当前版本。首次上传范围包含工程、审核课程资源、后端规则与索引、测试及文档；排除 raw、构建缓存、AVD、本机路径、Firebase 客户端配置和登录凭据。仓库访问权限与 Firebase 控制台权限分别管理，推送源码不会部署云端规则或改动已有服务。

本轮检查了上传文件清单与凭据匹配；应用实现没有改动，沿用上述构建与设备验证记录，未重新运行应用或云端测试。

## 协作资料与上手指南（2026-11-28）

按用户后续要求，将两门课程的 24 份原始 PDF（约 66 MiB）及现有 `app/google-services.json` 客户端配置纳入私有仓库，取代首次上传时对这两项的排除策略。原件和客户端配置内容不作改写；管理员凭据、本机路径、构建缓存与私人密码仍不提交。APK 打包范围没有改变。

新增新成员从零运行与协作指南，并在 README 添加入口。指南包含本机环境、模拟器/实体设备、测试和 main/任务分支/PR 流程；没有分配成员职责。源码打包脚本改为显式过滤 raw，并继续由 `--include-client-config` 控制客户端文件是否进入 ZIP，避免 Git 跟踪策略改变影响交付打包。

本轮验证：44 个本地 Markdown 链接有效，Git 差异空白检查通过；在独立临时 Git 工程中验证了已跟踪 raw 始终不进入源码 ZIP、已跟踪客户端配置仅在显式开关启用时进入 ZIP，两种模式均通过。未重跑 Android 构建、设备或云端验收，未改动本机现有 dist 产物。


## 西浦背景与全屏图谱（2026-12-02）

课程首页使用西浦中心楼照片和半透明课程卡片。全屏图谱采用浅蓝画布，工具栏合并课程代码与图谱标题，底部保留 Fit full map。知识点与 Lecture 关系列表使用独立圆角条目和取消操作区。

本机 Gradle Wrapper 的 `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline` 通过。API 37 模拟器覆盖安装 Debug APK 后，`LayoutFlowTest` 与 `LearningFlowTest` 共 7 项通过，覆盖拖动平移、无障碍缩放、恢复全图、知识点列表跳转、Lecture 切换、工具栏返回与视口恢复。微信链接能返回视频号页面，但未能播放参考视频，本轮按截图和文字反馈实现。


## 课程入口信息精简（2026-12-02）

课程图谱按钮下方的引导仅在本机首次进入课程页时显示。课程标题卡去掉常驻说明，课程入口去掉重复的 Reference material 标签。日程折叠时展示最多三个课程资料日期，展开后展示原有事项详情和学期状态说明。

Gradle Wrapper 构建、单元测试和 Lint 通过。API 37 模拟器上的 LayoutFlowTest 与 LearningFlowTest 共 8 项通过，覆盖首次提示关闭后再次进入、日程预览与详情切换，以及课程图谱和 PDF 流程。


## 西浦校园背景主题（2026-12-02）

课程首页使用西浦官网的中心楼校园全景，照片在标题下方淡出。CAN201 和 AIP304 的课程标题卡延续各自的浅蓝和浅杏色。应用共用暖白背景和米白正文卡片，全屏图谱用雾蓝画布叠在淡化的中心楼近景上。

Gradle Wrapper 的 assembleDebug、assembleDebugAndroidTest、testDebugUnitTest 和 lintDebug 通过。API 37 模拟器覆盖安装成功，LayoutFlowTest 与 LearningFlowTest 共 8 项通过，已目视检查首页、课程详情和全屏图谱截图。


## 功能页校园背景（2026-12-02）

共享校园照片延伸到课程详情、笔记、社区、日程、设置和其他功能页。PDF 阅读器外围使用更淡的照片，全屏图谱沿用中心楼近景。

构建、单元测试和 Lint 通过。新版覆盖安装至 API 37 模拟器，LayoutFlowTest 与 LearningFlowTest 共 8 项通过。已打开并截图检查课程详情、My Notes、Community、Schedule 和设置入口。


## AIP304 Lecture Map 与 Knowledge Map（2026-12-02）

AIP304 接入 11 份课件、91 个核心知识点和 111 条关系，分别绑定课件原文物理页。两份原文均为 Lecture 8，应用用 8A 和 8B 区分。未收到正文标为 Lecture 7 或 9 的课件，因此地图不推断其编号。保留已有内容 ID，独立人工复核仍待完成。

课程校验通过，两门课共 196 个节点，资料哈希、引用页码和前置关系无环检查通过。Gradle 构建、21 项单元测试和 Lint 通过。API 37 模拟器的 9 项 LearningFlowTest／LayoutFlowTest 通过，包含 8A／8B 关系查看、8B 讲次跳转及全量知识图到 Lecture 12 LSTM 物理第 71 页。

## 月历与图谱交互（2026-12-02）

基于 `f95e361`。Schedule 顶部显示月历和选中日事项，绿色圆点标记活动事项。下方保留新增、筛选及按日排列的计划和参考日期。断网时显示可用来源状态。关联课程仅用于归类个人事项，活动个人事项可独立设置提醒。

课程图谱首点突出选中节点与直接连线，邻居用浅绿色，其他节点淡化。再次点选或使用打开按钮进入详情。连线可打开对应关系和解释，全屏提供列表入口。减少常驻提示，功能页和图谱的校园照片透明度降低，保留两门课的浅蓝与浅杏配色。

`python tools/validate_content.py` 校验两门课合计 196 个知识点及 PDF 哈希、引用物理页码。Gradle Wrapper 的 `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline` 通过。22 项单元测试通过，Lint 0 错误、37 条警告。

API 36 模拟器在断网时通过 10 项界面、学习与存储测试，并以 320 dp 宽度复跑 1 项日程测试。使用本机 Firebase Auth/Firestore 模拟器另通过 2 项设备测试，确认关联参考课程的个人事项显示活动标记、发出后台通知并在完成后取消通知。目视检查了月历、320 dp 月历、知识点聚焦、全屏讲次聚焦及关系弹窗。本轮设备验证覆盖 API 36，未连接生产 Firebase。

## 学习页面与连续 PDF 阅读（2026-12-02）

基于合入 PR #3 的 `33dc3a2`。课程知识图和讲次图继续上下呈现，保留节点聚焦、关系与列表，常用工具收进图谱标题行。学习页采用暖米色实底，校园照片留在 Courses 总入口。按钮按图标工具、浅蓝次操作、深蓝主操作统一，展开使用箭头。头像显示在四个主页面，下级页工具随任务变化。

课程资料与版本进入 Course information。My Notes 提供 Review，课程页只在该课程有进度时展示继续入口。知识点解释、课件链接和书签提前，稍后复习进 Review。关系卡可直接打开目标概念，行菜单保留关系详情与按边纠错。课程社区下拉或顶栏刷新，请求失败提供 Retry。

PDF 使用现有 PdfRenderer 按需后台绘制，默认适宽连续滚动，放大后可平移。顶栏页码可点击跳转，本页关联概念使用底部抽屉。延续原课件物理页码、错误恢复和本地阅读位置。实拍后补上页内加载反馈和抽屉关闭入口。320 dp 加大字号时发现滚动中菜单重建会偶发吞掉跳页点击，改为原位更新页码后复验通过。

- 参考了 [Material Design 顶栏](https://m3.material.io/components/app-bars/)、[Acrobat 移动阅读模式](https://helpx.adobe.com/acrobat/mobile/view-manage-files/viewing-modes.html)及 [RemNote 阅读与知识关联](https://help.remnote.com/en/articles/6690975-learning-from-pdfs-and-files-with-the-remnote-reader)。
- `python tools/validate_content.py` 通过，覆盖两门课的 196 个节点、PDF 哈希与物理引用页码。Gradle Debug、测试 APK、22 项单元测试与 Lint 通过，Lint 为 0 错误。
- API 33 与 API 36 各通过 12 项访客界面、学习、PDF 恢复及存储回归。API 33 的 320 dp、1.3 倍字号另通过 3 项复验，覆盖课程入口、日历与 PDF 往返。API 36 本地 Firebase 模拟器通过 4 项设备测试，覆盖收藏、稍后复习、下拉和顶栏刷新、个人编辑与日程通知。最终版单独复跑收藏和续学路径通过。
- 仅使用测试模拟器及本地 Firebase Auth/Firestore，生产配置与正式数据未参与测试。实体机尚未复验。


## 课程社区讨论（2026-12-03）

从 Community 选课后进入 Discussions。已登录用户可发主题、回复、撤回自己的内容和举报其他内容。主题与回复使用课程版本区分，发送只在服务器确认后显示成功。同一请求的重试复用 ID，正文保留在发起账号的页面状态中，私人笔记不进入讨论数据。

Gradle Wrapper 的 assembleDebug、assembleDebugAndroidTest、testDebugUnitTest 和 lintDebug 通过。本机 Firebase Auth／Firestore 模拟器的 16 项规则测试通过。Android 模拟器用两个本地测试账号验证了发主题、跨账号回复、发起人重新进入后读到回复。正式项目未部署讨论规则和两项索引，本机 Firebase CLI 无登录会话。

## 公开笔记评论（2026-12-03）

新版入口在 Community 的公开笔记详情下方。评论关联笔记 ID，回复关联具体评论。撤下笔记或评论后，规则拒绝普通用户访问对应下级消息。

- `gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline` 通过。
- 本机 Firestore 模拟器运行 `node --test backend/rules.test.mjs`，20 项规则测试通过。
- Android API 37 模拟器连接本机 Firebase Auth／Firestore，`learnersCanCommentOnAPublishedNoteAndReplyToTheComment` 通过。两账号完成查看分享、发评论、回复具体评论和重新打开后读取回复。
- 正式 Firebase 的规则和索引尚未部署。未在生产项目和实体设备验收。

## My Notes 收藏建图与二创（2026-12-03）

- My Notes 课程页将本机收藏和个人图谱放入 Saved、My Maps。选择收藏可以带入课程节点及已有关系，并添加可在编辑器中预览的私人参考笔记。也可从参考笔记的标题开始创建自定义节点。
- `gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --offline` 通过。
- Android API 37 模拟器连接本机 Firebase Auth／Firestore，收藏、建图、预览参考、发布、评论、独立复制及保留来源重新发布的流程通过。评论与回复回归测试通过。测试同时检查公开快照不包含私人参考笔记，且副本拥有独立的节点 ID。
- 正式 Firebase 与实体设备未参与本轮验证。
