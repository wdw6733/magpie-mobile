# Magpie 客户端（非官方）v2

一个原创的、非官方的 Android 伴侣客户端，用手机管理你自己运行的 [Magpie](https://github.com/yetone/magpie)。

**非官方声明**：本项目与 Magpie 作者 yetone 无关，不包含、不复制 Magpie 的源码。接口依据是对 Magpie 开源代码的直读盘点（源码 commit `ab81a66`，盘点方法与逐条出处见开发记录），不是猜的。

## v2 的通道：官方管理 API（Admin API）

Magpie 专门为脚本/第三方客户端留了一条正门：**管理 API**，路径前缀 `/v1/magpie/admin/`，和网关共用同一个端口。它复用的就是官方页面背后的同一批 handler，所以 App 里做的事和网页里做的事不会漂移。

- 鉴权：网关 Key（`Authorization: Bearer <key>`），且这把 Key 必须被授予 **Admin** 权限。
- 它**拒绝一切浏览器请求**（带 `Origin` / `Sec-Fetch-*` 头一律 403，错误码 `admin_browser_refused`）——所以这条通道只能给原生 App / 脚本用，网页里用不了，本 App 天然符合。
- 错误是 JSON：`{"error":{"message","type","code"}}`，常见 code：`gateway_key_not_admin`（Key 没 Admin）、`admin_key_required`（没带 Key/Key 不对）、`admin_unavailable`（这个实例没开放管理 API）。
- 刻意排除的操作（管理 API 里没有）：读供应商已存的密钥、读网关 Key 明文、给 Key 授 Admin 本身。这些只能在网页版或 CLI 做。

管理 API 覆盖不到的功能（设置全量、插件、会话、Agent 接线等），在 App 的「全功能」页里用官方 Web UI 完成（Web UI 是另一套登录：Web 密钥 → Cookie，与网关 Key 不是一回事）。

## 怎么给网关 Key 开 Admin（任选一种，只需做一次）

1. **网页版**：打开 Magpie 网页版 →「网关 Key」→ 选中你的 Key → 开 Admin，范围选**允许任何地址**（手机不在本机，必须选 any，只选 local 手机用不了）。
2. **CLI**：`magpie gateway-key admin <id> any`，其中 `<id>` 是这把 Key 的 id。Docker 部署就对容器执行，例如 `docker exec <容器名> magpie gateway-key admin <id> any`（具体以你的部署为准）。

开好后，在 App「连接」页点「分步探测」，第三步显示 ✓ 即成功。

## 更新日志

- **0.2.1**：修复启动即闪退——底部导航有 6 项，超过 `BottomNavigationView` 的硬上限 5 项，布局加载时抛 `IllegalArgumentException`（v1 起的老 bug，0.2.0 的崩溃页把堆栈打出来才定位到）。底部导航改为 5 项（概览 / 供应商 / 路由组 / 对话 / 更多），「用量」移入「更多」页。
- **0.2.0**：主通道换成官方管理 API（Admin API），懒创建 Fragment + 全局崩溃页 + 分步探测。

## 功能（底部 5 个标签）

- **概览**：`GET /api/hello`（name/version）+ `/v1/magpie/quotas` + `/v1/magpie/usage` + `/v1/magpie/limit`，通用容错渲染，字段形状变了也不崩。
- **供应商**（管理 API）：`GET /v1/magpie/admin/providers` 列表与详情；点详情里的按钮可**开启 / 关闭 / 测试 / 查余额**（`POST /v1/magpie/admin/provider/{action}`，执行前有二次确认，服务端报错原文展示）。
- **路由组**（管理 API）：`GET /v1/magpie/admin/routing-groups` 列表与详情；可**启用 / 停用**组（`POST /v1/magpie/admin/routing-groups/switch`，源码核实该动作就是开关组，不是“切换当前组”）。
- **对话**：模型**下拉选择**（来自 `GET /v1/models?kind=chat`，v2 补上 v1 的缺口），`POST /v1/chat/completions` SSE 流式，带 `X-Magpie-Session`；首 token 后与本轮结束时各查一次 `GET /v1/magpie/route?session=` 显示路由信息。
- **更多**：
  - **用量**：用量汇总 + `/v1/magpie/usage/requests` 游标分页。
  - **网关 Key**（管理 API）：`GET /v1/magpie/admin/gateway-keys` 列表与详情，可**开启 / 关闭**某把 Key（`POST /v1/magpie/admin/gateway-keys/{on-key|off-key}`，二次确认）。**完整密钥永不显示**：优先显示服务端给的 masked，万一响应带 secret 也只显示短前缀。
  - **模型**：`GET /v1/models?kind=all`，搜索；点一项 = 复制 id **并设为对话模型**。
  - **全功能**：官方 Web UI（懒加载，第一次打开才创建 WebView）。
  - **连接**：多配置管理 + 分步探测（见下）。

## 连接与分步探测

预置连接（可编辑）：

- **局域网**：`http://192.168.124.251:3430`
- **NetBird**：`http://10.99.59.196:3430`
- **公网**：`https://magpie.66012943.xyz:54443`

在「连接」页填入网关 Key（只需填 Key，不需要 Web 密钥），点「分步探测」：

1. `/api/hello` — 站点是否可达、版本；
2. `/v1/models` — 网关 Key 是否可用、模型数；
3. `GET /v1/magpie/admin/providers` — 管理 API 是否可用：
   - 返回 `gateway_key_not_admin` → 页面给出开 Admin 的完整指引（网页版或 CLI，见上文）；
   - 返回 `admin_unavailable`（或 404）→ 说明这个实例没开放管理 API，App 自动退回「网关功能 + 官方 Web UI」模式，管理操作请去「全功能」页做。

## v2 对 v1 闪退的工程处理

v1 在用户手机上启动即闪退（原因未拿到日志）。v2 按最可能的几类原因逐项设防：

- **懒创建**：v1 在启动时一次性实例化全部 6 个 Fragment（含 WebView），任一初始化异常都会在启动时炸掉；v2 每个 Fragment 只在它的标签第一次被点开时才创建，容器里同一时刻只有一个，WebView 只在「全功能」第一次打开时创建。
- **每页初始加载全包 try/catch**：出错就把错误渲染成页面文字，不崩。
- **加密存储懒初始化 + 失败退回普通存储**，且初始化全程 try/catch。
- **全局崩溃页**：万一仍有未捕获异常，App 不再无声消失，而是打开一个崩溃页，显示完整堆栈，带「复制堆栈」和「重新打开」按钮——截图发给开发者即可定位到行。

## 安全

- 网关 Key 只存手机本地 EncryptedSharedPreferences（Android Keystore 加密），不写进代码、日志或 README，不上传任何服务器；`allowBackup=false`。
- App 任何界面都不显示完整网关 Key / 供应商密钥（只显示服务端 masked 或短前缀）。
- 明文 HTTP 只用于局域网 / NetBird 私有地址，请只在可信私有网络使用；公网请用 HTTPS 地址。

## 下载 APK

GitHub Actions 构建：推送到 `main` 后，打开仓库 **Actions → Build APK → 最新一次运行 → Artifacts**，下载 `magpie-mobile-debug-apk`，解压得到 `app-debug.apk` 安装（需允许安装未知来源）。打 `v*` 标签后 APK 还会挂到对应 Release。当前是 debug 签名 APK，仅供自己使用。

## 本地构建

需要 JDK 17、Android SDK（API 34、build-tools 34.0.0）、Gradle 8.7：

```sh
gradle assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

技术栈：Kotlin、Views/XML（非 Compose）、OkHttp、EncryptedSharedPreferences，compileSdk 34 / minSdk 26 / Java 17。

## 已知说明

- 管理动作的请求体均按源码核对：供应商动作发送该供应商的完整对象（与 `/api/provider/{action}` 同构）；路由组 switch 发送组对象 + `on` 布尔（`on` 是 groups handler 的扩展字段）；网关 Key 开/关发送 `{"key": "<id>"}`（access.Change 按 id 匹配，源码核实）。
- `POST /v1/magpie/admin/signin`（厂商账号登录）本版只在接口层预留，未做原生界面：它返回的是厂商登录页地址/验证码，本就需要在有浏览器的设备上完成，App 内请走「全功能」的官方 Web UI 登录。
- 未在真实 Magpie 实例上实测（开发环境连不到用户实例）；所有解析按「缺字段不崩溃、未知形状通用渲染、服务端错误原文展示」写。

## 许可证

本仓库原创代码按 MIT 发布，见 `LICENSE`。Magpie 本身为 MIT，其商标与权利归其作者所有。
