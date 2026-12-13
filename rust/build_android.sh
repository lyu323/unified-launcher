#!/usr/bin/env bash
# 统一隧道启动器 · Rust 核心层三 ABI 交叉编译
# 依赖：rustup 的 3 个 Android target、Android build-tools 里的 lld、ar
# 用法： ANDROID_BUILD_TOOLS=/path/to/build-tools/35.0.0 bash rust/build_android.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
BT="${ANDROID_BUILD_TOOLS:-${ANDROID_HOME:-}/build-tools/35.0.0}"
LLD="$BT/lld-bin/lld"
if [ ! -x "$LLD" ]; then echo "找不到 lld：$LLD（请设置 ANDROID_BUILD_TOOLS）"; exit 1; fi

TMP="${TMPDIR:-/tmp}/unified-rust-link"
mkdir -p "$TMP/stubs"
ln -sf "$LLD" "$TMP/ld.lld"          # argv0=ld.lld → LLD 的 ELF flavor
for l in dl log unwind m c; do ar rcs "$TMP/stubs/lib$l.a"; done  # Bionic stub，避免 -lc/-ldl 找不到

for T in aarch64-linux-android armv7-linux-androideabi x86_64-linux-android; do
  U="$(echo "$T" | tr 'a-z-' 'A-Z_')"
  export "CARGO_TARGET_${U}_LINKER=$TMP/ld.lld"
done
export RUSTFLAGS="-C link-arg=-L$TMP/stubs -C link-arg=-shared -C link-arg=--allow-shlib-undefined -C link-arg=-z -C link-arg=max-page-size=16384"
export CARGO_TARGET_DIR="$ROOT/core/target"

for T in aarch64-linux-android armv7-linux-androideabi x86_64-linux-android; do
  echo "== cargo build --target $T =="
  cargo build --release --target "$T" --manifest-path "$ROOT/core/Cargo.toml"
done

declare -A ABI=( [aarch64-linux-android]=arm64-v8a [armv7-linux-androideabi]=armeabi-v7a [x86_64-linux-android]=x86_64 )
for T in "${!ABI[@]}"; do
  D="$ROOT/out/lib/${ABI[$T]}"; mkdir -p "$D"
  cp "$ROOT/core/target/$T/release/libunified_core.so" "$D/libunified_core.so"
done
echo "Rust 核心产物："
find "$ROOT/out/lib" -name '*.so' -exec ls -lh {} \;
