#!/usr/bin/env bash
# 新项目签名初始化：把「同一张固定证书 + 指纹门禁 + 检查清单」复制进新仓库。
# 用法: bash signing/new_project.sh <新项目目录> [新包名]
# 铁律：绝不现场生成证书（不调用 keytool 的 genkeypair 参数）；包名可不同，证书必须同一张。
set -euo pipefail
SRC="$(cd "$(dirname "$0")" && pwd)"
DST="${1:-}"
PKG="${2:-}"
if [ -z "$DST" ]; then echo "用法: $0 <新项目目录> [新包名]"; exit 1; fi
mkdir -p "$DST/signing"
cp "$SRC/unified.jks.base64" "$DST/signing/unified.jks.base64"
cp "$SRC/fingerprint.txt" "$DST/signing/fingerprint.txt"
cp "$SRC/verify_signature.sh" "$DST/signing/verify_signature.sh"
chmod +x "$DST/signing/verify_signature.sh"
cp "$SRC/SIGNING_POLICY.md" "$DST/signing/SIGNING_POLICY.md"
cat > "$DST/signing/CHECKLIST.md" <<'EOC'
# 新项目签名检查清单（出包前逐项打勾）

- [ ] `signing/unified.jks.base64` 与本项目一致（同一张证书，不重新生成）
- [ ] AndroidManifest 的 `package` 唯一，不与已有项目重名
- [ ] `versionCode` 严格递增，不低于上一版
- [ ] 构建脚本末尾调用 `bash signing/verify_signature.sh <apk>`
- [ ] CI 发布前调用同一门禁
- [ ] `apksigner verify --print-certs` 指纹 == `signing/fingerprint.txt`
- [ ] 确认任何构建/CI 脚本里都没有现场生成证书的写法
- [ ] 图标齐全（mipmap 五档 + anydpi-v26 自适应）
EOC
mkdir -p "$DST/.github/workflows"
cat > "$DST/.github/workflows/signing-gate.yml" <<'EOY'
name: 签名指纹门禁
on: [push, pull_request, workflow_dispatch]
jobs:
  gate:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: 禁止现场生成证书
        run: |
          PAT="keytool[[:space:]]+-genkeypair"
          if grep -rInE "^[^#]*${PAT}" --include='*.sh' --include='*.yml' \
             --exclude='release.yml' --exclude='signing-gate.yml' . ; then
            echo "::error::检测到现场生成证书，会导致同包名不同签名"; exit 1
          fi
      - name: 发布包指纹与固定证书比对
        run: |
          for f in releases/*.apk; do
            [ -f "$f" ] || continue
            bash signing/verify_signature.sh "$f"
          done
EOY
echo "✓ 已初始化：$DST"
echo "  证书指纹：$(cat "$SRC/fingerprint.txt")"
[ -n "$PKG" ] && echo "  新包名：$PKG（唯一即可，证书不随包名变）"
echo "  下一步：把 signing/ 与 .github/workflows/signing-gate.yml 一起提交进新仓库"
