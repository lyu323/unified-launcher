# 统一隧道启动器 v6.0.0-rust

固定证书 v1/v2/v3 签名（SHA-256 `2d37807c…`），versionCode 61，约 32MB。
本仓库只保留本版本的源码、APK 与构建/发布文件。

## Rust 核心层

- `libunified_core.so` × 3 ABI（arm64-v8a / armeabi-v7a / x86_64），
  与 6 个 frpc 内核同进 `lib/<abi>/`
- 11 个 JNI 导出；`panic=abort`、LTO、strip、16KB LOAD 段对齐
- 迁移模块：16 套主题色板派生 / `mix`·`dist` 加权色距 / 状态色撞色避让、
  FNV-1a 64 Lattice 签名、节点四源并集合并、内核输出 11 类归因 + 中文原因建议、
  高位端口校验
- `cargo test --release`：2 个集成测试 + 18 项内置自检全过
- `rust/build_android.sh` 可复现三 ABI 构建（lld + Bionic 空 stub 归档）

## Java 侧

- `RustCore.java`：`System.loadLibrary("unified_core")` + native 桥，
  `friendly()` 把内核输出翻成中文原因与建议
- `Theme.at()` / `mix()` / `dist()` 优先走 Rust 色板（25 槽位），原 Java 实现兜底
- 启动时写一条「核心」日志：boot 信息与 `selftest()` 结果
- 官方错误归因 `mefFriendlyError()` 先过 Rust 诊断
- 设置页「当前版本」显示 Rust 核心状态

## 核验

- javac 715 个 class、dex 870,412 字节、dex 头 `dex\n035\0`
- APK 9 个 `.so`：6 内核 + 3 Rust 核心，三者 JNI 导出各 11 个、ELF 16KB 对齐
- zipalign 通过；apksigner v1/v2/v3 全通过
- aapt badging：`versionCode=61 versionName=6.0.0`、minSdk 23 / targetSdk 35

## 边界

- 这是核心层 Rust 化，不是全 App Rust 重写；UI 仍是纯 Java 绘制层
- 未做真机联网回归；核心加载失败时所有路径回退 Java，不会崩
- JNI 表按 `jni.h` 标准槽位取三个字符串函数；极老 ART 差异由回退兜住
- 签名证书仅用于覆盖安装一致性，正式上架请换自己的 keystore
