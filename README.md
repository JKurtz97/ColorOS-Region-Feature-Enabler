# ColorOS Region Feature Enabler

**Author:** JKurtz

Enable region-exclusive features from China/India on unsupported region firmwares—currently **iPhone calls & notifications sync** and **ColorOS 17 lock screen widgets**.

## What's Included

- **`module/`** — KernelSU / Magisk module (`ColorOS Region Feature Enabler`):
  - Re-enables iPhone Communication Sharing (`hfp_comm_shared_support` / `near_comm_shared_support`)
  - Routes SmartCard endpoints for lock screen widgets without breaking NA carrier configs
  - Populates `UMS` `CloudCardConfig` with the stock lock screen widgets + Weather (1x1 & 2x1) on boot
  - Bundles the companion LSPosed/Vector hook APK
- **`xposed/`** — Companion LSPosed/Vector module (`COS Lock screen Widgets` / `com.custom.cos17widgets`):
  - Enables lock screen widgets on unsupported region firmwares
  - Unlocks 2-row big-clock lock screen widget containers

## Requirements

- Rooted OnePlus / Oppo device on OxygenOS / ColorOS 17
- KernelSU / KernelSU Next (or Magisk)
- LSPosed / Vector (for `COS Lock screen Widgets`)
- Termux with `python3` installed (used by `service.sh` for SQLite sync)

## Installation

1. Download `ColorOS_Region_Feature_Enabler.zip` from the [Releases](../../releases) page.
2. Flash the ZIP in KernelSU / Magisk and reboot.
3. Open **LSPosed / Vector Manager → Modules**, enable **COS Lock screen Widgets**, and confirm its recommended scope is checked.
4. Reboot once more, then open **Settings → Home screen, Lock screen & style → Lock screen → Add widget**.
