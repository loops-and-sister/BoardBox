#!/usr/bin/env bash
set -euo pipefail

CONFIG_DIR="${HOME}/.config/boardbox"
CONFIG_FILE="${CONFIG_DIR}/config"
TOKEN_FILE="${CONFIG_DIR}/token"
DOWNLOAD_DIR="${HOME}/storage/downloads/BoardBox"

BUILD_TYPE="debug"
BRANCH=""
REPO_OVERRIDE=""
WORKFLOW_FILE="android-apk.yml"
TRIGGER_RUN=1

usage() {
  cat <<'EOF'
استفاده از اسکریپت ساخت مستقیم APK در Termux (BoardBox):
  boardbox-build.sh [گزینه‌ها]

گزینه‌ها:
  --type debug|release   نوع خروجی APK (پیش‌فرض: debug)
  --branch <name>        نام شاخه GitHub (پیش‌فرض از فایل config یا main)
  --repo <owner/repo>    تعیین مخزن به‌صورت owner/repo
  --workflow <file.yml>  نام فایل workflow (پیش‌فرض: android-apk.yml)
  --no-trigger           فقط دریافت آخرین خروجی بدون اجرای بیلد جدید
  -h, --help             نمایش راهنما
EOF
}

while [ $# -gt 0 ]; do
  case "$1" in
    --type)
      BUILD_TYPE="${2:-}"
      shift 2
      ;;
    --branch)
      BRANCH="${2:-}"
      shift 2
      ;;
    --repo)
      REPO_OVERRIDE="${2:-}"
      shift 2
      ;;
    --workflow)
      WORKFLOW_FILE="${2:-}"
      shift 2
      ;;
    --no-trigger)
      TRIGGER_RUN=0
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "خطا: گزینه ناشناخته '$1'"
      usage
      exit 1
      ;;
  esac
done

if [ "${BUILD_TYPE}" != "debug" ] && [ "${BUILD_TYPE}" != "release" ]; then
  echo "خطا: مقدار --type فقط می‌تواند debug یا release باشد."
  exit 1
fi

for cmd in curl jq unzip; do
  if ! command -v "$cmd" >/dev/null 2>&1; then
    echo "خطا: ابزار '$cmd' نصب نیست. ابتدا 'bash tools/termux/setup-termux.sh' را اجرا کنید."
    exit 1
  fi
done

if [ -f "${CONFIG_FILE}" ]; then
  # shellcheck disable=SC1090
  source "${CONFIG_FILE}"
fi

GITHUB_OWNER="${GITHUB_OWNER:-}"
GITHUB_REPO="${GITHUB_REPO:-}"
DEFAULT_BRANCH="${DEFAULT_BRANCH:-main}"
WORKFLOW_FILE="${WORKFLOW_FILE:-android-apk.yml}"

if [ -n "${REPO_OVERRIDE}" ]; then
  if [[ "${REPO_OVERRIDE}" != */* ]]; then
    echo "خطا: فرمت --repo باید به شکل owner/repo باشد."
    exit 1
  fi
  GITHUB_OWNER="${REPO_OVERRIDE%%/*}"
  GITHUB_REPO="${REPO_OVERRIDE#*/}"
fi

if [ -z "${BRANCH}" ]; then
  BRANCH="${DEFAULT_BRANCH}"
fi

if [ -z "${GITHUB_OWNER}" ] || [ -z "${GITHUB_REPO}" ]; then
  echo "خطا: مشخصات مخزن تنظیم نشده است. 'bash tools/termux/setup-termux.sh' را اجرا کنید یا --repo owner/repo بدهید."
  exit 1
fi

if [ ! -f "${TOKEN_FILE}" ]; then
  echo "خطا: فایل توکن در ${TOKEN_FILE} وجود ندارد. ابتدا setup-termux.sh را اجرا کنید."
  exit 1
fi

chmod 600 "${TOKEN_FILE}"
GITHUB_TOKEN="$(tr -d '\r\n' < "${TOKEN_FILE}")"
if [ -z "${GITHUB_TOKEN}" ]; then
  echo "خطا: فایل توکن خالی است."
  exit 1
fi

mkdir -p "${DOWNLOAD_DIR}"
TMP_DIR="$(mktemp -d)"
cleanup() {
  rm -rf "${TMP_DIR}"
}
trap cleanup EXIT

API_BASE="https://api.github.com/repos/${GITHUB_OWNER}/${GITHUB_REPO}"
ARTIFACT_NAME="BoardBox-debug-apk"
OUTPUT_APK_NAME="BoardBox-debug.apk"
BUILD_RELEASE_INPUT="false"
if [ "${BUILD_TYPE}" = "release" ]; then
  ARTIFACT_NAME="BoardBox-release-apk"
  OUTPUT_APK_NAME="BoardBox-release.apk"
  BUILD_RELEASE_INPUT="true"
fi

gh_api() {
  local method="$1"
  local url="$2"
  shift 2
  curl -fsSL -X "${method}" \
    -H "Accept: application/vnd.github+json" \
    -H "Authorization: Bearer ${GITHUB_TOKEN}" \
    -H "X-GitHub-Api-Version: 2022-11-28" \
    "$@" \
    "${url}"
}

echo "مخزن: ${GITHUB_OWNER}/${GITHUB_REPO} | شاخه: ${BRANCH} | نوع خروجی: ${BUILD_TYPE}"

RUN_ID=""
DISPATCH_EPOCH=0

if [ "${TRIGGER_RUN}" -eq 1 ]; then
  DISPATCH_EPOCH=$(date -u +%s)
  echo "[1/4] در حال ارسال درخواست ساخت به GitHub Actions (${WORKFLOW_FILE})..."
  DISPATCH_PAYLOAD=$(jq -n --arg ref "${BRANCH}" --arg rel "${BUILD_RELEASE_INPUT}" \
    '{ref: $ref, inputs: {build_release: ($rel == "true")}}')

  gh_api POST "${API_BASE}/actions/workflows/${WORKFLOW_FILE}/dispatches" \
    -d "${DISPATCH_PAYLOAD}" >/dev/null

  echo "[2/4] در انتظار ثبت و شروع اجرای جدید..."
  for _ in $(seq 1 30); do
    sleep 4
    RUNS_JSON=$(gh_api GET "${API_BASE}/actions/workflows/${WORKFLOW_FILE}/runs?branch=${BRANCH}&event=workflow_dispatch&per_page=5")
    RUN_ID=$(echo "${RUNS_JSON}" | jq -r --argjson min_epoch "$((DISPATCH_EPOCH - 15))" '
      .workflow_runs[]
      | select((.created_at | fromdateiso8601) >= $min_epoch)
      | .id
    ' | head -n 1 || true)
    if [ -n "${RUN_ID}" ] && [ "${RUN_ID}" != "null" ]; then
      break
    fi
  done
else
  echo "[1/4] جست‌وجوی آخرین اجرای موفق workflow..."
  RUNS_JSON=$(gh_api GET "${API_BASE}/actions/workflows/${WORKFLOW_FILE}/runs?branch=${BRANCH}&status=completed&per_page=10")
  RUN_ID=$(echo "${RUNS_JSON}" | jq -r '.workflow_runs[] | select(.conclusion == "success") | .id' | head -n 1 || true)
fi

if [ -z "${RUN_ID}" ] || [ "${RUN_ID}" = "null" ]; then
  echo "خطا: شناسه اجرای GitHub Actions پیدا نشد. دسترسی توکن (Actions: Read & write) و نام شاخه را بررسی کنید."
  exit 1
fi

echo "شناسه اجرا: ${RUN_ID}"
echo "[3/4] پیگیری وضعیت ساخت روی سرورهای GitHub..."

while true; do
  RUN_INFO=$(gh_api GET "${API_BASE}/actions/runs/${RUN_ID}")
  STATUS=$(echo "${RUN_INFO}" | jq -r '.status')
  CONCLUSION=$(echo "${RUN_INFO}" | jq -r '.conclusion // empty')
  HTML_URL=$(echo "${RUN_INFO}" | jq -r '.html_url')

  echo "  وضعیت فعلی: ${STATUS} ${CONCLUSION:+($CONCLUSION)}"
  if [ "${STATUS}" = "completed" ]; then
    if [ "${CONCLUSION}" != "success" ]; then
      echo "خطا: ساخت با وضعیت '${CONCLUSION}' متوقف شد."
      echo "مشاهده لاگ کامل در GitHub:"
      echo "  ${HTML_URL}"
      exit 1
    fi
    break
  fi
  sleep 12
done

echo "[4/4] دریافت Artifact (${ARTIFACT_NAME}) و استخراج APK..."
ARTIFACTS_JSON=$(gh_api GET "${API_BASE}/actions/runs/${RUN_ID}/artifacts")
ARCHIVE_URL=$(echo "${ARTIFACTS_JSON}" | jq -r --arg name "${ARTIFACT_NAME}" '
  .artifacts[] | select(.name == $name and .expired == false) | .archive_download_url
' | head -n 1 || true)

if [ -z "${ARCHIVE_URL}" ] || [ "${ARCHIVE_URL}" = "null" ]; then
  echo "خطا: Artifact با نام '${ARTIFACT_NAME}' پیدا نشد."
  if [ "${BUILD_TYPE}" = "release" ]; then
    echo "نکته: برای ساخت Release، چهار Secret امضا باید در Settings -> Secrets -> Actions ثبت شده باشند."
  fi
  exit 1
fi

ZIP_FILE="${TMP_DIR}/artifact.zip"
curl -fsSL \
  -H "Authorization: Bearer ${GITHUB_TOKEN}" \
  -H "Accept: application/vnd.github+json" \
  -L "${ARCHIVE_URL}" \
  -o "${ZIP_FILE}"

if ! unzip -tq "${ZIP_FILE}" >/dev/null 2>&1; then
  echo "خطا: فایل فشرده Artifact سالم نیست."
  exit 1
fi

EXTRACT_DIR="${TMP_DIR}/extracted"
mkdir -p "${EXTRACT_DIR}"
unzip -q -o "${ZIP_FILE}" -d "${EXTRACT_DIR}"

FOUND_APK=$(find "${EXTRACT_DIR}" -type f -name "*.apk" | head -n 1 || true)
if [ -z "${FOUND_APK}" ] || [ ! -s "${FOUND_APK}" ]; then
  echo "خطا: فایل APK داخل Artifact پیدا نشد یا خالی است."
  exit 1
fi

MAGIC_BYTES=$(head -c 2 "${FOUND_APK}")
if [ "${MAGIC_BYTES}" != "PK" ]; then
  echo "خطا: فایل دانلودشده یک APK معتبر نیست."
  exit 1
fi

FINAL_PATH="${DOWNLOAD_DIR}/${OUTPUT_APK_NAME}"
TMP_APK="${FINAL_PATH}.tmp"
cp "${FOUND_APK}" "${TMP_APK}"
mv -f "${TMP_APK}" "${FINAL_PATH}"

SIZE_BYTES=$(wc -c < "${FINAL_PATH}" | tr -d ' ')
echo ""
echo "=================================================="
echo "  ساخت و دریافت APK با موفقیت کامل شد!"
echo "  فایل خروجی: ${FINAL_PATH}"
echo "  حجم: ${SIZE_BYTES} بایت"
echo "=================================================="
