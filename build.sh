#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
OUT_DIR="${OUT_DIR:-$PWD/out}"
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

echo "== javac（统一壳 + 两个引擎全部源码）=="
$JH/bin/javac -encoding UTF-8 -source 8 -target 8 \
    -bootclasspath "$AJ" -cp "$AJ" -d classes $(find src -name '*.java')
echo "classes: $(find classes -name '*.class' | wc -l)"

echo "== d8 =="
$JH/bin/java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
    --lib "$AJ" --min-api 23 --output dexout $(find classes -name '*.class')
ls -lh dexout/classes.dex

echo "== aapt2 link =="
$BT/aapt2 link -o base.apk -I "$AJ" \
    --manifest AndroidManifest.xml \
    --min-sdk-version 23 --target-sdk-version 35 \
    --version-code 26 --version-name 6.2.0 \
    --java gen res.zip

WORK_ABS="$PWD/work.apk"
cp base.apk "$WORK_ABS"
zip -q -j "$WORK_ABS" dexout/classes.dex

echo "== 加入内核（v6.2.0：deflate -9 · 主包仅 arm64-v8a / 兼容包全 ABI）=="
# 两套内核都是第三方闭源二进制，不随本仓库分发：
# 请自备 libfrpc.so（3 个 ABI）与 libcpolar.so，放到 $UNIFIED_LIBS_DIR/lib/<abi>/ 下。
# 注意：系统只解压 primary ABI 那一个目录，所以 libcpolar.so 必须在
# arm64-v8a / armeabi-v7a 各留一份；x86_64 那份是 32 位 ARM，永远跑不起来，
# v4.3.7 起打包时排除，由「内核体检」提示用户导入对应架构客户端。
UNIFIED_LIBS_ABI="${UNIFIED_LIBS_ABI:-arm64-v8a}"
STAGE="${UNIFIED_LIBS_DIR:-../unified-libs}"
if [ ! -d "$STAGE/lib" ]; then
    echo "缺少内核二进制：请设置 UNIFIED_LIBS_DIR 指向含 lib/<abi>/ 的目录"; exit 1
fi
if [ "${UNIFIED_LIBS_STORE:-0}" = "1" ]; then
    (cd "$STAGE" && zip -q -0 -r "$WORK_ABS" lib)
elif [ "$UNIFIED_LIBS_ABI" = "all" ]; then
    (cd "$STAGE" && zip -q -9 -r "$WORK_ABS" lib -x "lib/x86_64/libcpolar.so")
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
KS_FILE="${KS_FILE:-$PWD/unified.jks}"
# 某些虚拟磁盘对 90MB APK 的并发 FileChannel 读会返回 EIO
# （apksig 的 v2 摘要走多线程 chunk digest）。设 SIGN_TMPDIR 指向内存盘，
# 可把输入/输出临时放到 tmpfs 上签名，签完再拷回 OUT_DIR。
SIGN_IN="aligned.apk"
SIGN_OUT="$OUT_DIR/UnifiedLauncher-v6.2.0.apk"
if [ -n "${SIGN_TMPDIR:-}" ] && [ -d "$SIGN_TMPDIR" ]; then
    cp aligned.apk "$SIGN_TMPDIR/unified-aligned.apk"
    SIGN_IN="$SIGN_TMPDIR/unified-aligned.apk"
    SIGN_OUT="$SIGN_TMPDIR/unified-signed.apk"
fi
if [ -n "${KS_PASS:-}" ] && [ -f "$KS_FILE" ]; then
    $BT/apksigner sign \
        --ks "$KS_FILE" --ks-pass "pass:$KS_PASS" \
        --key-pass "pass:${KEY_PASS:-$KS_PASS}" \
        --v1-signing-enabled true --v2-signing-enabled true \
        --out "$SIGN_OUT" "$SIGN_IN"
    if [ "$SIGN_OUT" != "$OUT_DIR/UnifiedLauncher-v6.2.0.apk" ]; then
        cp "$SIGN_OUT" "$OUT_DIR/UnifiedLauncher-v6.2.0.apk"
        rm -f "$SIGN_IN" "$SIGN_OUT"
    fi
    echo "== verify =="
    $BT/apksigner verify --verbose "$OUT_DIR/UnifiedLauncher-v6.2.0.apk"
else
    echo "== 未配置 KS_PASS / keystore，输出未签名 APK（仅供本地调试）=="
    cp aligned.apk "$OUT_DIR/UnifiedLauncher-v6.2.0-unsigned.apk"
fi
ls -lh "$OUT_DIR"
echo "== 全 ABI 兼容包（复用同一份 classes.dex / base.apk）=="
WORK_ALL="$PWD/work-allabi.apk"
cp base.apk "$WORK_ALL"
# base.apk 只含资源与清单，必须和主包一样补进 dex，否则全 ABI 包无代码可运行
zip -q -j "$WORK_ALL" dexout/classes.dex
(cd "$STAGE" && zip -q -9 -r "$WORK_ALL" lib -x "lib/x86_64/libcpolar.so")
$BT/zipalign -f 4 "$WORK_ALL" aligned-allabi.apk
ALL_OUT="$OUT_DIR/UnifiedLauncher-v6.2.0-allabi.apk"
ALL_IN="aligned-allabi.apk"
if [ -n "${SIGN_TMPDIR:-}" ] && [ -d "$SIGN_TMPDIR" ]; then
    cp aligned-allabi.apk "$SIGN_TMPDIR/unified-allabi-aligned.apk"
    ALL_IN="$SIGN_TMPDIR/unified-allabi-aligned.apk"
    ALL_OUT="$SIGN_TMPDIR/unified-allabi-signed.apk"
fi
if [ -n "${KS_PASS:-}" ] && [ -f "$KS_FILE" ]; then
    $BT/apksigner sign \
        --ks "$KS_FILE" --ks-pass "pass:$KS_PASS" \
        --key-pass "pass:${KEY_PASS:-$KS_PASS}" \
        --v1-signing-enabled true --v2-signing-enabled true \
        --out "$ALL_OUT" "$ALL_IN"
    if [ "$ALL_OUT" != "$OUT_DIR/UnifiedLauncher-v6.2.0-allabi.apk" ]; then
        cp "$ALL_OUT" "$OUT_DIR/UnifiedLauncher-v6.2.0-allabi.apk"
        rm -f "$ALL_IN" "$ALL_OUT"
    fi
    echo "== verify: allabi =="
    $BT/apksigner verify --verbose "$OUT_DIR/UnifiedLauncher-v6.2.0-allabi.apk"
else
    cp aligned-allabi.apk "$OUT_DIR/UnifiedLauncher-v6.2.0-allabi-unsigned.apk"
fi

echo "== 完成 =="
