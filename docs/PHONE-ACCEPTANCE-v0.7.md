# manutSosi V2 v0.7 — Phone Acceptance Checklist

Run on the real Android phone after GitHub Actions is green.

- [ ] App launches with the supplied manutSosi artwork as the launcher icon.
- [ ] App opens in dark monochrome theme; status/navigation surfaces are dark.
- [ ] DISCOVER is readable without horizontal clipping.
- [ ] CHART shows normal market colors: green bullish candles, red bearish candles, colored volume, dark background.
- [ ] CHART clearly says `PRESENTATION FIXTURE · NOT A SIGNAL`.
- [ ] PORT shows `NOT PORTED` / `—` instead of fabricated account values.
- [ ] ALERTS shows `NOT WIRED` and emits no mock READY notification.
- [ ] SYSTEM retains `RUN PUBLIC TRANSPORT SMOKE`.
- [ ] SYSTEM smoke returns REST OK + LIVE KLINE OK + closed 15m/1h history > 0.
- [ ] Bottom tabs DISCOVER / CHART / PORT / ALERTS / SYSTEM are all reachable.
- [ ] No crash, ANR, or obvious text overflow in portrait use.

If any item fails, v0.7 remains a candidate and must branch to a fix RC/HF rather than modifying a passed artifact in place.
