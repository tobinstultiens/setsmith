# Accessibility labels on Track and Records (issue 147)

The two icons that changed, cropped from the top bar on the `setsmith_current` emulator (Android 17, API 37), light and dark.

| Where | Light | Dark |
|---|---|---|
| Training screen: the last button is a calculator named "Calculators" (its menu holds only the calculators), no longer three dots | ![](training-top-bar-light.png) | ![](training-top-bar-dark.png) |
| Records: the date-range button is the date-range icon (a page with a row of three days), no longer the calendar icon of the navigation, still named "Date range: all time" | ![](records-top-bar-light.png) | ![](records-top-bar-dark.png) |

The rest of the issue changes no pixel; it changes what the semantics tree says (checked in a uiautomator dump of the Track tab and the Records screen, see the pull request).
