# راهنمای ساخت Keystore و امضای Release APK (BoardBox)

**هشدار امنیتی:** فایل کلید انتشار (`.jks` / `.keystore`) و رمزهای آن را **هرگز** داخل Repository آپلود نکنید. کلید را یک‌بار بسازید و در جای امن نگهداری کنید تا تمام آپدیت‌های بعدی برنامه با همین کلید امضا شوند.

---

## ۱. ساخت Keystore روی سیستم‌های مختلف

### الف) اندروید (با برنامه Termux)
```bash
pkg update && pkg install openjdk-17 -y
keytool -genkeypair -v \
  -keystore boardbox-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
base64 -w 0 boardbox-release.jks > keystore_base64.txt
```

### ب) Linux و macOS
```bash
keytool -genkeypair -v \
  -keystore boardbox-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
# Linux:
base64 -w 0 boardbox-release.jks > keystore_base64.txt
# macOS:
base64 -i boardbox-release.jks -o keystore_base64.txt
```

### ج) Windows (PowerShell)
```powershell
keytool -genkeypair -v `
  -keystore boardbox-release.jks `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -alias upload
[Convert]::ToBase64String([IO.File]::ReadAllBytes("boardbox-release.jks")) | Out-File -Encoding ascii keystore_base64.txt
```

---

## ۲. ثبت GitHub Secrets (از مرورگر گوشی یا کامپیوتر)

در صفحه Repository خود در GitHub به مسیر زیر بروید:
`Settings` → `Secrets and variables` → `Actions` → `New repository secret`

چهار Secret زیر را دقیقاً با همین نام‌ها بسازید:

| نام Secret | مقدار |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | کل متن تک‌خطی فایل `keystore_base64.txt` |
| `ANDROID_KEYSTORE_PASSWORD` | رمز Keystore که هنگام ساخت وارد کردید |
| `ANDROID_KEY_ALIAS` | نام Alias (پیشنهاد: `upload`) |
| `ANDROID_KEY_PASSWORD` | رمز Key Alias که وارد کردید |

---

## ۳. دریافت Release APK امضاشده

1. در GitHub یک Release/Tag جدید با نام `v1.0.0` بسازید (یا در تب **Actions** روی **Android APK CI/CD** کلیک کرده و `Run workflow` را با تیک `Build signed Release APK` اجرا کنید).
2. پس از اتمام موفق Workflow، امضای فایل با `apksigner verify` بررسی می‌شود و فایل `BoardBox-release-apk` در بخش Artifacts و همچنین صفحه Release آماده دانلود است.
