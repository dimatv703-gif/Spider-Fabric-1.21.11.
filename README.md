# Spider — Fabric 1.21.11

Standalone client-side Spider module, porting the movement logic from LiquidBounce's Spider module.

## Modes
- **Vanilla** — matches LiquidBounce's horizontal-collision Y motion setting (default 0.3; range 0.05–0.8).
- **Polar-29.03.2025** — ports the 0.55 jump-height setting (range 0.42–0.6) and collision-shape shrink used by LiquidBounce.
- **Vulcan-2.8.8** — ports the two-tick wait / motion boost / two-tick wait / stop sequence.

## Controls and Android / Fold Craft Launcher
- **B** — open settings.
- **G** — toggle Spider.
- **Unbound key** — cycle mode (assign it in Options → Controls → Key Binds).
- **/spider** in chat — open the settings screen (useful on touch screens).
- **/spider toggle** in chat — toggle the module.
- All settings can be tapped in the in-game screen. FCL supports Fabric and custom touch-control layouts; map B/G to on-screen buttons if you prefer the overlay.

Requires Minecraft 1.21.11, Fabric Loader, Fabric API and Java 21.

The Polar collision hook safely skips the early block-bootstrap phase before the client instance exists.

## Attribution and license
The mode logic is adapted from [LiquidBounce](https://github.com/CCBlueX/LiquidBounce), Copyright (c) 2015–2026 CCBlueX, licensed under GNU GPL v3 or later. This project is also distributed under GPL-3.0-or-later. See LICENSE.
