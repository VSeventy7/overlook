# Aurora Cinema design system

Use [Apple TV Home](https://support.apple.com/guide/tv/customize-the-home-screen-atvbad14dc6a/tvos) as the visual reference for artwork-led hierarchy and [Android TV layouts](https://developer.android.com/design/ui/tv/guides/styles/layouts) and [focus](https://developer.android.com/design/ui/tv/guides/styles/focus-system) for remote behavior. [Projectivy](https://play.google.com/store/apps/details?id=com.spocky.projengmenu) is the reference for configurable density. [Arctic: Zephyr – Reloaded](https://kodi.tv/addons/omega/skin.arctic.zephyr.mod/) is a reference for understated panels, rather than a template for launcher navigation.

### Foundations

- **Canvas:** `#111721` at the darkest point, with restrained teal `#243D43` and slate `#282A3B` toward the lower edge. Artwork supplies the saturated color. No photo or enclosing grid panel.
- **Surfaces:** Base panel `#181E27`, raised control `#232C38`, divider `#33404D`. Text `#F2F5F7`, supporting text `#AAB7C5`, focus `#B1F4DF`, saved selection `#294741`, destructive `#FFB5A9`. Use mint for focus and clearly labeled confirmation, never as decoration.
- **Type:** Inter, with a light clock, 26sp semibold panel titles, 15–16sp control labels and 14–16sp supporting copy. Prefer sentence case. Keep icon-only controls labeled for assistive technology.
- **Geometry:** Use a 4dp spacing scale, 5% screen-safe margins, 16dp panel corners, 8dp control corners and consistent 16:9 app artwork. Size focusable controls to at least 44dp high.
- **Motion:** Use immediate focus borders and Android's standard dialog transition. No moving background.

### Surfaces and interaction

| Surface | Visual and interaction rules |
| --- | --- |
| Home | Clock and a thin icon toolbar above the artwork. Default to two rows of six; preserve saved density and order. Scroll the grid only. Never add visible app captions or promo content. |
| Toolbar | One outline icon family. Use a clear focus ring and a short label on focus for unfamiliar actions. Remote Up reaches the toolbar, Down returns to the corresponding grid column. |
| Grid settings | A right-side panel keeps part of the live grid in view. Two direct choice groups, with no nested menus. Update on OK, keep focus on the chosen value, and save immediately. Done and Back both close. |
| Add apps | A right-side panel with a scrollable icon-and-name list and an explicit add affordance per item. Skip already-added apps. After adding, show feedback and focus the added tile on Home. |
| Versions | One list with version names, brief descriptors, and a marker for Grid as current Home. Explicitly say that opening a legacy layout does not change the default Home. |
| PatchWall | Show status in plain language. If present and enabled, offer the existing system app-info action. Do not imply Grid can disable it directly. |
| Wi-Fi and TV settings | Use Android's own settings screens for system changes. Preserve the launching toolbar control as the focus return point. |
| Empty, unavailable, success | Use one clear sentence and a next action where available. Use transient feedback for an added app; use persistent inline text for an empty list. Reserve confirmation dialogs for irreversible operations. |

**States:** Resting controls are subdued. Focus is a mint outline; saved selection is a tinted fill and is announced as selected. Use an explicit status label for the current home and PatchWall. Disabled actions are omitted when they have no effect. Back closes the current surface and returns focus to the control that opened it.

**Review on the TV:** Check every screen at 720p and 1080p, with two full rows and a partial final row. Verify the focus path, first and last items, scrolling in both directions, Back behavior, reduced motion, and whether labels remain readable from the couch. Compare the device screenshot with the approved preview before calling the design complete.
