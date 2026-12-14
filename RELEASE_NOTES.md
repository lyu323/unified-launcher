# v6.6.1（补丁）

同证书覆盖安装，versionCode 80。本版 APK 为 CI 注入官方内核后重签的完整包。

## 更新
- 补齐全部 frp 引擎内核声明，SELF 改用独立官方 frpc 内核
- Release 工作流按官方源补齐 fatedier frp 三 ABI、OpenFrp 自发行 frpc、cloudflared
- 内核池按注册表自动识别新内核

## Bug 修复
- SELF 复用魔改内核导致无法连自建 frps
- OpenFrp 内核下载源写错导致 CI 取不到内核
- OFR 启动参数与官方 fatedier frpc 不兼容

## 优化
- 内核是否内置如实显示；注入后固定证书重签 + 指纹门禁
