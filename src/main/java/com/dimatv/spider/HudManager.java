package com.dimatv.spider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;

final class HudManager {
    private static final String[] IDS = {"watermark", "tps", "keybinds", "friends", "notifications"};
    private static final String[] TITLES = {"Watermark", "TPS", "Keybinds", "Friends", "Notifications"};
    private static final boolean[] ENABLED = {true, true, true, true, true};
    private static final int[] X = {8, 8, 8, 190, 190};
    private static final int[] Y = {8, 38, 68, 8, 150};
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
        }
    }

    static void save(JsonObject json) {
        JsonObject widgets = new JsonObject();
        for (int i = 0; i < IDS.length; i++) {
            JsonObject item = new JsonObject();
            item.addProperty("enabled", ENABLED[i]);
            item.addProperty("x", X[i]);
            item.addProperty("y", Y[i]);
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
        for (String name : currentOnline) {
            if (!PREVIOUS_ONLINE_FRIENDS.contains(name)) notify("Friend online: " + name);
        }
        for (String name : PREVIOUS_ONLINE_FRIENDS) {
            if (!currentOnline.contains(name)) notify("Friend offline: " + name);
        }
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

    static boolean enabled(int index) { return ENABLED[index]; }
    static void toggle(int index) {
        ENABLED[index] = !ENABLED[index];
        notify(TITLES[index] + (ENABLED[index] ? " enabled" : " disabled"));
        SpiderClient.saveSettingsFromController();
    }
    static int x(int index) { return X[index]; }
    static int y(int index) { return Y[index]; }
    static void setX(int index, int value) { X[index] = Math.max(0, value); SpiderClient.saveSettingsFromController(); }
    static void setY(int index, int value) { Y[index] = Math.max(0, value); SpiderClient.saveSettingsFromController(); }
    static String title(int index) { return TITLES[index]; }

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
            g.fill(X[i] - 2, Y[i] - 2, X[i] + w + 2, Y[i], outline);
            g.fill(X[i] - 2, Y[i] + h, X[i] + w + 2, Y[i] + h + 2, outline);
            g.fill(X[i] - 2, Y[i], X[i], Y[i] + h, outline);
            g.fill(X[i] + w, Y[i], X[i] + w + 2, Y[i] + h, outline);
            if (!ENABLED[i]) g.drawString(Minecraft.getInstance().font, "OFF", X[i] + w - 24, Y[i] + 4, 0xFFFF7777, false);
        }
    }

    private static int widgetWidth(int id) {
        return switch (id) {
            case 0 -> 132;
            case 1 -> 104;
            case 2 -> 174;
            case 3 -> 154;
            default -> 190;
        };
    }

    private static List<String> keybindLines() {
        List<String> lines = SpiderClient.hudKeybindLines();
        if (lines.isEmpty()) lines.add("No active modules");
        return lines.subList(0, Math.min(6, lines.size()));
    }

    private static List<String> friendLines() {
        List<String> lines = FriendsManager.onlineFriends();
        if (lines.isEmpty()) lines.add("No friends online");
        return lines.subList(0, Math.min(6, lines.size()));
    }

    private static List<String> noticeLines() {
        List<String> lines = new ArrayList<>();
        long now = Util.getMillis();
        for (Notice notice : NOTICES) {
            if (now - notice.created() < 5000) lines.add(notice.text());
        }
        if (lines.isEmpty()) lines.add("No recent notifications");
        return lines.subList(0, Math.min(5, lines.size()));
    }

    private static int widgetHeight(int id) {
        return switch (id) {
            case 0 -> 22;
            case 1 -> 36;
            case 2 -> 20 + 14 * keybindLines().size();
            case 3 -> 20 + 14 * friendLines().size();
            default -> 20 + 14 * noticeLines().size();
        };
    }

    /**
     * Compact CatLean-inspired HUD plates: dark blue-gray surfaces, fine borders,
     * restrained accent color and short rows instead of oversized title cards.
     */
    private static void drawWidget(GuiGraphics g, int id, int x, int y, boolean preview) {
        List<String> lines = switch (id) {
            case 2 -> keybindLines();
            case 3 -> friendLines();
            case 4 -> noticeLines();
            default -> List.of();
        };
        int w = widgetWidth(id), h = widgetHeight(id);
        var font = Minecraft.getInstance().font;
        int accent = ENABLED[id] ? 0xFF8DA8D8 : 0xFF687386;
        int bg = preview && !ENABLED[id] ? 0xB70A101A : 0xD90A101A;

        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x44000000);
        g.fill(x, y, x + w, y + h, bg);
        g.fill(x, y, x + w, y + 1, 0xFF46566D);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF273448);
        g.fill(x, y, x + 1, y + h, 0xFF46566D);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF273448);
        g.fill(x + 1, y + 1, x + 3, y + h - 1, accent);

        if (id == 0) {
            g.drawString(font, "Banclient beta", x + 9, y + 7, 0xFFF0F3F8, false);
            g.fill(x + w - 10, y + 8, x + w - 6, y + 12, accent);
            return;
        }

        if (id == 1) {
            g.drawString(font, "TPS", x + 9, y + 6, 0xFFB7C4D8, false);
            int color = tps >= 18 ? 0xFF8BE0A2 : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777;
            g.drawString(font, String.format(Locale.ROOT, "%.1f", tps), x + 9, y + 19, color, false);
            g.drawString(font, tps >= 18 ? "Stable" : tps >= 14 ? "Warning" : "Low",
                    x + w - 43, y + 20, 0xFF91A0B7, false);
            return;
        }

        String title = switch (id) {
            case 2 -> "Keybinds";
            case 3 -> "Friends";
            default -> "Notifications";
        };
        g.fill(x + 3, y + 1, x + w - 2, y + 17, 0xB91B2738);
        g.drawString(font, title, x + 8, y + 5, 0xFFE0E7F1, false);
        g.fill(x + w - 10, y + 6, x + w - 6, y + 10, accent);

        int row = 0;
        for (String line : lines) {
            int rowY = y + 19 + row * 14;
            if ((row & 1) == 0) g.fill(x + 4, rowY, x + w - 3, rowY + 13, 0x181D2B3D);
            g.fill(x + 8, rowY + 5, x + 10, rowY + 7, accent);
            String clipped = line;
            int maxWidth = w - 24;
            while (!clipped.isEmpty() && font.width(clipped) > maxWidth) {
                clipped = clipped.substring(0, clipped.length() - 1);
            }
            if (!clipped.equals(line) && clipped.length() > 1) {
                clipped = clipped.substring(0, clipped.length() - 1) + "…";
            }
            g.drawString(font, clipped, x + 15, rowY + 3, 0xFFD8E0EB, false);
            row++;
        }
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

    static void endDrag() {
        if (dragging >= 0) SpiderClient.saveSettingsFromController();
        dragging = -1;
    }
}
