# Patches

> Generated from `patches-list.json` — **v0.0.1** (`main`) · **11 patches** across **1 app** · back to [README](README.md)

---

## Blinkit (com.grofers.customerapp)

**Supported versions:** `experimental 18.44.0`

| Patch | Details |
|---|---|
| **AppsFlyer advertising identifier opt-out** | Request AppsFlyer's advertising identifier opt-out on initialization. Experimental; does not block all tracking. |
| **Complete themed app icon support** | Add Blinkit's existing monochrome logo to the two HFS adaptive icons lacking it. The other four icons already have monochrome layers. Requires launcher support. |
| **Custom app icon** | Choose a stock seasonal icon or custom colors for the standard adaptive icon. Apply the same choice to all launcher aliases; no arbitrary image import in this version.<br><sub>Options: Icon style, Custom background (hex), Custom logo color (hex)</sub> |
| **Default to system appearance** | Use System Default on fresh installs by changing only the missing is_follow_system preference fallback. Explicit Light or Dark selections are preserved. |
| **Disable optional update reminders** | Skip the Play Store update prompt only when Blinkit's own update type is OPTIONAL. Mandatory, rollback and already downloaded updates unchanged. |
| **Hide app-rating dialog** | Skip the verified app-rating dialog branch in the quick-delivery dialog dispatcher. Other alerts are unchanged. |
| **In-app patch settings** | Native Profile Patches Settings with light/dark appearance, existing refresh/haptic controls, and four adaptive custom launcher icons. |
| **Order history inside Order Again** | Use the original authenticated order history fragment inside Blinkit's existing bottom-tab container, without launching an activity. Preserve tab selection, navigation and native order actions. |
| **Prefer 120 Hz refresh rate** | Request a supported 120 Hz display mode at current resolution on activity resume, or the highest supported mode below 120 Hz. System policies may override it. No animation changes. |
| **Reduce app haptic feedback** | Skip one verified Blinkit vibration helper. Other vibration paths and system notifications are unchanged. |
| **Reduce nonessential analytics** | Filter only af_ad_view, af_ad_click, af_content_view, af_list_view and af_search at two verified Blinkit AppsFlyer wrappers. Other events and callbacks remain unchanged. |

---
