#!/usr/bin/env bash
# 统一隧道启动器 · 一键把「完整项目源码 + 对应版本 APK」发到 GitHub 仓库与 Release
#
# 用法：  ./scripts/publish_release.sh 6.0.0-rust
# 前提：  git remote 已指向你的仓库（默认 lyu323/unified-launcher），且已登录 git / gh
# 效果：  1) 把 out 里的 APK 复制进 releases/ 随源码一起提交 → 仓库里源码与 APK 都在
#         2) 提交 + 打 vX.Y.Z 标签 + 推送 → 触发 .github/workflows/release.yml
#         3) 若装了 gh，再直接把 APK 与完整源码 zip 传到 Release
set -euo pipefail

V="${1:-}"
if [ -z "$V" ]; then echo "用法: $0 <版本号，如 5.8.0>"; exit 1; fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
APK_SRC="${APK_SRC_DIR:-/data/workspace/step4/out}/UnifiedLauncher-v${V}.apk"
APK_DST="releases/UnifiedLauncher-v${V}.apk"

if [ -f "$APK_SRC" ]; then
  SZ=$(stat -c%s "$APK_SRC")
  if [ "$SZ" -gt 95000000 ]; then
    echo "[1/4] 完整包 $((SZ/1048576))MiB 超仓库单文件上限：分片入库，完整版由 Release 资产交付"
    rm -rf releases/split && mkdir -p releases/split
    split -b 60000000 -d -a 2 "$APK_SRC" releases/split/part-
    printf '#!/bin/sh\ncd "$(dirname "$0")"\ncat part-* > ../UnifiedLauncher-v%s.apk\nsha256sum ../UnifiedLauncher-v%s.apk\n' "$V" "$V" > releases/split/merge.sh
    chmod +x releases/split/merge.sh
    if [ ! -f "$APK_DST" ]; then
      echo "缺少同版本基础包 $APK_DST（不含 CI 注入内核），请先放入"; exit 1
    fi
    echo "    仓库基础包: $APK_DST ($(du -h "$APK_DST" | cut -f1)) · 分片 $(ls releases/split/part-* | wc -l) 片"
  else
    cp -f "$APK_SRC" "$APK_DST"
    echo "[1/4] APK 已放入仓库: $APK_DST ($(du -h "$APK_DST" | cut -f1))"
  fi
else
  echo "[1/4] 未找到 $APK_SRC，跳过 APK（源码仍会发布）"
fi

REMOTE="${GITHUB_REPO:-lyu323/unified-launcher}"
if ! git remote get-url origin >/dev/null 2>&1; then
  git remote add origin "https://github.com/${REMOTE}.git"
fi

echo "[1.5/4] 签名指纹门禁"
bash signing/verify_signature.sh "$APK_DST"

echo "[2/4] 提交完整源码与 APK"
git add -A
git commit -m "release: v${V} · 源码与 APK 同步入库" || echo "（没有需要提交的改动）"

echo "[3/4] 打标签并推送（推送后 GitHub Actions 自动发 Release）"
git tag -f "v${V}"
git push origin HEAD
git push origin -f "v${V}"

echo "[4/4] 可选：用 gh 立即上传 Release 资产"
if command -v gh >/dev/null 2>&1; then
  zip -qr "UnifiedLauncher-v${V}-full-source.zip" . \
    -x '.git/*' 'classes*/*' 'dexout*/*' 'gen*/*' '*.idsig' '*.jks' '*.log' \
    '*.apk' 'releases/split/*'
  gh release create "v${V}" \
    "UnifiedLauncher-v${V}-full-source.zip" \
    ${APK_DST:+"$APK_DST"} \
    --title "统一隧道启动器 v${V}" --notes-file RELEASE_NOTES.md --clobber || true
  rm -f "UnifiedLauncher-v${V}-full-source.zip"
  echo "完成：https://github.com/${REMOTE}/releases/tag/v${V}"
else
  echo "未安装 gh，已由 Actions 自动发布；查看：https://github.com/${REMOTE}/actions"
fi
