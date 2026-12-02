# SystemUIGoogle

Source-built Google SystemUI on top of AOSP SystemUI (`SystemUI-core`).
It overrides AOSP `SystemUI`.

Tree path: `vendor/unbundled_google/packages/SystemUIGoogle`

## Modules

| Module | Type | Description |
|---|---|---|
| `SystemUIGoogle` | app | Phone SystemUI (`app/phone`) |
| `SystemUITitan` | app | Tablet SystemUI (`app/titan`), extends the phone component |
| `sysuig_monolith` | library | All `com.google.android.systemui` code and Google-added resources |
| `sysuig_phone`, `sysuig_titan` | library | Dagger root components and initializers per app |
| `bcsmartspace` | library | Smartspace cards, views and data providers (own R package) |
| `SystemUIClocks-*` | app | Lockscreen clocks: BigNum, Calligraphy, Growth, Inflate, Metro, NumOverlap, Weather |
| `SystemUIClocks-CoreLib` | library | Code and resources shared by the clocks |
| `columbus-lib` | library | Quick Tap AIDL |
| `googlebattery-lib` | library | Google battery HAL client |
| `reversecharging-lib` | library | Battery Share (wireless charger HAL) client |
| `*-proto-java`, `*-proto-lite-java` | library | Smartspace, Columbus, Elmyra, autorotate, CAPO and Pixel atoms protos |

## Layout

```
SystemUIGoogle/
├── Android.bp               SystemUIGoogle, SystemUITitan, sysuig_monolith
├── AndroidManifest.xml      manifest shared by both apps
├── AndroidManifest-res.xml  sysuig_monolith manifest
├── app/
│   ├── phone/               phone Dagger graph and manifest
│   └── titan/               tablet Dagger graph, manifest and resources
├── src/                     Google code
├── res/, res-product/       Google-added resources only
├── assets/                  TFLite models (back gesture, Quick Tap) and fonts
│
├── bcsmartspace/            smartspace cards, views and data providers
├── clocks/                  lockscreen clocks, one directory each
│   └── common/              code and resources shared by the clocks
├── columbus/                Quick Tap AIDL
├── googlebattery/           Google battery HAL client
├── reversecharging/         Battery Share HAL client
├── proto/                   smartspace, Columbus, Elmyra, autorotate, CAPO and Pixel atoms protos
│
└── overlay/no-rro/          overrides of AOSP SystemUI and WM Shell resources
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
- The platform also provides the privapp permissions file. On top of AOSP's
  allowlist, it must grant `ACCESS_CONTEXT_HUB`, `REGISTER_STATS_PULL_ATOM`
  and `SET_WALLPAPER_COMPONENT`.
- Some features still come from the stock product/vendor RROs and Pixel
  sysconfig features.
