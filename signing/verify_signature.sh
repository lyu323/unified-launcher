#!/usr/bin/env bash
# 统一隧道启动器 · 签名指纹门禁
# 用法: bash signing/verify_signature.sh <apk路径> [指纹文件]
# 任何构建/发布流程在出包后都必须调用本脚本；指纹不符直接非零退出。
set -euo pipefail
APK="${1:-}"
FP_FILE="${2:-$(dirname "$0")/fingerprint.txt}"
if [ -z "$APK" ] || [ ! -f "$APK" ]; then echo "✗ 缺少 APK：$APK"; exit 1; fi
if [ ! -f "$FP_FILE" ]; then echo "✗ 缺少指纹文件：$FP_FILE"; exit 1; fi
EXPECT="$(tr -d '[:space:]' < "$FP_FILE" | tr 'A-F' 'a-f' | tr -d ':')"

# 优先用 apksigner（能读 v2/v3 签名块）
GOT=""
if command -v apksigner >/dev/null 2>&1; then
  GOT="$(apksigner verify --print-certs "$APK" 2>/dev/null \
        | grep -m1 'SHA-256 digest' | sed 's/.*digest: *//' | tr -d '[:space:]' | tr 'A-F' 'a-f')" || true
fi
# 回退：从 v1 签名块 META-INF/*.RSA 用 openssl 提证书（不依赖 Android SDK）
if [ -z "$GOT" ]; then
  RSA="$(unzip -Z1 "$APK" | grep -m1 -E '^META-INF/[^/]+\.(RSA|DSA)$' || true)"
  if [ -n "$RSA" ]; then
    GOT="$(unzip -p "$APK" "$RSA" \
          | openssl pkcs7 -inform DER -print_certs 2>/dev/null \
          | openssl x509 -noout -fingerprint -sha256 2>/dev/null \
          | sed 's/.*= *//' | tr -d ':' | tr -d '[:space:]' | tr 'A-F' 'a-f')" || true
  fi
fi
if [ -z "$GOT" ]; then echo "✗ 无法读取签名证书：$APK"; exit 1; fi
if [ "$GOT" != "$EXPECT" ]; then
  echo "✗ 签名证书不一致！"
  echo "   期望：$EXPECT"
  echo "   实际：$GOT"
  echo "   禁止发布：同包名不同证书会导致 vivo/OPPO 等 ROM 报「软件包与现有软件包存在冲突」。"
  exit 1
fi
echo "✓ 签名指纹一致：$GOT"
