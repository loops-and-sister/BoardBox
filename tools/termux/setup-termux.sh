#!/usr/bin/env bash
set -euo pipefail

CONFIG_DIR="${HOME}/.config/boardbox"
CONFIG_FILE="${CONFIG_DIR}/config"
TOKEN_FILE="${CONFIG_DIR}/token"
DOWNLOAD_DIR="${HOME}/storage/downloads/BoardBox"

echo "=================================================="
echo "  BoardBox | راه‌اندازی محیط Termux برای ساخت APK  "
echo "=================================================="
echo ""

echo "[1/5] به‌روزرسانی بسته‌های Termux و نصب ابزارهای مورد نیاز (curl, jq, unzip, git)..."
pkg update -y
pkg upgrade -y
pkg install -y curl jq unzip git

echo ""
echo "[2/5] تنظیم دسترسی به حافظه اشتراکی اندروید (Download)..."
if [ ! -d "${HOME}/storage/downloads" ]; then
  termux-setup-storage || true
  sleep 2
fi
mkdir -p "${DOWNLOAD_DIR}"

echo ""
echo "[3/5] آماده‌سازی پوشه امن پیکربندی در ${CONFIG_DIR}..."
mkdir -p "${CONFIG_DIR}"
chmod 700 "${CONFIG_DIR}"

echo ""
echo "[4/5] تنظیم مشخصات مخزن GitHub:"
DEFAULT_OWNER=""
DEFAULT_REPO="BoardBox"
DEFAULT_BRANCH="main"
DEFAULT_WORKFLOW="android-apk.yml"

if [ -f "${CONFIG_FILE}" ]; then
  # shellcheck disable=SC1090
  source "${CONFIG_FILE}" || true
  DEFAULT_OWNER="${GITHUB_OWNER:-}"
  DEFAULT_REPO="${GITHUB_REPO:-BoardBox}"
  DEFAULT_BRANCH="${DEFAULT_BRANCH:-main}"
  DEFAULT_WORKFLOW="${WORKFLOW_FILE:-android-apk.yml}"
fi

read -r -p "نام کاربری یا سازمان GitHub (GITHUB_OWNER) [${DEFAULT_OWNER}]: " INPUT_OWNER
GITHUB_OWNER="${INPUT_OWNER:-$DEFAULT_OWNER}"
if [ -z "${GITHUB_OWNER}" ]; then
  echo "خطا: نام کاربری GitHub نمی‌تواند خالی باشد."
  exit 1
fi

read -r -p "نام مخزن GitHub (GITHUB_REPO) [${DEFAULT_REPO}]: " INPUT_REPO
GITHUB_REPO="${INPUT_REPO:-$DEFAULT_REPO}"

read -r -p "نام شاخه پیش‌فرض (DEFAULT_BRANCH) [${DEFAULT_BRANCH}]: " INPUT_BRANCH
DEFAULT_BRANCH="${INPUT_BRANCH:-$DEFAULT_BRANCH}"

cat > "${CONFIG_FILE}" <<EOF
GITHUB_OWNER=${GITHUB_OWNER}
GITHUB_REPO=${GITHUB_REPO}
WORKFLOW_FILE=${DEFAULT_WORKFLOW}
DEFAULT_BRANCH=${DEFAULT_BRANCH}
EOF
chmod 600 "${CONFIG_FILE}"

echo ""
echo "[5/5] تنظیم توکن GitHub (Fine-grained PAT):"
echo "توکن فقط در مسیر خصوصی ${TOKEN_FILE} با مجوز 600 ذخیره می‌شود و هرگز چاپ یا لاگ نمی‌شود."
read -r -s -p "توکن GitHub را وارد کنید (یا برای حفظ توکن قبلی Enter بزنید): " INPUT_TOKEN
echo ""
if [ -n "${INPUT_TOKEN}" ]; then
  printf '%s' "${INPUT_TOKEN}" > "${TOKEN_FILE}"
  chmod 600 "${TOKEN_FILE}"
  unset INPUT_TOKEN
  echo "توکن با موفقیت ذخیره شد."
elif [ -f "${TOKEN_FILE}" ]; then
  chmod 600 "${TOKEN_FILE}"
  echo "توکن قبلی حفظ شد."
else
  echo "هشدار: هنوز توکن ذخیره نشده است. قبل از اجرای اسکریپت ساخت، توکن را در ${TOKEN_FILE} ذخیره کنید."
fi

echo ""
echo "راه‌اندازی با موفقیت انجام شد!"
echo "مسیر ذخیره فایل APK خروجی:"
echo "  ${DOWNLOAD_DIR}"
echo ""
echo "برای ساخت Debug APK دستور زیر را اجرا کنید:"
echo "  bash tools/termux/boardbox-build.sh --type debug"
echo "برای ساخت Release APK امضاشده:"
echo "  bash tools/termux/boardbox-build.sh --type release"
