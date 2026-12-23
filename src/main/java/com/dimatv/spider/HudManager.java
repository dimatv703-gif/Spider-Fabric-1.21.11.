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
    private static final int[] Y = {8, 34, 52, 70, 88};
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
        for (int i = 0; i < IDS.length; i++) if (ENABLED[i] && hasContent(i)) drawWidget(g, i, X[i], Y[i], false);
    }

    static void renderEditor(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < IDS.length; i++) {
            if (!hasContent(i)) continue;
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

    private static boolean hasContent(int id) {
        return id != 2 || !SpiderClient.hudKeybindLines().isEmpty();
    }

    private static int widgetWidth(int id) {
        Minecraft mc = Minecraft.getInstance();
        return switch (id) {
            case 0 -> {
                String nick = mc.player == null ? "Player" : mc.player.getName().getString();
                String server = mc.getCurrentServer() == null ? "SinglePlayer" : mc.getCurrentServer().ip;
                yield Math.max(100, Math.min(190, Math.max(mc.font.width("Banclient beta"), mc.font.width(nick) + mc.font.width(server) + 22) + 10));
            }
            case 1 -> Math.max(64, mc.font.width(String.format(Locale.ROOT, "%.2f t/s", tps)) + 10);
            case 2 -> { int width = 50; for (String line : SpiderClient.hudKeybindLines()) width = Math.max(width, mc.font.width(line) + 8); yield Math.min(150, width); }
            case 3 -> { int width = 48; for (String line : FriendsManager.onlineFriends()) width = Math.max(width, mc.font.width(line) + 8); yield Math.min(130, width); }
            default -> 118;
        };
    }

    private static List<String> keybindLines() {
        List<String> lines = SpiderClient.hudKeybindLines();
        return lines.subList(0, Math.min(6, lines.size()));
    }

    private static List<String> friendLines() {
        List<String> lines = FriendsManager.onlineFriends();
        return lines.subList(0, Math.min(6, lines.size()));
    }

    private static List<String> noticeLines() {
        List<String> lines = new ArrayList<>();
        long now = Util.getMillis();
        for (Notice notice : NOTICES) {
            if (now - notice.created() < 5000) lines.add(notice.text());
        }
        return lines.subList(0, Math.min(5, lines.size()));
    }

    private static int widgetHeight(int id) {
        return switch (id) {
            case 0 -> 18;
            case 1 -> 15;
            case 2 -> 17 + 12 * keybindLines().size();
            case 3 -> 17 + 12 * friendLines().size();
            default -> 17 + 12 * noticeLines().size();
        };
    }

    /**
     * ThunderHack small HUD proportions: 10-15px tall, rounded translucent plates,
     * no portrait/avatar and no oversized decorative blocks.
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
        int accent = ENABLED[id] ? 0xFF42DCEB : 0xFF89909E;
        int plate = preview && !ENABLED[id] ? 0x70404050 : 0x9E171923;
        int chip = 0x78232634;
        drawRound(g, x, y, w, h, 3, 0x48000000);
        drawRound(g, x, y, w, h, 3, plate);

        if (id == 0) {
            String playerName = mc.player == null ? "Player" : mc.player.getName().getString();
            String serverName = mc.getCurrentServer() == null ? "SinglePlayer" : mc.getCurrentServer().ip;
            drawRound(g, x + 2, y + 2, 70, 14, 3, chip);
            drawRound(g, x + 75, y + 2, 86, 14, 3, chip);
            drawRound(g, x + 166, y + 2, 82, 14, 3, chip);
            drawRound(g, x + 252, y + 2, 32, 14, 3, chip);
            g.drawString(font, "Banclient", x + 7, y + 5, 0xFF42DCEB, false);
            g.drawString(font, "beta", x + 48, y + 5, 0xFFF4F2FA, false);
            g.drawString(font, trim(playerName, 13), x + 81, y + 5, 0xFFF4F2FA, false);
            g.drawString(font, trim(serverName, 12), x + 172, y + 5, 0xFFF4F2FA, false);
            g.drawString(font, "F:" + mc.getFps(), x + 256, y + 5, 0xFFB9C4D8, false);
            return;
        }

        if (id == 1) {
            // Small server-stack glyph and separator, matching ThunderHack TPS counter proportions.
            drawRound(g, x + 3, y + 2, 12, 4, 1, 0xFFD8DCE8);
            drawRound(g, x + 3, y + 8, 12, 4, 1, 0xFFD8DCE8);
            g.fill(x + 6, y + 4, x + 8, y + 5, 0xFF50566A);
            g.fill(x + 6, y + 10, x + 8, y + 11, 0xFF50566A);
            g.fill(x + 19, y + 2, x + 20, y + 13, 0x668F91A7);
            int color = tps >= 18 ? 0xFFF4F2FA : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777;
            g.drawString(font, String.format(Locale.ROOT, "%.2f (20.0) t/s", tps), x + 25, y + 4, color, false);
            return;
        }

        String title = switch (id) {
            case 2 -> "Keybinds";
            case 3 -> "Friends";
            default -> "Notifications";
        };
        drawRound(g, x + 3, y + 2, w - 6, 13, 3, chip);
        g.drawString(font, title, x + 8, y + 5, accent, false);
        int row = 0;
        for (String line : lines) {
            int rowY = y + 17 + row * 12;
            drawRound(g, x + 3, rowY, w - 6, 11, 2, chip);
            if (id == 3) {
                g.drawString(font, trim(line, Math.max(8, (w - 30) / 6)), x + 8, rowY + 2, 0xFFF1EFF8, false);
                g.fill(x + w - 12, rowY + 4, x + w - 8, rowY + 8, 0xFF42E879);
            } else {
                g.fill(x + 8, rowY + 4, x + 10, rowY + 6, accent);
                g.drawString(font, trim(line, Math.max(8, (w - 24) / 6)), x + 14, rowY + 2, 0xFFF1EFF8, false);
            }
            row++;
        }
    }

    private static void drawRound(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
        int r = Math.min(radius, Math.min(w / 2, h / 2));
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) {
                double dy = r - row - 0.5;
                inset = r - (int)Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            } else if (row >= h - r) {
                double dy = row - (h - r) + 0.5;
                inset = r - (int)Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            }
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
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
