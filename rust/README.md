# Rust 核心层 · unified_core

v6.0.0 起，统一隧道启动器把**纯逻辑层**从 Java 迁到 Rust，编译成
`libunified_core.so`（arm64-v8a / armeabi-v7a / x86_64 三 ABI），由
`net.lyu323.unified.RustCore` 通过 JNI 调用。UI、前台服务、双引擎网络与
API 仍留在 Java 层——这是**核心层重构**，不是把整个 App 换成 Rust UI 框架。

## 已迁移的逻辑

| 模块 | 内容 |
| --- | --- |
| 主题 | 16 套色板派生、`mix` / `dist` 加权色距、状态色撞色避让 `pick` |
| Lattice | `fnv1a64` 稳定签名（数据签名短路用同一哈希） |
| 节点 | 四源 `nodeId` 并集合并计数 |
| 诊断 | 内核/接口输出 → 11 类归因码 + 中文原因/建议 |
| 校验 | 高位端口 1024–65535 检查 |

`core/src/logic.rs` 无第三方依赖，`cargo test --release` 跑 18 项内置自检 +
2 个集成测试；`core/src/lib.rs` 只导出标量 JNI 函数与 `NewStringUTF`，
不依赖复杂 JNI 表操作。

## 构建

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
ANDROID_BUILD_TOOLS=/path/to/build-tools/35.0.0 bash rust/build_android.sh
```

产物在 `rust/out/lib/<abi>/libunified_core.so`，`build.sh` 会自动并入 APK。
`stubs/` 是 5 个空归档，仅用于满足 `-ldl/-llog/-lunwind/-lm/-lc` 链接期查找；
Android 运行时由系统 Bionic 解析这些符号。Rust 核心用 `panic=abort`，
并内置 `_Unwind_*` 空实现，避免 `BIND_NOW` 加载期找不到 libunwind。

## 边界

- JNI 表按 `jni.h` 标准槽位取 `NewStringUTF(167)` / `GetStringUTFChars(169)` /
  `ReleaseStringUTFChars(170)`；极老 ART 若表结构不同，`RustCore.ready()` 会为
  false，Java 侧自动回退到原 Java 实现，不会崩。
- 产物 LOAD 段 16KB 对齐；未做真机联网回归。
