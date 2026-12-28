#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="${ANDROID_SDK}/build-tools/35.0.0"
PLATFORM_JAR="${ANDROID_SDK}/platforms/android-35/android.jar"

BUILD_DIR="${ROOT_DIR}/build"
GEN_DIR="${BUILD_DIR}/gen"
OBJ_DIR="${BUILD_DIR}/obj"
RES_DIR="${BUILD_DIR}/res_compiled"
DEX_DIR="${BUILD_DIR}/dex"
TEST_OBJ_DIR="${BUILD_DIR}/test_obj"
OUT_DIR="${BUILD_DIR}/outputs"

VERSION_NAME="${1:-1.0.0}"
APK_NAME="bolt-rate-overlay-v${VERSION_NAME}.apk"

rm -rf "${BUILD_DIR}"
mkdir -p "${GEN_DIR}" "${OBJ_DIR}" "${RES_DIR}" "${DEX_DIR}" "${TEST_OBJ_DIR}" "${OUT_DIR}"

echo "==> 1. Running unit tests..."
javac --release 11 \
  -cp "${PLATFORM_JAR}" \
  -d "${TEST_OBJ_DIR}" \
  "${ROOT_DIR}/app/src/main/java/com/nube1369/boltrate/RemoteConfig.java" \
  "${ROOT_DIR}/app/src/main/java/com/nube1369/boltrate/BoltOfferParser.java" \
  "${ROOT_DIR}/app/src/test/java/com/nube1369/boltrate/BoltOfferParserTest.java"

java -cp "${TEST_OBJ_DIR}:${PLATFORM_JAR}" com.nube1369.boltrate.BoltOfferParserTest

echo "==> 2. Compiling resources with aapt2..."
"${BUILD_TOOLS}/aapt2" compile --dir "${ROOT_DIR}/app/src/main/res" -o "${RES_DIR}/res.zip"

echo "==> 3. Linking resources and generating R.java..."
"${BUILD_TOOLS}/aapt2" link \
  -I "${PLATFORM_JAR}" \
  --manifest "${ROOT_DIR}/app/src/main/AndroidManifest.xml" \
  --java "${GEN_DIR}" \
  -o "${BUILD_DIR}/unsigned-unaligned.apk" \
  "${RES_DIR}/res.zip"

echo "==> 4. Compiling Java sources..."
javac --release 11 \
  -cp "${PLATFORM_JAR}" \
  -d "${OBJ_DIR}" \
  $(find "${ROOT_DIR}/app/src/main/java" "${GEN_DIR}" -name "*.java")

echo "==> 5. Converting class files to classes.dex with d8..."
"${BUILD_TOOLS}/d8" \
  --min-api 26 \
  --lib "${PLATFORM_JAR}" \
  --output "${DEX_DIR}" \
  $(find "${OBJ_DIR}" -name "*.class")

echo "==> 6. Packaging classes.dex into APK..."
cp "${BUILD_DIR}/unsigned-unaligned.apk" "${BUILD_DIR}/app-unaligned.apk"
(cd "${DEX_DIR}" && zip -u "${BUILD_DIR}/app-unaligned.apk" classes.dex)

echo "==> 7. Aligning APK with zipalign..."
"${BUILD_TOOLS}/zipalign" -f 4 "${BUILD_DIR}/app-unaligned.apk" "${BUILD_DIR}/app-aligned.apk"

KEYSTORE_PATH="${KEYSTORE_PATH:-${ROOT_DIR}/keystore/bolt-rate.keystore}"
KEY_ALIAS="${KEY_ALIAS:-boltrate}"
KEY_PASS="${KEY_PASS:-boltrate123}"

if [ ! -f "${KEYSTORE_PATH}" ]; then
  echo "==> Generating signing keystore at ${KEYSTORE_PATH}..."
  mkdir -p "$(dirname "${KEYSTORE_PATH}")"
  keytool -genkeypair -v \
    -keystore "${KEYSTORE_PATH}" \
    -alias "${KEY_ALIAS}" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "${KEY_PASS}" -keypass "${KEY_PASS}" \
    -dname "CN=BoltRate, OU=Mobile, O=Nube1369, L=Bangkok, ST=Bangkok, C=TH"
fi

echo "==> 8. Signing APK with apksigner..."
"${BUILD_TOOLS}/apksigner" sign \
  --ks "${KEYSTORE_PATH}" \
  --ks-key-alias "${KEY_ALIAS}" \
  --ks-pass "pass:${KEY_PASS}" \
  --key-pass "pass:${KEY_PASS}" \
  --out "${OUT_DIR}/${APK_NAME}" \
  "${BUILD_DIR}/app-aligned.apk"

echo "==> 9. Verifying APK signature..."
"${BUILD_TOOLS}/apksigner" verify --verbose "${OUT_DIR}/${APK_NAME}"

echo "✅ Built signed APK: ${OUT_DIR}/${APK_NAME}"
ls -lh "${OUT_DIR}/${APK_NAME}"
