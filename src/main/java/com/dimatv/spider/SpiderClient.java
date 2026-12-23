package com.dimatv.spider;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/** BanClient client. Movement logic adapted from LiquidBounce (GPL-3.0-or-later). */
public final class SpiderClient implements ClientModInitializer {
    public enum Mode {
        VANILLA("Vanilla"), POLAR("Polar-29.03.2025"), VULCAN("Vulcan-2.8.8");
        private final String displayName;
        Mode(String name) { displayName = name; }
        public String displayName() { return displayName; }
        public Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum FlyMode {
        VANILLA("Vanilla"), CREATIVE("Creative"), JETPACK("Jetpack"),
        VULCAN_277("Vulcan-2.7.7"), SPARTAN_524("Spartan-524");
        private final String label;
        FlyMode(String label) { this.label = label; }
        public String label() { return label; }
        public FlyMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("banclient.json");
    private static final Path LEGACY_CONFIG = FabricLoader.getInstance().getConfigDir().resolve("spider.json");
    private static boolean loadingConfig;
    private static boolean spiderEnabled, flyEnabled, airWalkEnabled, clickTpEnabled;
    private static FlyMode flyMode = FlyMode.VANILLA;
    private static int flyTicks;
    private static boolean savedMayfly, savedFlying, abilitySnapshot;
    private static KeyMapping clickTpKey, thunderClickTpKey;
    private static Mode mode = Mode.VANILLA;
    private static float motion = 0.3f, jumpHeight = 0.55f;
    private static double flySpeed = 0.42, verticalSpeed = 0.42;
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("banclient", "general"));
    private static KeyMapping menuKey, spiderKey, flyKey, airWalkKey;
    private static int vulcanTicks, vulcanStage;
    private static boolean requiresStop;
    private static boolean thunderClickTpEnabled;
    private static final String[] BINDABLE_MODULES = {"spider","fly","airwalk","clicktp","thunder_clicktp","animations","aspect_ratio","jump_circle","name_tags","particles","bed_esp","world_tweaks"};
    private static final Map<String,Integer> MODULE_BIND_CODES = new LinkedHashMap<>();
    private static final Map<String,KeyMapping> MODULE_BINDINGS = new LinkedHashMap<>();

    @Override
    public void onInitializeClient() {
        loadConfig();
        FriendsManager.load();
        menuKey = register("key.banclient.menu", GLFW.GLFW_KEY_B);
        spiderKey = register("key.banclient.toggle", GLFW.GLFW_KEY_G);
        flyKey = register("key.banclient.fly", GLFW.GLFW_KEY_F);
        airWalkKey = register("key.banclient.airwalk", GLFW.GLFW_KEY_H);
        clickTpKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.banclient.clicktp", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, CATEGORY));
        thunderClickTpKey = register("key.banclient.thunder_clicktp", GLFW.GLFW_KEY_V);
        registerModuleBindings();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("banclient", "particles"),
                (graphics, deltaTracker) -> ThunderParticles.render(graphics));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("banclient", "widgets"),
                (graphics, deltaTracker) -> HudManager.render(graphics));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> { ClickTpController.abort(client.player, true); saveConfig(); });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClickTpController.abort(null, false));

        // World overlays belong to the per-frame render collector. The per-tick
        // collector is reserved for short-lived effects created by gameplay ticks.
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            try (var gizmoScope = context.worldRenderer().collectPerFrameGizmos()) {
                VisualModules.render();
                ClickTpController.renderTarget(mc.player);
                ThunderClickTpController.renderTarget(mc.player);
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("banclient").executes(context -> {
                Minecraft.getInstance().setScreen(new ThunderHackClickGuiScreen()); return 1;
            }).then(ClientCommandManager.literal("toggle").executes(context -> {
                setEnabled(!spiderEnabled); return 1;
            })).then(ClientCommandManager.literal("hud").executes(context -> {
                Minecraft.getInstance().setScreen(new HudEditorScreen()); return 1;
            })));
            dispatcher.register(ClientCommandManager.literal("friend")
                .then(ClientCommandManager.literal("add")
                    .then(ClientCommandManager.argument("player", StringArgumentType.word()).executes(context -> {
                        String name = StringArgumentType.getString(context, "player");
                        boolean added = FriendsManager.add(name);
                        clientMessage(added ? "Friend added: " + name : "Could not add friend (already added or invalid name).");
                        return added ? 1 : 0;
                    })))
                .then(ClientCommandManager.literal("remove")
                    .then(ClientCommandManager.argument("player", StringArgumentType.word()).executes(context -> {
                        String name = StringArgumentType.getString(context, "player");
                        boolean removed = FriendsManager.remove(name);
                        clientMessage(removed ? "Friend removed: " + name : "Friend not found: " + name);
                        return removed ? 1 : 0;
                    })))
                .then(ClientCommandManager.literal("list").executes(context -> {
                    List<String> names = FriendsManager.all();
                    clientMessage(names.isEmpty() ? "Friend list is empty." : "Friends: " + String.join(", ", names));
                    return names.size();
                })));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            HudManager.tick();
            while (menuKey.consumeClick()) if (client.screen == null) client.setScreen(new ThunderHackClickGuiScreen());
            if (client.screen == null) {
                while (spiderKey.consumeClick()) setEnabled(!spiderEnabled);
                while (flyKey.consumeClick()) setFlyEnabled(!flyEnabled);
                while (airWalkKey.consumeClick()) setAirWalkEnabled(!airWalkEnabled);
                while (clickTpKey.consumeClick()) { if (clickTpEnabled && client.player != null) ClickTpController.start(client.player); }
                while (thunderClickTpKey.consumeClick()) { if (isThunderClickTpEnabled()) ThunderClickTpController.teleport(client.player); }
                for (Map.Entry<String,KeyMapping> entry : MODULE_BINDINGS.entrySet()) {
                    while (entry.getValue().consumeClick()) toggleBoundModule(entry.getKey());
                }
            } else {
                // Consume gameplay bindings while a screen is open so key assignment is not
                // intercepted by the default Spider/Fly/ClickTP shortcuts.
                spiderKey.consumeClick(); flyKey.consumeClick(); airWalkKey.consumeClick();
                clickTpKey.consumeClick(); thunderClickTpKey.consumeClick();
                for (KeyMapping mapping : MODULE_BINDINGS.values()) mapping.consumeClick();
            }
            ThunderClickTpController.tick();


            LocalPlayer player = client.player;
            if (player != null) ClickTpController.tick(player);
            try (var gizmoScope = client.collectPerTickGizmos()) {
                VisualModules.tick(player);
            }
            if (player == null || client.level == null || client.screen != null) return;
            if (spiderEnabled) {
                switch (mode) {
                    case VANILLA -> vanilla(player);
                    case POLAR -> polar(player);
                    case VULCAN -> vulcan(player);
                }
            } else {
                vulcanStage = 0; vulcanTicks = 0; requiresStop = false;
            }
            if (flyEnabled) {
                if (!abilitySnapshot) {
                    savedMayfly = player.getAbilities().mayfly;
                    savedFlying = player.getAbilities().flying;
                    abilitySnapshot = true;
                }
                fly(player);
            } else if (abilitySnapshot) {
                player.getAbilities().mayfly = savedMayfly;
                player.getAbilities().flying = savedFlying;
                abilitySnapshot = false;
                flyTicks = 0;
            }
            if (airWalkEnabled && !player.isFallFlying() && !player.getAbilities().flying) {
                Vec3 v = player.getDeltaMovement();
                if (player.input.keyPresses.jump()) player.setDeltaMovement(v.x, Math.max(0, v.y), v.z);
                else if (player.input.keyPresses.shift()) player.setDeltaMovement(v.x, Math.min(0, v.y), v.z);
                else if (v.y < 0) player.setDeltaMovement(v.x, 0, v.z);
            }
        });
    }

    private static void loadConfig() {
        loadingConfig = true;
        try {
            Path source = Files.exists(CONFIG) ? CONFIG : LEGACY_CONFIG;
            if (Files.exists(source)) {
                JsonObject j = GSON.fromJson(Files.readString(source), JsonObject.class);
                if (j != null) {
                    spiderEnabled = bool(j, "spiderEnabled", false);
                    flyEnabled = bool(j, "flyEnabled", false);
                    airWalkEnabled = bool(j, "airWalkEnabled", false);
                    clickTpEnabled = bool(j, "clickTpEnabled", false);
                    thunderClickTpEnabled = bool(j, "thunderClickTpEnabled", false);
                    mode = enumValue(Mode.class, str(j, "spiderMode", "VANILLA"), Mode.VANILLA);
                    flyMode = enumValue(FlyMode.class, str(j, "flyMode", "VANILLA"), FlyMode.VANILLA);
                    motion = (float) clamp(number(j, "motion", 0.3), .05, .8);
                    jumpHeight = (float) clamp(number(j, "jumpHeight", 0.55), .42, .6);
                    flySpeed = clamp(number(j, "flySpeed", 0.42), .1, 2.0);
                    verticalSpeed = clamp(number(j, "verticalSpeed", 0.42), .1, 2.0);
                    ClickTpController.loadSettings(j);
                    ThunderClickTpController.loadSettings(j);
                    VisualModules.load(j);
                    HudManager.load(j);
                    MODULE_BIND_CODES.clear();
                    if (j.has("moduleBinds") && j.get("moduleBinds").isJsonObject()) {
                        for (var entry : j.getAsJsonObject("moduleBinds").entrySet()) {
                            try { MODULE_BIND_CODES.put(entry.getKey(), entry.getValue().getAsInt()); }
                            catch (Exception ignored) { }
                        }
                    }
                }
            } else {
                // Initialize a responsive HUD layout on a fresh install as well.
                HudManager.load(new JsonObject());
            }
        } catch (Exception e) {
            System.err.println("[BanClient] Could not load config: " + e.getMessage());
        } finally {
            loadingConfig = false;
        }
    }

    private static boolean bool(JsonObject j, String k, boolean d) { return j.has(k) ? j.get(k).getAsBoolean() : d; }
    private static String str(JsonObject j, String k, String d) { return j.has(k) ? j.get(k).getAsString() : d; }
    private static double number(JsonObject j, String k, double d) { return j.has(k) ? j.get(k).getAsDouble() : d; }
    private static <T extends Enum<T>> T enumValue(Class<T> type, String value, T fallback) {
        try { return Enum.valueOf(type, value); } catch (Exception ignored) { return fallback; }
    }
    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }

    private static void saveConfig() {
        if (loadingConfig) return;
        try {
            JsonObject j = new JsonObject();
            // Preserve desktop ClickGUI layout when module settings are saved.
            if (Files.exists(CONFIG)) {
                try {
                    JsonObject previous = GSON.fromJson(Files.readString(CONFIG), JsonObject.class);
                    if (previous != null) {
                        for (String key : new String[]{"guiWindowX", "guiWindowY", "guiScroll", "guiCollapsed"}) {
                            if (previous.has(key)) j.add(key, previous.get(key).deepCopy());
                        }
                    }
                } catch (Exception ignored) { }
            }
            j.addProperty("spiderEnabled", spiderEnabled);
            j.addProperty("flyEnabled", flyEnabled);
            j.addProperty("airWalkEnabled", airWalkEnabled);
            j.addProperty("clickTpEnabled", clickTpEnabled);
            j.addProperty("thunderClickTpEnabled", thunderClickTpEnabled);
            j.addProperty("spiderMode", mode.name());
            j.addProperty("flyMode", flyMode.name());
            j.addProperty("motion", motion);
            j.addProperty("jumpHeight", jumpHeight);
            j.addProperty("flySpeed", flySpeed);
            j.addProperty("verticalSpeed", verticalSpeed);
            ClickTpController.saveSettings(j);
            ThunderClickTpController.saveSettings(j);
            VisualModules.save(j);
            HudManager.save(j);
            JsonObject binds = new JsonObject();
            for (String id : BINDABLE_MODULES) binds.addProperty(id, MODULE_BIND_CODES.getOrDefault(id, GLFW.GLFW_KEY_UNKNOWN));
            j.add("moduleBinds", binds);
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, GSON.toJson(j));
        } catch (Exception e) {
            System.err.println("[BanClient] Could not save config: " + e.getMessage());
        }
    }

    private static void registerModuleBindings() {
        for (String id : BINDABLE_MODULES) {
            int key = MODULE_BIND_CODES.getOrDefault(id, GLFW.GLFW_KEY_UNKNOWN);
            KeyMapping mapping = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.banclient.bind." + id, InputConstants.Type.KEYSYM, key, CATEGORY));
            MODULE_BINDINGS.put(id, mapping);
        }
    }

    public static void setModuleBind(String id, int key) {
        if (!MODULE_BINDINGS.containsKey(id)) return;
        MODULE_BIND_CODES.put(id, key);
        MODULE_BINDINGS.get(id).setKey(InputConstants.Type.KEYSYM.getOrCreate(key));
        KeyMapping.resetMapping();
        saveConfig();
    }

    public static boolean hasModuleBind(String id) {
        return MODULE_BIND_CODES.getOrDefault(id, GLFW.GLFW_KEY_UNKNOWN) != GLFW.GLFW_KEY_UNKNOWN;
    }

    public static String moduleBindName(String id) {
        KeyMapping mapping = MODULE_BINDINGS.get(id);
        if (mapping != null) {
            String name = mapping.getTranslatedKeyMessage().getString();
            if (!"key.keyboard.unknown".equals(name) && !"Unknown".equalsIgnoreCase(name)) return name;
        }
        KeyMapping fallback = switch (id) {
            case "spider" -> spiderKey;
            case "fly" -> flyKey;
            case "airwalk" -> airWalkKey;
            case "clicktp" -> clickTpKey;
            case "thunder_clicktp" -> thunderClickTpKey;
            default -> null;
        };
        return fallback == null ? "—" : fallback.getTranslatedKeyMessage().getString();
    }

    private static void toggleBoundModule(String id) {
        switch (id) {
            case "spider" -> setEnabled(!spiderEnabled);
            case "fly" -> setFlyEnabled(!flyEnabled);
            case "airwalk" -> setAirWalkEnabled(!airWalkEnabled);
            case "clicktp" -> setClickTpEnabled(!clickTpEnabled);
            case "thunder_clicktp" -> setThunderClickTpEnabled(!thunderClickTpEnabled);
            case "animations" -> VisualModules.toggle("animations");
            case "aspect_ratio" -> VisualModules.toggle("aspect");
            case "jump_circle" -> VisualModules.toggle("jump");
            case "name_tags" -> VisualModules.toggle("nametags");
            case "particles" -> VisualModules.toggle("particles");
            case "bed_esp" -> VisualModules.toggle("bedesp");
            case "world_tweaks" -> VisualModules.toggle("world");
        }
        String label = switch (id) {
            case "spider" -> "Spider";
            case "fly" -> "Fly";
            case "airwalk" -> "AirWalk";
            case "clicktp" -> "ClickTP";
            case "thunder_clicktp" -> "ThunderTP";
            case "animations" -> "Animations";
            case "aspect_ratio" -> "AspectRatio";
            case "jump_circle" -> "JumpCircle";
            case "name_tags" -> "NameTags";
            case "particles" -> "Particles";
            case "bed_esp" -> "BedESP";
            case "world_tweaks" -> "WorldTweaks";
            default -> id;
        };
        HudManager.notifyKeybind(label + "  [" + moduleBindName(id) + "]");
    }

    private static KeyMapping register(String translation, int key) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(translation, InputConstants.Type.KEYSYM, key, CATEGORY));
    }

    private static void vanilla(LocalPlayer p) {
        if (p.horizontalCollision) { Vec3 v=p.getDeltaMovement(); p.setDeltaMovement(v.x,motion,v.z); }
    }
    private static void polar(LocalPlayer p) {
        if (p.horizontalCollision && p.input.keyPresses.jump()) { Vec3 v=p.getDeltaMovement(); p.setDeltaMovement(v.x,jumpHeight,v.z); }
    }
    private static void vulcan(LocalPlayer p) {
        if (p.horizontalCollision && !p.onClimbable() && vulcanStage == 0) {
            requiresStop=true; vulcanStage=1; vulcanTicks=2;
        } else if (!p.horizontalCollision && requiresStop && vulcanStage == 0) {
            Vec3 v=p.getDeltaMovement(); p.setDeltaMovement(v.x,0,v.z); requiresStop=false;
        }
        if (vulcanStage == 0 || --vulcanTicks > 0) return;
        if (vulcanStage == 1) {
            p.setDeltaMovement(0,9.6599696,0); vulcanStage=2; vulcanTicks=2;
        } else {
            p.setDeltaMovement(0,0.0001,0); vulcanStage=0;
        }
    }

    private static void fly(LocalPlayer p) {
        var keys = p.input.keyPresses;
        double forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
        double strafe = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
        double length = Math.sqrt(forward * forward + strafe * strafe);
        if (length > 1) { forward /= length; strafe /= length; }
        double yaw = Math.toRadians(p.getYRot());
        double x = (strafe * Math.cos(yaw) - forward * Math.sin(yaw)) * flySpeed;
        double z = (forward * Math.cos(yaw) + strafe * Math.sin(yaw)) * flySpeed;
        switch (flyMode) {
            case VANILLA -> {
                p.setDeltaMovement(x, keys.jump() ? verticalSpeed : keys.shift() ? -verticalSpeed : 0.0, z);
                if (++flyTicks % 40 == 0 && !p.onGround()) p.setDeltaMovement(x, -0.04, z);
            }
            case CREATIVE -> {
                p.getAbilities().mayfly = true;
                p.getAbilities().flying = true;
                p.getAbilities().setFlyingSpeed((float) Math.min(0.5, flySpeed * 0.1));
                p.setDeltaMovement(x, 0.0, z);
            }
            case JETPACK -> {
                double y = p.getDeltaMovement().y;
                if (keys.jump()) y = Math.min(verticalSpeed, y + 0.12);
                else if (keys.shift()) y = -verticalSpeed;
                p.setDeltaMovement(x, y, z);
            }
            case VULCAN_277 -> {
                if (p.fallDistance > 0.1f) {
                    double y = (p.tickCount % 2 == 0) ? -0.155 : -0.1;
                    p.setDeltaMovement(x, y, z);
                } else p.setDeltaMovement(x, p.getDeltaMovement().y, z);
            }
            case SPARTAN_524 -> p.setDeltaMovement(-Math.sin(yaw) * 0.28, 0.0, Math.cos(yaw) * 0.28);
        }
        p.fallDistance = 0;
    }

    public static void loadGuiState(int[] x, int[] y, int[] scroll, boolean[] collapsed) {
        try {
            if (!Files.exists(CONFIG)) return;
            JsonObject j = GSON.fromJson(Files.readString(CONFIG), JsonObject.class);
            if (j == null) return;
            readGuiArray(j, "guiWindowX", x);
            readGuiArray(j, "guiWindowY", y);
            readGuiArray(j, "guiScroll", scroll);
            readGuiBooleanArray(j, "guiCollapsed", collapsed);
        } catch (Exception e) {
            System.err.println("[BanClient] Could not load GUI layout: " + e.getMessage());
        }
    }

    private static void readGuiArray(JsonObject json, String key, int[] target) {
        if (!json.has(key) || !json.get(key).isJsonArray()) return;
        JsonArray values = json.getAsJsonArray(key);
        for (int i = 0; i < Math.min(target.length, values.size()); i++) {
            if (values.get(i).isJsonPrimitive()) target[i] = values.get(i).getAsInt();
        }
    }

    public static void saveGuiState(int[] x, int[] y, int[] scroll, boolean[] collapsed) {
        try {
            JsonObject j = Files.exists(CONFIG) ? GSON.fromJson(Files.readString(CONFIG), JsonObject.class) : new JsonObject();
            if (j == null) j = new JsonObject();
            j.add("guiWindowX", toJsonArray(x));
            j.add("guiWindowY", toJsonArray(y));
            j.add("guiScroll", toJsonArray(scroll));
            j.add("guiCollapsed", toJsonArray(collapsed));
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, GSON.toJson(j));
        } catch (Exception e) {
            System.err.println("[BanClient] Could not save GUI layout: " + e.getMessage());
        }
    }

    private static void readGuiBooleanArray(JsonObject json, String key, boolean[] target) {
        if (!json.has(key) || !json.get(key).isJsonArray()) return;
        JsonArray values = json.getAsJsonArray(key);
        for (int i = 0; i < Math.min(target.length, values.size()); i++) {
            if (values.get(i).isJsonPrimitive()) target[i] = values.get(i).getAsBoolean();
        }
    }

    private static JsonArray toJsonArray(int[] values) {
        JsonArray array = new JsonArray();
        for (int value : values) array.add(value);
        return array;
    }
    private static JsonArray toJsonArray(boolean[] values) {
        JsonArray array = new JsonArray();
        for (boolean value : values) array.add(value);
        return array;
    }

    private static void clientMessage(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[BanClient] " + message), false);
    }

    public static List<String> hudKeybindLines() {
        List<String> lines = new ArrayList<>();
        addHudBind(lines, "Spider", spiderEnabled, "spider");
        addHudBind(lines, "Fly", flyEnabled, "fly");
        addHudBind(lines, "AirWalk", airWalkEnabled, "airwalk");
        addHudBind(lines, "ClickTP", clickTpEnabled, "clicktp");
        addHudBind(lines, "ThunderTP", thunderClickTpEnabled, "thunder_clicktp");
        addHudBind(lines, "Animations", VisualModules.animations(), "animations");
        addHudBind(lines, "AspectRatio", VisualModules.aspectRatio(), "aspect_ratio");
        addHudBind(lines, "JumpCircle", VisualModules.jumpCircle(), "jump_circle");
        addHudBind(lines, "NameTags", VisualModules.nameTags(), "name_tags");
        addHudBind(lines, "Particles", VisualModules.particles(), "particles");
        addHudBind(lines, "BedESP", VisualModules.bedEsp(), "bed_esp");
        addHudBind(lines, "WorldTweaks", VisualModules.worldTweaks(), "world_tweaks");
        return lines;
    }

    private static void addHudBind(List<String> lines, String name, boolean enabled, String id) {
        if (enabled && hasModuleBind(id)) lines.add(name + "  [" + moduleBindName(id) + "]");
    }

    public static void saveSettingsFromController(){saveConfig();}
    public static boolean isClickTpEnabled(){return clickTpEnabled;}
    public static boolean isThunderClickTpEnabled(){return thunderClickTpEnabled;}
    public static void setThunderClickTpEnabled(boolean value){thunderClickTpEnabled=value; HudManager.notify("Thunder ClickTP " + (value ? "enabled" : "disabled")); saveConfig();}
    public static void setClickTpEnabled(boolean v){clickTpEnabled=v; if(!v) ClickTpController.abort(Minecraft.getInstance().player, true); HudManager.notify("ClickTP " + (v ? "enabled" : "disabled")); saveConfig();}
    public static boolean isEnabled(){return spiderEnabled;}
    public static void setEnabled(boolean v){spiderEnabled=v; HudManager.notify("Spider " + (v ? "enabled" : "disabled")); saveConfig();}
    public static Mode getMode(){return mode;}
    public static void cycleMode(){mode=mode.next(); saveConfig();}
    public static float getMotion(){return motion;}
    public static void changeMotion(float a){motion=clamp(motion+a,.05f,.8f); saveConfig();}
    public static float getJumpHeight(){return jumpHeight;}
    public static void changeJumpHeight(float a){jumpHeight=clamp(jumpHeight+a,.42f,.6f); saveConfig();}
    public static boolean isFlyEnabled(){return flyEnabled;}
    public static void setFlyEnabled(boolean v){flyEnabled=v; if(!v) flyTicks=0; HudManager.notify("Fly " + (v ? "enabled" : "disabled")); saveConfig();}
    public static FlyMode getFlyMode(){return flyMode;}
    public static void cycleFlyMode(){flyMode=flyMode.next(); saveConfig();}
    public static boolean isAirWalkEnabled(){return airWalkEnabled;}
    public static void setAirWalkEnabled(boolean v){airWalkEnabled=v; HudManager.notify("AirWalk " + (v ? "enabled" : "disabled")); saveConfig();}
    public static double getFlySpeed(){return flySpeed;}
    public static void changeFlySpeed(double a){flySpeed=clamp(flySpeed+a,.1,2.0); saveConfig();}
    public static double getVerticalSpeed(){return verticalSpeed;}
    public static void changeVerticalSpeed(double a){verticalSpeed=clamp(verticalSpeed+a,.1,2.0); saveConfig();}
}