# FogMap 课程资料管理

2026-11-27 基本信息更新：核对两门课 Handbook 物理第 1 页后，将每位教师的姓名、Office hour、Office 分开保存。CAN201 为 Fei Cheng（EE216，周二 14:00–16:00）与 Gordon Boateng（SC554A，周二及周三 14:00–15:00）；AIP304 为 Siyue Yu（SD553，周一 14:00–18:00）。这些是来源版本的信息，当前适用性仍待确认，CAN201 Lecture 3 署名冲突仍保留。Lecture 与 Lab / Tutorial 当前时间、教室未知，不填入示例课表；数据包修订号增至 2，课程与知识点 ID 不变。

本目录保存 AIP304 Machine Learning 与 CAN201 Introduction to Networking 的课程内容。2026-11-24 已接收 CAN201 的 12 份 Lecture PDF 和 1 份 Module Handbook；2026-11-25 已接收 AIP304 的 10 份课件 PDF 和 1 份 Handbook（562 页），完整性仍待核实。截至 2026-12-02，两门课的数据包共 23 个 Lecture 条目、196 个节点、250 条关系、25 份课件及 Handbook PDF 和 7 个事件。两包均为 `schemaVersion=1`、`datasetVersion=4`，均未声明完整课程覆盖。raw 原件保留不变，运行时使用 pdf 目录中的已核对副本。

当前 CAN201 与 AIP304 均使用部分真实来源内容，不是 Demo 包。格式规范见 [数据格式与状态约定](DATA_CONTRACT.md)；资料已接收、样例已接入和整门课程已复核是不同状态。

2026-11-28 协作更新：两课程原始资料共 24 份 PDF 已纳入私有 Git 仓库，协作者克隆即可取得，无需另行发送。原始文件保持不变；入库不表示已完成知识整理，也不改变 APK 只打包审核内容的规则。

## 放置位置

| 目录 | 放什么 |
| --- | --- |
| `courses/AIP304/raw/` | AIP304 原始课件、Module Handbook、教师发布的课程和考核安排 |
| `courses/AIP304/pdf/` | 核对后供 App 阅读的 PDF，保留明确版本与页码 |
| `courses/AIP304/data/` | 已维护的课程信息、Lecture、知识点、关系、资料引用及事件数据 |
| `courses/CAN201/raw/` | CAN201 原始课件、Module Handbook、教师发布的课程和考核安排 |
| `courses/CAN201/pdf/` | 核对后供 App 阅读的 PDF |
| `courses/CAN201/data/` | CAN201 整理后的结构化数据 |
| `demo/` | 明确标注为演示的课程内容和测试事件，与正式内容分开 |

原始文件可直接放入对应 `raw` 目录，不必事先手动改写。整理时保留来源、原文件名、课程学期或版本及核实状态；如同一 Lecture 有不同版本，不覆盖原件。

## 整理规则

1. 先取得课程材料，再确定真实 Lecture 划分、知识点位置和安排。
2. 当前采用 `manifest.json` 加 `course.json`、`lectures.json`、`nodes.json`、`edges.json`、`materials.json`、`events.json`；字段、版本、状态和校验均按 [数据约定](DATA_CONTRACT.md) 执行。
3. 节点与事件采用稳定 ID。事件改期不换 ID，显示名称变化也不改变关联。
4. 资料位置记录从 1 开始的 PDF 文件物理页码；课件印刷页码另记。
5. 解释和前置关系保留来源，并由另一位成员复核。资料不支持的依赖不能表述为教师明确要求。
6. 缺失日期、教师信息和考试范围标为待确认；示例数据不冒充真实课程信息。
7. App 只打包审核后的 PDF 与数据，`raw` 不直接进入 APK；发布个人理解不自动上传课件文件。

## CAN201 已接收材料

12 份 Lecture 合计 765 页，加 Handbook 4 页，共 13 份 PDF、769 页。下表按 Lecture 编号整理，页数是 PDF 物理页数；主题仅根据封面、目录和相关正文抽查概括，不表示整份课件已完成知识点提取或内容校验。

| 原始文件 | 页数 | 初步识别 |
| --- | --- | --- |
| `CAN201 - Lecture 1_v2025.pdf` | 91 | Lecture 1，课程与网络基础介绍 |
| `CAN201 - Lecture 2_v2025.pdf` | 78 | Lecture 2，Application Layer Part 1 |
| `CAN201-Lecture 3_v2025.pdf` | 84 | Lecture 3，Application Layer Part 2；DNS、P2P、Socket Programming，目录在物理第 8 页 |
| `CAN201 - Lecture 4_v2025.pdf` | 90 | Lecture 4，Transport Layer Part 1；服务、复用、UDP、可靠传输 |
| `CAN201 - Lecture 5.pdf` | 65 | Lecture 5，Transport Layer Part 2；流水线传输与 TCP |
| `CAN201 - Lecture 6_v2025.pdf` | 65 | Lecture 6，首部目录为 Transport Layer Part 3／TCP Congestion Control；主题覆盖需进一步核对 |
| `CAN201_Week7_Lecture_Slides.pdf` | 61 | Lecture 7；封面为 Network Layer Routing Algorithm，目录含 Data Plane／IP／SDN |
| `Lecture_8_Week_9.pdf` | 53 | Lecture 8，Week 9，Network Layer Control Plane |
| `Lecture_9_Week_10.pdf` | 49 | Lecture 9，Week 10，Link Layer Part 1 |
| `Lecture_10_Week_11.pdf` | 51 | Lecture 10，Week 11，Link Layer Part 2 与 Network Security Part 1 |
| `Lecture_11_Week_12.pdf` | 50 | Lecture 11，Week 12，Network Security Part 2 |
| `Lecture_12_Week_13.pdf` | 28 | Lecture 12，Week 13，Network Security Part 3 |
| `CAN201_A_202526_SEM1_Module_Handbook.pdf` | 4 | 2025/26 SEM1；e-Bridge Cut-off Date 为 24/Oct/2025 |

## 版本与冲突处理

以下是已经发现、会影响应用实现的区别：

- **旧学年日期**：Handbook 第 2–3 页列出的 In-class Test 为 2025-11-21 20:00，CW Part 1 为 2025-11-17 23:59，CW Part 2 为 2025-12-12 22:00；Final Exam 未给日期。原值仅用于该版本资料，不能替换年份后当作 2026 年安排。课程参考版本为 `can201-2025-26-s1`，`scheduleEnabled=false`。
- **教学周与课件主题差异**：Handbook 第 2 页将 Week 6 列为 Network Layer Part 1，而 Lecture 6 文件首部是 Transport Layer Part 3；Week 8 为 N/A，之后 Lecture 8 对应 Week 9。Lecture 编号、教学周、主题分别保存，不能机械一一对应。
- **教师署名差异**：Handbook 和多数课件列 Fei Cheng／Gordon Boateng；Lecture 3 封面仍列 Wenjun Fan／Fei Cheng。基础信息可以引用明确标年的 Handbook，但不能宣称其已经代表当前学年的任课安排。
- **封面与内容差异**：Lecture 7 的封面写 Routing Algorithm，但第 4 页目录包括 Data Plane、IP、SDN 等，主题划分需要结合正文，不能只读取文件名或封面。
- **物理页码偏移**：例如 Lecture 4 的物理第 2 页印刷页码是 1；节点引用必须指向物理页码，另存可选印刷页码标签。

上述材料的核实状态与学期有效性分别记录。未知考核范围保持未知，不把 learning outcomes 的字母直接当成 Lecture 范围；Handbook 的周次和 Office hour 也不能单独推出当前完整课表。

## 当前覆盖与后续整理

CAN201 的 Lecture Map 已覆盖 Lecture 1–12，完整 Knowledge Map 含 105 个核心知识点和 139 条关系，分别关联原始课件的物理页。依赖理由为整理者对课件内容的归纳。Lecture 6 同一课件同时包含 TCP 拥塞控制和网络层转发，Lecture 7 则包含 IP 寻址、数据平面和路由算法，课程框架按实际内容标注。AIP304 已覆盖收到的 11 份课件，含 91 个节点和 111 条关系。CAN201 的课件例题和细节仍应在原文查看，两门课都待独立人工内容复核。

课件例题和更多细节可以继续按需要整理。当前学期、考核安排和 AIP304 的官方讲次顺序仍需核实，不能以自动校验通过代替内容正确性判断。

## 内容维护入口

构建输入是 `courses/*/data/` 的 JSON 与 `pdf/` 的审核资料，`bundles.json` 决定包含哪些课程包。扩充内容时保留已有稳定 ID，按数据约定更新引用、实际覆盖范围、数据包修订号与更新时间，并检查新增 PDF 的物理页码和来源。

```powershell
python -m pip install PyMuPDF
python tools/validate_content.py
```

以上命令在仓库根目录运行。校验工具检查结构和引用等一致性，知识解释与关系依据仍需要人工复核。修改内置 JSON/PDF 后需要重新构建 App 才会进入安装包；Firestore 公共事件源的更新另按 [后端说明](../backend/README.md) 处理，保留事件 ID 并递增 `sourceRevision`。

`tools/prepare_reviewed_content.py` 保存初始样例的整理内容与来源映射，执行会重写两门课的数据包及 `bundles.json`，其中版本和更新时间也是脚本中的固定值。它不是增量合并工具；如需重建样例，先核对脚本与现有数据的差异，避免覆盖后续人工整理结果。正常构建不执行该脚本。

完整开发约定见 [FogMap 开发执行指南](../docs/FogMap_开发执行指南.md)。

## AIP304 材料核查（2026-11-25）

10 份课件的正文封面分别标记 Lecture 1、2、3、4、5、6、8（Decision Trees）、8（Bagging & Boosting）、10、11。两份 Lecture 8 不自动合并或重编号，Lecture 7／9 的缺失情况待确认。Handbook 未凭文件名认定适用 2026 学期；当前有效日期、完整日程和全量知识点均未审核。原件保持只读。

## AIP304 新增材料（2026-12-01）

新增原件 `courses/AIP304/raw/AIP304_2627_Lecture_12 RNN and LSTM.pdf`，共 93 个物理页，封面标记 AIP304 Lecture 12、Erick Purwanto。现有 AIP304 原始材料为 11 份课件和 1 份 Handbook，共 655 页；两课程原始 PDF 合计 25 份。

用户反馈补充后课程材料应已齐全。本次确认新增文件可读取及封面编号，未据此认定 Lecture 7／9 与重复 Lecture 8 的编号疑问已解决，也未完成全课程内容复核。新增文件仅纳入 raw 归档；App 内已审核内容覆盖与打包清单不变。


## AIP304 图谱扩展（2026-12-02）

Lecture Map 覆盖收到的 11 份课件。保留正文标记的 Lecture 1–6、8、10–12，其中两份 Lecture 8 分别显示为 8A（Decision Trees）和 8B（Bagging & Boosting）。两个条目各自连接对应的原文。Handbook 的周次不用于替换课件讲次，缺少标为 Lecture 7／9 的原件。

Knowledge Map 覆盖 91 个核心概念和 111 条关系。新增节点引用核对过的 PDF 物理页，并提供中英文检索别名。讲次关系从跨 Lecture 的知识边汇总。课程版本、原有 24 个节点的 ID、提醒安排和原始文件保持原值，独立内容复核待完成。
