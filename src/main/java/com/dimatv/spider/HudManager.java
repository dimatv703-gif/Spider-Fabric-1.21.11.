package com.dimatv.spider;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class HudManager {
    // Every item is a separate draggable HUD element.
    private static final String[] IDS = {"watermark", "nickname", "serverip", "tps", "keybinds", "friends", "notifications"};
    private static final String[] TITLES = {"Watermark", "Nickname", "Server IP", "TPS", "Keybinds", "Friends", "Notifications"};
    private static final boolean[] ENABLED = {true, true, true, true, true, true, true};
    private static final int[] X = {8, 92, 176, 292, 8, 8, 8};
    private static final int[] Y = {8, 8, 8, 8, 48, 96, 154};
    private static final float[] SCALE = {1f, 1f, 1f, 1f, 1f, 1f, 1f};
    private static final Deque<Notice> NOTICES = new ArrayDeque<>();
    private static long sampleStart, sampleGameTime = Long.MIN_VALUE;
    private static double tps = 20.0;
    private static final Set<String> PREVIOUS_ONLINE_FRIENDS = new LinkedHashSet<>();
    private static int dragging = -1, dragOffsetX, dragOffsetY;

    private record Notice(String text, long created) {}
    private HudManager() {}

    static void load(JsonObject json) {
        if (json == null) return;
        JsonObject widgets = json.has("hudWidgets") && json.get("hudWidgets").isJsonObject()
                ? json.getAsJsonObject("hudWidgets") : null;
        if (widgets == null) return;
        for (int i = 0; i < IDS.length; i++) {
            if (!widgets.has(IDS[i]) || !widgets.get(IDS[i]).isJsonObject()) continue;
            JsonObject item = widgets.getAsJsonObject(IDS[i]);
            ENABLED[i] = !item.has("enabled") || item.get("enabled").getAsBoolean();
            X[i] = item.has("x") ? item.get("x").getAsInt() : X[i];
            Y[i] = item.has("y") ? item.get("y").getAsInt() : Y[i];
            SCALE[i] = item.has("scale") ? Math.max(.65f, Math.min(1.8f, item.get("scale").getAsFloat())) : SCALE[i];
        }
    }

    static void save(JsonObject json) {
        JsonObject widgets = new JsonObject();
        for (int i = 0; i < IDS.length; i++) {
            JsonObject item = new JsonObject();
            item.addProperty("enabled", ENABLED[i]);
            item.addProperty("x", X[i]);
            item.addProperty("y", Y[i]);
            item.addProperty("scale", SCALE[i]);
            widgets.add(IDS[i], item);
        }
        json.add("hudWidgets", widgets);
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            sampleGameTime = Long.MIN_VALUE;
            sampleStart = 0;
            tps = 20.0;
            return;
        }
        long now = Util.getMillis();
        long gameTime = mc.level.getGameTime();
        if (sampleGameTime == Long.MIN_VALUE) {
            sampleGameTime = gameTime;
            sampleStart = now;
        } else if (now - sampleStart >= 1000) {
            long elapsed = Math.max(1, now - sampleStart);
            long ticks = Math.max(0, gameTime - sampleGameTime);
            tps = Math.max(0.0, Math.min(20.0, ticks * 1000.0 / elapsed));
            sampleGameTime = gameTime;
            sampleStart = now;
        }
        Set<String> currentOnline = new LinkedHashSet<>(FriendsManager.onlineFriends());
        for (String name : currentOnline) if (!PREVIOUS_ONLINE_FRIENDS.contains(name)) notify("Friend online: " + name);
        for (String name : PREVIOUS_ONLINE_FRIENDS) if (!currentOnline.contains(name)) notify("Friend offline: " + name);
        PREVIOUS_ONLINE_FRIENDS.clear();
        PREVIOUS_ONLINE_FRIENDS.addAll(currentOnline);
        long cutoff = now - 5500;
        while (!NOTICES.isEmpty() && NOTICES.peekFirst().created() < cutoff) NOTICES.removeFirst();
    }

    static void notify(String message) {
        if (message == null || message.isBlank()) return;
        NOTICES.addLast(new Notice(message, Util.getMillis()));
        while (NOTICES.size() > 5) NOTICES.removeFirst();
    }

    static boolean enabled(int index) { return index >= 0 && index < ENABLED.length && ENABLED[index]; }
    static void toggle(int index) {
        if (index < 0 || index >= ENABLED.length) return;
        ENABLED[index] = !ENABLED[index];
        notify(TITLES[index] + (ENABLED[index] ? " enabled" : " disabled"));
        SpiderClient.saveSettingsFromController();
    }
    static int x(int index) { return X[index]; }
    static int y(int index) { return Y[index]; }
    static void setX(int index, int value) { X[index] = Math.max(0, value); SpiderClient.saveSettingsFromController(); }
    static void setY(int index, int value) { Y[index] = Math.max(0, value); SpiderClient.saveSettingsFromController(); }
    static String title(int index) { return TITLES[index]; }
    static int count() { return IDS.length; }

    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        for (int i = 0; i < IDS.length; i++) if (ENABLED[i]) drawWidget(g, i, X[i], Y[i], false);
    }

    static void renderEditor(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < IDS.length; i++) {
            drawWidget(g, i, X[i], Y[i], true);
            int w = widgetWidth(i), h = widgetHeight(i);
            boolean hover = mouseX >= X[i] && mouseX <= X[i] + w && mouseY >= Y[i] && mouseY <= Y[i] + h;
            int outline = dragging == i ? 0xFFFFD66B : hover ? 0xFFFFFFFF : ENABLED[i] ? 0xFFB68CFF : 0xFF66616F;
            rectOutline(g, X[i] - 2, Y[i] - 2, w + 4, h + 4, outline);
            if (!ENABLED[i]) g.drawString(Minecraft.getInstance().font, "OFF", X[i] + w - 24, Y[i] + 4, 0xFFFF7777, false);
        }
    }

    private static String value(int id) {
        Minecraft mc = Minecraft.getInstance();
        return switch (id) {
            case 0 -> "BANCLIENT";
            case 1 -> mc.player == null ? "Player" : mc.player.getName().getString();
            case 2 -> mc.getCurrentServer() == null ? "Singleplayer" : mc.getCurrentServer().ip;
            case 3 -> String.format(Locale.ROOT, "%.2f", tps);
            default -> "";
        };
    }

    private static List<String> lines(int id) {
        if (id == 4) return limited(SpiderClient.hudKeybindLines(), 6);
        if (id == 5) return limited(FriendsManager.onlineFriends(), 6);
        if (id == 6) {
            List<String> out = new ArrayList<>();
            long now = Util.getMillis();
            for (Notice n : NOTICES) if (now - n.created() < 5000) out.add(n.text());
            return limited(out, 5);
        }
        return List.of();
    }

    private static List<String> limited(List<String> source, int max) {
        return source.subList(0, Math.min(max, source.size()));
    }

    private static int baseWidgetWidth(int id) {
        Minecraft mc = Minecraft.getInstance();
        if (id <= 3) {
            String text = value(id);
            String label = TITLES[id];
            return Math.max(mc.font.width(label), mc.font.width(text)) + 16;
        }
        int width = mc.font.width(TITLES[id]) + 16;
        List<String> content = lines(id);
        if (content.isEmpty()) {
            String empty = id == 5 ? "No friends online" : id == 4 ? "No active binds" : "No new notifications";
            return Math.max(width, mc.font.width(empty) + 16);
        }
        for (String line : content) width = Math.max(width, mc.font.width(line) + 16);
        return width;
    }

    private static int baseWidgetHeight(int id) {
        if (id <= 3) return 29;
        return 20 + Math.max(1, lines(id).size()) * 12;
    }
    private static int widgetWidth(int id) { return Math.round(baseWidgetWidth(id) * SCALE[id]); }
    private static int widgetHeight(int id) { return Math.round(baseWidgetHeight(id) * SCALE[id]); }

    /** Transparent HUD labels: only a crisp one-pixel outline, no filled panel. */
    private static void drawWidget(GuiGraphics g, int id, int x, int y, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        float scale = SCALE[id];
        g.pose().pushMatrix();
        g.pose().translate((float)x, (float)y);
        g.pose().scale(scale, scale);
        int width = baseWidgetWidth(id);
        int height = baseWidgetHeight(id);
        int border = preview && !ENABLED[id] ? 0xA0787888 : 0xCCB68CFF;
        int titleColor = 0xFFE0D0FF;
        int textColor = 0xFFF0F0F5;
        rectOutline(g, 0, 0, width, height, border);
        g.drawString(mc.font, TITLES[id].toUpperCase(Locale.ROOT), 7, 3, titleColor, false);
        if (id <= 3) {
            int color = id == 3 ? (tps >= 18 ? 0xFF9FE8C0 : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777) : textColor;
            g.drawString(mc.font, value(id), 7, 15, color, false);
        } else {
            List<String> content = lines(id);
            if (content.isEmpty()) {
                String empty = id == 5 ? "No friends online" : id == 4 ? "No active binds" : "No new notifications";
                g.drawString(mc.font, empty, 7, 16, 0xFF9292A0, false);
            } else {
                int row = 0;
                for (String line : content) {
                    g.drawString(mc.font, line, 7, 16 + row * 12, textColor, false);
                    row++;
                }
            }
        }
        g.pose().popMatrix();
    }

    private static void rectOutline(GuiGraphics g, int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) return;
        g.fill(x, y, x + width, y + 1, color);
        g.fill(x, y + height - 1, x + width, y + height, color);
        g.fill(x, y, x + 1, y + height, color);
        g.fill(x + width - 1, y, x + width, y + height, color);
    }

    static boolean beginDrag(double mx, double my) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            int w = widgetWidth(i), h = widgetHeight(i);
            if (mx >= X[i] && mx <= X[i] + w && my >= Y[i] && my <= Y[i] + h) {
                dragging = i;
                dragOffsetX = (int)mx - X[i];
                dragOffsetY = (int)my - Y[i];
                return true;
            }
        }
        return false;
    }

    static void dragTo(double mx, double my, int screenWidth, int screenHeight) {
        if (dragging < 0) return;
        int w = widgetWidth(dragging), h = widgetHeight(dragging);
        X[dragging] = Math.max(0, Math.min(screenWidth - w, (int)mx - dragOffsetX));
        Y[dragging] = Math.max(0, Math.min(screenHeight - h, (int)my - dragOffsetY));
    }

    static boolean resizeAt(double mx, double my, double amount) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            int w = widgetWidth(i), h = widgetHeight(i);
            if (mx >= X[i] && mx <= X[i] + w && my >= Y[i] && my <= Y[i] + h) {
                SCALE[i] = Math.max(.65f, Math.min(1.8f, SCALE[i] + (amount > 0 ? .1f : -.1f)));
                SpiderClient.saveSettingsFromController();
                return true;
            }
        }
        return false;
    }

    static void endDrag() {
        if (dragging >= 0) SpiderClient.saveSettingsFromController();
        dragging = -1;
    }
}
