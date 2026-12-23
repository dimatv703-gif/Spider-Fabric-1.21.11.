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

    /** Each HUD element is an independent outlined translucent capsule. */
    private static void drawWidget(GuiGraphics g, int id, int x, int y, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        float scale = SCALE[id];
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        int plate = preview && !ENABLED[id] ? 0x80505060 : 0xA80B0D16;
        int border = 0xA05D6175;
        if (id == 0) {
            String nick = mc.player == null ? "Player" : mc.player.getName().getString();
            String server = mc.getCurrentServer() == null ? "SinglePlayer" : mc.getCurrentServer().ip;
            String shownNick = trim(nick, 18), shownServer = trim(server, 24);
            int titleW = hudWidth("Banclient beta") + 10;
            drawCapsule(g, 0, 0, titleW, 13, plate, border);
            g.drawString(mc.font, hudText("Banclient beta"), 5, 3, 0xFF42DCEB, false);
            int nickW = hudWidth(shownNick) + 10, serverW = hudWidth(shownServer) + 10;
            drawCapsule(g, 0, 16, nickW, 13, plate, border);
            drawCapsule(g, nickW + 4, 16, serverW, 13, plate, border);
            g.drawString(mc.font, hudText(shownNick), 5, 19, 0xFFF0EFF6, false);
            g.drawString(mc.font, hudText(shownServer), nickW + 9, 19, 0xFFBFC5D4, false);
            g.pose().popPose();
            return;
        }
        if (id == 1) {
            String value = String.format(Locale.ROOT, "%.2f t/s", tps);
            int titleW = hudWidth("TPS") + 10;
            drawCapsule(g, 0, 0, titleW, 13, plate, border);
            drawCapsule(g, titleW + 4, 0, hudWidth(value) + 10, 13, plate, border);
            g.drawString(mc.font, hudText("TPS"), 5, 3, 0xFF42DCEB, false);
            g.drawString(mc.font, hudText(value), titleW + 9, 3,
                    tps >= 18 ? 0xFFF0EFF6 : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777, false);
            g.pose().popPose();
            return;
        }
        List<String> lines = switch (id) {
            case 2 -> keybindLines();
            case 3 -> friendLines();
            default -> noticeLines();
        };
        String title = id == 2 ? "Keybinds" : id == 3 ? "Friends" : "Notifications";
        int titleW = hudWidth(title) + 10;
        drawCapsule(g, 0, 0, titleW, 13, plate, border);
        g.drawString(mc.font, hudText(title), 5, 3, 0xFF42DCEB, false);
        int row = 0;
        for (String line : lines) {
            int rowY = 16 + row * 13;
            int rowW = hudWidth(line) + 10;
            drawCapsule(g, 0, rowY, rowW, 12, plate, border);
            g.drawString(mc.font, hudText(line), 5, rowY + 2, 0xFFF0EFF6, false);
            row++;
        }
        g.pose().popPose();
    }

    private static void drawCapsule(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        drawRound(g, x, y, w, h, h / 2, border);
        drawRound(g, x + 1, y + 1, Math.max(1, w - 2), Math.max(1, h - 2), Math.max(2, h / 2 - 1), fill);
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
