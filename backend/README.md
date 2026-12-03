# FogMap public backend

Firebase Authentication Email/Password；Firestore Standard，Spark 免费方案。客户端访问 `posts`、`profiles`、`courseEvents`、`feedbackTickets` 和 `discussionCourses`。私人文档、学习记录和个人事件没有对应云端集合。

当前生产项目 `fogmap-7f21f` 已创建 Android 应用并启用邮箱密码认证，数据库区域 `asia-east2`。2026-11-26 已通过官方 CLI 授权取得客户端配置，部署规则与索引（13 个 Ready），写入 7 条已审核课程事件。真实两设备注册登录、跨设备共享、越权拒绝、维护者下架和工单处理已通过。账号均为自动验收账号，不是用户试用记录。

## 接入现有项目

当前后端已初始化，`fogmap-7f21f` 的 Android 客户端配置 `app/google-services.json` 已纳入私有仓库。普通协作者克隆后即可构建，并通过 App 注册或登录自己的测试账号；无需每人新建项目、部署规则或取得管理员凭据。客户端配置可随代码保存，不包含管理员私钥；缺文件的特殊副本可由有控制台访问权限的协作者重新下载。首次运行步骤见 [新成员指南](../docs/新成员从零运行与协作指南.md)。

相同客户端配置连接相同云端，Git 分支不会隔离 Firebase 数据。代码合并不会自动部署规则或事件，代码回退也不会撤销已发生的云端变更。调整公共字段、规则、索引或事件源时，需要考虑现有客户端和共享数据的兼容性，并同步变更范围与验证结果；本说明不指定维护人员或固定审批流程。

GitHub 协作权限与 Firebase 控制台 IAM 权限分别管理。运行 App 不需要 Firebase CLI 登录；需要部署时使用本人获授权的会话，不共享登录令牌或服务账号密钥。

## Reproduce rules tests

使用 Node.js、Java 21 或更高版本运行当前 Firebase 模拟器；Android Gradle 构建仍使用 JDK 17。

```powershell
npm install --global firebase-tools@15.37.0
npm ci --prefix backend
firebase emulators:start --only 'firestore,auth' --project demo-fogmap
# 另一个终端：
node --test backend/rules.test.mjs
```

测试只访问 `127.0.0.1:8080` 的模拟数据库 `demo-fogmap`。测试会清空这个模拟数据库，绝不对实际项目执行该清理。11 项规则测试已通过，见 `verification/STATUS.md`。测试中的 `maintainer` 自定义 claim 只由规则测试环境模拟，App 不能设置角色。

## Configure an actual project

以下保留后端初始化的复现步骤；当前项目已完成这些配置，日常协作无需逐人重做。另建项目时将示例项目 ID 换成实际目标。

1. 注册 Android 包 `edu.xjtlu.csi301.fogmap`，将下载的客户端配置放在 `app/google-services.json`。
2. 启用 Email/Password；创建 Firestore Standard 的默认数据库，先采用生产锁定规则；不要启用全库测试模式。
3. 用具备对应项目部署权限的账号通过官方 CLI 登录，部署本仓库已测试规则和索引：

```powershell
firebase login
firebase deploy --only 'firestore:rules,firestore:indexes' --project fogmap-7f21f
```

4. 等待索引状态 Ready。`firestore.indexes.json` 覆盖作者管理、课程版本、类别、节点过滤和 20 条稳定分页，以及本人反馈工单列表。
5. 在受 IAM 限制的 Firebase/Google Cloud 控制台中，将已审核 `content/courses/*/data/events.json` 的各对象按稳定 `id` 写入 `courseEvents/{id}`。保留 JSON 字段与原年份；不要把历史课程改成当前学期。随后 App 刷新读取服务端并显示本机缓存。源更新递增 `sourceRevision`；取消保留记录且设为 `sourceStatus=cancelled`，不删除后让客户端猜测。

维护者仅通过受控的托管控制台查看工单、填写 status/resolution、更新事件及修改帖子的 moderationStatus。普通作者不能解除下架；撤回使用 publicationStatus=withdrawn，保留原稿与他人副本。无需将 Admin SDK、服务账号 JSON 或管理员口令放进 APK。

客户端和规则都检查顶层字段、身份、版本与规模。Firestore Rules 无法逐项遍历任意深度的图谱数组；客户端读取再次检查节点、连接、引用、环和 512 KiB 上限，并跳过坏记录。规则测试不能代替真实两账号、跨设备和网络异常验收。

## 可复现的初始化与真实验证

`maintain.cjs` 仅供部署端使用，调用已授权 Firebase CLI 会话及 Firestore REST，不进入 APK。它适配并检查 CLI 15.37.0；不打印或导出令牌。安装到本机工具目录后配置：

```powershell
npm install --prefix tmp/firebase-cli firebase-tools@15.37.0
$env:FIREBASE_CLI_DIR=(Resolve-Path tmp/firebase-cli/node_modules/firebase-tools).Path
node tmp/firebase-cli/node_modules/firebase-tools/lib/bin/firebase.js login
node backend/maintain.cjs check
node backend/maintain.cjs seed-events --apply
```

初始化按稳定 ID 和 sourceRevision 幂等写入，用 updateTime 前置条件拒绝并发覆盖；已运行第二次为 0 写入、7 跳过。数据只来自审核包，不改变历史日期。REST 协议见 [官方文档](https://firebase.google.com/docs/firestore/use-rest-api)。

真实验收的 `LiveBackendTest` 必须显式传 `cloudBackend=true`、唯一 `runId=verification-...` 和 `livePhase`；不会默认运行或使用本机服务。两个设备分别运行 author_publish / reader_copy_deny / author_update / reader_updated_copy_independent。维护者随后运行 `node backend/maintain.cjs moderate verification-ID hidden --apply`，设备运行 author_cannot_unhide / reader_hidden；再恢复 visible 并运行 `resolve-ticket verification-ID --apply`，最后运行 author_withdraw / reader_withdrawn。验收后公开测试内容已撤回，独立本机副本保留。不得将这些测试对真实用户内容执行。

## Public profile avatar update (2026-12-02)

The Edit profile UI requires the updated profiles rules allowing only preset avatarId values alongside displayName and updatedAt. Deploy firestore.rules with an authorized Firebase CLI session (`firebase deploy --only firestore:rules --project fogmap-7f21f`). Rule changes are not deployed by Git merge or APK installation. No new index or storage bucket is required. Until deployed, saving avatarId is denied; the UI retains input and reports failure. Community author details refresh from profiles; old post content remains unchanged.


## Shared-note comments

Deploy the rules and indexes together from an authorized Firebase CLI session.

```powershell
firebase deploy --only 'firestore:rules,firestore:indexes' --project fogmap-7f21f
```

Wait for the `comments` and `replies` collection indexes on `status ASC, createdAt DESC` to become ready. A hidden or withdrawn note blocks normal access to its comments and replies. A hidden or withdrawn comment also blocks access to its replies. Moderators can resolve reports using the note, comment and optional reply IDs stored in the ticket. The legacy course-discussion rules and index remain for compatibility with existing builds.
