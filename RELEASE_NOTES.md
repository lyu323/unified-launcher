# v6.5.9（补丁）

同证书覆盖安装，versionCode 76。

## 更新
- 按官方 openapi.yaml 4.1.0 对齐 SakuraFrp OpenAPI v4 全部返回形态与认证方式
- 节点页接入 /node/stats 实时在线与负载

## Bug 修复
- SAK 节点永远为空：/nodes 是对象不是数组
- /node/stats 键名与 online=-1 语义解析错误
- /tunnel/config 必填参数是 query + frpc，旧版发 id= 必然 500
- 官方 {code,msg} 错误未提取 msg
- 节点 flag 位未解析，节点卡缺能力与状态

## 优化
- 节点卡补 flag 派生字段；启动目标兼容官方 n 前缀节点 ID
