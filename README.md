# Phone Projection after Wi-Fi Use

The projection hotspot whenever Wi-Fi is off: it comes back when Wi-Fi is turned off, and when the Wi-Fi settings,
which turn it off, are left. A restart with Wi-Fi on comes back with Wi-Fi on.

A [NEMESIS](https://github.com/xwtk/hmg_nemesis) package (`id=projection.wifi-recovery`) for the Gen5W head unit. Install it from the NEMESIS Package Store.

## Building

- Package zip: `python3 tools/make_nemesis_package.py <this folder> -o projection.wifi-recovery.zip` from the NEMESIS repository.
- LivePatch packs (`files/porter/`) are made with the NEMESIS porter (`porter/`, `tools/porter.sh`). The stock head-unit
  apps they are made from belong to the manufacturer and are not published (`native/porter/` stays out of git).
## History

Moved out of [hmg_nemesis](https://github.com/xwtk/hmg_nemesis) (`NEMESIS Source/packages/projection.wifi-recovery`) at commit `41ae0bc`, with its history. Older history
(before the `Sources/` to `NEMESIS Source/` move on 2026-11-15) is in that repository.

## License

AGPL-3.0: see `LICENSE`.
