# v6.5.6（补丁）

同证书覆盖安装，versionCode 73。

## 更新
- CHM 改为轻爪 OAuth 永久登录（PKCE + refresh 自动续期），授权在 App 内完成
- 账户与安全新增永久登录状态行

## Bug 修复
- 回调地址 chmlerp → chmlfrp 拼写错误，导致授权拿不到 code
- QQ 登录后留在浏览器、App 不显示登录：改 App 内拦截 fragment token

## 优化
- 授权容器统一标题栏与关闭入口，授权动作写日志
