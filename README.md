# 统一隧道启动器 · Unified Tunnel Launcher

## ⚠️ 签名铁律（置顶）

**所有项目、所有版本共用同一张固定证书**，指纹
`2d37807c145593a7b8b6467f0e282ff08fcc6072ef7b64652045f00b20cbec8f`。
构建/CI 里禁止 `keytool -genkeypair`；出包与发布前强制跑
`bash signing/verify_signature.sh <apk>`，指纹不符禁止发布。
新项目用 `bash signing/new_project.sh <目录> <新包名>` 复制同一张证书。

若安装时提示「软件包与现有软件包存在冲突 / 开发者签名有异常」，说明机上已装
**另一张证书**的同包名包，需卸载一次旧包再装；之后永久覆盖安装。
详见 [签名冲突修复与防复发说明.md](签名冲突修复与防复发说明.md) 与
[signing/SIGNING_POLICY.md](signing/SIGNING_POLICY.md)。

**当前版本 v6.0.0-rust**（versionCode 61）· 包名 `net.lyu323.unified` · MIT
固定证书 v1/v2/v3 签名，可覆盖安装。

CHM（ChmlFrp）与 ME Frp 双引擎合体：隧道管理、节点监控、运行日志、内置网站、
我的账户、设置与 16 套主题，UI 全部用**纯 Java 代码绘制**（无 XML 布局、无第三方 UI 库）；
**纯逻辑核心层用 Rust** 实现，编译成三 ABI 的 `libunified_core.so` 由 JNI 调用。

本仓库为干净单版本仓库：只保留 v6.0.0-rust 的源码、APK 与必要的构建/发布文件，
不含任何历史版本、历史提交、旧标签、旧 Release 或变更日志。

## 结构

| 路径 | 内容 |
| --- | --- |
| `src/net/lyu323/unified/` | 84 个 Java 源文件（含 `RustCore.java`、`Theme.java`、`mef/`、`chm/`） |
| `rust/core/` | Rust crate：`logic.rs` 纯逻辑 + `lib.rs` JNI 导出，无第三方依赖 |
| `rust/build_android.sh` | 三 ABI 交叉编译（lld + Bionic stub，16KB 对齐） |
| `res/` / `AndroidManifest.xml` / `build.sh` | 资源、清单、完整构建脚本 |
| `releases/UnifiedLauncher-v6.0.0-rust.apk` | 本版本 APK，随源码入库 |
| `.github/workflows/release.yml` | 打 `v*` 标签自动发布源码 zip + APK |
| `scripts/publish_release.sh` | 一键提交、打标签、推送、上传 Release |
| `signing/` | 固定证书、指纹门禁、新项目初始化脚本与签名铁律 |

## 下载

- 仓库内：`releases/UnifiedLauncher-v6.0.0-rust.apk`
- [Releases](https://github.com/lyu323/unified-launcher/releases)：APK、完整源码 zip、中文说明

## 构建

```bash
export JH=/path/to/jdk17
export BT=/path/to/android-build-tools
export AJ=/path/to/android-35/android.jar
export KS_FILE=/path/to/unified.jks KS_PASS=... KEY_PASS=...
export UNIFIED_LIBS_DIR=/path/to/frpc-kernels
export ANDROID_BUILD_TOOLS=$BT
bash build.sh          # 自动调用 rust/build_android.sh，可用 SKIP_RUST=1 跳过
```

Rust 单测：`cd rust/core && cargo test --release`。
缺内核、密钥或工具链时脚本明确报错，不硬编码任何凭据。

## 如实说明

- APK 内 9 个 `.so`：6 个 frpc 内核 + 3 个 Rust 核心；第三方闭源 frpc 二进制不随源码分发
- 这是核心层 Rust 化，不是全 App Rust UI 重写；UI 仍是 Java 绘制层
- 已完成本地全量编译、dex 头校验、v1/v2/v3 签名与静态自检；未做真机联网回归
- `RustCore.ready()` 为 false 时全部路径自动回退 Java 实现
- 令牌、密钥等凭据不写进任何源码、产物或发布流程文件
