# Laundry Station for Android · 1.0.6

This fork of [xm2284/jsnu-laundry-radar](https://github.com/xm2284/jsnu-laundry-radar) defaults to Zaozhuang Vocational College of Science and Technology (Haile point 512, all floors) when no valid point is saved. Upgrades preserve existing selections. At campus 512 the dashboard reads all washer pages and initially shows all machines in numeric order with Building 2 first. Running machines are labeled and can be filtered without changing that order. Other filters remain available. Choose a laundry room by optional approximate location, manually entered coordinates or a Haile position ID. The generic Haile shortcut and per-card favorite star have been removed. Existing favorites and their filter are preserved locally. No AGC or Umeng integration. Unofficial, read-only; use Haile for transactions.

**Only idle machines with a matching local configuration offer a wash action.** A machine available for the next reservation can still be running. Active machines keep alarms and tracking; busy, faulty, unknown and cached-only states do not offer a wash action. Tap the arrow next to a machine name for read-only details. No locally configured ID means that the device-specific handoff is unavailable, not that the machine is offline.

See [the build and setup notes](README.md#build). Package app.laundry.station, Android 8.0+, SDK 36, JDK 21. MIT license retained in LICENSE and app/src/main/assets/LICENSE. The signing key is not included.

Public builds do not include device UUIDs, machine QR codes, photos, or signing keys. The optional Alipay handoff is disabled until locally configured with verified machine identifiers. See the Chinese README for setup. The app does not create orders or collect payments.
