# 发布流程

## 一键发布
```bash
./scripts/publish_release.sh 6.0.0-rust
```
把 `APK_SRC_DIR`（默认 `/data/workspace/step4/out`）下的
`UnifiedLauncher-v<版本>.apk` 放进 `releases/`，提交源码与 APK，
打 `v<版本>` 标签并推送，触发 `.github/workflows/release.yml` 自动发布
源码 zip + APK（`RELEASE_NOTES.md` 作为 Release 正文）。

## 构建顺序
1. `bash rust/build_android.sh` → `rust/out/lib/<abi>/libunified_core.so`
2. `bash build.sh` → javac / d8 / aapt2 → 并入 6 个 frpc 内核与 3 个 Rust 核心
   → zipalign → apksigner（v1/v2/v3）
3. 核验：证书指纹一致、dex 头、9 个 ELF、zipalign、badging

## 铁律
- 证书固定、包名唯一、图标齐全、版本递增、发布前比对指纹
- 令牌只用于推送认证，不写进 `.git/config` 或任何文件
- 每次更新同步：源码、APK、修复说明、README、发布流程文件
