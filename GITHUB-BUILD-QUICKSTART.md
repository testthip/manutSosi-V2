# GitHub APK Build — Quick Start

This project already contains `.github/workflows/android-build.yml`.

1. Create an empty GitHub repository (Private is fine). Do **not** add a README/license/gitignore when creating it.
2. Extract this project ZIP on the computer.
3. Upload the **contents inside** the extracted `manutSosi-V2-Native-Android-Transport-v0.6` folder to the repository root. Make sure `.github/workflows/android-build.yml` is included.
4. Commit to `main`.
5. Open the repository's **Actions** tab and open **V2 Design Gate + Android APK**.
6. Wait for `build-debug-apk` to finish. All source gates, Kotlin tests, and `:app:assembleDebug` must be green.
7. Download the workflow artifact named **manutSosi-V2-debug-apk** and install `app-debug.apk` on the Android phone.
8. In the app, open **SYSTEM** and tap **RUN PUBLIC TRANSPORT SMOKE**.

Phone PASS evidence for Step 4:
- Binance REST = PASS
- WebSocket = PASS / receives a kline
- Trading Spot USDT count > 0
- closed 15m history > 0
- closed 1h history > 0
- no authenticated/trading surface exists

Do not call v0.6 FINAL/FROZEN until both GitHub Actions and the real-phone smoke pass.
