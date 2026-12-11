# CC-Aeroworks 1.6.0 component acceptance — 2026-11-29

The release build uses Java 21, Minecraft 1.21.1, NeoForge 21.1.251, Create 6.0.10-281, Aeroworks 1.5.0, Aeronautics/Simulated 1.3.2, Sable 2.0.6, CC:Tweaked 1.120.2, Kotlin for Forge 5.11.0 and the exact TeutonLib 1.6.4 release artifact (`6b7162d9bcc85bfd80304612086f6302f93a4d1f0c0fd80ec487142fa353f6ee`). All worlds were disposable test copies. No productive world was opened.

| Gate | Evidence | Result |
|---|---|---|
| Unit tests, build, matching sources | `build/final-cc-build-v2.log`, `build/test-results/test/` | 179 tests, 0 failures/errors/skips; binary and sources built together |
| Repository/dependency/telemetry/radar/display contracts | `build/static-verification-20261129.json`, `build/static-verification-additional-20261129.json` | 27 verifiers passed |
| Dedicated server, original Radar 5.1.1 | `build/cockpit-audit/modern-511-guard-final/result.json` | Real public endpoint registry, two native Data Links/radars, scan/filter/selection, full native monitor packet hydration/projection and physical-link cleanup passed |
| Real client, Flywheel indirect | `build/cockpit-audit/modern-511-client-flywheel-v3/result.json` | Four display variants, NBT reload, signed actual rotor RPM, polling freshness, native projected contact tap and native observer rendering passed |
| Real client, Flywheel off | `build/cockpit-audit/modern-511-client-fallback-v2/result.json` | Same tests; backend confirmed `flywheel:off`; native renderer success at observer x=5, no native renderer exception |
| Legacy Radar 0.4.9.4 dedicated server | `build/cockpit-audit/legacy-0494-native-final/result.json` | Legacy classifier and four display/RPM/persistence cases passed |
| Radar absent dedicated server | `build/cockpit-audit/no-radar-native-final/result.json` | Optional classes/mixins absent; normal display/RPM/persistence cases passed |
| Unsupported 5.0.3 dedicated server | `build/cockpit-audit/unsupported-503-native-final/result.json` | Unknown snapshot schema stays disabled; ordinary display/RPM/persistence cases passed |
| Unsupported 5.0.3 plus packaged Firepower port | `build/cockpit-audit/unsupported-503-with-port-final/result.json` | Startup and ordinary display/RPM/persistence passed; CC Radar adapter remains UNSUPPORTED |

The final modern contract requires `MonitorRadarSnapshot.sourceSublevelId()`. The original 5.0.3 has several otherwise matching public methods but lacks this 5.1.1 snapshot schema; it is therefore not admitted as a modern CC cockpit backend. The accepted renderer profiles preceded this additional schema guard; the 5.1.1 rendering implementation was unchanged by that guard.

The exact final binary and matching sources hashes are in `build/final-coordinated-artifacts.json`: binary `8961135daba86056189d2e3566fd680f3e4ec943863c0a045cb34aafbd610381`, sources `9bdd9079a32695570474924ec61634fef3f7ef9738caa42c74bb4adae1f64e85`.

The native radar screenshots in both accepted client profiles were inspected. `cockpit-radar-native.png` visibly shows the original green radar grid, sweep and contact on an unobstructed observer display. The physical native Data Link remains on the ingress desk. The two desks share a real explicit console assembly; the observer reads the ingress snapshot rather than creating another native link.

The upright numeric display fixes and Flywheel color fixes present at task start were preserved. After `setDisplayColor(..., 0xFF00FF)`, both renderer paths changed from 0 to 636 magenta pixels in the same capture area (`build/cockpit-audit/final-display-color-pixels.json`).

The native RPM fixture uses an actual Create Speedometer and Display Link, checks -128, 0 and 64 RPM against deliberately incorrect formatted text, then changes the real shaft to -42 RPM without another display-text packet. Polling still returns age 0 with the same source ID. Retargeting that link prevents resampling and allows the old measurement to age. Values come from Create's native kinetic state; no software transmission estimate or text parsing is used.

The real Heli flight and automatic-landing acceptance is deferred because the user's reference Heli is unavailable. These component results do not claim that flight/landing gate or the separate shared final-modpack lifecycle gate. No publication was performed.
