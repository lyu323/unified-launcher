# v6.5.11（补丁）

同证书覆盖安装，versionCode 78。

## 更新
- 每日用量改引擎注册表，SAK 正式纳入；新引擎只需注册一行
- SAK 每日流量来自官方 /user/traffic_history?type=day，失败按 /tunnel/traffic 聚合兜底
- SAK 用户中心卡与 CHM / MEF 统一，管理动作收进「樱花工具箱」

## Bug 修复
- 每日用量不显示 SAK
- SAK 卡与另两家显示不一致
- QQ 卡信息过载

## 优化
- 详细资料内可刷新；切换天数与刷新樱花数据会重拉全部引擎流量
