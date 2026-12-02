# SystemUIGoogle

Source-built Google SystemUI on top of AOSP SystemUI (`SystemUI-core`).
It replaces the stock `system_ext` prebuilt and overrides AOSP `SystemUI`.

Tree path: `vendor/unbundled_google/packages/SystemUIGoogle`

## Modules

| Module | Type | Description |
|---|---|---|
| `SystemUIGoogle` | app | Phone SystemUI (`app/phone`) |
| `SystemUITitan` | app | Tablet SystemUI (`app/titan`), extends the phone component |
| `sysuig_monolith` | library | All `com.google.android.systemui` code and Google-added resources |
| `sysuig_phone`, `sysuig_titan` | library | Dagger root components and initializers per app |
| `bcsmartspace` | library | Smartspace cards and views (own R package) |
| `SystemUIClocks-*` | app | Lockscreen clocks: BigNum, Calligraphy, Growth, Inflate, Metro, NumOverlap, Weather |
| `SystemUIClocks-CoreLib` | library | Code and resources shared by the clocks |
| `columbus-lib` | library | Quick Tap AIDL |
| `googlebattery-lib` | library | Google battery HAL client |
| `reversecharging-lib` | library | Battery Share (wireless charger HAL) client |
| `*-proto-java`, `*-proto-lite-java` | library | Smartspace, Columbus, Elmyra, autorotate, CAPO and Pixel atoms protos |

## Layout

```
Android.bp              sysuig_monolith, SystemUIGoogle, SystemUITitan
AndroidManifest*.xml    manifest shared by both apps
app/phone/ app/titan/   per-app Dagger graph and manifest differences
src/ res/ res-product/  Google code and Google-added resources only
assets/                 TFLite models (back gesture, Quick Tap) and fonts
bcsmartspace/           smartspace UI
clocks/                 clock plugins
columbus/ googlebattery/ reversecharging/ proto/
overlay/no-rro/         overrides of AOSP SystemUI and WM Shell resources
```

## Product integration

Nothing here adds itself to a product. The platform source is expected to
do the wiring in its product makefiles:

```make
PRODUCT_PACKAGES += SystemUIGoogle    # or SystemUITitan on tablets
PRODUCT_PACKAGES += SystemUIClocks-BigNum SystemUIClocks-Calligraphy ...

PRODUCT_PACKAGE_OVERLAYS += vendor/unbundled_google/packages/SystemUIGoogle/overlay/no-rro
PRODUCT_ENFORCE_RRO_EXCLUDED_OVERLAYS += vendor/unbundled_google/packages/SystemUIGoogle/overlay/no-rro
```

- `overlay/no-rro` must stay a static overlay. It mirrors the AOSP paths of
  SystemUI's `res`, `res-keyguard`, `res-product` and the WM Shell `res`.
- The platform also provides the privapp permissions file, for example the
  device's stock `privapp-permissions-google-se.xml`. Besides AOSP's
  allowlist, SystemUIGoogle needs `ACCESS_CONTEXT_HUB`,
  `REGISTER_STATS_PULL_ATOM` and `SET_WALLPAPER_COMPONENT`. Without them,
  system_server throws at `onSystemReady` when privapp permissions are
  enforced.
- Some features still come from the stock product/vendor RROs and Pixel
  sysconfig features.
