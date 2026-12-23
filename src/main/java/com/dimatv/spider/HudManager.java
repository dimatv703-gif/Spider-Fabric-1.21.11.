package com.dimatv.spider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.util.Util;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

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
    private static final float[] SCALE = {1f, 1f, 1f, 1f, 1f};
    private static final Identifier HUD_FONT = Identifier.fromNamespaceAndPath("banclient", "hud");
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

    private static int baseWidgetWidth(int id) {
        Minecraft mc = Minecraft.getInstance();
        return switch (id) {
            case 0 -> {
                String nick = mc.player == null ? "Player" : mc.player.getName().getString();
                String server = mc.getCurrentServer() == null ? "SinglePlayer" : mc.getCurrentServer().ip;
                int row = hudWidth(nick) + hudWidth(server) + 18;
                yield Math.max(hudWidth("Banclient beta") + 10, row);
            }
            case 1 -> hudWidth("TPS") + hudWidth(String.format(Locale.ROOT, "%.2f t/s", tps)) + 24;
            case 2 -> { int w = hudWidth("Keybinds") + 10; for (String line : keybindLines()) w = Math.max(w, hudWidth(line) + 10); yield w; }
            case 3 -> { int w = hudWidth("Friends") + 10; for (String line : friendLines()) w = Math.max(w, hudWidth(line) + 10); yield w; }
            default -> { int w = hudWidth("Notifications") + 10; for (String line : noticeLines()) w = Math.max(w, hudWidth(line) + 10); yield w; }
        };
    }

    private static int widgetWidth(int id) { return Math.round(baseWidgetWidth(id) * SCALE[id]); }
    private static int widgetHeight(int id) { return Math.round(baseWidgetHeight(id) * SCALE[id]); }
    private static int baseWidgetHeight(int id) {
        return switch (id) {
            case 0 -> 30;
            case 1 -> 15;
            case 2 -> 15 + keybindLines().size() * 13;
            case 3 -> 15 + friendLines().size() * 13;
            default -> 15 + noticeLines().size() * 13;
        };
    }
    private static Component hudText(String value) { return Component.literal(value).withStyle(style -> style.withFont(HUD_FONT)); }
    private static int hudWidth(String value) { return Minecraft.getInstance().font.width(hudText(value)); }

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
            case 0 -> 24;
            case 1 -> 15;
            case 2 -> Math.max(12, keybindLines().size() * 12);
            case 3 -> Math.max(12, friendLines().size() * 12);
            default -> Math.max(12, noticeLines().size() * 12);
        };
    }

    /** Small separate translucent HUD elements, with no FPS or decorative frames. */
    private static void drawWidget(GuiGraphics g, int id, int x, int y, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        var font = mc.font;
        List<String> lines = switch (id) {
            case 2 -> keybindLines();
            case 3 -> friendLines();
            case 4 -> noticeLines();
            default -> List.of();
        };
        int w = widgetWidth(id), h = widgetHeight(id);
        int plate = preview && !ENABLED[id] ? 0x50303040 : 0x78090A10;
        if (id == 0) {
            String nick = mc.player == null ? "Player" : mc.player.getName().getString();
            String server = mc.getCurrentServer() == null ? "SinglePlayer" : mc.getCurrentServer().ip;
            drawRound(g, x, y, w, h, 4, plate);
            g.drawString(font, "Banclient beta", x + 5, y + 2, 0xFF42DCEB, false);
            g.drawString(font, trim(nick, 16), x + 5, y + 13, 0xFFF0EFF6, false);
            String shownServer = trim(server, 22);
            g.drawString(font, shownServer, x + w - font.width(shownServer) - 5, y + 13, 0xFFBFC5D4, false);
            return;
        }
        if (id == 1) {
            String value = String.format(Locale.ROOT, "%.2f t/s", tps);
            drawRound(g, x, y, w, h, 4, plate);
            g.drawString(font, value, x + 5, y + 4, tps >= 18 ? 0xFFF0EFF6 : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777, false);
            return;
        }
        int row = 0;
        for (String line : lines) {
            int rowY = y + row * 12;
            drawRound(g, x, rowY, w, 11, 3, plate);
            g.drawString(font, trim(line, Math.max(6, (w - 8) / 6)), x + 4, rowY + 2, id == 3 ? 0xFFF0EFF6 : 0xFFBFC5D4, false);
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
