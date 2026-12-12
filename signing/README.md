# امضای نسخهٔ release

> برای انتشار در مایکت و کافه‌بازار اول **[راهنمای انتشار](../docs/STORE.md)** را بخوان؛
> کلید خصوصی با `./tools/make-store-key.sh` ساخته می‌شود.

نسخهٔ `release` با کلید `signing/rakhsh-release.p12` امضا می‌شود تا هر بیلد خودکار گیت‌هاب قابل نصب روی نسخهٔ قبلی باشد (اندروید اجازهٔ آپدیت با امضای متفاوت نمی‌دهد).

## نکتهٔ امنیتی — مهم

این کلید و گذرواژه‌اش **داخل مخزن عمومی** هستند، چون بیلد خودکار گیت‌هاب بدون دسترسی به Secrets به آن نیاز دارد. نتیجه‌اش این است:

- هر کسی می‌تواند یک APK هم‌نام امضا کند. برای نصب مستقیم (sideload) این ریسک را بپذیر یا کلید را عوض کن.
- **قبل از انتشار در گوگل‌پلی / کافه‌بازار / مایکت، کلید خودت را بساز** و از آن استفاده کن.

## عوض کردن کلید

۱. کلید تازه بساز (با `keytool` روی سیستمی که JDK دارد، یا با openssl):

```bash
openssl req -x509 -newkey rsa:2048 -sha256 -nodes -days 10950 \
  -keyout key.pem -out cert.pem \
  -subj "/C=IR/O=Rakhsh/CN=Rakhsh Download Manager"
openssl pkcs12 -export -in cert.pem -inkey key.pem \
  -name rakhsh -out signing/rakhsh-release.p12
```

۲. `keystore.properties` را با گذرواژهٔ تازه به‌روز کن.

۳. در گیت‌هاب → Settings → Secrets، این‌ها را بگذار تا مقدار مخزن نادیده گرفته شود:

| Secret | مقدار |
|---|---|
| `RAKHSH_STORE_PASSWORD` | گذرواژهٔ keystore |
| `RAKHSH_KEY_PASSWORD` | گذرواژهٔ کلید |
| `RAKHSH_KEY_ALIAS` | `rakhsh` |

متغیرهای محیطی بر `keystore.properties` اولویت دارند، پس می‌توانی بدون تغییر مخزن کلید را بچرخانی.
