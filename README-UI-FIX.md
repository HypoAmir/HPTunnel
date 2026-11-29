# HPTunnel UI redesign

## Changes in this update

### Visual design
- Icy frosted-glass theme kept and refined (`Ice`, glass gradient cards, soft ambient glow).
- All primary text uses **Bold / ExtraBold** weights.
- Soft spring + tween animations for tab transitions, navigation capsules, language chips, bolt fill, and expandable comparison results.
- Shared scroll viewport between fixed header and floating bottom navigation (no nested competing scroll).
- Soft custom buttons with animated border/background instead of default Material buttons.

### Localization (English + فارسی)
- Full in-app string table for both languages.
- Language switch in Settings applies immediately across Home, Servers, Import, Settings, and navigation labels.
- RTL layout direction enabled automatically when فارسی is selected (`CompositionLocalProvider` + `LayoutDirection.Rtl`).

### Screens
- **Home**: animated lightning bolt with soft glow when connected, glass config card, stat cards, IP check.
- **Servers**: diagnostics + comparison cards with icons, expandable ranked results, selectable profile cards with check indicator.
- **Import**: large glass tiles with icon badges for file / QR / paste.
- **Settings**: language chips (English / فارسی), privacy summary, about.

### Notes
- Source-level update only. Build and device test still required on a machine with Android SDK / JDK 17.
- Full AmneziaWG support: dual backend (WireGuard GoBackend + AmneziaWG GoBackend with native obfuscation).
