# v6.1.0

同证书覆盖安装，versionCode 62。

## 更新
- 外壳骨架改用 XML 布局，颜色/尺寸/主题下沉 res/values
- 新增 ui/Shell 资源层，构建脚本编译 R.java
- 文档改为更新 / 优化 / 修复三类日志

## 优化
- Dock、工具条、悬浮按钮、提示条尺寸统一由 dimen 管理
- XML 骨架 / Java 动态渲染 / Rust 纯逻辑三层拆清
- 清理根目录冗余说明

## Bug 修复
- 窗口适配不再靠 getChildAt(1) 猜 Dock，改为引用字段
