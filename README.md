# 统一隧道启动器

**v6.1.0 三仓库同步**：UI 沿用参考图五页框架（1:1），把 v5.1.0 的真实功能全部接回——配置编辑/新建/导入/导出/转换、Token 登录与多账号、隧道启停走真实 Service、节点聚合与测速、runtime.log 读取复制清空分享、真实流量统计、保活开关写回原有 SharedPreferences、内核探测与更新检查、权限体检。

五个页面框架不变：隧道管理 / 节点监控 / 运行日志 / 用户中心 / 设置 + 白色胶囊 Dock。
本版修掉：状态栏压住顶栏、底栏字形不统一、停止按钮仍显示 ▶、缺连接地址、⋮ 无菜单。

---

# 统一隧道启动器

**v6.0.0 三仓库同步重构（已被 v6.1.0 取代）**：界面按参考图 1:1 重做为五个页面，非参考图内的面板、特效、皮肤、创意工具全部删除。

页面：隧道管理 / 节点监控 / 运行日志 / 用户中心 / 设置，底部五 Tab 胶囊 dock。
保留：隧道启停、节点与统计、运行日志复制、账号信息、流量趋势、守护进程与保活开关、内核管理。

---

# 统一隧道启动器

**v5.1.0 三仓库同步发版**：`unified-launcher` / `chmlfrp-launcher` / `cpolar-launcher` 三个仓库同时更新、同时出包。

界面统一为系统原生浅色：白底大卡片、加大字号、加深文字、足留白、细线按钮、干净底栏。业务功能一个没删。

版本：统一壳 5.1.0 · ChmlFrp 3.7.0 · Cpolar 1.8.0。签名沿用原证书，可直接覆盖升级。

---

# 统一隧道启动器

一个 Android App，同时管理 **ChmlFrp** 和 **Cpolar** 两套内网穿透客户端。本地配置、本地运行，不托管账号。

三个仓库各自独立发版，界面与版本同步：

| 仓库 | 状态 |
| --- | --- |
| `unified-launcher` | 主仓库，唯一发版，包名 `net.lyu323.unified` |
| `chmlfrp-launcher` | 单引擎独立版，与主仓库同步发版 |
| `cpolar-launcher` | 单引擎独立版，与主仓库同步发版 |

## 它能做什么

- 填写账号与隧道配置，启动 / 停止 frpc 与 cpolar 内核，前台服务保活
- 两套引擎共用一套通知、快捷磁贴、开机自启、日志与诊断
- 本地站点部署、端口探测、访问排障、配置备份与恢复、版本检查
- 统一壳里两套控制台可直接切换，配置各自独立存放

两套内核是第三方闭源二进制，**不随源码分发**。构建时把 `libfrpc.so` / `libcpolar.so` 放到 `lib/<abi>/` 下（见「构建」）。

## 安装与升级

- 包名 `net.lyu323.unified`，签名沿用 `chmlfrp.jks` 同一张证书
- v4.x 用户**直接覆盖安装**，不用卸载，配置保留
- 与 `com.termux` 等其它 App 无包名冲突

## 界面

v5.0.0 把界面统一成系统原生浅色样式：白底、细分割线、蓝色强调、纯文字按钮。

去掉了这些内容：深色渐变底、玻璃底纹与底纹、长按浮层、描边与投影、装饰符号、口号式文案。两个控制台与统一壳现在用同一套色板，看起来是一个 App。

业务代码、类、方法、Activity、Service 全部保留，功能没有删减。

## 构建

纯本地构建，零 Gradle、零第三方依赖：

```bash
export JH=/path/to/jdk17
export BT=/path/to/android-build-tools
export AJ=/path/to/android-35/android.jar
export UNIFIED_LIBS_DIR=/path/to/unified-libs   # 含 lib/<abi>/libfrpc.so、libcpolar.so
export UNIFIED_LIBS_ABI=arm64-v8a               # 或 all
export KS_FILE=/path/to/chmlfrp.jks
export KS_PASS='密钥口令'
export SIGN_TMPDIR=/dev/shm                     # 大包签名避开 overlay 磁盘 EIO
./build.sh
```

链路：`aapt2` → `javac` → `d8` → 加入内核 → `zipalign` → `apksigner`（v2/v3）。
产物：`out/UnifiedLauncher-v5.0.0.apk`。

密钥与内核二进制都不在仓库里。

## 隐私与边界

- 网络请求只用于登录、拉取隧道配置、检查更新、下载官方客户端
- 账号与 Token 存在 App 私有目录，不上传第三方
- 不读通讯录、位置、剪贴板；无统计、无广告 SDK
- 免费三级域名只有 HTTP，公网访问请用 `http://` 打开
- 这是第三方本地启动器，不是 ChmlFrp / Cpolar 官方客户端

## 文档

`CHANGELOG.md` 版本记录 · `CODE_GUIDE.md` 代码结构 · `FAQ.md` 常见问题 · `CHECKLIST.md` 发布检查 · `TASKS.md` 任务记录。

## 许可证

MIT。
