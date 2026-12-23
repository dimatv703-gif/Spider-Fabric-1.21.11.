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

/**
 * BanClient ClickGUI using the ThunderHack Recode component hierarchy,
 * adapted to Minecraft 1.21.11 Mojang mappings.
 */
public final class ThunderHackClickGuiScreen extends Screen {
    private final List<ThunderHackGuiPort.Category> categories = new ArrayList<>();
    private static final float[] SAVED_X = new float[4], SAVED_Y = new float[4];
    private static final int[] SAVED_SCROLL = new int[4];
    private static final boolean[] SAVED_OPEN = {true, true, true, true}, HAS_SAVED_STATE = new boolean[4];

    public ThunderHackClickGuiScreen() {
        super(Component.literal("ThunderHack / BanClient"));
    }

    @Override protected void init() {
        categories.clear();
        boolean compact = width < 760;
        int columns = compact ? 2 : 4;
        int gap = 8;
        int categoryWidth = compact
                ? Math.max(170, (width - gap * 3) / 2)
                : Math.max(170, (width - gap * 5) / 4);
        int categoryHeight = compact ? Math.max(150, (height - 90) / 2) : Math.max(170, height - 76);
        int startX = Math.max(5, (width - (columns * categoryWidth + (columns - 1) * gap)) / 2);
        int startY = compact ? 34 : 40;

        categories.add(category("MOVEMENT", startX, startY, categoryWidth, categoryHeight)
                .add(module("Spider", "spider", SpiderClient::isEnabled, () -> SpiderClient.setEnabled(!SpiderClient.isEnabled()))
                        .add(mode("Mode", () -> SpiderClient.getMode().displayName(), SpiderClient::cycleMode))
                        .add(slider("Motion", SpiderClient::getMotion, v -> SpiderClient.changeMotion((float)(v - SpiderClient.getMotion())), .05, .8))
                        .add(slider("Jump height", SpiderClient::getJumpHeight, v -> SpiderClient.changeJumpHeight((float)(v - SpiderClient.getJumpHeight())), .42, .6)))
                .add(module("Fly", "fly", SpiderClient::isFlyEnabled, () -> SpiderClient.setFlyEnabled(!SpiderClient.isFlyEnabled()))
                        .add(mode("Mode", () -> SpiderClient.getFlyMode().label(), SpiderClient::cycleFlyMode))
                        .add(slider("Horizontal", SpiderClient::getFlySpeed, v -> SpiderClient.changeFlySpeed(v - SpiderClient.getFlySpeed()), .1, 2))
                        .add(slider("Vertical", SpiderClient::getVerticalSpeed, v -> SpiderClient.changeVerticalSpeed(v - SpiderClient.getVerticalSpeed()), .1, 2)))
                .add(module("AirWalk", "airwalk", SpiderClient::isAirWalkEnabled, () -> SpiderClient.setAirWalkEnabled(!SpiderClient.isAirWalkEnabled()))));

        categories.add(category("EXPLOIT", startX + (categoryWidth + gap), startY, categoryWidth, categoryHeight)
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

        categories.add(category("RENDER", compact ? startX : startX + 2 * (categoryWidth + gap), compact ? startY + categoryHeight + gap : startY, categoryWidth, categoryHeight)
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
                .add(module("StorageESP", "storage_esp", VisualModules::storageEsp, () -> VisualModules.toggle("storage"))
                        .add(slider("Radius", () -> VisualModules.storageRadius(), v -> VisualModules.changeStorageRadius((int)Math.round(v) - VisualModules.storageRadius()), 4, 16))
                        .add(toggle("Chests", VisualModules::storageChests, VisualModules::toggleStorageChests))
                        .add(toggle("Barrels", VisualModules::storageBarrels, VisualModules::toggleStorageBarrels))
                        .add(toggle("Shulkers", VisualModules::storageShulkers, VisualModules::toggleStorageShulkers))
                        .add(toggle("Utility", VisualModules::storageUtility, VisualModules::toggleStorageUtility))
                        .add(color("ESP color", VisualModules::storageColor, VisualModules::setStorageColor))));

        categories.add(category("WORLD", compact ? startX + categoryWidth + gap : startX + 3 * (categoryWidth + gap), compact ? startY + categoryHeight + gap : startY, categoryWidth, categoryHeight)
                .add(module("WorldTweaks", "world_tweaks", VisualModules::worldTweaks, () -> VisualModules.toggle("world"))
                        .add(slider("Time", () -> VisualModules.worldTime(), v -> VisualModules.changeWorldTime((int)Math.round(v) - VisualModules.worldTime()), 0, 23))
                        .add(mode("Weather", () -> weatherName(VisualModules.worldWeather()), VisualModules::cycleWorldWeather))
                        .add(toggle("Gamma override", VisualModules::gammaOverride, VisualModules::toggleGammaOverride))
                        .add(slider("Gamma", VisualModules::worldGamma, v -> VisualModules.changeWorldGamma(v - VisualModules.worldGamma()), .5, 1))
                        .add(toggle("Fog tint", VisualModules::worldTintEnabled, VisualModules::toggleWorldTint))
                        .add(color("Tint color", VisualModules::worldTint, VisualModules::setWorldTint))
                        .add(slider("Tint strength", VisualModules::worldTintStrength, v -> VisualModules.changeWorldTintStrength((float)(v - VisualModules.worldTintStrength())), 0, 1))));

        // Four category windows are kept independently draggable. On narrow screens
        // the windows wrap into two columns without changing the module hierarchy.
        for (int i = 0; i < categories.size(); i++) {
            ThunderHackGuiPort.Category category = categories.get(i);
            if (HAS_SAVED_STATE[i]) category.restoreState(SAVED_X[i], SAVED_Y[i], SAVED_SCROLL[i], SAVED_OPEN[i]);
            category.constrain(width, height);
        }
    }

    private ThunderHackGuiPort.Category category(String name, int x, int y, int w, int h) {
        return new ThunderHackGuiPort.Category(name, x, y, w, h);
    }

    @Override public void removed() {
        for (int i = 0; i < categories.size() && i < 4; i++) {
            ThunderHackGuiPort.Category category = categories.get(i);
            SAVED_X[i] = category.x();
            SAVED_Y[i] = category.y();
            SAVED_SCROLL[i] = category.scrollPosition();
            SAVED_OPEN[i] = category.isOpen();
            HAS_SAVED_STATE[i] = true;
        }
        super.removed();
    }

    private ThunderHackGuiPort.ModuleButton module(String name, String id,
            java.util.function.BooleanSupplier enabled, Runnable toggle) {
        return new ThunderHackGuiPort.ModuleButton(new ThunderHackGuiPort.ModuleAccess() {
            @Override public String name() { return name; }
            @Override public boolean enabled() { return enabled.getAsBoolean(); }
            @Override public void toggle() { toggle.run(); }
            @Override public String bindName() { return SpiderClient.moduleBindName(id); }
            @Override public void bind(int keyCode) { SpiderClient.setModuleBind(id, keyCode); }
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
        g.fill(0, 0, width, height, 0x66060910);
        g.fill(10, 8, width - 10, 29, 0xE61A1525);
        g.fill(10, 8, 13, 29, 0xFFB68CFF);
        g.drawString(font, "THUNDERHACK RECODE  /  BANCLIENT", 21, 15, 0xFFF1E9FF, false);
        g.drawString(font, "1.21.11", Math.max(20, width - 62), 15, 0xFF9B91AE, false);
        for (ThunderHackGuiPort.Category category : categories) category.render(g, font, mouseX, mouseY);
        g.drawString(font, "ЛКМ — toggle / перетаскивание  •  ПКМ — настройки / свернуть  •  СКМ — bind  •  колесо — прокрутка",
                12, height - 16, 0xFFAAA0BA, false);
        super.render(g, mouseX, mouseY, delta);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (ThunderHackGuiPort.Category category : categories)
            if (category.mouseClicked(mx, my, event.button())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        for (ThunderHackGuiPort.Category category : categories) {
            category.mouseDragged(event.x(), event.y());
            category.constrain(width, height);
        }
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        for (ThunderHackGuiPort.Category category : categories)
            category.mouseReleased(event.x(), event.y(), event.button());
        return super.mouseReleased(event);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        for (ThunderHackGuiPort.Category category : categories) {
            if (category.contains(mouseX, mouseY)) { category.scroll(vertical); return true; }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        for (ThunderHackGuiPort.Category category : categories)
            if (category.keyPressed(event.key())) return true;
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override public boolean isPauseScreen() { return false; }

    private static String particleName(int id) {
        return switch (id) {
            case 1 -> "Flame"; case 2 -> "Soul"; case 3 -> "Portal"; case 4 -> "Heart";
            case 5 -> "Enchant"; case 6 -> "Crit"; case 7 -> "Cloud"; case 8 -> "Totem";
            case 9 -> "Witch"; case 10 -> "Happy"; default -> "End Rod";
        };
    }

    private static String weatherName(int id) {
        return switch (id) { case 1 -> "Clear"; case 2 -> "Rain"; case 3 -> "Thunder"; default -> "Server"; };
    }
}
