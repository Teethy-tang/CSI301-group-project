# FogMap 界面视觉与交互改版

## 设计规则

- Courses 用校园照片作为页首，照片向暖色页面底色过渡。课程卡使用课程图标、编号、名称、资料覆盖与统一箭头。窄屏压缩照片高度，给课程入口留出空间。
- 学习页采用均匀暖底、深色正文、可选中文字和较疏的行距。课程点缀色主要用于列表及图谱状态。PDF 保留课件原页颜色，个人图谱沿用浅蓝画布。
- 图谱先展示内容。轻点节点后显示关联线和带有节点名称的打开操作，轻点连线看类型与理由。图旁提供目录、适配和图例。课程图提供全屏操作，个人图谱通过铅笔进入编辑。图线在阅读与编辑时分别打开说明或编辑操作。
- 一次编辑围绕一个对象。私人批注继承课程与概念，写一段文字即可保存。建图节点用标题即可起步，解释可选，例子和链接放在同一个展开区。已有可选内容时编辑器默认展开该区域。个人日程沿用选中日期，提供日期、时间和附加项编辑。
- 输入统一使用 Material 描边、浮动标签、16 dp 圆角与按任务选择的键盘。内容卡使用 12 dp 圆角，图标按钮保留 48 dp 点击区域及可访问名称。低频选项跟随对象，展开区以箭头与文字说明范围。

## 英文词汇

| 界面词 | 含义 |
| --- | --- |
| Concept | 课程知识点 |
| Node | 图谱上的对象，包含个人图谱中的自建节点 |
| Connection | 图谱中连起两个节点的关系 |
| Private note | 跟随概念的本机私人批注 |
| Bookmark | 收藏，回到 My Notes 下的 Saved |
| Review later | 将知识点标记为稍后复习 |
| Save | 保存当前编辑 |
| Publish | 在预览后明确发布公开副本 |

## 设计参考

- 用实际设备截图比较首页构图、字重、信息密度和图标重复。校园照片延续原本的页首位置，课程卡收敛为一个整行入口。[Distinctive AI Design @ 92c68366767b](https://github.com/houxin0010/distinctive-ai-design/tree/92c68366767b) · [Taste Skill @ 952435f63ace](https://github.com/Leonxlnx/taste-skill/tree/952435f63ace) · [Impeccable @ 63469aab280a](https://github.com/pbakaus/impeccable/tree/63469aab280a)
- 用局部选中来展示当前节点及相邻关系，保持课程关系方向和实际出处。[Obsidian Graph view](https://help.obsidian.md/plugins/graph)
- 阅读优先保留正文、页码和返回位置。私人记录保持一个主要输入，例子、链接和较少使用的操作按需展开。[Readwise Reader](https://docs.readwise.io/reader/guides/workflows/longform-reading) · [Jakob Nielsen 的渐进披露](https://www.nngroup.com/articles/progressive-disclosure/)

## 截图与可读性

基线为 `ffc24f0`。新版包含 `189489e` 的私人批注和发布恢复修复。截图来自 Pixel 7 模拟器，前后使用相同的两门课，社区使用相同的合成帖子。窄屏图使用 320 dp 和 1.3 倍字号。

| 场景 | 基线 | 改版 |
| --- | --- | --- |
| Courses 首页 | [查看](screenshots/fogmap-ui-refresh/before-courses.png) | [查看](screenshots/fogmap-ui-refresh/after-courses.png) |
| CAN201 图谱选中 | [查看](screenshots/fogmap-ui-refresh/before-graph-focus.png) | [查看](screenshots/fogmap-ui-refresh/after-graph-focus.png) |
| DNS 知识点 | [查看](screenshots/fogmap-ui-refresh/before-concept.png) | [查看](screenshots/fogmap-ui-refresh/after-concept.png) |
| DNS 私人批注 | [查看](screenshots/fogmap-ui-refresh/before-note.png) | [查看](screenshots/fogmap-ui-refresh/after-note.png) |
| Community 帖子 | [查看](screenshots/fogmap-ui-refresh/before-community.png) | [查看](screenshots/fogmap-ui-refresh/after-community.png) |
| Schedule 选中日 | [查看](screenshots/fogmap-ui-refresh/before-schedule.png) | [查看](screenshots/fogmap-ui-refresh/after-schedule.png) |

[窄屏首页](screenshots/fogmap-ui-refresh/after-courses-320dp.png) · [窄屏批注](screenshots/fogmap-ui-refresh/after-note-320dp.png) · [AIP304 Gradient descent 引用 PDF 第 32 页](screenshots/fogmap-ui-refresh/aip304-page-32.png)

学习页正文与暖底的对比度为 11.64:1，辅助文字与暖底为 4.62:1，蓝色主按钮白字为 6.69:1。基线批注需点开后再点正文才能输入。新版从概念页打开即可输入。两版保存的必填字段均为一处正文，返回均落在原知识点。建图节点默认区由四个输入框收敛到两个，标题保留为唯一必填项。

## 设备验收

- API 33 的 11 项学习和布局回归通过。API 36 的 20 项合并后回归通过。对最后调整的批注在 API 36 标准屏和 API 33 的 320 dp、1.3 倍字号各复跑一次，通过。窄屏还通过新建连点、蓝色画布、节点与连线、草稿恢复及丢弃修改。公开图谱通过只读账号的列表入口查看节点详情。
- 覆盖 CAN201 的 DNS 搜索、PDF 页码、页面重建、回到搜索、私人批注与 Saved，覆盖 AIP304 的 Logistic regression → Gradient descent → Lecture 2 物理第 32 页，另测 Lecture 8A/8B、LSTM 引用、图谱焦点、日程筛选与提醒。分享测试使用本地 Firebase，覆盖双账号、评论、复制、选内容与预览、私有草稿及更新重试。
- 在 API 33 开启 TalkBack，确认 Courses 首屏可取得无障碍焦点。图谱用设备测试覆盖可命名的列表入口及全屏缩放操作。测试后恢复模拟器字号、宽度和辅助功能设置。[TalkBack 首屏焦点](screenshots/fogmap-ui-refresh/talkback-home-focus.png)
- 使用 JDK 17 离线构建 Debug APK 与测试 APK。22 项单元测试通过，Lint 为 0 错误、58 警告。两门课 196 个知识点和课件哈希及物理页码校验通过。Debug APK 签名校验通过，SHA-256 为 `036bc9d0c0d71abc1e3aa08b16e6d690c0c7b89f6033378d7f3f099680edcc19`。
- 仍待组员完成实体机与从头到尾的 TalkBack 试用。正式 Firebase 使用情况沿用小组自己的验收记录。

## 组员试用

从 Courses 进入 CAN201，找到一个前置概念，打开原文后返回，写一句私人批注，再从 Saved 找到它。打开一张个人图和一张公开图，观察第一次点节点能否看懂接下来怎么打开。记录设备、字号、第一次停顿的位置和发生的误操作。
