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
    private static final boolean[] ENABLED = {true, false, false, false, true, false, true};
    private static final int[] X = {20, 190, 0, 760, 20, 764, 20};
    private static final int[] Y = {20, 20, 20, 20, 82, 120, 190};
    private static final float[] SCALE = {1f, 1f, 1f, 1f, 1f, 1f, 1f};
    private static final Deque<Notice> NOTICES = new ArrayDeque<>();
    private static final Deque<Notice> KEY_NOTICES = new ArrayDeque<>();
    private static long sampleStart, sampleGameTime = Long.MIN_VALUE;
    private static double tps = 20.0;
    private static final Set<String> PREVIOUS_ONLINE_FRIENDS = new LinkedHashSet<>();
    private static int dragging = -1, dragOffsetX, dragOffsetY;

    private record Notice(String text, long created) {}
    private HudManager() {}

    static void load(JsonObject json) {
        if (json == null) return;
        int layoutVersion = json.has("hudLayoutVersion") ? json.get("hudLayoutVersion").getAsInt() : 0;
        boolean modernLayout = layoutVersion >= 5;
        if (!modernLayout) {
            Minecraft mc = Minecraft.getInstance();
            int screenWidth = mc.getWindow().getGuiScaledWidth();
            int[] defaultX;
            int[] defaultY;
            if (screenWidth >= 760) {
                int rightX = Math.max(20, screenWidth - 250);
                defaultX = new int[]{20, 200, 320, rightX, 20, rightX, rightX};
                defaultY = new int[]{20, 20, 20, 20, 44, 120, 20};
            } else {
                int rightX = Math.max(12, screenWidth - 210);
                defaultX = new int[]{12, Math.max(150, screenWidth / 3), 12, rightX, 12, rightX, rightX};
                defaultY = new int[]{12, 12, 42, 42, 36, 90, 12};
            }
            System.arraycopy(defaultX, 0, X, 0, X.length);
            System.arraycopy(defaultY, 0, Y, 0, Y.length);
            for (int i = 0; i < SCALE.length; i++) SCALE[i] = screenWidth >= 760 ? 1f : .75f;
        }
        JsonObject widgets = json.has("hudWidgets") && json.get("hudWidgets").isJsonObject()
                ? json.getAsJsonObject("hudWidgets") : null;
        if (widgets != null) {
            for (int i = 0; i < IDS.length; i++) {
                if (!widgets.has(IDS[i]) || !widgets.get(IDS[i]).isJsonObject()) continue;
                JsonObject item = widgets.getAsJsonObject(IDS[i]);
                ENABLED[i] = !item.has("enabled") || item.get("enabled").getAsBoolean();
                if (modernLayout) {
                    X[i] = item.has("x") ? item.get("x").getAsInt() : X[i];
                    Y[i] = item.has("y") ? item.get("y").getAsInt() : Y[i];
                    SCALE[i] = item.has("scale") ? Math.max(.65f, Math.min(1.25f, item.get("scale").getAsFloat())) : SCALE[i];
                }
            }
        }
        // The unified watermark replaces the old separate nickname and server panels.
        // TPS and friends stay available as optional widgets, but are off in the compact preset.
        if (!modernLayout) {
            ENABLED[1] = false;
            ENABLED[2] = false;
            ENABLED[3] = false;
            ENABLED[5] = false;
        }
        Minecraft mc = Minecraft.getInstance();
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        for (int i = 0; i < IDS.length; i++) {
            X[i] = Math.max(0, Math.min(Math.max(0, screenWidth - widgetWidth(i)), X[i]));
            Y[i] = Math.max(0, Math.min(Math.max(0, screenHeight - widgetHeight(i)), Y[i]));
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
        json.addProperty("hudLayoutVersion", 5);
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
        long cutoff = now - 3000;
        while (!NOTICES.isEmpty() && NOTICES.peekFirst().created() < cutoff) NOTICES.removeFirst();
        while (!KEY_NOTICES.isEmpty() && KEY_NOTICES.peekFirst().created() < cutoff) KEY_NOTICES.removeFirst();
    }

    static void notify(String message) {
        if (message == null || message.isBlank()) return;
        NOTICES.addLast(new Notice(message, Util.getMillis()));
        while (NOTICES.size() > 3) NOTICES.removeFirst();
    }

    static void notifyKeybind(String message) {
        if (message == null || message.isBlank()) return;
        KEY_NOTICES.addLast(new Notice(message, Util.getMillis()));
        while (KEY_NOTICES.size() > 2) KEY_NOTICES.removeFirst();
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
        for (int i = 0; i < IDS.length; i++) {
            if (i == 1 || !ENABLED[i]) continue;
            if (i == 4 && lines(4).isEmpty()) continue;
            if (i == 6 && lines(6).isEmpty()) continue;
            drawWidget(g, i, X[i], Y[i], false);
        }
    }

    static void renderEditor(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < IDS.length; i++) {
            if (i == 1) continue;
            drawWidget(g, i, X[i], Y[i], true);
            int w = widgetWidth(i), h = widgetHeight(i);
            boolean hover = mouseX >= X[i] && mouseX <= X[i] + w && mouseY >= Y[i] && mouseY <= Y[i] + h;
            int marker = dragging == i ? 0xFFFFD66B : hover ? 0xFFE8E4FF : ENABLED[i] ? 0xFF9B7BFF : 0xFF77717F;
            // Four small corner marks replace the heavy full-card outline.
            int arm = Math.max(5, Math.min(9, w / 18));
            g.fill(X[i] - 1, Y[i] - 1, X[i] - 1 + arm, Y[i] + 1, marker);
            g.fill(X[i] - 1, Y[i] - 1, X[i] + 1, Y[i] - 1 + arm, marker);
            g.fill(X[i] + w - arm + 1, Y[i] - 1, X[i] + w + 1, Y[i] + 1, marker);
            g.fill(X[i] + w - 1, Y[i] - 1, X[i] + w + 1, Y[i] - 1 + arm, marker);
            g.fill(X[i] - 1, Y[i] + h - 1, X[i] - 1 + arm, Y[i] + h + 1, marker);
            g.fill(X[i] - 1, Y[i] + h - arm + 1, X[i] + 1, Y[i] + h + 1, marker);
            g.fill(X[i] + w - arm + 1, Y[i] + h - 1, X[i] + w + 1, Y[i] + h + 1, marker);
            g.fill(X[i] + w - 1, Y[i] + h - arm + 1, X[i] + w + 1, Y[i] + h + 1, marker);
            if (!ENABLED[i]) BanGuiRender.drawString(g, Minecraft.getInstance().font, "OFF", X[i] + w - 24, Y[i] + 4, 0xFFFF7777, false);
        }
    }

    private static String value(int id) {
        Minecraft mc = Minecraft.getInstance();
        return switch (id) {
            case 0 -> "BanClient";
            case 1 -> mc.player == null ? "Player" : mc.player.getName().getString();
            case 2 -> mc.getCurrentServer() == null ? "Singleplayer" : mc.getCurrentServer().ip;
            case 3 -> String.format(Locale.ROOT, "%.2f", tps);
            default -> "";
        };
    }

    private static List<String> lines(int id) {
        if (id == 4) {
            List<String> out = new ArrayList<>();
            long now = Util.getMillis();
            for (Notice n : KEY_NOTICES) if (now - n.created() < 2200) out.add(n.text());
            return limited(out, 2);
        }
        if (id == 5) return limited(FriendsManager.onlineFriends(), 6);
        if (id == 6) {
            List<String> out = new ArrayList<>();
            long now = Util.getMillis();
            for (Notice n : NOTICES) if (now - n.created() < 3000) out.add(n.text());
            return limited(out, 3);
        }
        return List.of();
    }

    private static List<String> limited(List<String> source, int max) {
        return source.subList(0, Math.min(max, source.size()));
    }

    private static int baseWidgetWidth(int id) {
        Minecraft mc = Minecraft.getInstance();
        if (id == 0) {
            String player = value(1);
            String address = value(2);
            int width = 24 + BanGuiRender.hudWidth(mc.font, "BanClient") + 30
                    + BanGuiRender.hudWidth(mc.font, player) + 24
                    + BanGuiRender.hudWidth(mc.font, address);
            return Math.max(150, Math.min(390, width));
        }
        if (id == 1) return 0;
        if (id == 2) return 0;
        if (id == 3) return 104;
        if (id == 4) {
            int width = 8;
            for (String line : lines(id)) width += BanGuiRender.vanillaWidth(mc.font, line) + 12;
            return Math.max(72, Math.min(320, width));
        }
        if (id == 5) { int width = 142; for (String n : lines(id)) width = Math.max(width, Math.min(220, BanGuiRender.vanillaWidth(mc.font, n) + 54)); return width; }
        int width = 130;
        for (String line : lines(id)) width = Math.max(width, Math.min(240, BanGuiRender.vanillaWidth(mc.font, line) + 30));
        return width;
    }

    private static int baseWidgetHeight(int id) {
        if (id == 0) return 20;
        if (id == 1 || id == 2) return 0;
        if (id == 3) return 38;
        if (id == 4) return 20;
        if (id == 5) return 47 + Math.max(1, Math.min(4, lines(id).size())) * 23;
        return Math.max(20, Math.min(3, lines(id).size()) * 22);
    }
    private static int widgetWidth(int id) { return Math.round(baseWidgetWidth(id) * SCALE[id]); }
    private static int widgetHeight(int id) { return Math.round(baseWidgetHeight(id) * SCALE[id]); }

    /** Seven independent HUD components with distinct layouts, not one repeated card template. */
    private static void drawWidget(GuiGraphics g, int id, int x, int y, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        g.pose().pushMatrix();
        g.pose().translate((float)x, (float)y);
        g.pose().scale(SCALE[id], SCALE[id]);
        int w = baseWidgetWidth(id);
        int h = baseWidgetHeight(id);
        int panel = preview && !ENABLED[id] ? 0xC70A0D15 : 0xF00B0E16;
        int text = 0xFFF0F2FA;
        int muted = 0xFF8993A8;

        // Each component has its own composition and visual hierarchy.
        switch (id) {
            case 0 -> { // Compact single-line watermark: BanClient beta / player / server.
                BanGuiRender.roundedRect(g, 0, 1, w, h, 5, 0xB90A0C13);
                g.fill(0, 4, 2, h - 3, 0xFF9A78F0);
                String playerName = value(1);
                String address = value(2);
                int maxAddress = Math.max(30, w - 34 - BanGuiRender.hudWidth(mc.font, "BanClient")
                        - BanGuiRender.hudWidth(mc.font, "beta") - BanGuiRender.hudWidth(mc.font, playerName) - 25);
                while (BanGuiRender.hudWidth(mc.font, address) > maxAddress && address.length() > 6)
                    address = address.substring(0, address.length() - 2) + "...";
                int tx = 9;
                BanGuiRender.drawString(g, mc.font, "BanClient", tx, 6, 0xFFF3F0FA, false);
                tx += BanGuiRender.hudWidth(mc.font, "BanClient") + 5;
                BanGuiRender.roundedRect(g, tx, 4, 25, 12, 3, 0xFF302442);
                BanGuiRender.drawCenteredString(g, mc.font, "beta", tx + 12, 6, 0xFFCAB1FF);
                tx += 31;
                BanGuiRender.drawString(g, mc.font, playerName, tx, 6, 0xFFE0DCEB, false);
                tx += BanGuiRender.hudWidth(mc.font, playerName) + 8;
                g.fill(tx, 5, tx + 1, 15, 0x665D6272);
                tx += 7;
                BanGuiRender.drawString(g, mc.font, address, tx, 6, 0xFF9FA9BC, false);
            }
            case 1 -> { /* Legacy nickname slot: identity is now part of the watermark. */ }
            case 2 -> { // Server — network status pill.
                BanGuiRender.roundedRect(g, 0, 3, w, h, 8, 0x50000000);
                BanGuiRender.roundedRect(g, 0, 0, w, h, 8, panel);
                BanGuiRender.roundedRect(g, 9, 9, 26, 26, 7, 0xFF142D38);
                g.fill(15, 14, 17, 16, 0xFF67E3E8);
                g.fill(25, 14, 27, 16, 0xFF67E3E8);
                g.fill(20, 27, 22, 29, 0xFF67E3E8);
                g.fill(16, 16, 21, 26, 0xFF67E3E8);
                g.fill(21, 16, 26, 26, 0xFF67E3E8);
                BanGuiRender.drawString(g, mc.font, "SERVER", 43, 7, muted, false);
                String address = value(id);
                while (BanGuiRender.vanillaWidth(mc.font, address) > w - 55 && address.length() > 5)
                    address = address.substring(0, address.length() - 2) + "...";
                BanGuiRender.drawVanillaString(g, mc.font, address, 43, 22, text, false);
                BanGuiRender.roundedRect(g, w - 14, 17, 5, 5, 3, 0xFF58D9A5);
            }
            case 3 -> { // TPS — numeric monitor with quality bar.
                BanGuiRender.roundedRect(g, 0, 3, w, h, 9, 0x50000000);
                BanGuiRender.roundedRect(g, 0, 0, w, h, 9, panel);
                BanGuiRender.drawString(g, mc.font, "SERVER TICKRATE", 11, 8, muted, false);
                int c = tps >= 18 ? 0xFF58D9C0 : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777;
                g.pose().pushMatrix();
                g.pose().translate(11f, 22f);
                g.pose().scale(2.15f, 2.15f);
                BanGuiRender.drawString(g, mc.font, String.format(Locale.ROOT, "%.1f", tps), 0, 0, c, false);
                g.pose().popMatrix();
                BanGuiRender.drawString(g, mc.font, "TPS", 78, 31, muted, false);
                BanGuiRender.roundedRect(g, 11, h - 12, w - 22, 3, 2, 0xFF283142);
                BanGuiRender.roundedRect(g, 11, h - 12, Math.max(1, (int)((w - 22) * Math.min(1.0, tps / 20.0))), 3, 2, c);
            }
            case 4 -> { // Temporary key-press chips, shown only after a bound module is toggled.
                List<String> rows = lines(id);
                if (rows.isEmpty() && preview) {
                    BanGuiRender.roundedRect(g, 0, 1, w, h, 4, 0x880A0C13);
                    BanGuiRender.drawVanillaString(g, mc.font, "KEYBIND TOAST", 8, 6, muted, false);
                } else {
                    int tx = 0;
                    for (String line : rows) {
                        int chipW = BanGuiRender.vanillaWidth(mc.font, line) + 12;
                        if (tx + chipW > w) break;
                        BanGuiRender.roundedRect(g, tx, 1, chipW, 17, 4, 0xB90A0C13);
                        g.fill(tx, 4, tx + 2, 15, 0xFF9A78F0);
                        BanGuiRender.drawVanillaString(g, mc.font, line, tx + 7, 6, text, false);
                        tx += chipW + 4;
                    }
                }
            }
            case 5 -> { // Friends — live roster with clear online indicators.
                BanGuiRender.roundedRect(g, 0, 3, w, h, 8, 0x50000000);
                BanGuiRender.roundedRect(g, 0, 0, w, h, 8, panel);
                BanGuiRender.drawString(g, mc.font, "FRIENDS", 11, 8, text, false);
                List<String> friends = lines(id);
                BanGuiRender.roundedRect(g, w - 39, 7, 28, 15, 5, 0x243CCB91);
                BanGuiRender.drawCenteredString(g, mc.font, String.valueOf(FriendsManager.onlineFriends().size()), w - 25, 11, 0xFF65D9A8);
                if (friends.isEmpty()) {
                    BanGuiRender.drawVanillaString(g, mc.font, "Nobody online", 11, 29, muted, false);
                } else {
                    int row = 0;
                    for (String name : friends) {
                        if (row >= 4) break;
                        int yy = 27 + row * 23;
                        BanGuiRender.roundedRect(g, 10, yy - 2, 18, 18, 9, 0xFF2C2940);
                        String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
                        BanGuiRender.drawVanillaCenteredString(g, mc.font, initial, 19, yy + 3, 0xFFD7C8FF);
                        BanGuiRender.roundedRect(g, 25, yy + 11, 5, 5, 3, 0xFF58D9A5);
                        String shown = name;
                        while (BanGuiRender.vanillaWidth(mc.font, shown) > w - 48 && shown.length() > 4)
                            shown = shown.substring(0, shown.length() - 2) + "...";
                        BanGuiRender.drawVanillaString(g, mc.font, shown, 36, yy + 2, text, false);
                        row++;
                    }
                }
                BanGuiRender.drawVanillaString(g, mc.font, friends.size() + " online / " + FriendsManager.all().size() + " friends",
                        11, h - 13, muted, false);
            }
            default -> { // Timed toast messages: visible only while an event is recent.
                List<String> rows = lines(id);
                long now = Util.getMillis();
                if (rows.isEmpty() && preview) {
                    BanGuiRender.roundedRect(g, 0, 1, w, h, 4, 0x880A0C13);
                    BanGuiRender.drawVanillaString(g, mc.font, "TOAST PREVIEW", 8, 6, muted, false);
                }
                int row = 0;
                for (Notice notice : NOTICES) {
                    long age = now - notice.created();
                    if (age >= 3000 || row >= 3) continue;
                    String shown = notice.text();
                    while (BanGuiRender.vanillaWidth(mc.font, shown) > w - 30 && shown.length() > 5)
                        shown = shown.substring(0, shown.length() - 2) + "...";
                    float fade = age > 2400 ? (3000f - age) / 600f : 1f;
                    int alpha = Math.max(0, Math.min(255, (int)(220 * fade)));
                    int bg = (alpha << 24) | 0x0A0C13;
                    BanGuiRender.roundedRect(g, 0, row * 22, w, 19, 4, bg);
                    g.fill(0, row * 22 + 4, 2, row * 22 + 15, (Math.max(0, Math.min(255, (int)(245 * fade))) << 24) | 0x9A78F0);
                    BanGuiRender.drawVanillaString(g, mc.font, shown, 8, row * 22 + 6,
                            (Math.max(0, Math.min(255, (int)(255 * fade))) << 24) | 0xF0F2FA, false);
                    row++;
                }
            }
        }
        if (preview && id != 4 && id != 6 && !ENABLED[id]) {
            BanGuiRender.roundedRect(g, w - 35, 3, 28, 14, 4, 0xCC7A2938);
            BanGuiRender.drawVanillaCenteredString(g, mc.font, "OFF", w - 21, 6, 0xFFFFFFFF);
        }
        g.pose().popMatrix();
    }

    static boolean toggleAt(double mx, double my) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            if (i == 1) continue;
            int w = widgetWidth(i), h = widgetHeight(i);
            if (mx >= X[i] && mx <= X[i] + w && my >= Y[i] && my <= Y[i] + h) {
                toggle(i);
                return true;
            }
        }
        return false;
    }

    static boolean beginDrag(double mx, double my) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            if (i == 1) continue;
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
        int nx = Math.round(((int)mx - dragOffsetX) / 4f) * 4;
        int ny = Math.round(((int)my - dragOffsetY) / 4f) * 4;
        // Sticky alignment, like ThunderHack's HUD editor: align edges and baselines.
        for (int i = 0; i < IDS.length; i++) {
            if (i == dragging || i == 1) continue;
            int ow = widgetWidth(i), oh = widgetHeight(i);
            if (Math.abs(nx - X[i]) < 7) nx = X[i];
            if (Math.abs(nx + w - X[i] - ow) < 7) nx = X[i] + ow - w;
            if (Math.abs(nx + w - X[i]) < 7) nx = X[i] - w;
            if (Math.abs(nx - X[i] - ow) < 7) nx = X[i] + ow;
            if (Math.abs(ny - Y[i]) < 7) ny = Y[i];
            if (Math.abs(ny + h - Y[i] - oh) < 7) ny = Y[i] + oh - h;
            if (Math.abs(ny + h - Y[i]) < 7) ny = Y[i] - h;
            if (Math.abs(ny - Y[i] - oh) < 7) ny = Y[i] + oh;
        }
        if (Math.abs(nx) < 8) nx = 0;
        if (Math.abs(ny) < 8) ny = 0;
        if (Math.abs(screenWidth - nx - w) < 8) nx = screenWidth - w;
        if (Math.abs(screenHeight - ny - h) < 8) ny = screenHeight - h;
        X[dragging] = Math.max(0, Math.min(screenWidth - w, nx));
        Y[dragging] = Math.max(0, Math.min(screenHeight - h, ny));
    }

    static boolean resizeAt(double mx, double my, double amount) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            if (i == 1) continue;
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
