# Phone Projection after Wi-Fi Use

The projection hotspot whenever Wi-Fi is off: it comes back when Wi-Fi is turned off, and when the Wi-Fi settings,
which turn it off, are left. After a restart Wi-Fi is off. An Android Auto phone that is ready before the hotspot is up
connects once it is.

A [NEMESIS](https://github.com/xwtk/hmg_nemesis) package (`id=projection.wifi-recovery`) for the Gen5W head unit. Install it from the NEMESIS Package Store.

## Building

- Package zip: `python3 tools/make_nemesis_package.py <this folder> -o projection.wifi-recovery.zip` from the NEMESIS repository.
- LivePatch packs (`files/porter/`) are made with the NEMESIS porter (`porter/`, `tools/porter.sh`). The stock head-unit
  apps they are made from belong to the manufacturer and are not published (`native/porter/` stays out of git).
- After a change to `native/NemWifiAp.java`: `native/build.py` puts it into the delta (needs a JDK, d8 and baksmali), and
  `native/tests/wifi_ap_test.sh` tests it against fake Wi-Fi services (host only, needs a JDK).

## History

Moved out of [hmg_nemesis](https://github.com/xwtk/hmg_nemesis) (`NEMESIS Source/packages/projection.wifi-recovery`) at commit `41ae0bc`, with its history. Older history
(before the `Sources/` to `NEMESIS Source/` move on 2026-11-15) is in that repository.

## License

AGPL-3.0: see `LICENSE`.
