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
    private static final int[] X = {20, 190, 0, 760, 20, 764, 20};
    private static final int[] Y = {20, 20, 20, 20, 82, 120, 190};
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
        boolean currentLayout = json.has("hudLayoutVersion") && json.get("hudLayoutVersion").getAsInt() == 2;
        if (!currentLayout) {
            Minecraft mc = Minecraft.getInstance();
            int screenWidth = mc.getWindow().getGuiScaledWidth();
            int[] defaultX;
            int[] defaultY;
            if (screenWidth >= 760) {
                int rightX = Math.max(20, screenWidth - 150);
                defaultX = new int[]{20, 200, 320, rightX, 20, rightX, 20};
                defaultY = new int[]{20, 20, 20, 20, 82, 120, 190};
            } else {
                int rightX = Math.max(12, screenWidth - 142);
                defaultX = new int[]{12, Math.max(150, screenWidth / 3), 12, rightX, 12, rightX, 12};
                defaultY = new int[]{12, 12, 62, 62, 130, 130, 175};
            }
            System.arraycopy(defaultX, 0, X, 0, X.length);
            System.arraycopy(defaultY, 0, Y, 0, Y.length);
            for (int i = 0; i < SCALE.length; i++) SCALE[i] = screenWidth >= 760 ? 1f : .75f;
        }
        JsonObject widgets = json.has("hudWidgets") && json.get("hudWidgets").isJsonObject()
                ? json.getAsJsonObject("hudWidgets") : null;
        if (widgets == null || !currentLayout) return;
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
        json.addProperty("hudLayoutVersion", 2);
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
        if (id == 0) return 154;
        if (id == 1) return Math.max(148, Math.min(196, BanGuiRender.hudWidth(mc.font, value(id)) + 48));
        if (id == 2) return Math.max(156, Math.min(238, BanGuiRender.hudWidth(mc.font, value(id)) + 48));
        if (id == 3 || id == 5) return 130;
        int width = Math.max(130, BanGuiRender.hudWidth(mc.font, TITLES[id]) + 24);
        for (String line : lines(id)) width = Math.max(width, Math.min(210, BanGuiRender.hudWidth(mc.font, line) + 24));
        return width;
    }

    private static int baseWidgetHeight(int id) {
        if (id == 0) return 54;
        if (id == 1 || id == 2) return 48;
        if (id == 3) return 72;
        if (id == 5) return lines(id).isEmpty() ? 60 : 38 + Math.min(4, lines(id).size()) * 24;
        return 24 + Math.max(1, lines(id).size()) * 13;
    }
    private static int widgetWidth(int id) { return Math.round(baseWidgetWidth(id) * SCALE[id]); }
    private static int widgetHeight(int id) { return Math.round(baseWidgetHeight(id) * SCALE[id]); }

    /** Independent HUD cards: each has its own frame, accent and visual identity. */
    private static void drawWidget(GuiGraphics g, int id, int x, int y, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        float scale = SCALE[id];
        g.pose().pushMatrix();
        g.pose().translate((float)x, (float)y);
        g.pose().scale(scale, scale);
        int width = baseWidgetWidth(id);
        int height = baseWidgetHeight(id);
        // Flat translucent surface, soft shadow and one restrained accent: no thick outline.
        int fill = preview && !ENABLED[id] ? 0xA90A0C12 : 0xE20B0E16;
        BanGuiRender.roundedRect(g, 0, 2, width, height, 7, 0x35000000);
        BanGuiRender.roundedRect(g, 0, 0, width, height, 7, fill);
        int accent = switch (id) {
            case 0, 1 -> 0xFF9B7BFF;
            case 2 -> 0xFF55D9E8;
            case 3 -> 0xFF62D6B0;
            case 4 -> 0xFFB28CFF;
            case 5 -> 0xFF62D6B0;
            default -> 0xFFFFB86B;
        };
        BanGuiRender.roundedRect(g, 10, 0, Math.min(width - 20, 26), 2, 1, accent);

        if (id == 0) {
            // Watermark: compact brand plaque, deliberately unlike the two data widgets.
            BanGuiRender.roundedRect(g, 0, 0, 3, height, 1, 0xFF9A72FF);
            BanGuiRender.roundedRect(g, 12, 10, 32, 32, 7, 0xFF7650D8);
            BanGuiRender.roundedRect(g, 14, 12, 28, 28, 5, 0xFF172235);
            BanGuiRender.drawCenteredString(g, mc.font, "B", 28, 20, 0xFFFFFFFF);
            BanGuiRender.drawString(g, mc.font, "BanClient", 53, 12, 0xFFF4F2FF, false);
            BanGuiRender.roundedRect(g, 111, 12, 31, 14, 4, 0x332DCAFF);
            BanGuiRender.drawCenteredString(g, mc.font, "BETA", 126, 15, 0xFF67DFFF);
            BanGuiRender.drawString(g, mc.font, "FABRIC CLIENT", 53, 30, 0xFF8994AA, false);
        } else if (id == 1) {
            // Nickname: dedicated player identity card with its own violet marker.
            BanGuiRender.roundedRect(g, 10, 10, 28, 28, 6, 0xFF25213A);
            BanGuiRender.roundedRect(g, 10, 10, 2, 28, 1, 0xFFB18AFF);
            BanGuiRender.drawCenteredString(g, mc.font, "P", 25, 20, 0xFFD8C8FF);
            BanGuiRender.drawString(g, mc.font, "PLAYER", 47, 8, 0xFF929BB0, false);
            String text = value(id);
            int maxWidth = width - 59;
            while (BanGuiRender.hudWidth(mc.font, text) > maxWidth && text.length() > 4)
                text = text.substring(0, text.length() - 2) + "…";
            BanGuiRender.drawString(g, mc.font, text, 47, 25, 0xFFF2F3FA, false);
        } else if (id == 2) {
            // Server address: cyan network marker and a separate, wider frame.
            BanGuiRender.roundedRect(g, 10, 10, 28, 28, 6, 0xFF142D38);
            BanGuiRender.roundedRect(g, 10, 10, 2, 28, 1, 0xFF48D7E8);
            g.fill(17, 16, 19, 18, 0xFF75E8F0);
            g.fill(29, 16, 31, 18, 0xFF75E8F0);
            g.fill(23, 28, 25, 30, 0xFF75E8F0);
            g.fill(18, 18, 24, 27, 0xFF75E8F0);
            g.fill(24, 18, 30, 27, 0xFF75E8F0);
            BanGuiRender.drawString(g, mc.font, "SERVER", 47, 8, 0xFF7FAAB3, false);
            String text = value(id);
            int maxWidth = width - 59;
            while (BanGuiRender.hudWidth(mc.font, text) > maxWidth && text.length() > 4)
                text = text.substring(0, text.length() - 2) + "…";
            BanGuiRender.drawString(g, mc.font, text, 47, 25, 0xFFE0F8FA, false);
        } else if (id == 3) {
            BanGuiRender.drawString(g, mc.font, "TPS", 13, 10, 0xFF929BB0, false);
            g.pose().pushMatrix();
            g.pose().translate(13f, 22f);
            g.pose().scale(2.0f, 2.0f);
            int tpsColor = tps >= 18 ? 0xFF58D9C0 : tps >= 14 ? 0xFFFFC56E : 0xFFFF7777;
            BanGuiRender.drawString(g, mc.font, String.format(Locale.ROOT, "%.1f", tps), 0, 0, tpsColor, false);
            g.pose().popMatrix();
            BanGuiRender.roundedRect(g, 13, 57, width - 26, 3, 1, 0x303C4658);
            BanGuiRender.roundedRect(g, 13, 57, Math.max(1, (int)((width - 26) * Math.min(1.0, tps / 20.0))), 3, 1, 0xFF58D9C0);
        } else if (id == 5) {
            BanGuiRender.drawString(g, mc.font, "FRIENDS ONLINE", 12, 9, 0xFF929BB0, false);
            List<String> friends = lines(id);
            int row = 0;
            for (String name : friends) {
                if (row >= 4) break;
                int ry = 25 + row * 24;
                BanGuiRender.roundedRect(g, 12, ry - 2, 19, 19, 5, 0xFF29243D);
                BanGuiRender.drawCenteredString(g, mc.font, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT),
                        21, ry + 3, 0xFFD8C8FF);
                BanGuiRender.roundedRect(g, 26, ry + 12, 6, 6, 3, 0xFF58D9A5);
                String shown = name;
                while (BanGuiRender.hudWidth(mc.font, shown) > width - 48 && shown.length() > 4)
                    shown = shown.substring(0, shown.length() - 2) + "…";
                BanGuiRender.drawString(g, mc.font, shown, 38, ry + 4, 0xFFE3E7F0, false);
                row++;
            }
            if (friends.isEmpty()) BanGuiRender.drawString(g, mc.font, "No friends online", 12, 27, 0xFF929BB0, false);
            String count = friends.size() + " / " + FriendsManager.all().size();
            BanGuiRender.drawString(g, mc.font, count, 12, height - 14, 0xFF58D9A5, false);
        } else {
            BanGuiRender.drawString(g, mc.font, TITLES[id].toUpperCase(Locale.ROOT), 12, 8, 0xFF929BB0, false);
            List<String> content = lines(id);
            if (content.isEmpty()) {
                String empty = id == 4 ? "No active binds" : "No notifications";
                BanGuiRender.drawString(g, mc.font, empty, 12, 22, 0xFF828DA2, false);
            } else {
                int row = 0;
                for (String line : content) {
                    if (row >= (height - 24) / 13) break;
                    BanGuiRender.drawString(g, mc.font, line, 12, 21 + row * 13, 0xFFE3E7F0, false);
                    row++;
                }
            }
        }
        g.pose().popMatrix();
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
