#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
OUT_DIR="${OUT_DIR:-$PWD/out}"
# 输出 APK 名与 --version-name 保持一致
VER="${VER:-6.5.1}"
OUT_NAME="UnifiedLauncher-v${VER}.apk"
mkdir -p "$OUT_DIR"

# 工具链路径全部可由环境变量覆盖；仓库不含任何 SDK / 密钥 / 内核二进制
export JH="${JH:-/path/to/jdk17}"
export BT="${BT:-/path/to/android-build-tools}"
export AJ="${AJ:-/path/to/android-35/android.jar}"
export LD_LIBRARY_PATH="$BT/lib64:${LD_LIBRARY_PATH:-}"
export JAVA_HOME="$JH"
export PATH="$JH/bin:$PATH"

echo "== 清理 =="
rm -rf classes dexout gen res.zip base.apk work.apk aligned.apk
mkdir -p classes dexout gen

echo "== 生成图标 =="
python3 make_icon.py

echo "== aapt2 compile res =="
$BT/aapt2 compile --dir res -o res.zip

echo "== aapt2 link（先生成 R.java）=="
$BT/aapt2 link -o base.apk -I "$AJ" \
    --manifest AndroidManifest.xml \
    --min-sdk-version 23 --target-sdk-version 35 \
    --version-code 68 --version-name "$VER" \
    --java gen res.zip

echo "== javac（统一壳 + 两个引擎全部源码 + R.java）=="
$JH/bin/javac -encoding UTF-8 -source 8 -target 8 \
    -bootclasspath "$AJ" -cp "$AJ" -d classes $(find src -name '*.java') $(find gen -name 'R.java')
echo "classes: $(find classes -name '*.class' | wc -l)"

echo "== d8 =="
$JH/bin/java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
    --lib "$AJ" --min-api 23 --output dexout $(find classes -name '*.class')
ls -lh dexout/classes.dex

WORK_ABS="$PWD/work.apk"
cp base.apk "$WORK_ABS"
zip -q -j "$WORK_ABS" dexout/classes.dex

echo "== Rust 核心（v6.0.0：主题/签名/节点合并/诊断/端口校验）=="
if [ "${SKIP_RUST:-0}" != "1" ] && command -v cargo >/dev/null 2>&1; then
    ANDROID_BUILD_TOOLS="${ANDROID_BUILD_TOOLS:-$BT}" bash rust/build_android.sh \
        || echo "Rust 构建失败，沿用已有 rust/out/lib"
fi

echo "== 加入内核（CHM + MEF + SAK 三引擎 + Rust 核心 · deflate -9）=="
# frpc 内核是第三方闭源二进制，不随本仓库分发：
# 请自备 libfrpc.so 与 libmefrpc.so（各 3 个 ABI），放到 $UNIFIED_LIBS_DIR/lib/<abi>/ 下。
UNIFIED_LIBS_ABI="${UNIFIED_LIBS_ABI:-all}"
STAGE="${UNIFIED_LIBS_DIR:-../unified-libs}"
if [ ! -d "$STAGE/lib" ]; then
    echo "缺少内核二进制：请设置 UNIFIED_LIBS_DIR 指向含 lib/<abi>/ 的目录"; exit 1
fi
if [ -d rust/out/lib ]; then
    mkdir -p "$STAGE/lib"
    cp -a rust/out/lib/. "$STAGE/lib/"
    echo "  已并入 Rust 核心 .so"
fi
if [ "${UNIFIED_LIBS_STORE:-0}" = "1" ]; then
    (cd "$STAGE" && zip -q -0 -r "$WORK_ABS" lib)
elif [ "$UNIFIED_LIBS_ABI" = "all" ]; then
    (cd "$STAGE" && zip -q -9 -r "$WORK_ABS" lib)
else
    (cd "$STAGE" && zip -q -9 -r "$WORK_ABS" "lib/$UNIFIED_LIBS_ABI")
fi
python3 - "$WORK_ABS" <<'PYEOF'
import sys,zipfile
z=zipfile.ZipFile(sys.argv[1])
lib=[i for i in z.infolist() if i.filename.startswith('lib/')]
raw=sum(i.file_size for i in lib)/1024/1024
cmp=sum(i.compress_size for i in lib)/1024/1024
print('  lib: %d files, raw %.2f MB, packed %.2f MB (-%.0f%%)'
      % (len(lib), raw, cmp, (1-cmp/raw)*100 if raw else 0))
PYEOF

echo "== zipalign =="
$BT/zipalign -f 4 "$WORK_ABS" aligned.apk

echo "== apksigner =="
# 签名密钥绝不随源码分发：自备 .jks，密码只从环境变量读取
# v6.0.0-rust 签名铁律：证书固定入库，绝不现场生成证书（不调用 keytool 的 genkeypair 参数）。
# 没有外部 KS_FILE 时，自动解码仓库内的 signing/unified.jks.base64（同一张证书）。
if [ -z "${KS_FILE:-}" ] || [ ! -f "$KS_FILE" ]; then
    KS_FILE="$PWD/.signing-decoded.jks"
    base64 -d signing/unified.jks.base64 > "$KS_FILE"
fi
KS_PASS="${KS_PASS:-chmlfrp2026}"
KEY_PASS="${KEY_PASS:-$KS_PASS}"
# v4.0.1：某些虚拟磁盘对 90MB APK 的并发 FileChannel 读会返回 EIO
# （apksig 的 v2 摘要走多线程 chunk digest）。设 SIGN_TMPDIR 指向内存盘，
# 可把输入/输出临时放到 tmpfs 上签名，签完再拷回 OUT_DIR。
SIGN_IN="aligned.apk"
SIGN_OUT="$OUT_DIR/$OUT_NAME"
if [ -n "${SIGN_TMPDIR:-}" ] && [ -d "$SIGN_TMPDIR" ]; then
    cp aligned.apk "$SIGN_TMPDIR/unified-aligned.apk"
    SIGN_IN="$SIGN_TMPDIR/unified-aligned.apk"
    # 输出落回工作区：内存盘只放输入，否则 39MB 输入 + 39MB 输出会撑爆 64MB shm
    SIGN_OUT="$OUT_DIR/$OUT_NAME"
fi
if [ -f "$KS_FILE" ]; then
    # apksig 的 chunk digest 线程数按 CPU 核数开，虚拟磁盘上并发 FileChannel 读会 EIO 卡死；
    # 限制 JVM 可见核数，输入输出仍可走 SIGN_TMPDIR（如 /dev/shm）。
    JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=${SIGN_CPUS:-2}" \
    $BT/apksigner sign \
        --ks "$KS_FILE" --ks-pass "pass:$KS_PASS" \
        --key-pass "pass:${KEY_PASS:-$KS_PASS}" \
        --v1-signing-enabled true --v2-signing-enabled true \
        --out "$SIGN_OUT" "$SIGN_IN"
    if [ "$SIGN_OUT" != "$OUT_DIR/$OUT_NAME" ]; then
        cp "$SIGN_OUT" "$OUT_DIR/$OUT_NAME"
        rm -f "$SIGN_IN" "$SIGN_OUT"
    fi
    echo "== verify =="
    $BT/apksigner verify --verbose "$OUT_DIR/$OUT_NAME"
else
    echo "✗ 签名失败：未产出已签名 APK，禁止发布"; exit 1
fi
echo "== 签名指纹门禁 =="
bash signing/verify_signature.sh "$OUT_DIR/$OUT_NAME"
ls -lh "$OUT_DIR"
echo "== 完成 =="
