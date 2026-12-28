#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SIM_DIR="${ROOT_DIR}/simulator"
ANDROID_SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="${ANDROID_SDK}/build-tools/35.0.0"
PLATFORM_JAR="${ANDROID_SDK}/platforms/android-35/android.jar"

BUILD_DIR="${ROOT_DIR}/build_sim"
GEN_DIR="${BUILD_DIR}/gen"
OBJ_DIR="${BUILD_DIR}/obj"
RES_DIR="${BUILD_DIR}/res_compiled"
DEX_DIR="${BUILD_DIR}/dex"
OUT_DIR="${BUILD_DIR}/outputs"

VERSION_NAME="${1:-1.0.0}"
APK_NAME="bolt-test-sim-v${VERSION_NAME}.apk"

rm -rf "${BUILD_DIR}"
mkdir -p "${GEN_DIR}" "${OBJ_DIR}" "${RES_DIR}" "${DEX_DIR}" "${OUT_DIR}"

echo "==> 1. Compiling simulator resources..."
"${BUILD_TOOLS}/aapt2" compile --dir "${SIM_DIR}/src/main/res" -o "${RES_DIR}/res.zip"

echo "==> 2. Linking simulator resources..."
"${BUILD_TOOLS}/aapt2" link \
  -I "${PLATFORM_JAR}" \
  --manifest "${SIM_DIR}/src/main/AndroidManifest.xml" \
  --java "${GEN_DIR}" \
  -o "${BUILD_DIR}/unsigned-unaligned.apk" \
  "${RES_DIR}/res.zip"

echo "==> 3. Compiling simulator Java sources..."
javac --release 11 \
  -cp "${PLATFORM_JAR}" \
  -d "${OBJ_DIR}" \
  $(find "${SIM_DIR}/src/main/java" "${GEN_DIR}" -name "*.java")

echo "==> 4. Dexing simulator classes..."
"${BUILD_TOOLS}/d8" \
  --min-api 26 \
  --lib "${PLATFORM_JAR}" \
  --output "${DEX_DIR}" \
  $(find "${OBJ_DIR}" -name "*.class")

echo "==> 5. Packaging classes.dex into APK..."
cp "${BUILD_DIR}/unsigned-unaligned.apk" "${BUILD_DIR}/app-unaligned.apk"
(cd "${DEX_DIR}" && zip -u "${BUILD_DIR}/app-unaligned.apk" classes.dex)

echo "==> 6. Aligning simulator APK..."
"${BUILD_TOOLS}/zipalign" -f 4 "${BUILD_DIR}/app-unaligned.apk" "${BUILD_DIR}/app-aligned.apk"

KEYSTORE_PATH="${KEYSTORE_PATH:-${ROOT_DIR}/keystore/bolt-rate.keystore}"
KEY_ALIAS="${KEY_ALIAS:-boltrate}"
KEY_PASS="${KEY_PASS:-boltrate123}"

echo "==> 7. Signing simulator APK..."
"${BUILD_TOOLS}/apksigner" sign \
  --ks "${KEYSTORE_PATH}" \
  --ks-key-alias "${KEY_ALIAS}" \
  --ks-pass "pass:${KEY_PASS}" \
  --key-pass "pass:${KEY_PASS}" \
  --out "${OUT_DIR}/${APK_NAME}" \
  "${BUILD_DIR}/app-aligned.apk"

"${BUILD_TOOLS}/apksigner" verify --verbose "${OUT_DIR}/${APK_NAME}"
echo "✅ Built simulator APK: ${OUT_DIR}/${APK_NAME}"
ls -lh "${OUT_DIR}/${APK_NAME}"
