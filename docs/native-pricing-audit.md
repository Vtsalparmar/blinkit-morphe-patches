# Native pricing request audit (Blinkit 18.44.0, 280180440)

Original APKM SHA-256: d433a0655859ad21a3cdd37d34ccfc6a52541c5b4a01733a3453b41897d83c04. Inspected base.apk classes.dex through classes5.dex, API annotations, route strings and referenced methods.

| Native entry | Static evidence | Decision |
| --- | --- | --- |
| v5/carts; v5/carts/{cart_id} | common/deeplink/g.b code units 1905–1941; POST creates, PATCH updates. cart/utils/a.c also builds POST/PATCH requests and wraps them in native actions. | Not verified non-mutating pricing. |
| v1/layout/cart; v1/layout/cart/{cart_id} | views/cwCart/a.a code units 51–75 selects POST/PATCH; initial call and shared-cart parameters. | Not verified non-mutating pricing. |
| /v1/layout/cart_preview_unmodified; /v1/layout/cart_preview_modified | cart_preview/h static initializer defines ApiParams; cart_preview/f.a reads assets/cart/preview_template.json; CartPreview repository C reads cache. Bundled template has no bill, fee, charge or payable keys. | Preview is not proven to return a server-calculated bill. |
| v5/carts/{cart_id}/validate | Native API interface cart/a.o has a native HTTP annotation (validation semantics not verified); validation is not a verified standalone quote. | Do not invoke in background. |
| v5/carts/{cart_id}/order_status | Native API interface cart/a.w; order status is not cart pricing. | Excluded. |

The actual numeric total getter is CartResponse.s() -> CartData.b() -> CartData.BillDetails.a(). A getter alone cannot obtain a new server quote. No independently verified read-only dedicated pricing route was identified in the inspected APK. A server-provided route may exist at runtime; this audit cannot establish server behavior.

## Discovery candidate

Based on device-tested v0.0.5 commit 06c9de93533243b1cc2ece55e91ef441a5de2c19, not the unsuccessful last-bill feature branch. Opt-in three-minute in-memory recording observes the native repository entry, raw Gson response callback and numeric CartResponse getter. Records only sanitized route shapes, method categories and fixed billing-field presence/counts. No raw payloads, query values, amounts, account/address identifiers, credentials, network requests, cart writes or payment operations. It is not a pricing implementation.

A successful observation is not proof of non-mutating behavior. Verify the actual request contract, response completeness, side effects, identity and cart freshness before making any new request. The limited page-repository hooks may miss other native network paths.

## Discovery v2

Device feedback on v1: PATCH /v1/layout/cart/:param, two repository entries, zero raw callbacks or native legacy bill responses, zero probe errors. The original repository o.y (20 registers) calls the common callback interface b.c twice at code units 267 and 423, passing raw JSON in v0 and ApiParams in v6 or v3. It calls b.u at unit 543 for an already parsed page. The original Compose callback g.c (10 registers) deserializes CwPageResponseV2 directly; legacy m.c handles v5/carts and uses a different transformer. Instrument the shared dispatch sites, preserving all stock calls and return values, rather than only observing the legacy callback. Record exact fixed bill-label matches as flags because widgetized checkout can provide formatted text rather than numeric billing fields. Parsed page observations count only; no payload is serialized. No new requests or final total implementation. These counters cannot establish a safe dedicated pricing contract or prove absence of billing data beyond the bounded traversal. Ask the tester for a shopping-only snapshot before opening checkout, then a second snapshot after checkout.

## Discovery v3

Two device screenshots of v2 show no recorded routes in the shopping-only snapshot and two PATCH /v1/layout/cart/:param repository entries with two parsed-page dispatches in the checkout snapshot. Both snapshots show 165 seconds remaining, so they may be separate recording windows. No raw callback or legacy CartResponse was recorded. V2 counted parsed pages without inspecting their model content; zero fields in that report cannot establish absence of billing data.

Verified original APK fields: CwPageResponseV2.response -> CwResponseV2.components -> CwComposeComponentModel.data; TextData.text; container items, sticky component lists. Legacy CwPageResponse.response -> CwResponse.snippets, WidgetModel.data/objects, BType118Data.billComponents and BillDetailItemData headers. V3 inspects only bounded UI-model fields and reports flags, supported root type, counts, truncation and scan errors. It does not traverse action payloads, inactive state maps or tracking data, retain text or amounts, or issue requests. Synthetic model fixtures exercise both branches. A currency-text count is not a total, and the observed PATCH route is not proof of a non-mutating pricing quote. No dedicated pricing endpoint has been established. Existing live subtotal and all map code remain unchanged.

## Discovery v4

V3 device feedback shows two legacy pages, 113 nodes, no currency text or bill labels, no scan errors or truncation. Original DEX confirms the legacy CwResponse.snippets list is wrapped by CwBaseSnippetModel, with a data field of UniversalRvData type; sticky models likewise contain a snippet field. V3 omitted this model's package and the singular snippet field. V4 includes both and counts reached wrappers and bill rows. It also observes the verified BillDetailItemVH.setData(BillDetailItemData) entry (public, 74 registers), reporting only known header labels and currency-shaped right-header presence. The actual typed checkout renderer uses the left and right TextData headers. No bill values, request payloads or personal identifiers are stored, and no new requests are sent. These observations can verify the bill representation but cannot prove that a dedicated safe pricing request exists. The candidate is intentionally diagnostic only; all working map and subtotal code remains unchanged.
