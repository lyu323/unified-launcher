# v6.6.2（补丁）

同证书覆盖安装，versionCode 81。

## 更新
- 设置页升级为 6 引擎 × 3 ABI 内核矩阵，新增未内置/未收拢两个折叠清单
- 新增 KernelMatrix，按注册表内核名识别 APK 内全部内核
- CI 补齐 cloudflared 的 armv7 / x86_64

## Bug 修复
- 内核池漏扫 cloudflared；运行器成功后不清失败计数；日志文件名并发遍历 MAP；observe 全引擎误跑；内核阈值不一致；旧清单只看当前 ABI

## 优化
- 矩阵随主题与引擎色，折叠默认收起；注入前清理重复条目
