# BanClient beta — Fabric 1.21.11

Client-side utility and visual client for Minecraft 1.21.11. The movement modes are adapted from LiquidBounce; see the attribution and GPL-3.0-or-later license below.

## Main features

- **Movement:** Spider, Fly and AirWalk.
- **Teleport:** LiquidBounce-style ClickTP and ThunderHack-style ClickTP.
- **Render:** Animations, AspectRatio, JumpCircle and configurable NameTags.
- **World:** WorldTweaks for local time, weather, gamma, sky/fog tint and adjustable fog density.
- **ESP:** BedESP highlights both halves of nearby beds. StorageESP has been removed.
- **HUD:** draggable Watermark, TPS, Keybinds, Friends and Notifications widgets with a compact ThunderHack-inspired panel style.
- **Friends:** `/friend add <player>`, `/friend remove <player>` and `/friend list`.

## Controls and Android / Fold Craft Launcher

- **B** — open the ClickGUI.
- **G** — toggle Spider.
- **F** — toggle Fly.
- **H** — toggle AirWalk.
- **V** — Thunder ClickTP.
- **Middle mouse button** — ClickTP.
- **/banclient** — open the ClickGUI.
- **/banclient hud** — open the HUD editor.
- **/banclient toggle** — toggle Spider.

The ClickGUI supports touch input, category scrolling, module settings, keybind assignment and a separate HUD editor. HUD widgets can be dragged and their enabled state and position are saved in `config/banclient.json`. Friends are stored in `config/banclient-friends.json`.

Requires Minecraft 1.21.11, Fabric Loader, Fabric API and Java 21.

## Attribution and license

Movement logic is adapted from [LiquidBounce](https://github.com/CCBlueX/LiquidBounce), Copyright (c) 2015–2026 CCBlueX, licensed under GNU GPL v3 or later. BedESP is based on the client-side bed-search/rendering approach used by LiquidBounce and adapted to Minecraft 1.21.11's block-state and Gizmo APIs. This project is distributed under GPL-3.0-or-later. See LICENSE.


### ClickGUI visual update
- Added in-menu scale controls (65%–135%).
- Reduced panel opacity for a translucent in-game background.
- Refined category panel and module row contrast.
