package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact, touch-friendly click-GUI with persistent module settings. */
public final class SpiderScreen extends Screen {
    private enum Module { SPIDER, FLY, AIRWALK, CLICKTP, THUNDER_CLICKTP, ANIMATIONS, ASPECT_RATIO, JUMP_CIRCLE, NAME_TAGS, PARTICLES, STORAGE_ESP, WORLD_TWEAKS }
    private Module selected = Module.SPIDER;
    private enum Category { MOVEMENT, EXPLOIT, RENDER, WORLD }
    private Category category = Category.MOVEMENT;
    private static final Category[] CATEGORIES = Category.values();
    private Module[] visibleModules() {
        return switch (category) {
            case MOVEMENT -> new Module[]{Module.SPIDER, Module.FLY, Module.AIRWALK};
            case EXPLOIT -> new Module[]{Module.CLICKTP, Module.THUNDER_CLICKTP};
            case RENDER -> new Module[]{Module.ANIMATIONS, Module.ASPECT_RATIO, Module.JUMP_CIRCLE, Module.NAME_TAGS, Module.PARTICLES, Module.STORAGE_ESP};
            case WORLD -> new Module[]{Module.WORLD_TWEAKS};
        };
    }
    private static String categoryName(Category c) {
        return switch (c) { case MOVEMENT -> "MOVEMENT"; case EXPLOIT -> "EXPLOIT"; case RENDER -> "RENDER"; case WORLD -> "WORLD"; };
    }
    private int panelX, panelY, panelW, panelH, sidebarW;
    private int scrollOffset;

    public SpiderScreen() { super(Component.literal("BanClient")); }

    @Override protected void init() {
        panelW = Math.min(760, width - 24);
        panelH = Math.min(620, height - 20);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        sidebarW = Math.max(145, Math.min(190, panelW / 4));
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderTransparentBackground(g);
        g.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xFF080B12);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF0141925);
        g.fill(panelX, panelY, panelX + panelW, panelY + 42, 0xFF111827);
        g.fill(panelX, panelY + 42, panelX + sidebarW, panelY + panelH, 0xFF0D121D);
        g.fill(panelX + sidebarW, panelY + 42, panelX + sidebarW + 1, panelY + panelH, 0xFF293449);
        g.drawString(font, "BANCLIENT", panelX + 18, panelY + 13, 0xFFB68CFF, false);
        g.drawString(font, "CLIENT  /  1.21.11", panelX + 78, panelY + 14, 0xFF77849B, false);
        g.drawString(font, "X", panelX + panelW - 35, panelY + 14, 0xFFB8C2D6, false);
        g.drawString(font, "CATEGORIES", panelX + 15, panelY + 51, 0xFF68758C, false);
        for (int i = 0; i < CATEGORIES.length; i++) {
            int cy = panelY + 68 + i * 27;
            boolean chosen = category == CATEGORIES[i];
            g.fill(panelX + 8, cy, panelX + sidebarW - 8, cy + 23, chosen ? 0xFF302A46 : 0xFF131B29);
            g.drawString(font, categoryName(CATEGORIES[i]), panelX + 16, cy + 7, chosen ? 0xFFE5D9FF : 0xFF8C9AB0, false);
        }
        g.drawString(font, "MODULES", panelX + 15, panelY + 185, 0xFF68758C, false);

        Module[] modules = visibleModules();
        int visibleRows = Math.max(1, (panelH - 285) / 40);
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, modules.length - visibleRows)));
        for (int i = scrollOffset; i < Math.min(modules.length, scrollOffset + visibleRows); i++) {
            int y = panelY + 205 + (i - scrollOffset) * 40;
            boolean active = enabled(modules[i]);
            boolean hover = mouseX >= panelX + 8 && mouseX <= panelX + sidebarW - 8 && mouseY >= y && mouseY < y + 36;
            if (selected == modules[i]) g.fill(panelX + 7, y, panelX + sidebarW - 7, y + 36, 0xFF25243B);
            else if (hover) g.fill(panelX + 7, y, panelX + sidebarW - 7, y + 36, 0xFF1B2433);
            g.fill(panelX + 15, y + 12, panelX + 19, y + 24, active ? 0xFF9B78FF : 0xFF4B5669);
            g.drawString(font, moduleName(modules[i]), panelX + 28, y + 9, selected == modules[i] ? 0xFFE9DFFF : 0xFFD0D8E6, false);
            g.drawString(font, active ? "ON" : "OFF", panelX + sidebarW - 42, y + 9, active ? 0xFF83E0B0 : 0xFF788397, false);
        }
        g.drawString(font, "Выбери модуль", panelX + 13, panelY + panelH - 29, 0xFF647187, false);

        int contentX = panelX + sidebarW + 22;
        int contentW = panelW - sidebarW - 42;
        g.drawString(font, moduleTitle(), contentX, panelY + 57, 0xFFF1F4FA, false);
        g.drawString(font, moduleDescription(), contentX, panelY + 73, 0xFF8794A9, false);
        boolean activeSelected = enabled(selected);
        g.fill(contentX, panelY + 91, contentX + contentW, panelY + 127, activeSelected ? 0xFF234536 : 0xFF302A46);
        g.drawCenteredString(font, activeSelected ? "MODULE ENABLED  ·  TAP TO DISABLE" : "MODULE DISABLED  ·  TAP TO ENABLE",
            contentX + contentW / 2, panelY + 104, activeSelected ? 0xFF9AE6BE : 0xFFE5D9FF);
        renderSettings(g, mouseX, mouseY, contentX, contentW);
        g.drawString(font, "Автосохранение: config/banclient.json", contentX, panelY + panelH - 24, 0xFF68758A, false);
        super.render(g, mouseX, mouseY, delta);
    }

    private void renderSettings(GuiGraphics g, int mx, int my, int x, int w) {
        int y = panelY + 145;
        switch (selected) {
            case SPIDER -> {
                setting(g, mx, my, x, y, w, "Режим", SpiderClient.getMode().displayName(), "mode");
                setting(g, mx, my, x, y + 58, w, "Motion", String.format(java.util.Locale.ROOT, "%.2f", SpiderClient.getMotion()), "motion");
                setting(g, mx, my, x, y + 116, w, "Jump height", String.format(java.util.Locale.ROOT, "%.2f", SpiderClient.getJumpHeight()), "jump");
            }
            case FLY -> {
                setting(g, mx, my, x, y, w, "Режим полёта", SpiderClient.getFlyMode().label(), "flymode");
                setting(g, mx, my, x, y + 58, w, "Горизонтальная скорость", String.format(java.util.Locale.ROOT, "%.2f", SpiderClient.getFlySpeed()), "flyspeed");
                setting(g, mx, my, x, y + 116, w, "Вертикальная скорость", String.format(java.util.Locale.ROOT, "%.2f", SpiderClient.getVerticalSpeed()), "vertical");
                g.drawString(font, "Creative требует разрешения на сервере.", x + 2, y + 180, 0xFFFFC77A, false);
                g.drawString(font, "Vulcan / Spartan — экспериментальные адаптации.", x + 2, y + 195, 0xFFFFC77A, false);
            }
            case AIRWALK -> {
                g.drawString(font, "AirWalk удерживает игрока над поверхностью.", x + 2, y + 8, 0xFFCBD5E1, false);
                g.drawString(font, "H — быстрое включение / выключение.", x + 2, y + 29, 0xFF8794A9, false);
                g.drawString(font, "Локальная коллизия не гарантирует обход серверной проверки.", x + 2, y + 50, 0xFFFFC77A, false);
            }
            case ASPECT_RATIO -> {
                setting(g, mx, my, x, y, w, "Ratio", String.format(java.util.Locale.ROOT, "%.2f", VisualModules.ratio()), "aspectratio");
                g.drawString(font, "Изменяет горизонтальное поле зрения.", x + 2, y + 62, 0xFF8794A9, false);
            }
            case WORLD_TWEAKS -> {
                setting(g, mx, my, x, y, w, "Время суток", VisualModules.worldTime() + ":00", "worldtime");
                g.drawString(font, "Время меняется только на клиенте.", x + 2, y + 62, 0xFF8794A9, false);
            }
            case ANIMATIONS -> {
                g.drawString(font, "NoSwap: убирает просадку предмета при смене слота.", x + 2, y + 8, 0xFFCBD5E1, false);
                g.drawString(font, "Обе руки остаются в поднятом положении.", x + 2, y + 29, 0xFF8794A9, false);
            }
            case JUMP_CIRCLE -> {
                g.drawString(font, "Кольцо из частиц появляется в момент отрыва.", x + 2, y + 8, 0xFFCBD5E1, false);
                g.drawString(font, "Эффект локальный, без отправки пакетов.", x + 2, y + 29, 0xFF8794A9, false);
            }
            case NAME_TAGS -> {
                g.drawString(font, "Над игроками отображаются имя и здоровье.", x + 2, y + 8, 0xFFCBD5E1, false);
                g.drawString(font, "Также показывается расстояние до тебя.", x + 2, y + 29, 0xFF8794A9, false);
            }
            case PARTICLES -> {
                g.drawString(font, "Фиолетово-белые частицы вокруг игрока.", x + 2, y + 8, 0xFFCBD5E1, false);
                g.drawString(font, "Частота ограничена для экономии FPS.", x + 2, y + 29, 0xFF8794A9, false);
            }
            case STORAGE_ESP -> {
                setting(g, mx, my, x, y, w, "Радиус поиска", VisualModules.storageRadius() + " блоков", "storageRadius");
                g.drawString(font, "Контуры сундуков, бочек, шалкеров, печей и др.", x + 2, y + 62, 0xFFCBD5E1, false);
                g.drawString(font, "Контуры видны сквозь блоки.", x + 2, y + 81, 0xFF8794A9, false);
            }
            case THUNDER_CLICKTP -> {
                setting(g, mx, my, x, y, w, "Block offset", String.format(java.util.Locale.ROOT, "%.2f", ThunderClickTpController.getBlockOffset()), "thoffset");
                setting(g, mx, my, x, y + 58, w, "Spoof packets", String.valueOf(ThunderClickTpController.getSpoofs()), "thspoofs");
                setting(g, mx, my, x, y + 116, w, "Ground flag", ThunderClickTpController.isGround() ? "ON" : "OFF", "thground");
                g.fill(x, y + 174, x + w, y + 220, 0xFF302A46);
                g.drawCenteredString(font, "НАЖМИ — ТЕЛЕПОРТ К БЛОКУ", x + w / 2, y + 190, 0xFFE5D9FF);
                g.drawString(font, "Также клавиша V · дальность 256 блоков", x + 2, y + 230, 0xFF8794A9, false);
            }
            case CLICKTP -> {
                setting(g, mx, my, x, y, w, "Дальность", String.format(java.util.Locale.ROOT, "%.0f", ClickTpController.getRange()), "ctprange");
                setting(g, mx, my, x, y + 50, w, "Перезарядка", ClickTpController.getCooldown() + " т.", "ctpcooldown");
                setting(g, mx, my, x, y + 100, w, "Blink после прыжков", ClickTpController.getLagAfter() + " т.", "ctplag");
                setting(g, mx, my, x, y + 150, w, "Количество прыжков", String.valueOf(ClickTpController.getJumps()), "tcpjumps");
                setting(g, mx, my, x, y + 200, w, "Задержка старта", ClickTpController.getStartDelay() + " т.", "ctpdelay");
                g.drawString(font, "Средняя кнопка мыши — запуск. Требуется Vulcan.", x + 2, y + 257, 0xFFFFC77A, false);
            }
        }
    }

    private void setting(GuiGraphics g, int mx, int my, int x, int y, int w, String name, String value, String action) {
        g.fill(x, y, x + w, y + 48, 0xFF1A2231);
        g.drawString(font, name, x + 12, y + 8, 0xFFCAD3E2, false);
        int bx = x + w - 132;
        g.fill(bx, y + 7, x + w - 8, y + 40, mx >= bx && mx <= x + w - 8 && my >= y + 7 && my <= y + 40 ? 0xFF493B69 : 0xFF302A46);
        g.drawCenteredString(font, value, bx + 62, y + 19, 0xFFE5D9FF);
        if (!action.equals("mode") && !action.equals("flymode")) {
            g.drawString(font, "−", x + w - 158, y + 18, 0xFFB7C3D6, false);
            g.drawString(font, "+", x + w - 24, y + 18, 0xFFB7C3D6, false);
        }
    }

    private boolean enabled(Module m) {
        return switch (m) {
            case SPIDER -> SpiderClient.isEnabled();
            case FLY -> SpiderClient.isFlyEnabled();
            case AIRWALK -> SpiderClient.isAirWalkEnabled();
            case CLICKTP -> SpiderClient.isClickTpEnabled();
            case THUNDER_CLICKTP -> SpiderClient.isThunderClickTpEnabled();
            case ANIMATIONS -> VisualModules.animations();
            case ASPECT_RATIO -> VisualModules.aspectRatio();
            case JUMP_CIRCLE -> VisualModules.jumpCircle();
            case NAME_TAGS -> VisualModules.nameTags();
            case PARTICLES -> VisualModules.particles();
            case STORAGE_ESP -> VisualModules.storageEsp();
            case WORLD_TWEAKS -> VisualModules.worldTweaks();
        };
    }
    private void toggle(Module m) {
        switch (m) {
            case SPIDER -> SpiderClient.setEnabled(!SpiderClient.isEnabled());
            case FLY -> SpiderClient.setFlyEnabled(!SpiderClient.isFlyEnabled());
            case AIRWALK -> SpiderClient.setAirWalkEnabled(!SpiderClient.isAirWalkEnabled());
            case CLICKTP -> SpiderClient.setClickTpEnabled(!SpiderClient.isClickTpEnabled());
            case THUNDER_CLICKTP -> SpiderClient.setThunderClickTpEnabled(!SpiderClient.isThunderClickTpEnabled());
            case ANIMATIONS -> VisualModules.toggle("animations");
            case ASPECT_RATIO -> VisualModules.toggle("aspect");
            case JUMP_CIRCLE -> VisualModules.toggle("jump");
            case NAME_TAGS -> VisualModules.toggle("nametags");
            case PARTICLES -> VisualModules.toggle("particles");
            case STORAGE_ESP -> VisualModules.toggle("storage");
            case WORLD_TWEAKS -> VisualModules.toggle("world");
        }
    }
    private String moduleName(Module m) {
        return switch (m) {
            case SPIDER -> "Spider"; case FLY -> "Fly"; case AIRWALK -> "AirWalk";
            case CLICKTP -> "LB ClickTP"; case THUNDER_CLICKTP -> "Thunder ClickTP";
            case ANIMATIONS -> "Animations"; case ASPECT_RATIO -> "AspectRatio";
            case JUMP_CIRCLE -> "JumpCircle"; case NAME_TAGS -> "NameTags";
            case PARTICLES -> "Particles"; case STORAGE_ESP -> "StorageESP";
            case WORLD_TWEAKS -> "WorldTweaks";
        };
    }

    private String moduleTitle() {
        return switch (selected) {
            case SPIDER -> "Spider";
            case FLY -> "Fly";
            case AIRWALK -> "AirWalk";
            case CLICKTP -> "LiquidBounce ClickTP";
            case THUNDER_CLICKTP -> "ThunderHack ClickTP";
            case ANIMATIONS -> "Animations";
            case ASPECT_RATIO -> "AspectRatio";
            case JUMP_CIRCLE -> "JumpCircle";
            case NAME_TAGS -> "NameTags";
            case PARTICLES -> "Particles";
            case STORAGE_ESP -> "StorageESP";
            case WORLD_TWEAKS -> "WorldTweaks";
        };
    }
    private String moduleDescription() {
        return switch (selected) {
            case SPIDER -> "Перемещение по вертикальным поверхностям";
            case FLY -> "Режимы полёта и управление скоростью";
            case AIRWALK -> "Ходьба по воздуху / удержание высоты";
            case CLICKTP -> "LiquidBounce: Blink, прыжки и временная коллизия";
            case THUNDER_CLICKTP -> "ThunderHack: спуфы позиции и BlockOffset";
            case ANIMATIONS -> "Настройки анимаций предметов";
            case ASPECT_RATIO -> "Настройка соотношения сторон";
            case JUMP_CIRCLE -> "Кольцо частиц при прыжке";
            case NAME_TAGS -> "Дополнительная информация над игроками";
            case PARTICLES -> "Декоративные частицы вокруг игрока";
            case STORAGE_ESP -> "Маркеры ближайших хранилищ";
            case WORLD_TWEAKS -> "Локальное изменение времени мира";
        };
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == 0 && mouseX >= panelX + panelW - 48 && mouseY >= panelY && mouseY <= panelY + 42) {
            onClose(); return true;
        }
        if (button == 0 && mouseX >= panelX + 7 && mouseX <= panelX + sidebarW - 7) {
            for (int i = 0; i < CATEGORIES.length; i++) {
                int cy = panelY + 68 + i * 27;
                if (mouseY >= cy && mouseY < cy + 23) {
                    category = CATEGORIES[i]; scrollOffset = 0;
                    Module[] list = visibleModules();
                    if (java.util.Arrays.stream(list).noneMatch(m -> m == selected)) selected = list[0];
                    return true;
                }
            }
            Module[] list = visibleModules();
            for (int i = 0; i < list.length; i++) {
                int my = panelY + 205 + (i - scrollOffset) * 40;
                if (mouseY >= my && mouseY < my + 36) { selected = list[i]; return true; }
            }
        }
        int contentX = panelX + sidebarW + 22, contentW = panelW - sidebarW - 42;
        if (button == 0 && mouseX >= contentX && mouseX <= contentX + contentW
                && mouseY >= panelY + 91 && mouseY <= panelY + 127) {
            toggle(selected); return true;
        }
        if (button == 0 && mouseX >= panelX + sidebarW + 15) {
            int x = contentX, w = contentW, y = panelY + 145;
            if (selected == Module.SPIDER) {
                if (inside(mouseX, mouseY, x, y, w)) SpiderClient.cycleMode();
                else if (inside(mouseX, mouseY, x, y + 58, w)) {
                    if (mouseX < x + w - 132) SpiderClient.changeMotion(-.05f);
                    else if (mouseX > x + w - 30) SpiderClient.changeMotion(.05f);
                } else if (inside(mouseX, mouseY, x, y + 116, w)) {
                    if (mouseX < x + w - 132) SpiderClient.changeJumpHeight(-.02f);
                    else if (mouseX > x + w - 30) SpiderClient.changeJumpHeight(.02f);
                }
                return true;
            }
            if (selected == Module.FLY) {
                if (inside(mouseX, mouseY, x, y, w)) SpiderClient.cycleFlyMode();
                else if (inside(mouseX, mouseY, x, y + 58, w)) {
                    if (mouseX < x + w - 132) SpiderClient.changeFlySpeed(-.05);
                    else if (mouseX > x + w - 30) SpiderClient.changeFlySpeed(.05);
                } else if (inside(mouseX, mouseY, x, y + 116, w)) {
                    if (mouseX < x + w - 132) SpiderClient.changeVerticalSpeed(-.05);
                    else if (mouseX > x + w - 30) SpiderClient.changeVerticalSpeed(.05);
                }
                return true;
            }
            if (selected == Module.ASPECT_RATIO && inside(mouseX, mouseY, x, y, w)) {
                if (mouseX < x + w - 132) VisualModules.changeRatio(-0.05f);
                else if (mouseX > x + w - 30) VisualModules.changeRatio(0.05f);
                return true;
            }
            if (selected == Module.WORLD_TWEAKS && inside(mouseX, mouseY, x, y, w)) {
                if (mouseX < x + w - 132) VisualModules.changeWorldTime(-1);
                else if (mouseX > x + w - 30) VisualModules.changeWorldTime(1);
                return true;
            }
            if (selected == Module.STORAGE_ESP && inside(mouseX, mouseY, x, y, w)) {
                if (mouseX < x + w - 132) VisualModules.changeStorageRadius(-1);
                else if (mouseX > x + w - 30) VisualModules.changeStorageRadius(1);
                return true;
            }
            if (selected == Module.THUNDER_CLICKTP) {
                if (mouseX >= x && mouseX <= x + w && mouseY >= y + 174 && mouseY <= y + 220) {
                    ThunderClickTpController.teleport(net.minecraft.client.Minecraft.getInstance().player);
                    return true;
                }
                if (inside(mouseX, mouseY, x, y, w)) {
                    if (mouseX < x + w - 132) ThunderClickTpController.changeBlockOffset(-0.1f);
                    else if (mouseX > x + w - 30) ThunderClickTpController.changeBlockOffset(0.1f);
                    return true;
                }
                if (inside(mouseX, mouseY, x, y + 58, w)) {
                    if (mouseX < x + w - 132) ThunderClickTpController.changeSpoofs(-1);
                    else if (mouseX > x + w - 30) ThunderClickTpController.changeSpoofs(1);
                    return true;
                }
                if (inside(mouseX, mouseY, x, y + 116, w)) {
                    ThunderClickTpController.toggleGround();
                    return true;
                }
            }
            if (selected == Module.CLICKTP) {
                int[] offsets = {0, 50, 100, 150, 200};
                for (int i = 0; i < offsets.length; i++) {
                    if (!inside(mouseX, mouseY, x, y + offsets[i], w)) continue;
                    int direction = mouseX < x + w - 132 ? -1 : mouseX > x + w - 30 ? 1 : 0;
                    if (direction == 0) return true;
                    switch (i) {
                        case 0 -> ClickTpController.changeRange(direction * 10);
                        case 1 -> ClickTpController.changeCooldown(direction * 5);
                        case 2 -> ClickTpController.changeLagAfter(direction * 5);
                        case 3 -> ClickTpController.changeJumps(direction);
                        case 4 -> ClickTpController.changeStartDelay(direction);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean inside(double mx, double my, int x, int y, int w) {
        return mx >= x && mx <= x + w && my >= y && my <= y + 48;
    }
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= panelX && mouseX <= panelX + sidebarW) {
            scrollOffset = Math.max(0, Math.min(Math.max(0, visibleModules().length - 1), scrollOffset + (verticalAmount < 0 ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override public boolean isPauseScreen() { return false; }
}