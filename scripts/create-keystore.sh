#!/usr/bin/env bash
set -euo pipefail
umask 077

KEYSTORE="nexo.keystore"
ALIAS="nexo"

echo "سيتم إنشاء مفتاح توقيع واحد لنسختي NexoWeb Lite و NexoWeb Pro..."
keytool -genkeypair -v -keystore "$KEYSTORE" -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10000

base64 -w 0 "$KEYSTORE" > signing.base64
chmod 600 "$KEYSTORE" signing.base64
echo "تم بنجاح!"
echo "1) ارفع محتوى signing.base64 إلى GitHub Secret باسم SIGNING_KEYSTORE_BASE64"
echo "2) احتفظ بملف $KEYSTORE وكلمة مروره في مكان آمن خارج المستودع."
