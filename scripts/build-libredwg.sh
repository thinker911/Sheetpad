#!/usr/bin/env bash
# 重新生成 libcadbin_jni.so（DWG → CadBinary 原生直写）
#
# 仓库里提交的是编译好的 .so（和原来的 libredwg_jni.so 一样），普通构建不需要 NDK。
# 只有改了 cpp/cadbin_jni.cpp 或升级 LibreDWG 时才需要重跑本脚本。
#
# 依赖：Android NDK r27（sdkmanager "ndk;27.2.12479018"）、cmake/ninja 不需要，
#       只需要 clang；LibreDWG 0.13.3 源码（GPL-3.0，见 third_party 说明）。
#
# 用法：NDK=/path/to/ndk LIBREDWG_SRC=/path/to/libredwg-0.13.3 ./scripts/build-libredwg.sh

set -euo pipefail
cd "$(dirname "$0")/.."

NDK="${NDK:-$HOME/android-sdk/ndk/27.2.12479018}"
LIBREDWG_SRC="${LIBREDWG_SRC:-/tmp/libredwg-0.13.3}"
TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
OUT="libs/cadcore/src/main/jniLibs"
WORK="${WORK:-/tmp/lwdwg-build}"

[ -d "$LIBREDWG_SRC" ] || { echo "找不到 LibreDWG 源码：$LIBREDWG_SRC"; exit 1; }
[ -x "$TOOLCHAIN/bin/clang" ] || { echo "找不到 NDK clang：$TOOLCHAIN"; exit 1; }

build_libredwg() {
  local abi="$1" host="$2" cc="$3" dir="$WORK/$abi"
  echo "== 交叉编译 LibreDWG ($abi)"
  rm -rf "$dir" && cp -a "$LIBREDWG_SRC" "$dir"
  ( cd "$dir" && make distclean >/dev/null 2>&1 || true
    CC="$cc" CXX="${cc}++" AR=llvm-ar NM=llvm-nm RANLIB=llvm-ranlib STRIP=llvm-strip \
    CFLAGS="-O2 -fPIC -DANDROID -Wno-error -Wno-sign-compare" LDFLAGS="-fPIC" \
    PATH="$TOOLCHAIN/bin:$PATH" \
    ./configure --host="$host" --disable-bindings --disable-shared --enable-static >/tmp/cfg-$abi.log 2>&1
    PATH="$TOOLCHAIN/bin:$PATH" make -C src -j"$(nproc)" \
      CFLAGS="-O2 -fPIC -DANDROID -Wno-error -Wno-sign-compare -Wno-unused-function" \
      libredwg.la >/tmp/make-$abi.log 2>&1 )
}

link_jni() {
  local abi="$1" target="$2" dir="$WORK/$abi"
  echo "== 链接 libcadbin_jni.so ($abi)"
  # -static-libstdc++：否则会依赖 libc++_shared.so，APK 里没打就会 loadLibrary 失败
  "$TOOLCHAIN/bin/clang++" --target="$target" -std=c++17 -O2 -fPIC -shared -static-libstdc++ \
    -o "$OUT/$abi/libcadbin_jni.so" \
    libs/cadcore/src/main/cpp/cadbin_jni.cpp \
    -I"$dir/include" -I"$dir/src" -L"$dir/src/.libs" -l:libredwg.a -llog -lm
  "$TOOLCHAIN/bin/llvm-strip" --strip-unneeded "$OUT/$abi/libcadbin_jni.so"
}

build_libredwg arm64-v8a aarch64-linux-android aarch64-linux-android24-clang
build_libredwg armeabi-v7a armv7a-linux-androideabi armv7a-linux-androideabi24-clang

mkdir -p "$OUT/arm64-v8a" "$OUT/armeabi-v7a"
link_jni arm64-v8a aarch64-linux-android24
link_jni armeabi-v7a armv7a-linux-androideabi24

echo "完成："
ls -lh "$OUT"/*/libcadbin_jni.so
