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
    private static final int[] X = {8, 8, 8, 8, 8};
    private static final int[] Y = {8, 92, 148, 204, 260};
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
            case 0 -> 430;
            case 1 -> 252;
            case 2 -> 244;
            case 3 -> 300;
            default -> 330;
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
            case 0 -> 72;
            case 1 -> 42;
            case 2 -> 20 + 14 * keybindLines().size();
            case 3 -> 20 + 14 * friendLines().size();
            default -> 20 + 14 * noticeLines().size();
        };
    }

    /**
     * CatLean-style HUD plates: near-black violet surfaces, vivid cyan labels,
     * horizontal information capsules and compact server-style TPS indicator.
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
        Minecraft mc = Minecraft.getInstance();
        int accent = ENABLED[id] ? 0xFF42DCEB : 0xFF687386;
        int bg = preview && !ENABLED[id] ? 0xD20A0B16 : 0xE80A0B16;

        g.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x55000000);
        g.fill(x, y, x + w, y + h, bg);
        g.fill(x, y, x + w, y + 1, 0xFF34334E);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF242338);
        g.fill(x, y, x + 1, y + h, 0xFF34334E);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF242338);
        g.fill(x + 2, y + 2, x + 4, y + h - 2, accent);

        if (id == 0) {
            g.fill(x + 12, y + 10, x + 64, y + 62, 0xFF24243A);
            g.drawCenteredString(font, "B", x + 38, y + 27, 0xFFF4F4FF);
            g.fill(x + 74, y + 7, x + 292, y + 34, 0xFF171725);
            g.drawString(font, "Banclient", x + 84, y + 13, 0xFF42E6F5, false);
            g.drawString(font, "beta", x + 164, y + 13, 0xFFF4F2FA, false);
            String playerName = mc.player == null ? "Player" : mc.player.getName().getString();
            String serverName = mc.getCurrentServer() == null ? "Singleplayer" : mc.getCurrentServer().ip;
            g.fill(x + 74, y + 39, x + 224, y + 66, 0xFF171725);
            g.fill(x + 230, y + 39, x + 390, y + 66, 0xFF171725);
            g.drawString(font, trim(playerName, 18), x + 84, y + 48, 0xFFF4F2FA, false);
            g.drawString(font, trim(serverName, 21), x + 240, y + 48, 0xFFF4F2FA, false);
            g.drawString(font, "FPS:" + mc.getFps(), x + 330, y + 14, 0xFFF4F2FA, false);
            return;
        }

        if (id == 1) {
            g.fill(x + 10, y + 9, x + 45, y + 19, 0xFF171725);
            g.fill(x + 10, y + 23, x + 45, y + 33, 0xFF171725);
            g.fill(x + 15, y + 13, x + 19, y + 15, 0xFFB7C7E8);
            g.fill(x + 15, y + 27, x + 19, y + 29, 0xFFB7C7E8);
            g.fill(x + 53, y + 7, x + 54, y + h - 7, 0xFF6B637C);
            int color = tps >= 18 ? 0xFFF4F2FA : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777;
            g.drawString(font, String.format(Locale.ROOT, "%.2f (20.0) t/s", tps), x + 65, y + 14, color, false);
            return;
        }

        String title = switch (id) {
            case 2 -> "Keybinds";
            case 3 -> "Friends";
            default -> "Notifications";
        };
        g.fill(x + 7, y + 5, x + w - 7, y + 22, 0xFF171725);
        g.drawString(font, title, x + 14, y + 10, 0xFF42DCEB, false);
        g.fill(x + w - 17, y + 11, x + w - 12, y + 16, accent);

        int row = 0;
        for (String line : lines) {
            int rowY = y + 25 + row * 14;
            g.fill(x + 8, rowY, x + w - 8, rowY + 13, 0xFF171725);
            if (id == 3) {
                g.drawString(font, trim(line, Math.max(8, (w - 42) / 6)), x + 16, rowY + 3, 0xFFF1EFF8, false);
                g.fill(x + w - 20, rowY + 4, x + w - 13, rowY + 11, 0xFF42E879);
            } else {
                g.fill(x + 13, rowY + 5, x + 16, rowY + 8, accent);
                g.drawString(font, trim(line, Math.max(8, (w - 36) / 6)), x + 22, rowY + 3, 0xFFF1EFF8, false);
            }
            row++;
        }
    }

    private static String trim(String value, int maxChars) {
        if (value == null) return "";
        if (value.length() <= maxChars) return value;
        return value.substring(0, Math.max(1, maxChars - 1)) + "…";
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
