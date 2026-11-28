# Magpie 客户端（非官方）

一个原创的、非官方的 Android 伴侣客户端，用手机使用你自己运行的 [Magpie](https://github.com/yetone/magpie) 网关。

**非官方声明**：本项目与 Magpie 作者 yetone 无关，不包含、不复制 Magpie 的源码。原生界面只使用 Magpie 官方文档 `docs/integrating.md` 里写明的网关接口；其余全部功能通过 WebView 打开 Magpie 官方 Web UI 完成。

## 功能（底部导航，6 页）

- **概览**：`GET /api/hello` 显示 name / version 与连接状态；`GET /v1/magpie/quotas`、`GET /v1/magpie/usage`、`GET /v1/magpie/limit` 通用 pretty 渲染（字段形状变了也不崩溃，未知 JSON 原样分行展示）。
- **模型**：`GET /v1/models?kind=all`，搜索过滤，显示 id / display_name / owned_by / context_window / max_output_tokens / reasoning_levels，点一项复制模型 id。
- **对话**：从模型页复制 id 后粘贴选择模型，`POST /v1/chat/completions` 流式（SSE）对话，逐字显示；每段对话带 `X-Magpie-Session: <uuid>`，「新对话」生成新 uuid。
- **用量**：用量汇总 + `GET /v1/magpie/usage/requests?cursor=start` 请求列表，按 `next_cursor` 游标分页「加载更多」。
- **全功能**：WebView 打开你配置的 Magpie 地址根路径（官方 Web UI），Providers / Agents / Groups / Plugins / Settings 都在里面；JS 开启、支持文件下载、后退与刷新。
- **连接**：多连接配置，可新增 / 编辑 / 删除 / 切换 / 测试连接。

另：文档里的 `GET /v1/magpie/route?session=<id>` 已在代码接口层预留说明（对话页使用同一 session id），当前原生界面主要用于排障时查询路由选择。

## 只用文档接口

| 接口 | 用途 |
| --- | --- |
| `GET /api/hello` | 连接检测（name / version） |
| `GET /v1/models?kind=all` | 模型目录 |
| `POST /v1/chat/completions` | 流式对话 |
| `GET /v1/magpie/quotas` | 订阅额度 |
| `GET /v1/magpie/usage` | 用量汇总 |
| `GET /v1/magpie/usage/requests` | 请求列表（游标分页） |
| `GET /v1/magpie/limit` | 当前密钥限额 |
| `GET /v1/magpie/route?session=<id>` | 路由选择查询（文档接口） |

鉴权：`Authorization: Bearer <gateway key>`。没有发明任何未文档化的管理 REST 接口；管理类操作一律走官方 Web UI。

## 怎么填连接

1. 先让 Magpie 在你的电脑 / NAS 上运行，并开启局域网共享：Magpie **Settings → Network and sharing / 网络与共享** 里打开共享，在那里创建 / 查看 **gateway keys（网关密钥）**。
2. 在本 App「连接」页填写：
   - 名称：随便起，如「局域网」
   - Base URL：见下方预置
   - Gateway Key：上一步的网关密钥
3. 点「测试连接」，看到 `{"name":"magpie","version":...}` 即成功，再点「保存并选用」。

预置连接（可编辑）：

- **局域网**：`http://192.168.124.251:3430`
- **NetBird**：`http://10.99.59.196:3430`

注意：端口以你自己 Magpie 的实际设置为准（官方默认本地端口见 Magpie 文档 / settings.json 的 `port`；上面预置的 3430 是本用户当前实例的端口，不对就改）。手机必须能到达该地址：同一局域网，或手机已加入同一 NetBird 网络。不要把网关端口直接暴露到公网。

## 安全

- 网关密钥只存手机本地的 EncryptedSharedPreferences（Android Keystore 加密），不写进代码、日志或 README，不上传任何服务器；App `allowBackup=false`。
- 明文 HTTP 只用于局域网 / NetBird 私有地址（`network_security_config` 与 openbox 项目同款放行方式），请只在可信私有网络使用。

## 下载 APK

GitHub Actions 构建：推送到 `main` 后，打开仓库 **Actions → Build APK → 最新一次运行 → Artifacts**，下载 `magpie-mobile-debug-apk`，解压得到 `app-debug.apk` 安装（需允许安装未知来源）。打 `v*` 标签后 APK 还会挂到对应 Release。

当前是 debug 签名 APK，仅供自己使用。

## 本地构建

需要 JDK 17、Android SDK（API 34、build-tools 34.0.0）、Gradle 8.7：

```sh
gradle assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

本仓库没有 Gradle Wrapper（与 openbox-panel-companion 同款做法），本地请直接安装 Gradle。

技术栈：Kotlin、Views/XML（非 Compose）、OkHttp、EncryptedSharedPreferences，compileSdk 34 / minSdk 26 / Java 17。

## 局限

- 原生接口未在真实 Magpie 实例上逐项实测；解析全部按「缺字段不崩溃、未知形状通用渲染」写。显示异常时请先用「全功能」页的官方 Web UI，并反馈时不要带上网关密钥。
- 对话页模型选择是粘贴模型 id（模型页点按即复制），没有做下拉选择器。

## 许可证

本仓库原创代码按 MIT 发布，见 `LICENSE`。Magpie 本身为 MIT，其商标与权利归其作者所有。
