package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** ThunderHack-style category navigation and module/setting component model for BanClient. */
public final class ThunderHackClickGuiScreen extends Screen {
    private final List<ThunderHackGuiPort.Category> categories = new ArrayList<>();
    private static final String[] CATEGORY_NAMES = {"MOVEMENT", "EXPLOIT", "RENDER", "WORLD", "HUD"};
    private static final int SIDEBAR_X = 12, SIDEBAR_WIDTH = 142;
    private static final int PANEL_GAP = 10;
    private int selectedCategory;
    private int menuX, menuY, menuWidth, menuHeight;
    private int sidebarWidth = 166;
    private EditBox searchBox;
    private static final String[] CATEGORY_DESCRIPTIONS = {
            "Модули перемещения и физики", "Эксплойты и дополнительные механики",
            "Визуальные модули и ESP", "Взаимодействие с игровым миром", "Элементы интерфейса"
    };
    private int uiWidth() { return width; }
    private int uiHeight() { return height; }
    private double uiX(double x) { return x; }
    private double uiY(double y) { return y; }

    public ThunderHackClickGuiScreen() { super(Component.literal("Banclient beta")); }

    @Override protected void init() {
        categories.clear();
        int logicalWidth = uiWidth(), logicalHeight = uiHeight();
        int panelX = SIDEBAR_X + SIDEBAR_WIDTH + PANEL_GAP;
        int panelY = 42;
        int panelW = Math.max(120, logicalWidth - panelX - 12);
        int panelH = Math.max(90, logicalHeight - 56);

        categories.add(category("MOVEMENT", panelX, panelY, panelW, panelH)
                .add(module("Spider", "spider", SpiderClient::isEnabled, () -> SpiderClient.setEnabled(!SpiderClient.isEnabled()))
                        .add(mode("Mode", () -> SpiderClient.getMode().displayName(), SpiderClient::cycleMode))
                        .add(slider("Motion", SpiderClient::getMotion, v -> SpiderClient.changeMotion((float)(v - SpiderClient.getMotion())), .05, .8))
                        .add(slider("Jump height", SpiderClient::getJumpHeight, v -> SpiderClient.changeJumpHeight((float)(v - SpiderClient.getJumpHeight())), .42, .6)))
                .add(module("Fly", "fly", SpiderClient::isFlyEnabled, () -> SpiderClient.setFlyEnabled(!SpiderClient.isFlyEnabled()))
                        .add(mode("Mode", () -> SpiderClient.getFlyMode().label(), SpiderClient::cycleFlyMode))
                        .add(slider("Horizontal", SpiderClient::getFlySpeed, v -> SpiderClient.changeFlySpeed(v - SpiderClient.getFlySpeed()), .1, 2))
                        .add(slider("Vertical", SpiderClient::getVerticalSpeed, v -> SpiderClient.changeVerticalSpeed(v - SpiderClient.getVerticalSpeed()), .1, 2)))
                .add(module("AirWalk", "airwalk", SpiderClient::isAirWalkEnabled, () -> SpiderClient.setAirWalkEnabled(!SpiderClient.isAirWalkEnabled()))));

        categories.add(category("EXPLOIT", panelX, panelY, panelW, panelH)
                .add(module("ClickTP", "clicktp", SpiderClient::isClickTpEnabled, () -> SpiderClient.setClickTpEnabled(!SpiderClient.isClickTpEnabled()))
                        .add(slider("Range", ClickTpController::getRange, ClickTpController::setRange, 10, 500))
                        .add(slider("Cooldown", () -> ClickTpController.getCooldown(), v -> ClickTpController.setCooldown((int)Math.round(v)), 0, 120))
                        .add(slider("Blink", () -> ClickTpController.getLagAfter(), v -> ClickTpController.setLagAfter((int)Math.round(v)), 0, 120))
                        .add(slider("Jumps", () -> ClickTpController.getJumps(), v -> ClickTpController.setJumps((int)Math.round(v)), 1, 10))
                        .add(slider("Start delay", () -> ClickTpController.getStartDelay(), v -> ClickTpController.setStartDelay((int)Math.round(v)), 0, 20)))
                .add(module("Thunder ClickTP", "thunder_clicktp", SpiderClient::isThunderClickTpEnabled, () -> SpiderClient.setThunderClickTpEnabled(!SpiderClient.isThunderClickTpEnabled()))
                        .add(slider("Block offset", ThunderClickTpController::getBlockOffset, v -> ThunderClickTpController.changeBlockOffset((float)(v - ThunderClickTpController.getBlockOffset())), -1, 1))
                        .add(slider("Spoof packets", () -> ThunderClickTpController.getSpoofs(), v -> ThunderClickTpController.changeSpoofs((int)Math.round(v) - ThunderClickTpController.getSpoofs()), 0, 40))
                        .add(toggle("Ground flag", ThunderClickTpController::isGround, ThunderClickTpController::toggleGround))));

        categories.add(category("RENDER", panelX, panelY, panelW, panelH)
                .add(module("Animations", "animations", VisualModules::animations, () -> VisualModules.toggle("animations"))
                        .add(toggle("Main hand", VisualModules::animationMainHand, VisualModules::toggleAnimationMainHand))
                        .add(toggle("Off hand", VisualModules::animationOffHand, VisualModules::toggleAnimationOffHand)))
                .add(module("AspectRatio", "aspect_ratio", VisualModules::aspectRatio, () -> VisualModules.toggle("aspect"))
                        .add(slider("Ratio", VisualModules::ratio, v -> VisualModules.changeRatio((float)(v - VisualModules.ratio())), .5, 3)))
                .add(module("JumpCircle", "jump_circle", VisualModules::jumpCircle, () -> VisualModules.toggle("jump"))
                        .add(mode("Particle", () -> particleName(VisualModules.jumpParticle()), VisualModules::cycleJumpParticle))
                        .add(slider("Count", () -> VisualModules.jumpCount(), v -> VisualModules.changeJumpCount((int)Math.round(v) - VisualModules.jumpCount()), 12, 96))
                        .add(slider("Radius", VisualModules::jumpRadius, v -> VisualModules.changeJumpRadius((float)(v - VisualModules.jumpRadius())), .25, 2.5))
                        .add(color("Ring color", VisualModules::jumpColor, VisualModules::setJumpColor)))
                .add(module("NameTags", "name_tags", VisualModules::nameTags, () -> VisualModules.toggle("nametags"))
                        .add(toggle("Health", VisualModules::nameHealth, VisualModules::toggleNameHealth))
                        .add(toggle("Distance", VisualModules::nameDistance, VisualModules::toggleNameDistance))
                        .add(toggle("Background", VisualModules::nameBackground, VisualModules::toggleNameBackground))
                        .add(toggle("Ping", VisualModules::namePing, VisualModules::toggleNamePing))
                        .add(toggle("Gamemode", VisualModules::nameGamemode, VisualModules::toggleNameGamemode))
                        .add(slider("Scale", VisualModules::nameScale, v -> VisualModules.changeNameScale((float)(v - VisualModules.nameScale())), .5, 1.5))
                        .add(slider("Range", () -> VisualModules.nameRange(), v -> VisualModules.changeNameRange((int)Math.round(v) - VisualModules.nameRange()), 8, 256))
                        .add(color("Name color", VisualModules::nameColor, VisualModules::setNameColor))
                        .add(color("Info color", VisualModules::nameInfoColor, VisualModules::setInfoColor)))
                .add(module("Particles", "particles", VisualModules::particles, () -> VisualModules.toggle("particles"))
                        .add(mode("Type", () -> particleName(VisualModules.particleType()), VisualModules::cycleParticleType))
                        .add(slider("Density", () -> VisualModules.particleDensity(), v -> VisualModules.changeParticleDensity((int)Math.round(v) - VisualModules.particleDensity()), 1, 12))
                        .add(slider("Radius", VisualModules::particleRadius, v -> VisualModules.changeParticleRadius((float)(v - VisualModules.particleRadius())), .25, 4)))
                .add(module("BedESP", "bed_esp", VisualModules::bedEsp, () -> VisualModules.toggle("bedesp"))
                        .add(slider("Range", () -> VisualModules.bedRadius(), v -> VisualModules.changeBedRadius((int)Math.round(v) - VisualModules.bedRadius()), 4, 16))
                        .add(color("ESP color", VisualModules::bedColor, VisualModules::setBedColor))));

        categories.add(category("WORLD", panelX, panelY, panelW, panelH)
                .add(module("WorldTweaks", "world_tweaks", VisualModules::worldTweaks, () -> VisualModules.toggle("world"))
                        .add(slider("Time", () -> VisualModules.worldTime(), v -> VisualModules.changeWorldTime((int)Math.round(v) - VisualModules.worldTime()), 0, 23))
                        .add(mode("Weather", () -> weatherName(VisualModules.worldWeather()), VisualModules::cycleWorldWeather))
                        .add(toggle("Gamma override", VisualModules::gammaOverride, VisualModules::toggleGammaOverride))
                        .add(slider("Gamma", VisualModules::worldGamma, v -> VisualModules.changeWorldGamma(v - VisualModules.worldGamma()), .5, 1))
                        .add(toggle("Sky / fog color", VisualModules::worldTintEnabled, VisualModules::toggleWorldTint))
                        .add(toggle("Fog density", VisualModules::fogEnabled, VisualModules::toggleFog))
                        .add(slider("Density", VisualModules::fogDensity, v -> VisualModules.changeFogDensity((float)(v - VisualModules.fogDensity())), .05, .9))
                        .add(color("Tint color", VisualModules::worldTint, VisualModules::setWorldTint))
                        .add(slider("Tint strength", VisualModules::worldTintStrength, v -> VisualModules.changeWorldTintStrength((float)(v - VisualModules.worldTintStrength())), 0, 1))));

        categories.add(category("HUD", panelX, panelY, panelW, panelH)
                .add(module("Watermark widget", "hud_watermark", () -> HudManager.enabled(0), () -> HudManager.toggle(0)))
                .add(module("Server IP widget", "hud_serverip", () -> HudManager.enabled(2), () -> HudManager.toggle(2)))
                .add(module("TPS widget", "hud_tps", () -> HudManager.enabled(3), () -> HudManager.toggle(3)))
                .add(module("Keybinds widget", "hud_keybinds", () -> HudManager.enabled(4), () -> HudManager.toggle(4)))
                .add(module("Friends widget", "hud_friends", () -> HudManager.enabled(5), () -> HudManager.toggle(5)))
                .add(module("Notifications widget", "hud_notifications", () -> HudManager.enabled(6), () -> HudManager.toggle(6))));

        selectedCategory = Math.max(0, Math.min(categories.size() - 1, selectedCategory));
        menuWidth = Math.min(480, Math.max(260, width - 32));
        menuHeight = Math.min(310, Math.max(210, height - 32));
        menuX = (width - menuWidth) / 2;
        menuY = (height - menuHeight) / 2;
        sidebarWidth = Math.min(112, Math.max(92, Math.round(menuWidth * .235f)));
        int contentX = menuX + sidebarWidth + 16;
        int contentWidth = menuX + menuWidth - contentX - 16;
        int contentTop = menuY + 61;
        int contentHeight = menuHeight - 82;
        for (ThunderHackGuiPort.Category category : categories)
            category.setBounds(contentX, contentTop, Math.max(120, contentWidth), Math.max(90, contentHeight));

        searchBox = new EditBox(font, menuX + menuWidth - 132, menuY + 17, 116, 18, Component.literal("Search"));
        searchBox.setMaxLength(64);
        searchBox.setBordered(false);
        searchBox.setHint(Component.literal("Поиск..."));
        searchBox.setResponder(value -> categories.get(selectedCategory).setSearchQuery(value));
        addRenderableWidget(searchBox);
    }

    private ThunderHackGuiPort.Category category(String name, int x, int y, int w, int h) {
        return new ThunderHackGuiPort.Category(name, x, y, w, h);
    }

    private ThunderHackGuiPort.ModuleButton module(String name, String id,
            java.util.function.BooleanSupplier enabled, Runnable toggle) {
        return new ThunderHackGuiPort.ModuleButton(new ThunderHackGuiPort.ModuleAccess() {
            @Override public String name() { return name; }
            @Override public String description() { return moduleDescription(name); }
            @Override public boolean enabled() { return enabled.getAsBoolean(); }
            @Override public void toggle() { toggle.run(); }
            @Override public String bindName() { return id.startsWith("hud_") ? "" : SpiderClient.moduleBindName(id); }
            @Override public void bind(int keyCode) { if (!id.startsWith("hud_")) SpiderClient.setModuleBind(id, keyCode); }
        });
    }

    private static String moduleDescription(String name) {
        return switch (name) {
            case "Spider" -> "Автоматический подъём по стенам";
            case "Fly" -> "Полёт и управление в воздухе";
            case "AirWalk" -> "Передвижение по воздуху";
            case "ClickTP" -> "Телепортация по выбранной точке";
            case "Thunder ClickTP" -> "Альтернативный режим ClickTP";
            case "Animations" -> "Настройка анимаций рук";
            case "AspectRatio" -> "Изменение соотношения сторон";
            case "JumpCircle" -> "Кольца и эффекты при прыжке";
            case "NameTags" -> "Настраиваемые теги игроков";
            case "Particles" -> "Декоративные частицы в мире";
            case "BedESP" -> "Подсветка кроватей";
            case "WorldTweaks" -> "Настройка времени, погоды и цвета";
            case "Watermark widget" -> "Логотип, версия и игровой ник";
            case "Nickname widget" -> "Ваш игровой ник";
            case "Server IP widget" -> "Адрес текущего сервера";
            case "TPS widget" -> "Текущая скорость сервера";
            case "Keybinds widget" -> "Активные модули и клавиши";
            case "Friends widget" -> "Друзья, находящиеся онлайн";
            case "Notifications widget" -> "Последние уведомления клиента";
            default -> "Настройки модуля BanClient";
        };
    }

    private ThunderHackGuiPort.SettingAccess setting(String name) {
        return new ThunderHackGuiPort.SettingAccess() {
            @Override public String name() { return name; }
            @Override public boolean visible() { return true; }
        };
    }

    private ThunderHackGuiPort.BooleanElement toggle(String name, Supplier<Boolean> get, Runnable action) {
        return new ThunderHackGuiPort.BooleanElement(setting(name), get, value -> {
            if (get.get() != value) action.run();
        });
    }

    private ThunderHackGuiPort.SliderElement slider(String name, DoubleSupplier get, DoubleConsumer set, double min, double max) {
        return new ThunderHackGuiPort.SliderElement(setting(name), get, set, min, max);
    }

    private ThunderHackGuiPort.ModeElement mode(String name, Supplier<String> get, Runnable cycle) {
        return new ThunderHackGuiPort.ModeElement(setting(name), get, cycle);
    }

    private ThunderHackGuiPort.ColorElement color(String name, Supplier<Integer> get, java.util.function.Consumer<Integer> set) {
        return new ThunderHackGuiPort.ColorElement(setting(name), get, set);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderTransparentBackground(g);
        g.fill(0, 0, width, height, 0x65000000);

        BanGuiRender.roundedRect(g, menuX + 1, menuY + 3, menuWidth, menuHeight, 9, 0x50000000);
        BanGuiRender.roundedRect(g, menuX, menuY, menuWidth, menuHeight, 9, 0xF20D1018);
        int sx = menuX, sy = menuY;
        BanGuiRender.roundedRect(g, sx, sy, sidebarWidth + 5, menuHeight, 9, 0xFF11141D);
        g.fill(sx + sidebarWidth + 4, sy + 12, sx + sidebarWidth + 5, sy + menuHeight - 12, 0x243D4354);

        BanGuiRender.roundedRect(g, sx + 12, sy + 14, 25, 25, 7, 0xFF8060D9);
        BanGuiRender.drawCenteredString(g, font, "B", sx + 24, sy + 22, 0xFFFFFFFF);
        BanGuiRender.drawString(g, font, "BanClient", sx + 44, sy + 15, 0xFFF4F2FA, false);
        BanGuiRender.drawString(g, font, "beta", sx + 44, sy + 28, 0xFFAA91E8, false);
        g.fill(sx + 12, sy + 49, sx + sidebarWidth - 9, sy + 50, 0x253D4354);

        String[] nav = {"Move", "Exploit", "Render", "World", "HUD"};
        int navY = sy + 59;
        for (int i = 0; i < nav.length; i++) {
            int y = navY + i * 29;
            boolean active = i == selectedCategory;
            boolean hover = mouseX >= sx + 7 && mouseX <= sx + sidebarWidth - 5
                    && mouseY >= y && mouseY <= y + 25;
            if (active || hover)
                BanGuiRender.roundedRect(g, sx + 7, y, sidebarWidth - 12, 25, 5,
                        active ? 0xFF29243A : 0xFF1A1E29);
            if (active) g.fill(sx + 7, y + 6, sx + 9, y + 19, 0xFFAA8BFF);
            BanGuiRender.drawString(g, font, nav[i], sx + 17, y + 8,
                    active ? 0xFFF5F1FF : 0xFF9AA2B4, false);
        }

        int cx = sx + sidebarWidth + 16;
        BanGuiRender.drawString(g, font, CATEGORY_NAMES[selectedCategory], cx, sy + 15, 0xFFF4F2FA, false);
        BanGuiRender.drawString(g, font, CATEGORY_DESCRIPTIONS[selectedCategory], cx, sy + 29, 0xFF858DA2, false);
        g.fill(cx, sy + 49, sx + menuWidth - 14, sy + 50, 0x253D4354);

        BanGuiRender.roundedRect(g, menuX + menuWidth - 137, menuY + 14, 121, 24, 5, 0xFF191E2A);
        categories.get(selectedCategory).render(g, font, mouseX, mouseY);

        BanGuiRender.drawString(g, font, "LMB toggle   RMB settings   MMB bind",
                cx, menuY + menuHeight - 15, 0xFF747D91, false);
        super.render(g, mouseX, mouseY, delta);
    }

    private static void drawRounded(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        BanGuiRender.roundedRect(g, x1, y1, x2 - x1, y2 - y1, 5, color);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (event.button() == 0) {
            int sx = menuX, sy = menuY;
            int navTop = sy + 59;
            if (mx >= sx + 10 && mx <= sx + sidebarWidth - 10
                    && my >= navTop && my < navTop + CATEGORY_NAMES.length * 29) {
                selectedCategory = Math.max(0, Math.min(categories.size() - 1, (int)((my - navTop) / 29)));
                searchBox.setValue("");
                searchBox.setFocused(false);
                return true;
            }
        }
        if (categories.get(selectedCategory).mouseClicked(mx, my, event.button())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        categories.get(selectedCategory).mouseDragged(event.x(), event.y());
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        for (ThunderHackGuiPort.Category category : categories)
            category.mouseReleased(event.x(), event.y(), event.button());
        return super.mouseReleased(event);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (categories.get(selectedCategory).contains(mouseX, mouseY)) {
            categories.get(selectedCategory).scroll(vertical);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (searchBox != null && searchBox.isFocused() && super.keyPressed(event)) return true;
        if (categories.get(selectedCategory).keyPressed(event.key())) return true;
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override public boolean isPauseScreen() { return false; }

    private static String particleName(int id) {
        return switch (id) {
            case 1 -> "Stars"; case 2 -> "Hearts"; case 3 -> "Dollars"; case 4 -> "Bloom"; default -> "Snowflake";
        };
    }

    private static String weatherName(int id) {
        return switch (id) { case 1 -> "Clear"; case 2 -> "Rain"; case 3 -> "Thunder"; default -> "Server"; };
    }
}
