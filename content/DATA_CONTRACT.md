# FogMap 数据格式与状态约定

版本：1。确定日期：2026-11-24。本文件定义应用实现和课程整理共用的数据契约。2026-11-26 已有两门课程的部分真实材料数据包、Room 本机存储和应用读取代码；实际覆盖及验证边界见 content/README.md 与 verification/STATUS.md。

首版通过本地数据包提供课程内容，私人记录保存在本机，公共分享与课程事件更新使用云端。模型不依赖某一门课的具体名称、固定 Lecture 数量或特定 PDF。原始材料版本与 App 开发日期分开保存。

## 1 数据包结构

每门课程沿用 `raw/`、`pdf/`、`data/`。正式资料和开发演示使用相同结构；演示包放 `content/demo/`，使用独立版本 ID，不混入正式课程包。

```text
courses/CAN201/
  raw/                 用户导入的原始文件 保留原名
  pdf/                 运行时使用且已核对的 PDF
  data/
    manifest.json      格式版本 数据版本 文件清单 覆盖范围
    course.json        单个课程对象
    lectures.json      Lecture 数组
    nodes.json         知识点数组
    edges.json         关系数组
    materials.json     PDF 与来源元数据数组
    events.json        课程事件数组
```

使用 UTF-8、合法 JSON、camelCase 字段和固定字符串枚举。数组没有内容时为 `[]`，可空标量为 `null`；不要用空字符串、0、1970 年日期或“待确认”文本代替未知值。界面根据状态生成提示。字段描述中 `?` 表示允许 null，数组未注明可空则始终为数组。

`manifest.json` 必需字段：`schemaVersion`（当前为 1）、`datasetVersion`（单调递增整数）、`courseId`、`courseVersionId`、`datasetKind`（`reference`／`demo`）、`academicYear?`、`semester?`、`updatedAt`、`files`、`coverage`。`files` 列出六份 JSON 的相对文件名；`coverage` 含 `lectureIds`、`nodeCount`、`description` 和 `isCompleteCourse`，不因全部 PDF 已收到就自动设为完整课程。

默认初版一门课程加载一个选择明确的版本。未来需要并存多个学期时，保留相同字段并让版本选择变为显式操作；不能把旧版覆盖成新学期却保留旧事件日期。App 仅打包清单所引用的 PDF 与数据，不扫描 raw 自动导入。

## 2 身份 版本与时间

| 字段／约定 | 含义 |
| --- | --- |
| `courseId` | 跨学期稳定代码，如 `can201`、`aip304`；显示用大写 code 独立保存 |
| `courseVersionId` | 内容适用版本，如 `can201-2025-26-s1`；该值来自材料版本，不取手机当前年份 |
| `lectureId` | 在课程版本内稳定，如 `can201-2025-26-s1:l04`；与标题和教学周无关 |
| `nodeId` | 版本内稳定、可读 slug，如 `can201-2025-26-s1:udp`；改名不换 ID |
| `materialId` | 版本内独立资料身份，如 `can201-2025-26-s1:slides-l04`；文件更新另增 revision 和哈希 |
| `eventId` | 同一事件生命周期内不变；改期不换 ID，另一学期是新事件 |
| 个人文档、节点、边和分享 ID | 随机 UUID；不取标题、不复用原作者 ID，不暴露邮箱 |
| `schemaVersion` | 格式兼容性版本；破坏性改动必须升级并处理旧数据 |
| `datasetVersion`／`revision` | 数据包或记录内容修订号，不能互相替代 |
| 时间戳 | 序列化使用带时区的 ISO 8601；本机持久层可存 UTC epoch milliseconds；云端创建／更新时间使用服务端时间 |
| `zoneId` | 课程初始时区为 `Asia/Shanghai`；不随设备旅行自动改变课程发生时刻 |
| 原文日期 | 保留原年、原时间文字和来源。不得因日期过期自动加一年或改成测试日期 |

演示版本使用 `demo-can201-v1`、`demo-aip304-v1` 等显式前缀。演示中的节点、分享和事件仍携带 `datasetKind=demo`，显示与存储均不能冒充正式数据；同一物理 PDF 可被不同测试引用，但来源仍指向真实材料。

所有节点、边、资料、事件关联必须处于对应 `courseVersionId`。跨 Lecture 关系允许，跨课程依赖首版不自动生成。复制到个人图谱时内部 ID 改为本机 UUID，原知识点 ID 作为可空来源引用保留。

## 3 来源与核实状态

统一的 `SourceRef` 包含：`materialId?`、`pageNumber?`、`printedPageLabel?`、`url?`、`sourceText?`、`note?`。`materialId` 或 `url` 至少提供一个，原文件资料通过 materials 记录追溯。`pageNumber` 是从 1 开始的 PDF 文件物理页，不能直接使用课件右下角数字。

记录来源状态使用 `verificationStatus=unreviewed|reviewed|conflict`，另可带 `verificationNote`；它只表示内容核实程度，不表示该学期当前有效。课程学年、来源截止日期、冲突状态和提醒开关分别表示，不能合成一个含义模糊的 confirmed 字段。

教师／办公室等基础信息允许采用 `{value, sources, verificationStatus, note}` 形式保存。来自不同版本的冲突值保留在资料清单或核实备注，不静默挑一个后删除依据。团队写的知识解释与关系理由标明整理性质，不把它们当作课件逐字陈述。

2026-11-27 兼容扩展：`staff[]` 每项只表示一位教师，`value` 为姓名，可选 `officeHour` 和 `office` 各为独立 Info 对象（同样包含 value、sources、verificationStatus、note），未知时为 null。禁止把多人姓名或姓名、办公室、时间拼成一个 value。旧数据缺少新增字段时显示待确认，不解析字符串猜测归属。`teachingInfo[]` 可选 `kind=lecture|lab_tutorial|general`，缺省 general；value 可为 null，界面显示时间与教室待确认。该扩展保留 schemaVersion 1、稳定课程版本与私人数据，不需要 Room 迁移；本次包 datasetVersion 增至 2。

材料路径必须是限定目录内的相对路径，禁止绝对盘符、`..` 越界和任意文件 URI。外部参考链接首版只允许 `https`／`http`，交给外部浏览器打开；不执行链接内容或任意 HTML。

## 4 课程数据对象

| 对象 | 必要字段与可空字段 |
| --- | --- |
| Course | `id`、`code`、`name`、`courseVersionId`、`description`、`academicYear?`、`semester?`、`zoneId`、`datasetKind`、`scheduleEnabled`、`staff[]`、`teachingInfo[]`、`sources[]`、`overviewNodeIds[]?` |
| Lecture | `id`、`courseId`、`courseVersionId`、`lectureNumber`、`lectureSuffix?`、`teachingWeek?`、`title`、`summary`、`displayOrder`、`materialIds[]`、`verificationStatus`、`sources[]` |
| KnowledgeNode | `id`、`courseId`、`courseVersionId`、`lectureId`、`title`、`aliases[]`、`keywords[]`、`summary`、`explanation`、`examples[]`、`sources[]`、`displayOrder`、`verificationStatus` |
| KnowledgeEdge | `id`、`courseVersionId`、`fromNodeId`、`toNodeId`、`type`、`reason`、`sources[]`、`verificationStatus` |
| Material | `id`、`courseId`、`courseVersionId`、`kind`、`title`、`sourceFile`、`pdfPath?`、`pageCount`、`sha256`、`revision`、`sourceDate?`、`verificationStatus` |

`Material.kind` 为 `slides`、`handbook` 或 `other`。`sourceFile` 仅作原始来源记录，`pdfPath` 才是运行时文件路径；尚未整理到 pdf 目录时允许 null，读者入口相应显示尚不可用。sha256 对应实际可引用的 PDF 文件版本；若转换或裁剪产生新 PDF，保存独立 materialId 和来源关联，不能沿用旧哈希与页码。

`Lecture.lectureNumber` 与 `teachingWeek` 分开。例如 Lecture 8 可以对应 Week 9。`displayOrder` 用于排序，不参与身份识别；文件自然排序不能覆盖课件正文和核实过的元数据。课件正文编号重复且内容独立时，可选 `lectureSuffix` 使用单个大写英文字母区分展示（如 Lecture 8A／8B），同时保留原始 `lectureNumber`，字母仅为 App 的显示区分。同一课程版本的展示编号必须唯一，旧包的普通讲次可省略该字段。

知识边 `type` 首版为 `prerequisite` 或 `related`。`prerequisite` 有方向，起点是前置，终点是目标，必须有理由；预设前置子图禁止自环和有向环。`related` 无方向，以端点规范顺序去重，不要求无环。Course／Lecture 从属关系通过结构字段表示，不写为 prerequisite 边。

`overviewNodeIds` 可选，按展示顺序引用同课程版本最多 6 个已核实的知识点，ID 不得重复。课程概念总览只显示这些节点及它们已有的已核实关系。字段缺省时，按知识点的展示顺序为每个 Lecture 选取一个代表节点，最多 6 个。

节点归属于一个主要 Lecture，其他课件位置通过多个 SourceRef 关联，避免因为一个概念在多处出现就强制复制成不关联的节点。解释内容允许中文或英文，别名可以同时包含两种语言；全文不要求重复保存两份翻译。

预设布局采用确定性生成，不把屏幕像素写入课程数据。目标周边局部图可以含其他 Lecture 的节点，页面要展示其归属并保留原目标上下文。

## 5 私人内容与学习状态

私人内容放当前 UID 对应的本机数据库；对象带 ownerUid 便于边界校验，但所有 DAO／Repository 仍必须绑定该账号数据库。

| 对象 | 字段 |
| --- | --- |
| PersonalDocument | `id`、`ownerUid`、`courseId`、`courseVersionId`、`title`、`overallExplanation`、`nodes[]`、`edges[]`、`linkedNodeIds[]`、`referenceNotes[]?`、`origin?`、`revision`、`createdAt`、`updatedAt`、`schemaVersion` |
| PersonalNode | 本机 `id`、`sourceNodeId?`、`title`、`explanation`、`examples[]`、`links[]`、`position`（图谱逻辑坐标 x／y）、`origin?` |
| PersonalEdge | 本机 `id`、`fromNodeId`、`toNodeId`、`type`、`reason`；type 增加 `learning_order` |
| Origin | `kind`（preset／shared）、`sourceId`、`sourceRevision`、`authorName?`、`copiedAt` |
| Draft | `documentId`、`ownerUid`、`baseRevision`、完整编辑缓冲、`updatedAt`；与正式文档分开 |
| LearningState | `ownerUid`、`courseVersionId`、`targetType`、`targetId`、`bookmarked`、`status`、`updatedAt` |
| ReadingPosition | `ownerUid`、`courseVersionId`、`materialId`、`materialRevision`、`pageNumber`、`updatedAt` |
| LastLearningLocation | 课程版本、Lecture／节点／个人文档 ID、页面来源、PDF 位置等恢复所需小量状态 |

`LearningState.status` 为 `none`、`in_progress`、`stuck`、`review_later`、`completed`，全部是用户主动标记，不产生计算掌握率。收藏可针对预设知识点、个人路径或共享内容，通过 targetType 明确区分。

课程概念的私人批注使用同一账号的 `LearningState.annotation` 可选字段保存，旧记录缺少该字段时视为空。保存非空批注也会将概念收藏到 Saved，清空批注保留当前收藏状态。取消收藏或清除收藏与学习标记时保留批注，仍可从 Saved 或课程查看。发布不会读取该字段。用户可以显式把批注复制到新图谱，再从发布预览选择是否共享正文。

实现中的文档／分享收藏作为本账号 Room `records.kind=bookmark` 保存，含 `targetType=document|post`、`targetId`、`courseVersionId` 和可选显示标题 `title`。新收藏的分享同时缓存作者昵称 `authorName` 与版本 `revision`。文档记录 ID 使用 `document:` 前缀，分享沿用 postId。预设节点收藏仍在 LearningState 中。

从同一课程版本的收藏创建图谱时，只导入勾选的预设知识点，以及两端都已勾选的预设关系。社区收藏以 `referenceNotes[]` 保存为本机参考，字段为 `postId`、`title`、可选 `authorName` 与 `revision`。旧收藏可能缺少昵称和版本。建图只从本机收藏取引用，打开引用时读取分享当前的公开版本。用户可从参考笔记打开预填标题的节点编辑器，正文和关系由用户填写。发布快照不包含 `referenceNotes`。用户主动复制一份公开分享时，沿用 `origin` 记录原帖 ID、版本和作者，发布时可以看到这个来源。

首版图谱结构以带 schemaVersion 的 JSON 存在 PersonalDocument 的 Room 字段中；可查询的标题、课程、更新时间等保持单独列。保存文档和递增 revision 使用事务。草稿恢复必须检查账号和 baseRevision，不覆盖已被更新的正式文档。

个人前置边仍禁止自环和有向环，`related` 允许普通图环；`learning_order` 可表达复习回环，但必须有清楚方向，遍历始终维护 visited。布局坐标变化不会更改关系类型或方向。

最近位置和历史摘要限制保留量以防无界增长；辅助统计只保留每个目标的聚合计数／时长及最近时间，不保存完整逐触摸日志。关闭辅助统计后停止累积，清除统计不删除笔记、收藏和主动状态。

本机实现补充：最近位置每个课程版本保留一条，包含 courseId、lectureId、nodeId、mode、query、scroll、depth 与 viewport（zoom/x/y）；PDF 阅读位置按课程版本和 materialId 保存 materialRevision 与物理页码，并保留缩放视口。Room 的 JSON 时间戳使用 epoch milliseconds，公开课程包仍使用带时区的 ISO 8601。辅助统计按目标聚合 visits 和 foregroundMillis，不上传。

## 6 公共分享与工单

云端集合采用 `profiles`、`posts`、`courseEvents`、`feedbackTickets`。私人数据库不自动映射成云端 users 子集合。

`SharedPost` 字段：`id`、`authorUid`、`authorDisplayName`、`courseId`、`courseVersionId`、`category`、`title`、`linkedLectureIds[]`、`linkedNodeIds[]`、`payload`、`origin?`、`revision`、`publicationStatus`、`moderationStatus`、`createdAt`、`updatedAt`、`schemaVersion`、`datasetKind`。

- `category` 为 `path`、`explanation`、`pitfall` 或 `resource`。
- `publicationStatus` 为 `published`／`withdrawn`，由作者控制。
- `moderationStatus` 为 `visible`／`hidden`，仅维护者控制；作者更新必须保留原维护状态。
- `payload` 只允许明确选择的 `overallExplanation`、公开节点说明、公开边、图谱位置与参考链接，不包含 ownerUid、私人事项、学习状态、行为统计、未选择的草稿、密码或邮箱。
- 部分发布节点组时只保留两端都在已选集合内的边，不能留下悬空引用。预览中展示实际公开节点、关系和整体解释，用户确认后发送相同快照。
- 每次发布有稳定 postId 和请求状态 `prepared`／`sending`／`confirmed`／`failed`／`unknown`；prepared 表示本机预览快照已准备、尚未发送。状态存本机发布记录，不作为公开帖子字段。unknown 必须用同一 ID 查服务端，不能直接创建另一条。
- 后续更新携带上次已确认 revision，通过事务或等效版本前置条件检查；冲突时保留原稿，让用户重新查看公共版本。撤回也递增 revision。
- 复制共享内容时将公开图谱重映射为新个人 ID，并记录来源分享 ID 与 revision。作者撤回后他人已经保存的副本不被远程删除。

初版限制：客户端序列化的整个公开快照（公开元数据及 payload）UTF-8 编码不超过 512 KiB；标题最多 200 字符，整体解释最多 20000 字符，每节点解释最多 4000 字符，公开节点最多 100、边最多 300，链接最多 20 条。服务端规则检查可表达的身份、顶层字段、状态和数组规模；不能假设 Firestore Rules 支持遍历任意嵌套数组，客户端读取时仍检查每个节点和连接的结构、大小及有效关联。超限提示缩小公开范围，不影响个人原稿；异常公共记录隔离处理，不令整个列表或图谱崩溃。

`profiles` 只公开昵称等必要字段；认证邮箱仍由 Auth 保存。客户端不能指定另一个 authorUid。访客不能读帖子，已登录用户仅浏览 published 且 visible 的内容；作者可在管理入口查看自己的撤回或下架记录。

`FeedbackTicket` 包含 `id`、`reporterUid`、`targetKind`（preset_node／preset_edge／post／course_event）、`targetId`、`courseVersionId`、`reason`、`status`（open／in_review／resolved／dismissed）、`resolution?`、`createdAt`、`updatedAt`。提交者可创建、查看本人记录，维护者处理；其他普通账号不可读。处理预设纠错后发布新版审核数据包，处理事件修改时更新同一事件 ID 的 revision。

## 7 事件与个人覆盖

`CourseEvent` 必需字段：`id`、`courseId`、`courseVersionId`、`title`、`type`、`startAt?`、`endAt?`、`dateOnly?`、`zoneId`、`timeStatus`、`location?`、`scopeStatus`、`scopeLectureIds[]`、`scopeNodeIds[]`、`sourceRefs[]`、`sourceRevision`、`sourceStatus`、`datasetKind`、`updatedAt`。

- `type` 为 `lecture`、`lab`、`tutorial`、`office_hour`、`quiz`、`in_class_test`、`coursework_deadline` 或 `final_exam`。
- `startAt` 表示事件关键时刻：教学或考试为开始时间，coursework_deadline 为截止时间；截止事项通常 `endAt=null`。发布日期可另记 `releaseAt?`，不能误当提醒所针对的截止日期。
- `timeStatus` 为 `confirmed`、`date_only`、`unknown` 或 `conflict`；仅日期使用 dateOnly，不擅自补 00:00 或 23:59。
- `scopeStatus` 为 `confirmed`／`unknown`；unknown 时范围数组为空，不从教师的 learning outcomes 字母猜测具体 Lecture 范围。
- `sourceStatus` 为 `active`／`cancelled`。取消以显式记录传播，不从分页查询缺项推断。
- `sourceRevision` 随源变更递增；相同或旧 revision 重复导入不改变状态、不重复提醒。
- `Course.scheduleEnabled=false` 表示该版本当前不参与活动提醒；现有 2025/26 CAN201 参考包默认 false。已有日期保持历史原值，不转为未来时间。

`PersonalEvent` 使用 UUID、ownerUid、title、可空 courseId／courseVersionId、可空 startAt、zoneId、note 和个人状态。标题为基本必填，课程与时间可后补。个人记录不写回 courseEvents。

`EventPreference` 包含 ownerUid、eventId、reminderEnabled、leadMinutes、personalStatus（active／completed／cancelled）、`override`（可空时间／地点／个人备注）、`baseSourceRevision`、`conflict`。没有覆盖和用户明确清除值用不同字段语义表示：以 override 中是否存在字段表示是否覆盖，而非简单用 null 推断。

本机 JSON 用 `hasTimeOverride` 和可空 `overrideStartAt` 表达上述时间覆盖。另存 `baseSourceStartAt`、`baseSourceTimeStatus` 及 `sourceBaselineKnown`；每个账号在读取新版公共缓存时与自己最后确认的源比较，防止其他账号或访客先刷新公共缓存后漏报改期冲突。新增字段缺失时保留原数据，有旧覆盖但无基线时保守提示确认。解决冲突后更新本账号基线。

源更新处理顺序：

1. 按事件 ID 和 sourceRevision 幂等更新公共源缓存。
2. 明确源取消时停止该事件提醒，保留个人备注与记录。
3. 无个人时间覆盖时使用新源；有个人覆盖且来源时间改变时保留个人值，标记差异，取消旧调度并暂停新通知，提供采用来源／保留个人值的选择。
4. 个人 completed／cancelled 状态及提醒偏好不被来源更新重置。
5. 重新计算提醒，取消旧调度，只对有效新条件建立一次性调度。

提醒成立需同时满足：当前登录账号、该课程版本启用日程（个人无课程事项不受此项限制）、非 Demo 事项（当前实现不提供 Demo 定时提醒模式）、确认的完整时刻、源与个人均未取消／完成、用户已开启、通知可用、计划触发时刻尚未过去。无时间、冲突未解决和历史版本均只展示应用内状态。源更新引起时间冲突期间先暂停该事件新通知，用户选择后重新调度。

首版教学日程按有限学期展开为明确日期的事件，不实现通用 RRULE 编辑器。Handbook 的教学周、每周 Office hour 和课程时数无法独立推出整学期精确日期，需要实际学期日历及明确时间后才能展开。

## 8 验证与格式演进

现有课程数据校验入口为 `tools/validate_content.py`，在仓库根目录执行 `python tools/validate_content.py`；所需 PyMuPDF 安装命令见 [课程资料管理](README.md)。课程包检查由该工具执行，发布快照与事件行为等另由对应单元、规则及设备测试验证；下列要求不表示一个脚本覆盖全部行为。

必须检查：文件清单存在、JSON 类型和版本、唯一 ID、课程版本一致、所有关联端点存在、预设前置边无环、PDF 文件与哈希／页数匹配、页码范围、分享选择后的边完整、时间状态与字段一致、历史课程提醒禁用，以及 demo 不能进入正式数据包。

格式不支持时清楚报错，不静默把整个课程读成空数据；未知的可选新字段可忽略，但未知枚举和破坏性版本必须处理。数据包更新用校验后整体替换，失败保留上一有效包。节点被移除时个人副本继续存在，历史引用显示来源已变更，不能级联删掉私人内容。

Room schema 单独版本化并导出到源码。改变字段或索引时提供需要的迁移；有实际个人数据后不得以 destructive migration 默认清库。应用内容包版本、Room schemaVersion 与个人文档 schemaVersion 分别管理。

后续补课程资料时按此格式整理即可。真实知识内容、页码和日程尚未核实完整，不影响先用有效的开发样例搭建应用，但最终内容完成度必须单独记录。

## Public profile extension 2026-12-02

profiles/{Firebase UID}: displayName (trimmed 1-100 characters), optional avatarId (fox, cat, panda, owl, koala, rabbit), updatedAt (server timestamp). Only the owner writes; signed-in users read. No email, private notes or learning records are uploaded. Missing legacy avatar defaults to fox. Community displays a current server-read profile after refresh, falling back to the publication author name if unavailable; immutable post payloads and revisions are unchanged. Firebase Auth displayName is a compatibility mirror; the public profile is the source of truth. Nicknames are not unique login identifiers.


## 公开笔记评论

`posts/{postId}/comments/{commentId}` 保存公开笔记的评论，下面的 `replies/{replyId}` 保存对该条评论的一层回复。评论和回复均含 `body`（最多 4,000 字符）、`authorUid`、`authorName`、`status` 和服务端时间戳 `createdAt`。公开的正文和昵称随发送提交。笔记作者更新同一 `postId` 的版本后，评论仍关联这条分享。

`status` 为 `visible`、`hidden` 或 `withdrawn`。正常客户端只读取公开且可见的笔记下的可见评论。父评论不可见时普通用户不能读写回复。列表按创建时间倒序，每页最多 20 条。作者可撤回自己的内容，维护者可下架或恢复内容。已撤回的消息不能恢复。发送重试复用同一 ID，由服务器确认后刷新。举报类型为 `post_comment` 或 `post_reply`，目标 ID 为 `postId/commentId` 或 `postId/commentId/replyId`。

旧版课程讨论数据保留在 `discussionCourses`，供旧客户端访问。课程主题没有对应的笔记 ID，因此不迁移到笔记评论。
