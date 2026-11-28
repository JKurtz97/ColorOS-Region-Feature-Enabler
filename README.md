# ColorOS Region Feature Enabler

**Author:** JKurtz

Enable region-exclusive features from China/India on unsupported region firmwares—currently **iPhone calls & notifications sync** and **ColorOS 17 lock screen widgets**.

## What's Included

- **`module/`** — KernelSU / Magisk module (`ColorOS Region Feature Enabler`):
  - Re-enables iPhone Communication Sharing (`hfp_comm_shared_support` / `near_comm_shared_support`)
  - Unhides ColorOS Phone/Contacts, InCallUI, BlackListApp, Nearby Communication Sharing, and Instant Platform
  - Routes NA/US SmartCard host URLs (`smartcard-apps-us.allawnos.com` -> `smartcard-apps-in.allawnos.com`) without altering NA carrier configs (targets NA/US-host OxygenOS 17 firmwares; non-US hosts are left untouched and logged)
  - Auto-installs the companion LSPosed/Vector hook APK (`COS Lock screen Widgets`) and cleans up on module removal via `uninstall.sh`
- **`xposed/`** — Companion LSPosed/Vector module (`COS Lock screen Widgets` / `com.custom.cos17widgets`):
  - Enables lock screen widgets on unsupported region firmwares
  - Unlocks 2-row big-clock lock screen widget containers
  - Seeds `UMS` `CloudCardConfig` (stock lock screen widgets + Weather 1x1 & 2x1 with dynamic icon/RPK version lookup) directly inside `com.oplus.pantanal.ums`—no Termux or root Python scripts required

## Requirements

- Rooted OnePlus / Oppo device on OxygenOS 17 (NA/US-host firmware for SmartCard host swap)
- KernelSU / KernelSU Next (or Magisk)
- LSPosed / Vector (for `COS Lock screen Widgets`)

## Installation

1. Download `ColorOS_Region_Feature_Enabler.zip` from the [Releases](../../releases) page.
2. Flash the ZIP in KernelSU / Magisk and reboot.
3. Open **LSPosed / Vector Manager → Modules**, enable **COS Lock screen Widgets**, and verify its scope includes System UI, Wallpapers, UMS, and Instant Platform/Card.
4. Reboot once more, then open **Settings → Home screen, Lock screen & style → Lock screen → Add widget**.

> **Root hiding note:** Magisk's DenyList unmounts bind mounts sourced from `/data/adb/modules`, and KernelSU's per-app unmount maintains its own path list. Verify your hiding setup covers the `/my_region` and `/my_stock` bind mounts if any sensitive apps detect modified XML files.

## Building `COS Lock screen Widgets` From Source

The `xposed/` directory includes minimal compile-time stubs so no external Android SDK JARs are required for `javac`:

```sh
cd xposed
KEYSTORE=/path/to/your.jks KEYSTORE_PASS=yourpass ./build.sh
```
