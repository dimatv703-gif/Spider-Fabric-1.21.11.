package com.dimatv.spider;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class FriendsManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("banclient-friends.json");
    private static final Map<String, String> FRIENDS = new LinkedHashMap<>();
    private FriendsManager() {}

    static void load() {
        FRIENDS.clear();
        try {
            if (!Files.exists(FILE)) return;
            JsonObject json = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            if (json == null || !json.has("friends") || !json.get("friends").isJsonArray()) return;
            for (var element : json.getAsJsonArray("friends")) {
                if (!element.isJsonPrimitive()) continue;
                String name = element.getAsString();
                if (valid(name)) FRIENDS.put(name.toLowerCase(Locale.ROOT), name);
            }
        } catch (Exception e) {
            System.err.println("[BanClient] Could not load friends: " + e.getMessage());
        }
    }

    static boolean add(String name) {
        if (!valid(name)) return false;
        String key = name.toLowerCase(Locale.ROOT);
        if (FRIENDS.containsKey(key)) return false;
        FRIENDS.put(key, name);
        save();
        HudManager.notify("Friend added: " + name);
        return true;
    }

    static boolean remove(String name) {
        if (FRIENDS.remove(name.toLowerCase(Locale.ROOT)) == null) return false;
        save();
        HudManager.notify("Friend removed: " + name);
        return true;
    }

    static List<String> all() { return new ArrayList<>(FRIENDS.values()); }

    static List<String> onlineFriends() {
        List<String> result = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return result;
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            String name = info.getProfile().name();
            if (FRIENDS.containsKey(name.toLowerCase(Locale.ROOT))) result.add(name);
        }
        return result;
    }

    private static boolean valid(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    private static void save() {
        try {
            JsonObject json = new JsonObject();
            JsonArray array = new JsonArray();
            for (String name : FRIENDS.values()) array.add(name);
            json.add("friends", array);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(json));
        } catch (Exception e) {
            System.err.println("[BanClient] Could not save friends: " + e.getMessage());
        }
    }
}
