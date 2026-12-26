# QUAZIX

לקוח צ'אט עצמאי ו**לא רשמי** לאנדרואיד, מבוסס על הקוד הפתוח של [Telegram for Android](https://github.com/DrKLO/Telegram).
QUAZIX אינה קשורה לטלגרם ואינה מאושרת על ידה.

**הורדה:** בעמוד Releases של המאגר, הקובץ `quazix.apk`.

## איך זה בנוי
המאגר מכיל רק את מה ש-QUAZIX מוסיפה ומשנה. בזמן הבנייה GitHub מוריד את קוד המקור הרשמי (ה-commit שרשום ב-`UPSTREAM`) ומחיל עליו את השינויים.

| מה | איפה |
|---|---|
| קבצים חדשים (קוד ותמונות) | `overlay/` |
| שינויים בקוד הרשמי | `tools/apply.py` |
| בדיקת ה-APK ופרסום | `tools/release.py` |
| ציור האייקונים והלוגו | `art/` |
| הבנייה | `.github/workflows/android.yml` |
| העלאה ל-GitHub ומעקב | `deploy/publish.sh` |
| גרסה ומה חדש | `VERSION`, `notes.txt` |

## בנייה עצמאית
ב-Secrets של המאגר: `APP_ID` ו-`APP_HASH` מ-https://my.telegram.org, `KEYSTORE_B64` ו-`KEYSTORE_PASSWORD` (PKCS12, שם המפתח `quazix`, הנושא `CN=QUAZIX`).
לא חובה: `GOOGLE_SERVICES_B64` להתראות של Google, ו-`MAPS_KEY` למפות.

## רישיון
GNU GPL v2 ומעלה, כמו הפרויקט המקורי. ראו `LICENSE`.
