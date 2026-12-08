# Blinkit Community Patches

Unofficial personal-use Morphe patch development. Not affiliated with Blinkit or Morphe. Experimental; Alpha 1 device smoke checks reported passing. Alpha 2: all eight user-reported checks passed. Alpha 3.1 launcher hotfix passed 18 reported checks; five calculator functions unverified. Alpha 4 removes the manual launcher and adds experimental automatic product-card labels.

Target: Blinkit 18.44.0, version code 280180440, arm64-v8a APKM. Patcher 2.8.2. Exact base SHA-256: 8c070708f910947b3ee8a08cf9d8ee623206ad672257aeba1fb6e259a924730d. Bundle SHA-256: d433a0655859ad21a3cdd37d34ccfc6a52541c5b4a01733a3453b41897d83c04. Splits: base, arm64-v8a, xxhdpi.

## Status

- Experimental source: AppsFlyer advertising identifier opt-out; reduce AppsFlyer event reporting (three-argument logEvent only). Both off by default; Alpha 2 applied both successfully, efficacy still unverified. Exact DEX descriptors and register counts observed in target APK. SDK initialization behavior and effectiveness unverified.
- Standalone Kotlin shopping logic: unit price, discount, best value sorting, price change, budget checks. Not integrated into Blinkit UI.
- Build: use existing Morphe Gradle wrapper, ./gradlew :patches:buildAndroid --no-daemon. GitHub Packages may require authorized credentials.
- Standalone tests: kotlinc core/ShoppingMath.kt tests/ShoppingMathTest.kt -include-runtime -d /tmp/shopping-test.jar && java -jar /tmp/shopping-test.jar

## Planned scope

| Feature | State |
|---|---|
| Unit price calculator | Alpha 4 automatic quantity-label candidate |
| Real discount calculator | Alpha 4 automatic quantity-label candidate |
| Best value sort | Planned; manual launcher removed |
| Price drop indicator | Planned |
| Budget limit | Planned |
| Smart cart analysis | Planned |
| Local price history | Planned |
| AppsFlyer tracking reduction | Partial candidate |
| Advertising ID opt-out | Partial candidate |
| Disable local search history | Planned |
| Clear local search history | Planned |
| Disable app rating pop-up | Alpha 2 candidate |
| Disable optional update reminders | Planned |
| Disable video autoplay | Deferred to preserve original visual experience |
| Reduce decorative animations | Removed from roadmap at tester request |
| Disable decorative Lottie animations | Removed in Alpha 3; retain stock animations |
| AMOLED theme | Planned |
| Custom accent colors | Planned |
| Custom icon and name | Partial Alpha 2 candidate: fixed launcher name |
| Custom splash screen | Planned |
| Disable haptic feedback | Partial Alpha 2 candidate: one helper |
| Promotional banners | Planned |
| Sponsored product filtering | Planned |
| Nonessential analytics | Planned |
| Hide out-of-stock products | Planned |
| Patch settings menu | Planned |

## Test gates
Build bundle, test each patch individually using original split APKs; smoke test launch, search, cart, checkout and order tracking before any production-account use. Do not bypass signature, integrity, authentication or payment checks. Preserve real prices, fees and order status. Do not commit original APK, personal data or credentials. No purchase is required for initial smoke tests. Release only after device testing.

See [device test record](docs/device-tests.md) for scope and limitations.

Alpha 3 adds a separate Smart Shopping launcher entry; all calculations use manually entered values. No product card or cart data is modified. Automatic in-app integration, price history, and other requested features are pending. The new entry and extension are untested on device.

Alpha 4: automatic UI-only labels on four verified Compose card mappers, strict plain quantity/price formats only. Not all cards covered; may clip in original layouts. The original label and price model remain untouched; no manual launcher. Automatic pack ranking, budget, price history, and other requested patches are still pending.
