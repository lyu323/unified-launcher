# v6.6.0（大版本）

同证书覆盖安装，versionCode 79。

## 更新
- 统一引擎注册表，新增引擎只加一行；统计、趋势、日志、卡片、分派按注册表循环
- 内置 SELF 自建 frp（复用官方 frpc 内核，TOML/INI 配置 -c 启动，零账号）
- 接入 OFR OpenFrp 官方 OPENAPI；CFD Cloudflare Quick Tunnel
- 通用内核运行器：幂等/三态/中文归因/日志落盘
- 用户中心三张新折叠卡、设置页引擎清单、日志页按注册表纳入
- CI 注入 cloudflared 与 OpenFrp 自发行内核，固定证书重签发布

## Bug 修复
- 引擎清单散落多处导致新增引擎必漏；内核池只认三种文件名

## 优化
- 统计副标题按注册表生成；趋势只收有官方日流量接口的引擎；密钥不落明文

此项目由社区开发，OpenFrp 官方不负责除节点问题以外的技术支持 · 使用 OpenFrp OPENAPI
