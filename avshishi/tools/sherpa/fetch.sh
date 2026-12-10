#!/usr/bin/env bash
# Downloads the native sherpa-onnx libraries and the wake-word model into third_party/sherpa,
# where the Android build picks them up. Every file is checked against a pinned SHA-256.
# Runs in CI (the build container that writes this app cannot reach these hosts).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/third_party/sherpa"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

AAR_URL="https://huggingface.co/csukuangfj2/sherpa-onnx-libs/resolve/main/android/aar/sherpa-onnx-2.0.4.aar"
AAR_SHA="e1e4798f2b6cec28d3c28ee40cc01832f67549a423894b86bd3d117821d02f1b"

MODEL_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2"
MODEL_SHA="f170013b4716e41b62b9bfd809687c207cef798ef9bc6534d524e17af9b6561a"
MODEL_DIR="sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01"
# file in the archive -> name in the app, with its SHA-256
MODEL_FILES=(
  "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx encoder.onnx 1e721676515bcd42a186979733981213c66c80db680e1cc582dfedf3be76e678"
  "decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx decoder.onnx e40ff43297abe815e8898494c17e71bba2152d9d40fa3eb803f75d0f7533329a"
  "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx joiner.onnx eae9da0c7e1e6c6a3f4cc42d167899c388f6c6701b94cb96320e4f55df79624c"
  "tokens.txt tokens.txt fd2ded4050a55d2b1578870ba8697d02371980217806b7558bd0a5cc60f3ba53"
)

fetch() { # url file sha
  for i in 1 2 3 4; do
    if curl -sSfL --retry 2 -o "$2" "$1"; then break; fi
    echo "retry $i: $1" >&2; sleep $((i * 5))
  done
  echo "$3  $2" | sha256sum -c --quiet
}

rm -rf "$OUT"
mkdir -p "$OUT/jniLibs/arm64-v8a" "$OUT/assets/kws"

fetch "$AAR_URL" "$TMP/sherpa.aar" "$AAR_SHA"
# Only the native code: the Kotlin classes are compiled from app/src/main/java/com/k2fsa.
unzip -q -j "$TMP/sherpa.aar" 'jni/arm64-v8a/*.so' -d "$OUT/jniLibs/arm64-v8a"

fetch "$MODEL_URL" "$TMP/model.tar.bz2" "$MODEL_SHA"
tar xjf "$TMP/model.tar.bz2" -C "$TMP"
for entry in "${MODEL_FILES[@]}"; do
  read -r src dst sha <<<"$entry"
  cp "$TMP/$MODEL_DIR/$src" "$OUT/assets/kws/$dst"
  echo "$sha  $OUT/assets/kws/$dst" | sha256sum -c --quiet
done
cp "$ROOT/app/src/main/java/com/k2fsa/sherpa/onnx/LICENSE" "$OUT/assets/kws/LICENSE-sherpa-onnx.txt"

ls -la "$OUT/jniLibs/arm64-v8a" "$OUT/assets/kws"
