# v6.7.4（补丁）

同证书覆盖安装，versionCode 87。按规则补丁 +0.0.1，下次补丁 6.7.5。

## 更新
- 新增 `TESTING.md` 真机回归清单：内核与 ABI、登录授权、UI 体验、工程凭据四组逐项打勾，明确「静态核验 ≠ 运行核验」
- 新增 `kernels.sha256`（32 项）与 `scripts/verify_kernels.py`：`--libs` 严格哈希校验、`--apk` 结构核验（齐全 / 无重复 / ELF / 体积阈值）
- 新增 `scripts/scan_secrets.py`：疑似凭据残留扫描，只报文件行号不打印命中内容
- CI 注入全部内核后自动核验并出报告；缺格、重复条目、非 ELF 不再被「Actions 全绿」掩盖

## 优化
- 版本与文档统一到 v6.7.4（versionCode 87），三处 User-Agent、README、构建脚本同步
- 发布口径写进文档：照 `TESTING.md` 打勾前不把任何引擎标「已验证可跑」
- 凭据轮换责任写进清单：明文贴过的 bot-token、ima API Key、GitHub token 由本人去平台撤销换新

## Bug 修复
- 修正规划误判：`CommunityApi` / `BtOfficial` / `BtPanel` 仍被社区页、宝塔页与 `/__bt*` 运维面板引用，属存活功能，本版不清理并如实登记
- 内核注入补上清单门禁，避免 CI 少注入一格仍当作可用版本发出
