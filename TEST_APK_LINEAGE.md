# Kâtip Test APK permanent identity
- Package: `com.fatihkooc.katip.test`, launcher Kâtip Test.
- Pinned certificate SHA-256: `1ef905cef4dad1afa1d97d5e6ca7e1e981246d97265def84e9700275e1527e59`.
- Independently generated private PKCS#12 key and high-entropy recovery password are backed up privately in the owner's authorized storage; do not commit signing material or print secrets. CI produces unsigned candidates only. Sign locally with the same key, verify certificate and exact package/version before publication.
- Test updates use `katip-test-v<versionCode>` prereleases and asset `Katip-Test.apk`, not normal or Play releases.
- Maintain strictly increasing versionCode; restore the same pinned signing identity for all subsequent Test APKs.
- Existing normal `com.fatihkooc.katip` app/data and releases unchanged. Old key cannot be used for this Test identity. The Test package is a distinct first install and does not automatically migrate existing local data.
