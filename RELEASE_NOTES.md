# v6.5.7（补丁）

同证书覆盖安装，versionCode 74。

## 更新
- QQ 登录改接 QQ 互联官方 Android SDK 3.5.20，授权结果经 AuthActivity 回到 App
- SDK 回调写入 openid / unionid / 昵称；新增接入信息入口

## Bug 修复
- QQ 登录后跳到 wiki 不回 App：App 内嵌 H5 登录官方不支持，移除 WebView 授权容器
- CHM 授权页 400：client_id 与控制台审批通过的实际 ID 不一致
- client_id 不一致同时导致换 token 与 refresh 续期失效，永久登录建立不起来

## 优化
- SDK jar 进编译与 dex；反射避开 support-v4 重载；授权页错误给可读提示
