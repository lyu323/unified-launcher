# 签名铁律（所有项目通用）

## 为什么会有「软件包与现有软件包存在冲突」

Android 用「包名 + 签名证书」共同确认应用身份。包名相同但证书不同，系统**不允许覆盖安装**，
vivo / OPPO 等 ROM 会直接报「应用未安装：软件包与现有软件包存在冲突」「开发者签名有异常」。
一旦用户装的是另一张证书的包，任何新证书都盖不上去——**只能卸载一次旧包**，这是系统行为，
不是 App 的 bug。

历史教训：CI 里写「没有 keystore 就 `keytool -genkeypair` 现场生成」，每次构建都是全新机器、
全新证书，于是每个版本都无法覆盖上一版。

## 铁律

1. **证书固定**：所有项目共用 `signing/unified.jks.base64` 这一张证书，永不重新生成。
   `keytool -genkeypair` 禁止出现在任何构建脚本与 CI 里（门禁会扫描）。
2. **包名唯一**：不同项目用不同 `package`；同项目所有版本包名不变。
3. **版本递增**：`versionCode` 严格递增，降级安装同样会被拦。
4. **出包必校验**：`bash signing/verify_signature.sh <apk>`，指纹不等于
   `signing/fingerprint.txt` 直接非零退出，禁止发布。
5. **发布前比对**：`apksigner verify --print-certs <apk>` 的 SHA-256 与指纹文件一致才算通过。
6. **卸载一次说明**：若用户已装不同证书的同包名包，明确告知需卸载旧包一次，之后永久覆盖安装。

固定指纹：`2d37807c145593a7b8b6467f0e282ff08fcc6072ef7b64652045f00b20cbec8f`
（CN=ChmlFrp Mobile Launcher, OU=OpenSource, O=ChmlFrp, C=CN）

## 新项目怎么起步

```bash
bash signing/new_project.sh <新项目目录> <新包名>
git add signing .github && git commit -m "init: 固定签名证书与门禁"
```
脚本会复制证书、指纹、校验脚本、检查清单，并放一个 CI 门禁工作流。

## 安全边界（如实说明）

- 仓库里的 keystore 是**演示/开发证书**，口令 `chmlfrp2026`，目的只有一个：保证覆盖安装一致性。
  放在公开仓库意味着任何人都能用它签包，**不具备身份唯一性**。
- 正式上架请用私有证书：设置 `KS_FILE`（或 Actions Secret `SIGNING_KEYSTORE_BASE64`）覆盖，
  并同步更新 `signing/fingerprint.txt`；换证书必然要求用户卸载一次，因此尽量在首发前定好。
- GitHub 令牌只用于推送认证，绝不写进仓库文件；与签名证书是两回事。
