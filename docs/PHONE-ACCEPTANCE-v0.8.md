# manutSosi V2 v0.8 — Real Phone Acceptance

Build gate first: GitHub Actions must be green and publish both `manutSosi-V2-debug-apk` and `manutSosi-V2-room-schema-v1`.

On the Android phone:

1. Install/upgrade the v0.8 debug APK without clearing app data from v0.7 HF1.
2. Open SYSTEM. Confirm `Persistence = ROOM SQLITE WIRED`, `Database = ROOM SQLITE OK`, `Schema = v1`.
3. Run `RUN PUBLIC TRANSPORT SMOKE`. Expect transport PASS and `Evidence save = ROOM SAVED`.
4. Run `RUN PERSISTENCE RECOVERY SMOKE` once. Expect `Recovery = ACTIVE`, `Unresolved gaps = 0`, and nonzero BTC 15m/1h candle rows.
5. Run the recovery smoke a second time. Expect ACTIVE/gaps=0 again; row counts should not duplicate explosively because candle PKs are idempotent.
6. Fully close the app and reopen it. SYSTEM must restore stored smoke/recovery/candle counts. Stored smoke must be labeled `STORED / NOT CURRENT`, never current health.
7. Transport smoke should still run successfully after restart.
8. Verify no API-key/login/order/Futures/leverage surface exists.

Fail the v0.8 gate on any database crash, destructive reset, stored PASS shown as current health, unresolved gap with ACTIVE state, or unbounded/duplicating candle growth.


## HF2 main-thread Room regression
- Tap `RUN PERSISTENCE RECOVERY SMOKE`: app process must remain alive through completion.
- Synchronous Room snapshot/DAO reads must execute on the recovery executor, never inside `main.post`.
- Healthy Binance path should finish `ACTIVE` with unresolved gaps `0`.
- After force-close/reopen, stored smoke remains historical `STORED / NOT CURRENT`.
