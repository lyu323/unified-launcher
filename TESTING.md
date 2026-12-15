# 真机回归清单

> 口径先立住：**静态核验 ≠ 运行核验**。
> `scripts/selfcheck.py` 与 CI 全绿只证明"源码与 dex 对得上、结构齐全"；
> `kernels.sha256` 与 `scripts/verify_kernels.py` 只证明"二进制在、没被换"。
> 下面每一项都要在真机上打勾，没勾之前任何一家都不标"已验证可跑"。
> 版本发布时复制本清单的一段进 Release 说明，逐项填结果。

## A. 内核与 ABI（32 项，先抽查高风险）

- [ ] arm64 全量：CHM / MEF / SAK / SELF / OFR / CFD 六家逐个点启动，内核日志有真实输出且状态稳定"运行中"
- [ ] cloudflared 非 arm64：armeabi-v7a、x86_64 能否在 Android 真 exec（CI 注入，从未实机验）
- [ ] zrok 约 91MB 单二进制冷启动耗时与内存占用（体积策略只留 arm64）
- [ ] burrow 三 ABI、rathole 三 ABI、gost 三 ABI、bore 三 ABI 各抽一个启动
- [ ] chisel 仅 arm64/x86_64，矩阵如实留空格不误报
- [ ] OFR 官方 `-u/-p` 参数与自发行内核匹配；SAK 官方 config 下发是 ini 还是 toml
- [ ] 同节点收敛：不同节点隧道分别启动，不再互踢
- [ ] 前台服务托管：退后台 10 分钟不回收、粘性恢复按代际幂等，不多开守护线程
- [ ] `python3 scripts/verify_kernels.py --libs <内核目录>` 全项 OK；`--apk <完整包>` 无 MISS/DUP/ELF/SIZE

## B. 登录与授权

- [ ] QQ 互联 SDK：`setIsPermissionGranted(true, Build.MODEL)` 后不再报 -6；授权完直接回 App，QQ 卡显示头像与 openid
- [ ] CHM 轻爪 OAuth 永久登录：授权完成、refresh 静默续期、**覆盖安装后不掉登录**
- [ ] CHM 回调 `chmlfrp://oauth/callback` 与控制台一致
- [ ] 设置页「一键获取必要权限」按序引导通知 → 电池白名单 → 厂商自启动
- [ ] AI 云端对话外部 http 自动升级 https；回环明文不受影响

## C. UI 与体验

- [ ] 日志页「看全部」是连续秒级时间线：内核原文按行、真实 I/W/E/D、不截断、不合并
- [ ] 「只看异常」按真实级别过滤，导出全量原文
- [ ] 底栏按住冒出胶囊内透镜：彩边、高光、内阴影随按压进度渐显，回弹不抖
- [ ] 弹窗快照模糊无彩条（v6.5.1 溢出已修）、键盘弹出时 Dock 收起不压搜索框
- [ ] 设置页 6 引擎 × 3 ABI 矩阵、两个折叠、第三方许可清单逐项可展开
- [ ] 用户中心各折叠卡互不串状态；每日用量 SAK 一段有柱子或如实空态
- [ ] AI 助手四形态：本地排障零配置可出诊断；第三格「未知」占位不误触发

## D. 工程与凭据

- [ ] `python3 scripts/scan_secrets.py` 零命中；`bash signing/verify_signature.sh <APK>` 指纹 `2d37807c…` 不变
- [ ] 仓库基础包 + `releases/split/merge.sh` 合并后与交付完整包 sha256 一致
- [ ] 版本规则：补丁 +0.0.1、大版本 +0.1；CHANGELOG / RELEASE_NOTES 只有更新 / 优化 / Bug 修复三段
- [ ] **凭据轮换**：对话里明文贴过的 bot-token、ima API Key、GitHub token 去各平台撤销换新（脚本无法代劳）
- [ ] 演示证书与正式证书决策：换证必然要卸载一次，越早定越好

## 6.7.4 核查记录（影响规划）

- 原计划"清理 `CommunityApi` / `BtOfficial` / `BtPanel` 三个残留类"，实地核查发现它们**仍被活跃功能引用**：社区页的云端同步、宝塔页的官方 API 对接与 Web 运维面板 `/__bt*`、`btRunCmd` 等，属于存活功能而非残留。本版不动；后续若要清理，须先下线对应入口并删调用链，再删类。
- `CommunityStore` 是内置网站的本地留言存储，仍在用，不在清理范围。
