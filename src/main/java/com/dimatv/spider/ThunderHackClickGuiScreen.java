package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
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
    private float guiScale = 1.0f;
    private int uiWidth() { return Math.max(1, (int)(width / guiScale)); }
    private int uiHeight() { return Math.max(1, (int)(height / guiScale)); }
    private double uiX(double x) { return x / guiScale; }
    private double uiY(double y) { return y / guiScale; }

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
                .add(module("Nickname widget", "hud_nickname", () -> HudManager.enabled(1), () -> HudManager.toggle(1)))
                .add(module("Server IP widget", "hud_serverip", () -> HudManager.enabled(2), () -> HudManager.toggle(2)))
                .add(module("TPS widget", "hud_tps", () -> HudManager.enabled(3), () -> HudManager.toggle(3)))
                .add(module("Keybinds widget", "hud_keybinds", () -> HudManager.enabled(4), () -> HudManager.toggle(4)))
                .add(module("Friends widget", "hud_friends", () -> HudManager.enabled(5), () -> HudManager.toggle(5)))
                .add(module("Notifications widget", "hud_notifications", () -> HudManager.enabled(6), () -> HudManager.toggle(6))));

        selectedCategory = Math.max(0, Math.min(categories.size() - 1, selectedCategory));
        if (logicalWidth >= 820) {
            int gap = 8;
            int windowWidth = (logicalWidth - 24 - gap * 4) / 5;
            int windowHeight = Math.max(90, logicalHeight - 58);
            for (int i = 0; i < categories.size(); i++) {
                categories.get(i).setBounds(12 + i * (windowWidth + gap), 42, windowWidth, windowHeight);
            }
        }
    }

    private ThunderHackGuiPort.Category category(String name, int x, int y, int w, int h) {
        return new ThunderHackGuiPort.Category(name, x, y, w, h);
    }

    private ThunderHackGuiPort.ModuleButton module(String name, String id,
            java.util.function.BooleanSupplier enabled, Runnable toggle) {
        return new ThunderHackGuiPort.ModuleButton(new ThunderHackGuiPort.ModuleAccess() {
            @Override public String name() { return name; }
            @Override public boolean enabled() { return enabled.getAsBoolean(); }
            @Override public void toggle() { toggle.run(); }
            @Override public String bindName() { return id.startsWith("hud_") ? "" : SpiderClient.moduleBindName(id); }
            @Override public void bind(int keyCode) { if (!id.startsWith("hud_")) SpiderClient.setModuleBind(id, keyCode); }
        });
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
        g.fill(0, 0, width, height, 0x76060810);
        g.pose().pushMatrix();
        g.pose().scale(guiScale, guiScale);
        int w = uiWidth(), h = uiHeight();
        int mx = (int)uiX(mouseX), my = (int)uiY(mouseY);

        BanGuiRender.roundedOutline(g, 10, 8, w - 20, 24, 7, 0xA95A526C, 0xA91A1724);
        g.fill(10, 8, 13, 32, 0xFFB68CFF);
        BanGuiRender.drawString(g, font, "Banclient beta", 22, 16, 0xFFF1E9FF, true);
        int editorX = w - 208;
        drawRounded(g, editorX, 10, editorX + 88, 29, mx >= editorX && mx <= editorX + 88 && my >= 10 && my <= 29 ? 0xC45A477A : 0x96342A45);
        BanGuiRender.drawString(g, font, "HUD EDITOR", editorX + 8, 16, 0xFFF3E9FF, true);
        drawRounded(g, w - 108, 10, w - 80, 29, 0xA9342A45);
        BanGuiRender.drawCenteredString(g, font, "−", w - 94, 16, 0xFFF3E9FF);
        drawRounded(g, w - 74, 10, w - 46, 29, 0xA9342A45);
        BanGuiRender.drawCenteredString(g, font, "+", w - 60, 16, 0xFFF3E9FF);
        BanGuiRender.drawString(g, font, Math.round(guiScale * 100) + "%", w - 42, 16, 0xFFD8CDEB, true);

        if (w >= 820) {
            for (ThunderHackGuiPort.Category category : categories) category.render(g, font, mx, my);
        } else {
            drawRounded(g, SIDEBAR_X, 40, SIDEBAR_X + SIDEBAR_WIDTH, h - 12, 0x8E171522);
            g.fill(SIDEBAR_X, 40, SIDEBAR_X + 2, h - 12, 0xB851445F);
            BanGuiRender.drawString(g, font, "CATEGORIES", SIDEBAR_X + 10, 49, 0xFF9D92AE, true);
            for (int i = 0; i < CATEGORY_NAMES.length; i++) {
                int y = 66 + i * 31;
                boolean active = i == selectedCategory;
                boolean hover = mx >= SIDEBAR_X + 5 && mx <= SIDEBAR_X + SIDEBAR_WIDTH - 5 && my >= y && my <= y + 25;
                if (active || hover) drawRounded(g, SIDEBAR_X + 5, y, SIDEBAR_X + SIDEBAR_WIDTH - 5, y + 25, active ? 0xC43B304D : 0x8C2C2837);
                if (active) g.fill(SIDEBAR_X + 5, y + 4, SIDEBAR_X + 8, y + 21, 0xFFB68CFF);
                BanGuiRender.drawString(g, font, CATEGORY_NAMES[i], SIDEBAR_X + 15, y + 9, active ? 0xFFF3E9FF : 0xFFB8B0C4, true);
            }
            categories.get(selectedCategory).render(g, font, mx, my);
        }
        BanGuiRender.drawString(g, font, "ЛКМ — toggle  •  ПКМ — settings  •  СКМ — bind  •  колесо — scroll", 12, h - 9, 0xFFAAA0BA, true);
        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, delta);
    }

    private static void drawRounded(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        BanGuiRender.roundedRect(g, x1, y1, x2 - x1, y2 - y1, 5, color);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = uiX(event.x()), my = uiY(event.y());
        int w = uiWidth();
        if (event.button() == 0 && mx >= w - 208 && mx <= w - 120 && my >= 10 && my <= 29) {
            net.minecraft.client.Minecraft.getInstance().setScreen(new HudEditorScreen());
            return true;
        }
        if (event.button() == 0 && my >= 10 && my <= 29 && mx >= w - 108 && mx <= w - 46) { guiScale = Math.max(0.65f, Math.min(1.35f, guiScale + (mx < w - 80 ? -0.05f : 0.05f))); init(); return true; }
        if (w >= 820) {
            for (int i = categories.size() - 1; i >= 0; i--) {
                if (categories.get(i).mouseClicked(mx, my, event.button())) return true;
            }
        } else {
            if (event.button() == 0 && mx >= SIDEBAR_X && mx <= SIDEBAR_X + SIDEBAR_WIDTH && my >= 66 && my < 66 + CATEGORY_NAMES.length * 31) {
                int index = (int)((my - 66) / 31);
                if (index >= 0 && index < categories.size()) { selectedCategory = index; return true; }
            }
            if (categories.get(selectedCategory).mouseClicked(mx, my, event.button())) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (uiWidth() >= 820) for (ThunderHackGuiPort.Category category : categories) category.mouseDragged(uiX(event.x()), uiY(event.y()));
        else categories.get(selectedCategory).mouseDragged(uiX(event.x()), uiY(event.y()));
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        for (ThunderHackGuiPort.Category category : categories) category.mouseReleased(uiX(event.x()), uiY(event.y()), event.button());
        return super.mouseReleased(event);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        mouseX = uiX(mouseX); mouseY = uiY(mouseY);
        if (uiWidth() >= 820) {
            for (ThunderHackGuiPort.Category category : categories) {
                if (category.contains(mouseX, mouseY)) { category.scroll(vertical); return true; }
            }
        } else if (categories.get(selectedCategory).contains(mouseX, mouseY)) {
            categories.get(selectedCategory).scroll(vertical);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_MINUS || event.key() == GLFW.GLFW_KEY_KP_SUBTRACT) { guiScale = Math.max(0.65f, guiScale - 0.05f); init(); return true; }
        if (event.key() == GLFW.GLFW_KEY_EQUAL || event.key() == GLFW.GLFW_KEY_KP_ADD) { guiScale = Math.min(1.35f, guiScale + 0.05f); init(); return true; }
        if (uiWidth() >= 820) {
            for (ThunderHackGuiPort.Category category : categories) if (category.keyPressed(event.key())) return true;
        } else if (categories.get(selectedCategory).keyPressed(event.key())) return true;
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
