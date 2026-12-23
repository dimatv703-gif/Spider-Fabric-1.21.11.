package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.network.chat.Component;

/**
 * Desktop-oriented ThunderHack Recode-inspired category ClickGUI.
 * Draggable category windows, mouse-first module interaction and inline settings;
 * BanClient keeps its own module and settings implementation.
 */
public final class ThunderGuiScreen extends Screen {
    private enum Category { MOVEMENT, EXPLOIT, RENDER, WORLD }
    private enum Module {
        SPIDER, FLY, AIRWALK, CLICKTP, THUNDER_CLICKTP,
        ANIMATIONS, ASPECT_RATIO, JUMP_CIRCLE, NAME_TAGS, PARTICLES, STORAGE_ESP, WORLD_TWEAKS
    }
    private enum SettingKind { TOGGLE, SLIDER, MODE, COLOR }
    private record GuiSetting(String name, String value, SettingKind kind, double progress,
                              int picker, Runnable action, java.util.function.DoubleConsumer update) {}

    private static final Category[] CATEGORIES = Category.values();
    private static final int[] ACCENTS = {0xFFB68CFF, 0xFF9D83E8, 0xFF83B7FF, 0xFFB18AE6};
    private static final int[] scroll = new int[4];
    private static final int[] winX = new int[4];
    private static final int[] winY = new int[4];
    private static final boolean[] collapsed = new boolean[4];
    private int winW = 158;
    private int winH;
    private int selectedCategory = -1;
    private Module selectedModule;
    private boolean settingsOpen;
    private int colorPicker;
    private static final int[] PALETTE = {0xFFFF5B6E,0xFFFFB347,0xFFFFFF66,0xFF62E6A7,0xFF61C7FF,0xFFB68CFF,0xFFFFFFFF};
    private String searchText = "";
    private boolean searchFocused;
    private int dragging = -1;
    private int dragOffsetX, dragOffsetY;
    private int settingDragIndex = -1;
    private Module bindingModule;
    private float settingsProgress;

    public ThunderGuiScreen() {
        super(Component.literal("BanClient ThunderGUI"));
    }

    @Override protected void init() {
        SpiderClient.loadGuiState(winX, winY, scroll, collapsed);
        // Four desktop-style category columns; use a 2x2 fallback only on narrow screens.
        boolean compact = width < 760;
        int columns = compact ? 2 : 4;
        int gap = 8;
        winW = compact
                ? Math.max(170, Math.min(260, (width - 3 * gap) / 2))
                : Math.max(170, Math.min(250, (width - (columns + 1) * gap) / columns));
        winH = compact ? Math.max(180, (height - 92) / 2) : Math.max(180, height - 76);
        int totalW = columns * winW + (columns - 1) * gap;
        int startX = Math.max(6, (width - totalW) / 2);
        int startY = compact ? 36 : 40;
        for (int i = 0; i < 4; i++) {
            if (winX[i] == 0 && winY[i] == 0) {
                winX[i] = startX + (i % columns) * (winW + gap);
                winY[i] = startY + (i / columns) * (winH + gap);
            }
            winX[i] = Math.max(0, Math.min(Math.max(0, width - winW), winX[i]));
            winY[i] = Math.max(4, Math.min(Math.max(4, height - 70), winY[i]));
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        settingsProgress = settingsOpen ? Math.min(1.0f, settingsProgress + 0.16f)
                : Math.max(0.0f, settingsProgress - 0.16f);
        renderTransparentBackground(g);
        g.fill(0, 0, width, height, 0x66060910);
        g.fill(10, 8, width - 10, 29, 0xE61A1525);
        g.fill(10, 8, 13, 29, 0xFFB68CFF);
        g.drawString(font, "THUNDER  /  BANCLIENT", 21, 15, 0xFFF1E9FF, false);
        int searchX = Math.min(205, Math.max(150, width / 4));
        int searchW = Math.max(92, width - searchX - 132);
        g.fill(searchX, 10, searchX + searchW, 27, searchFocused ? 0xFF39304B : 0xFF292536);
        g.fill(searchX, 10, searchX + 2, 27, searchFocused ? 0xFFB68CFF : 0xFF655777);
        g.drawString(font, searchText.isEmpty() ? "⌕  Поиск модулей..." : searchText,
                searchX + 8, 15, searchText.isEmpty() ? 0xFF93899F : 0xFFF1E9FF, false);
        g.drawString(font, "1.21.11", Math.max(searchX + searchW + 8, width - 58), 15, 0xFF9B91AE, false);

        for (int i = 0; i < 4; i++) renderCategory(g, mx, my, i);

        g.drawString(font, "ЛКМ — toggle  •  ПКМ — настройки  •  СКМ — bind  •  колесо — scroll  •  перетаскивай заголовок",
                14, height - 17, 0xFFAAA0BA, false);
        super.render(g, mx, my, delta);
    }

    private void renderCategory(GuiGraphics g, int mx, int my, int index) {
        int x = winX[index], y = winY[index];
        int bottom = collapsed[index] ? y + 27 : Math.min(height - 30, y + winH);
        int accent = ACCENTS[index];
        g.fill(x + 3, y + 4, x + winW + 3, bottom + 4, 0x55000000);
        g.fill(x, y, x + winW, bottom, 0xF0181722);
        g.fill(x, y, x + winW, y + 27, 0xFF292238);
        g.fill(x, y, x + 3, bottom, accent);
        g.fill(x + 3, y + 26, x + winW, y + 27, 0xFF514365);
        g.drawString(font, categoryName(index), x + 10, y + 9, 0xFFF3EFFF, false);
        g.drawString(font, collapsed[index] ? "＋" : "−", x + winW - 25, y + 8, 0xFFBBA9D7, false);
        if (collapsed[index]) return;

        g.enableScissor(x + 3, y + 28, x + winW - 3, bottom - 3);
        Module[] modules = filteredModules(index);
        int cursorY = y + 33;
        int endIndex = Math.min(modules.length, scroll[index] + modules.length);
        for (int n = scroll[index]; n < endIndex; n++) {
            Module m = modules[n];
            if (cursorY + 22 > bottom - 3) break;
            boolean active = enabled(m);
            boolean selected = m == selectedModule && selectedCategory == index && settingsProgress > 0.0f;
            boolean hover = mx >= x + 5 && mx <= x + winW - 5 && my >= cursorY && my < cursorY + 22;
            g.fill(x + 5, cursorY, x + winW - 5, cursorY + 22,
                    selected ? 0xFF3A304D : hover ? 0xFF302B3D : 0xFF211F2C);
            if (selected) g.fill(x + 5, cursorY, x + 7, cursorY + 22, accent);
            g.fill(x + 9, cursorY + 7, x + 12, cursorY + 15, active ? accent : 0xFF5D5968);
            g.drawString(font, moduleName(m), x + 18, cursorY + 7, active ? 0xFFF0E9FF : 0xFFB7B1C2, false);
            String bindLabel = bindingModule == m ? "PRESS" : SpiderClient.moduleBindName(bindId(m));
            g.drawString(font, bindLabel, x + winW - 82, cursorY + 7,
                    bindingModule == m ? 0xFFFFD479 : 0xFF827B91, false);
            g.fill(x + winW - 43, cursorY + 5, x + winW - 27, cursorY + 18, active ? 0xFF7659A0 : 0xFF393642);
            g.drawCenteredString(font, active ? "ON" : "OFF", x + winW - 35, cursorY + 8, active ? 0xFFFFFFFF : 0xFF9993A1);
            g.drawCenteredString(font, selected ? "▾" : "⚙", x + winW - 16, cursorY + 7, selected ? 0xFFEAD9FF : 0xFFAAA1B7);
            cursorY += 25;
            if (selected) {
                int fullHeight = settingsRows(m) * 29 + (colorPicker == 0 ? 5 : 29);
                int animatedHeight = Math.max(1, Math.round(fullHeight * settingsProgress));
                g.enableScissor(x + 6, cursorY, x + winW - 6, Math.min(bottom - 3, cursorY + animatedHeight));
                renderInlineSettings(g, mx, my, x, cursorY, winW, bottom, m);
                g.disableScissor();
                cursorY += animatedHeight;
            }
        }
        g.disableScissor();
    }

    private java.util.List<GuiSetting> moduleSettings(Module module) {
        java.util.ArrayList<GuiSetting> out = new java.util.ArrayList<>();
        switch (module) {
            case SPIDER -> {
                out.add(modeSetting("Mode",SpiderClient.getMode().displayName(),SpiderClient::cycleMode));
                out.add(sliderSetting("Motion",fmt(SpiderClient.getMotion()),SpiderClient.getMotion(),.05,.8,
                        v -> SpiderClient.changeMotion((float)(v-SpiderClient.getMotion()))));
                out.add(sliderSetting("Jump height",fmt(SpiderClient.getJumpHeight()),SpiderClient.getJumpHeight(),.42,.6,
                        v -> SpiderClient.changeJumpHeight((float)(v-SpiderClient.getJumpHeight()))));
            }
            case FLY -> {
                out.add(modeSetting("Mode",SpiderClient.getFlyMode().label(),SpiderClient::cycleFlyMode));
                out.add(sliderSetting("Horizontal",fmt(SpiderClient.getFlySpeed()),SpiderClient.getFlySpeed(),.1,2,
                        v -> SpiderClient.changeFlySpeed(v-SpiderClient.getFlySpeed())));
                out.add(sliderSetting("Vertical",fmt(SpiderClient.getVerticalSpeed()),SpiderClient.getVerticalSpeed(),.1,2,
                        v -> SpiderClient.changeVerticalSpeed(v-SpiderClient.getVerticalSpeed())));
            }
            case CLICKTP -> {
                out.add(sliderSetting("Range",String.valueOf((int)ClickTpController.getRange()),ClickTpController.getRange(),10,500,
                        v -> ClickTpController.setRange(v)));
                out.add(sliderSetting("Cooldown",ClickTpController.getCooldown()+"t",ClickTpController.getCooldown(),0,120,
                        v -> ClickTpController.setCooldown((int)Math.round(v))));
                out.add(sliderSetting("Blink",ClickTpController.getLagAfter()+"t",ClickTpController.getLagAfter(),0,120,
                        v -> ClickTpController.setLagAfter((int)Math.round(v))));
                out.add(sliderSetting("Jumps",String.valueOf(ClickTpController.getJumps()),ClickTpController.getJumps(),1,10,
                        v -> ClickTpController.setJumps((int)Math.round(v))));
                out.add(sliderSetting("Start delay",ClickTpController.getStartDelay()+"t",ClickTpController.getStartDelay(),0,20,
                        v -> ClickTpController.setStartDelay((int)Math.round(v))));
            }
            case THUNDER_CLICKTP -> {
                out.add(sliderSetting("Block offset",fmt(ThunderClickTpController.getBlockOffset()),ThunderClickTpController.getBlockOffset(),-1,1,
                        v -> ThunderClickTpController.changeBlockOffset((float)(v-ThunderClickTpController.getBlockOffset()))));
                out.add(sliderSetting("Spoof packets",String.valueOf(ThunderClickTpController.getSpoofs()),ThunderClickTpController.getSpoofs(),0,40,
                        v -> ThunderClickTpController.changeSpoofs((int)Math.round(v)-ThunderClickTpController.getSpoofs())));
                out.add(toggleSetting("Ground flag",ThunderClickTpController.isGround(),ThunderClickTpController::toggleGround));
            }
            case NAME_TAGS -> {
                out.add(toggleSetting("Health", VisualModules.nameHealth(), VisualModules::toggleNameHealth));
                out.add(toggleSetting("Distance", VisualModules.nameDistance(), VisualModules::toggleNameDistance));
                out.add(toggleSetting("Ping", VisualModules.namePing(), VisualModules::toggleNamePing));
                out.add(toggleSetting("Gamemode", VisualModules.nameGamemode(), VisualModules::toggleNameGamemode));
                out.add(sliderSetting("Scale", fmt(VisualModules.nameScale()), VisualModules.nameScale(), .5, 1.5,
                        v -> VisualModules.changeNameScale((float)(v-VisualModules.nameScale()))));
                out.add(sliderSetting("Range", VisualModules.nameRange()+"b", VisualModules.nameRange(), 8, 256,
                        v -> VisualModules.changeNameRange((int)Math.round(v)-VisualModules.nameRange())));
                out.add(colorSetting("Name color", colorName(VisualModules.nameColor()), 1));
                out.add(colorSetting("Info color", colorName(VisualModules.nameInfoColor()), 2));
            }
            case JUMP_CIRCLE -> {
                out.add(modeSetting("Particle", particleName(VisualModules.jumpParticle()), VisualModules::cycleJumpParticle));
                out.add(sliderSetting("Count", String.valueOf(VisualModules.jumpCount()), VisualModules.jumpCount(), 12, 96,
                        v -> VisualModules.changeJumpCount((int)Math.round(v)-VisualModules.jumpCount())));
                out.add(sliderSetting("Radius", fmt(VisualModules.jumpRadius()), VisualModules.jumpRadius(), .25, 2.5,
                        v -> VisualModules.changeJumpRadius((float)(v-VisualModules.jumpRadius()))));
                out.add(colorSetting("Ring color", colorName(VisualModules.jumpColor()), 3));
            }
            case PARTICLES -> {
                out.add(modeSetting("Type", particleName(VisualModules.particleType()), VisualModules::cycleParticleType));
                out.add(sliderSetting("Density", String.valueOf(VisualModules.particleDensity()), VisualModules.particleDensity(), 1, 12,
                        v -> VisualModules.changeParticleDensity((int)Math.round(v)-VisualModules.particleDensity())));
                out.add(sliderSetting("Radius", fmt(VisualModules.particleRadius()), VisualModules.particleRadius(), .25, 4,
                        v -> VisualModules.changeParticleRadius((float)(v-VisualModules.particleRadius()))));
            }
            case STORAGE_ESP -> {
                out.add(sliderSetting("Radius", VisualModules.storageRadius()+"b", VisualModules.storageRadius(), 4, 16,
                        v -> VisualModules.changeStorageRadius((int)Math.round(v)-VisualModules.storageRadius())));
                out.add(toggleSetting("Chests", VisualModules.storageChests(), VisualModules::toggleStorageChests));
                out.add(toggleSetting("Barrels", VisualModules.storageBarrels(), VisualModules::toggleStorageBarrels));
                out.add(toggleSetting("Shulkers", VisualModules.storageShulkers(), VisualModules::toggleStorageShulkers));
                out.add(toggleSetting("Utility", VisualModules.storageUtility(), VisualModules::toggleStorageUtility));
                out.add(colorSetting("ESP color", colorName(VisualModules.storageColor()), 4));
            }
            case WORLD_TWEAKS -> {
                out.add(sliderSetting("Time", String.format(java.util.Locale.ROOT,"%02d:00",VisualModules.worldTime()),
                        VisualModules.worldTime(), 0, 23,
                        v -> VisualModules.changeWorldTime((int)Math.round(v)-VisualModules.worldTime())));
                out.add(modeSetting("Weather", weatherName(VisualModules.worldWeather()), VisualModules::cycleWorldWeather));
                out.add(toggleSetting("Gamma", VisualModules.gammaOverride(), VisualModules::toggleGammaOverride));
                out.add(sliderSetting("Gamma level", fmt(VisualModules.worldGamma()), VisualModules.worldGamma(), .5, 1,
                        v -> VisualModules.changeWorldGamma(v-VisualModules.worldGamma())));
                out.add(toggleSetting("Fog tint", VisualModules.worldTintEnabled(), VisualModules::toggleWorldTint));
                out.add(colorSetting("Tint color", colorName(VisualModules.worldTint()), 5));
                out.add(sliderSetting("Strength", fmt(VisualModules.worldTintStrength()), VisualModules.worldTintStrength(), 0, 1,
                        v -> VisualModules.changeWorldTintStrength((float)(v-VisualModules.worldTintStrength()))));
            }
            case ANIMATIONS -> {
                out.add(toggleSetting("Main hand", VisualModules.animationMainHand(), VisualModules::toggleAnimationMainHand));
                out.add(toggleSetting("Off hand", VisualModules.animationOffHand(), VisualModules::toggleAnimationOffHand));
            }
            case ASPECT_RATIO -> out.add(sliderSetting("Ratio", fmt(VisualModules.ratio()), VisualModules.ratio(), .5, 3,
                    v -> VisualModules.changeRatio((float)(v-VisualModules.ratio()))));
            default -> { }
        }
        return out;
    }

    private GuiSetting toggleSetting(String name, boolean value, Runnable action) {
        return new GuiSetting(name, value ? "ON" : "OFF", SettingKind.TOGGLE, value ? 1 : 0, 0, action, null);
    }
    private GuiSetting modeSetting(String name, String value, Runnable action) {
        return new GuiSetting(name, value, SettingKind.MODE, 0, 0, action, null);
    }
    private GuiSetting colorSetting(String name, String value, int picker) {
        return new GuiSetting(name, value, SettingKind.COLOR, 0, picker, null, null);
    }
    private GuiSetting sliderSetting(String name, String value, double current, double min, double max,
                                     java.util.function.DoubleConsumer update) {
        return new GuiSetting(name, value, SettingKind.SLIDER,
                Math.max(0, Math.min(1, (current-min)/(max-min))), 0, null, update);
    }

    private void renderVisualSetting(GuiGraphics g, int x, int y, int w, GuiSetting setting) {
        g.fill(x+9,y,x+w-9,y+25,0xFF252230);
        g.drawString(font,setting.name(),x+14,y+8,0xFFD8D0E2,false);
        switch (setting.kind()) {
            case TOGGLE -> {
                int sx=x+w-43, sy=y+5;
                g.fill(sx,sy,sx+28,sy+15,setting.progress()>0?0xFF7659A0:0xFF514D5A);
                g.fill(sx+(setting.progress()>0?15:2),sy+2,sx+(setting.progress()>0?26:13),sy+13,0xFFF3EFFF);
            }
            case MODE -> {
                g.drawString(font,setting.value(),x+w-88,y+8,0xFFE9DFFF,false);
                g.drawString(font,"›",x+w-20,y+7,0xFFBBA9D7,false);
            }
            case SLIDER -> {
                g.drawString(font,setting.value(),x+w-83,y+3,0xFFE9DFFF,false);
                int left=x+w-82, right=x+w-12, trackY=y+19;
                g.fill(left,trackY,right,trackY+3,0xFF514D5A);
                int knob=left+(int)Math.round((right-left)*setting.progress());
                g.fill(left,trackY,knob,trackY+3,0xFFB68CFF);
                g.fill(knob-3,trackY-2,knob+3,trackY+5,0xFFEAD9FF);
            }
            case COLOR -> {
                g.drawString(font,setting.value(),x+w-84,y+8,0xFFE9DFFF,false);
                g.fill(x+w-24,y+5,x+w-12,y+18,currentPickerColorFor(setting.picker()));
            }
        }
    }

    private int currentPickerColorFor(int picker) {
        return switch(picker) {
            case 1 -> VisualModules.nameColor(); case 2 -> VisualModules.nameInfoColor();
            case 3 -> VisualModules.jumpColor(); case 4 -> VisualModules.storageColor();
            case 5 -> VisualModules.worldTint(); default -> 0xFFFFFFFF;
        };
    }

    private boolean handleModuleSettingClick(int mx, int my, int x, int top, int w, boolean draggingSlider) {
        java.util.List<GuiSetting> defs = moduleSettings(selectedModule);
        int index = (my - (top + 3)) / 29;
        if (index < 0 || index >= defs.size()) return false;
        GuiSetting setting = defs.get(index);
        if (setting.kind() == SettingKind.COLOR) {
            if (!draggingSlider) colorPicker = setting.picker();
            return true;
        }
        if (setting.kind() == SettingKind.TOGGLE || setting.kind() == SettingKind.MODE) {
            if (!draggingSlider && setting.action() != null) setting.action().run();
            return true;
        }
        if (setting.kind() == SettingKind.SLIDER && setting.update() != null) {
            if (!draggingSlider) settingDragIndex = index;
            updateModuleSlider(mx,index,x,w);
            return true;
        }
        return false;
    }

    private void updateModuleSlider(int mx, int index, int x, int w) {
        java.util.List<GuiSetting> defs = moduleSettings(selectedModule);
        if (index < 0 || index >= defs.size()) return;
        GuiSetting setting = defs.get(index);
        if (setting.kind() != SettingKind.SLIDER || setting.update() == null) return;
        int left=x+w-82, right=x+w-12;
        double progress=Math.max(0,Math.min(1,(double)(mx-left)/(right-left)));
        double[] minMax=moduleSliderRange(selectedModule,index);
        setting.update().accept(minMax[0]+progress*(minMax[1]-minMax[0]));
    }

    private double[] moduleSliderRange(Module module, int index) {
        if (module == Module.SPIDER) return index==1?new double[]{.05,.8}:new double[]{.42,.6};
        if (module == Module.FLY) return new double[]{.1,2};
        if (module == Module.CLICKTP) return switch(index) {
            case 0 -> new double[]{10,500}; case 1,2 -> new double[]{0,120};
            case 3 -> new double[]{1,10}; default -> new double[]{0,20};
        };
        if (module == Module.THUNDER_CLICKTP) return index==0?new double[]{-1,1}:new double[]{0,40};
        if (module == Module.NAME_TAGS) return index==4?new double[]{.5,1.5}:new double[]{8,256};
        if (module == Module.JUMP_CIRCLE) return index==1?new double[]{12,96}:new double[]{.25,2.5};
        if (module == Module.PARTICLES) return index==1?new double[]{1,12}:new double[]{.25,4};
        if (module == Module.STORAGE_ESP) return new double[]{4,16};
        if (module == Module.WORLD_TWEAKS) return switch(index) {
            case 0 -> new double[]{0,23}; case 3 -> new double[]{.5,1}; default -> new double[]{0,1};
        };
        if (module == Module.ASPECT_RATIO) return new double[]{.5,3};
        return new double[]{0,1};
    }

    private int renderInlineSettings(GuiGraphics g, int mx, int my, int x, int top, int w, int clipBottom, Module module) {
        java.util.List<GuiSetting> visual = moduleSettings(module);
        if (!visual.isEmpty()) {
            int rows = visual.size();
            int panelBottom = Math.min(clipBottom - 3, top + rows * 29 + (colorPicker == 0 ? 5 : 29));
            g.fill(x + 6, top, x + w - 6, panelBottom, 0xFF191622);
            g.fill(x + 6, top, x + 8, panelBottom, 0xFF8F70C4);
            for (int i=0;i<visual.size();i++) renderVisualSetting(g,x,top+3+i*29,w,visual.get(i));
            if (colorPicker != 0) {
                int py = top + rows * 29 + 5;
                for (int i=0;i<PALETTE.length;i++) {
                    int px=x+10+i*22;
                    if (px+18>x+w-8) break;
                    g.fill(px,py,px+18,py+18,PALETTE[i]);
                    if (PALETTE[i]==currentPickerColor()) g.fill(px-1,py-1,px+19,py,0xFFFFFFFF);
                }
            }
            return top + rows * 29 + (colorPicker == 0 ? 5 : 29);
        }
        int rows = settingsRows(module);
        int panelBottom = Math.min(clipBottom - 3, top + rows * 29 + 5);
        g.fill(x + 6, top, x + w - 6, panelBottom, 0xFF191622);
        g.fill(x + 6, top, x + 8, panelBottom, 0xFF8F70C4);
        int sy = top + 3;
        if (module == Module.SPIDER) {
            setting(g,x,sy,w,"Mode",SpiderClient.getMode().displayName()); sy+=29;
            setting(g,x,sy,w,"Motion",fmt(SpiderClient.getMotion())); sy+=29;
            setting(g,x,sy,w,"Jump",fmt(SpiderClient.getJumpHeight()));
        } else if (module == Module.FLY) {
            setting(g,x,sy,w,"Mode",SpiderClient.getFlyMode().label()); sy+=29;
            setting(g,x,sy,w,"Horizontal",fmt(SpiderClient.getFlySpeed())); sy+=29;
            setting(g,x,sy,w,"Vertical",fmt(SpiderClient.getVerticalSpeed()));
        } else if (module == Module.CLICKTP) {
            setting(g,x,sy,w,"Range",String.valueOf((int)ClickTpController.getRange())); sy+=29;
            setting(g,x,sy,w,"Cooldown",ClickTpController.getCooldown()+"t"); sy+=29;
            setting(g,x,sy,w,"Blink",ClickTpController.getLagAfter()+"t"); sy+=29;
            setting(g,x,sy,w,"Jumps",String.valueOf(ClickTpController.getJumps())); sy+=29;
            setting(g,x,sy,w,"Delay",ClickTpController.getStartDelay()+"t");
        } else if (module == Module.THUNDER_CLICKTP) {
            setting(g,x,sy,w,"Offset",fmt(ThunderClickTpController.getBlockOffset())); sy+=29;
            setting(g,x,sy,w,"Spoofs",String.valueOf(ThunderClickTpController.getSpoofs())); sy+=29;
            setting(g,x,sy,w,"Ground",ThunderClickTpController.isGround()?"ON":"OFF");
        } else if (module == Module.NAME_TAGS) {
            setting(g,x,sy,w,"Health",VisualModules.nameHealth()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Distance",VisualModules.nameDistance()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Scale",fmt(VisualModules.nameScale())); sy+=29;
            setting(g,x,sy,w,"Range",VisualModules.nameRange()+"b"); sy+=29;
            setting(g,x,sy,w,"Name color",colorName(VisualModules.nameColor())); sy+=29;
            setting(g,x,sy,w,"Info color",colorName(VisualModules.nameInfoColor()));
        } else if (module == Module.JUMP_CIRCLE) {
            setting(g,x,sy,w,"Particle",particleName(VisualModules.jumpParticle())); sy+=29;
            setting(g,x,sy,w,"Count",String.valueOf(VisualModules.jumpCount())); sy+=29;
            setting(g,x,sy,w,"Radius",fmt(VisualModules.jumpRadius())); sy+=29;
            setting(g,x,sy,w,"Color",colorName(VisualModules.jumpColor()));
        } else if (module == Module.PARTICLES) {
            setting(g,x,sy,w,"Type",particleName(VisualModules.particleType())); sy+=29;
            setting(g,x,sy,w,"Density",String.valueOf(VisualModules.particleDensity())); sy+=29;
            setting(g,x,sy,w,"Radius",fmt(VisualModules.particleRadius()));
        } else if (module == Module.STORAGE_ESP) {
            setting(g,x,sy,w,"Radius",VisualModules.storageRadius()+"b"); sy+=29;
            setting(g,x,sy,w,"Chests",VisualModules.storageChests()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Barrels",VisualModules.storageBarrels()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Shulkers",VisualModules.storageShulkers()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Utility",VisualModules.storageUtility()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Color",colorName(VisualModules.storageColor()));
        } else if (module == Module.WORLD_TWEAKS) {
            setting(g,x,sy,w,"Time",String.format(java.util.Locale.ROOT,"%02d:00",VisualModules.worldTime())); sy+=29;
            setting(g,x,sy,w,"Weather",weatherName(VisualModules.worldWeather())); sy+=29;
            setting(g,x,sy,w,"Gamma",VisualModules.gammaOverride()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Level",fmt(VisualModules.worldGamma())); sy+=29;
            setting(g,x,sy,w,"Fog tint",VisualModules.worldTintEnabled()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Tint color",colorName(VisualModules.worldTint())); sy+=29;
            setting(g,x,sy,w,"Strength",fmt(VisualModules.worldTintStrength()));
        } else if (module == Module.ANIMATIONS) {
            setting(g,x,sy,w,"Main hand",VisualModules.animationMainHand()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Off hand",VisualModules.animationOffHand()?"ON":"OFF");
        } else if (module == Module.ASPECT_RATIO) {
            setting(g,x,sy,w,"Ratio",fmt(VisualModules.ratio()));
        } else if (module == Module.AIRWALK) {
            g.drawString(font,"No settings",x+12,sy+8,0xFFAAA0BA,false);
        }
        if (colorPicker != 0) {
            int py = top + rows * 29 + 5;
            for (int i=0;i<PALETTE.length;i++) {
                int px=x+10+i*22;
                if (px+18>x+w-8) break;
                g.fill(px,py,px+18,py+18,PALETTE[i]);
                if (PALETTE[i]==currentPickerColor()) g.fill(px-1,py-1,px+19,py,0xFFFFFFFF);
            }
        }
        return top + rows * 29 + (colorPicker == 0 ? 5 : 29);
    }

    private int settingsRows() { return settingsRows(selectedModule); }

    private int settingsRows(Module module) {
        if (module == null) return 1;
        return switch (module) {
            case SPIDER, FLY -> 3;
            case ANIMATIONS -> 2;
            case CLICKTP -> 5;
            case THUNDER_CLICKTP -> 3;
            case NAME_TAGS -> 8;
            case JUMP_CIRCLE -> 4;
            case PARTICLES -> 3;
            case STORAGE_ESP -> 6;
            case WORLD_TWEAKS -> 7;
            case ASPECT_RATIO -> 1;
            default -> 1;
        };
    }

    private int settingsHeight() { return 48 + settingsRows() * 29 + 24 + (colorPicker == 0 ? 0 : 52); }

    private void renderSettings(GuiGraphics g, int mx, int my) {
        int w = Math.min(350, width - 24);
        int h = Math.min(settingsHeight(), height - 48);
        int x = width - w - 12, y = Math.max(34, height - h - 28);
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x88000000);
        g.fill(x, y, x + w, y + h, 0xF01B1826);
        // Keep category windows visible while the settings inspector is open.
        // The previous full-screen fill darkened every window on every frame.
        g.fill(x, y, x + w, y + 29, 0xFF342844);
        g.fill(x, y, x + 3, y + h, 0xFFB68CFF);
        g.fill(x + 8, y + 34, x + w - 8, y + 35, 0xFF514365);
        g.drawString(font, moduleName(selectedModule) + "  /  SETTINGS", x + 10, y + 10, 0xFFF4ECFF, false);
        g.drawString(font, "×", x + w - 18, y + 9, 0xFFFFFFFF, false);
        int sy = y + 36;
        if (selectedModule == Module.SPIDER) {
            setting(g,x,sy,w,"Mode",SpiderClient.getMode().displayName()); sy+=29;
            setting(g,x,sy,w,"Motion",fmt(SpiderClient.getMotion())); sy+=29;
            setting(g,x,sy,w,"Jump height",fmt(SpiderClient.getJumpHeight()));
        } else if (selectedModule == Module.FLY) {
            setting(g,x,sy,w,"Fly mode",SpiderClient.getFlyMode().label()); sy+=29;
            setting(g,x,sy,w,"Horizontal",fmt(SpiderClient.getFlySpeed())); sy+=29;
            setting(g,x,sy,w,"Vertical",fmt(SpiderClient.getVerticalSpeed()));
        } else if (selectedModule == Module.CLICKTP) {
            setting(g,x,sy,w,"Range",String.valueOf((int)ClickTpController.getRange())); sy+=29;
            setting(g,x,sy,w,"Cooldown",ClickTpController.getCooldown()+" ticks"); sy+=29;
            setting(g,x,sy,w,"Blink",ClickTpController.getLagAfter()+" ticks"); sy+=29;
            setting(g,x,sy,w,"Jumps",String.valueOf(ClickTpController.getJumps())); sy+=29;
            setting(g,x,sy,w,"Start delay",ClickTpController.getStartDelay()+" ticks");
        } else if (selectedModule == Module.THUNDER_CLICKTP) {
            setting(g,x,sy,w,"Block offset",fmt(ThunderClickTpController.getBlockOffset())); sy+=29;
            setting(g,x,sy,w,"Spoof packets",String.valueOf(ThunderClickTpController.getSpoofs())); sy+=29;
            setting(g,x,sy,w,"Ground flag",ThunderClickTpController.isGround()?"ON":"OFF");
        } else if (selectedModule == Module.NAME_TAGS) {
            setting(g,x,sy,w,"Show health",VisualModules.nameHealth()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Show distance",VisualModules.nameDistance()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Text scale",fmt(VisualModules.nameScale())); sy+=29;
            setting(g,x,sy,w,"Max distance",VisualModules.nameRange()+" blocks"); sy+=29;
            setting(g,x,sy,w,"Name color",colorName(VisualModules.nameColor())); sy+=29;
            setting(g,x,sy,w,"Info color",colorName(VisualModules.nameInfoColor()));
        } else if (selectedModule == Module.JUMP_CIRCLE) {
            setting(g,x,sy,w,"Particle",particleName(VisualModules.jumpParticle())); sy+=29;
            setting(g,x,sy,w,"Ring particles",String.valueOf(VisualModules.jumpCount())); sy+=29;
            setting(g,x,sy,w,"Ring radius",fmt(VisualModules.jumpRadius())); sy+=29;
            setting(g,x,sy,w,"Ring color",colorName(VisualModules.jumpColor()));
        } else if (selectedModule == Module.PARTICLES) {
            setting(g,x,sy,w,"Particle type",particleName(VisualModules.particleType())); sy+=29;
            setting(g,x,sy,w,"Density",String.valueOf(VisualModules.particleDensity())); sy+=29;
            setting(g,x,sy,w,"Radius",fmt(VisualModules.particleRadius()));
        } else if (selectedModule == Module.STORAGE_ESP) {
            setting(g,x,sy,w,"Search radius",VisualModules.storageRadius()+" blocks"); sy+=29;
            setting(g,x,sy,w,"Chests / Ender",VisualModules.storageChests()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Barrels",VisualModules.storageBarrels()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Shulker boxes",VisualModules.storageShulkers()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Utility blocks",VisualModules.storageUtility()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"ESP color",colorName(VisualModules.storageColor()));
        } else if (selectedModule == Module.WORLD_TWEAKS) {
            setting(g,x,sy,w,"Time",String.format(java.util.Locale.ROOT,"%02d:00",VisualModules.worldTime())); sy+=29;
            setting(g,x,sy,w,"Weather",weatherName(VisualModules.worldWeather())); sy+=29;
            setting(g,x,sy,w,"Gamma override",VisualModules.gammaOverride()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Gamma",fmt(VisualModules.worldGamma())); sy+=29;
            setting(g,x,sy,w,"Fog tint",VisualModules.worldTintEnabled()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Tint color",colorName(VisualModules.worldTint())); sy+=29;
            setting(g,x,sy,w,"Tint strength",fmt(VisualModules.worldTintStrength()));
        } else if (selectedModule == Module.ANIMATIONS) {
            setting(g,x,sy,w,"Main hand",VisualModules.animationMainHand()?"ON":"OFF"); sy+=29;
            setting(g,x,sy,w,"Off hand",VisualModules.animationOffHand()?"ON":"OFF");
        } else if (selectedModule == Module.ASPECT_RATIO) {
            setting(g,x,sy,w,"Ratio",fmt(VisualModules.ratio()));
        } else {
            g.drawString(font, description(selectedModule),x+9,sy+5,0xFFD0C7DB,false);
        }
        if (colorPicker != 0) renderColorPicker(g,x,y,w,h);
        else g.drawString(font,"Кнопки − / + изменяют значение",x+9,y+h-15,0xFF93899F,false);
    }


    private void renderColorPicker(GuiGraphics g,int x,int y,int w,int h) {
        int py=y+h-48;
        g.drawString(font,"COLOR PALETTE",x+10,py,0xFFBBA9D7,false);
        for(int i=0;i<PALETTE.length;i++){
            int sx=x+10+i*34;
            g.fill(sx,py+13,sx+27,py+32,PALETTE[i]);
            if(PALETTE[i]==currentPickerColor()) {
                g.fill(sx-1,py+12,sx+28,py+13,0xFFFFFFFF);
                g.fill(sx-1,py+32,sx+28,py+33,0xFFFFFFFF);
            }
        }
    }
    private int currentPickerColor() {
        return switch(colorPicker) {
            case 1 -> VisualModules.nameColor(); case 2 -> VisualModules.nameInfoColor();
            case 3 -> VisualModules.jumpColor(); case 4 -> VisualModules.storageColor();
            case 5 -> VisualModules.worldTint(); default -> 0;
        };
    }
    private void applyPickerColor(int color) {
        switch(colorPicker) {
            case 1 -> VisualModules.setNameColor(color); case 2 -> VisualModules.setInfoColor(color);
            case 3 -> VisualModules.setJumpColor(color); case 4 -> VisualModules.setStorageColor(color);
            case 5 -> VisualModules.setWorldTint(color);
        }
        colorPicker=0;
    }

    private void setting(GuiGraphics g,int x,int y,int w,String name,String value) {
        g.fill(x+7,y,x+w-7,y+25,0xFF292536);
        int controlLeft = x + w - 48;
        int valueRight = controlLeft - 7;
        int valueWidth = Math.max(34, Math.min(92, w - 150));
        int valueX = Math.max(x + 82, valueRight - valueWidth);
        g.drawString(font,name,x+13,y+8,0xFFD8D0E2,false);
        g.drawString(font,value,valueX,y+8,0xFFE9DFFF,false);
        g.fill(x+w-46,y+3,x+w-27,y+22,0xFF493A5F);
        g.fill(x+w-24,y+3,x+w-5,y+22,0xFF493A5F);
        g.drawCenteredString(font,"−",x+w-36,y+7,0xFFFFFFFF);
        g.drawCenteredString(font,"+",x+w-14,y+7,0xFFFFFFFF);
    }

    private String particleName(int id) { return switch(id) {
        case 1 -> "Flame"; case 2 -> "Soul"; case 3 -> "Portal";
        case 4 -> "Heart"; case 5 -> "Enchant"; case 6 -> "Crit";
        case 7 -> "Cloud"; case 8 -> "Totem"; case 9 -> "Witch";
        case 10 -> "Happy"; default -> "End Rod";
    }; }
    private String colorName(int color) { return switch(color) {
        case 0xFFFF5B6E -> "Red"; case 0xFFFFB347 -> "Orange"; case 0xFFFFFF66 -> "Yellow";
        case 0xFF62E6A7 -> "Green"; case 0xFF61C7FF -> "Blue"; case 0xFFB68CFF -> "Purple";
        default -> "White";
    }; }
    private String weatherName(int id) { return switch(id) {
        case 1 -> "Clear"; case 2 -> "Rain"; case 3 -> "Thunder"; default -> "Server";
    }; }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx=(int)event.x(), my=(int)event.y(), button=event.button();
        int searchX = Math.min(205, Math.max(150, width / 4));
        int searchW = Math.max(92, width - searchX - 132);
        if (my >= 8 && my <= 29 && mx >= searchX && mx <= searchX + searchW) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;
        if (settingsOpen && selectedModule != null && selectedCategory >= 0) {
            int[] bounds = inlineSettingsBounds(selectedCategory);
            if (bounds != null && mx >= bounds[0] && mx <= bounds[0] + bounds[2]
                    && my >= bounds[1] && my <= bounds[1] + bounds[3] && button == 0) {
                if (colorPicker != 0 && my >= bounds[1] + settingsRows() * 29
                        && my <= bounds[1] + settingsRows() * 29 + 24) {
                    int index = (mx - (bounds[0] + 10)) / 22;
                    if (index >= 0 && index < PALETTE.length) applyPickerColor(PALETTE[index]);
                    return true;
                }
                if (!moduleSettings(selectedModule).isEmpty()) {
                    handleModuleSettingClick(mx,my,bounds[0],bounds[1],bounds[2],false);
                } else {
                    handleSettingClick(mx, my, bounds[0], bounds[1] - 36, bounds[2]);
                }
                return true;
            }
        }
        for(int i=0;i<4;i++) {
            int x=winX[i], y=winY[i], bottom=collapsed[i] ? y+27 : Math.min(height-30,y+winH);
            if(mx>=x && mx<=x+winW && my>=y && my<=bottom) {
                if(my<y+27 && button==1) {
                    collapsed[i] = !collapsed[i];
                    SpiderClient.saveGuiState(winX, winY, scroll, collapsed);
                    return true;
                }
                if(my<y+27 && button==0) { dragging=i; dragOffsetX=mx-x; dragOffsetY=my-y; return true; }
                Module[] list=filteredModules(i);
                int cursorY = y + 33;
                for (int n = scroll[i]; n < list.length; n++) {
                    Module candidate = list[n];
                    if (cursorY + 22 > bottom - 3) break;
                    if (mx >= x + 5 && mx <= x + winW - 5 && my >= cursorY && my < cursorY + 22) {
                        if (button == 2) {
                            bindingModule = candidate;
                            settingsOpen = false;
                            colorPicker = 0;
                            return true;
                        }
                        boolean sameModule = selectedModule == candidate && selectedCategory == i;
                        boolean wasOpen = settingsOpen && sameModule;
                        if (!sameModule) settingsProgress = 0.0f;
                        selectedModule = candidate;
                        selectedCategory = i;
                        if (button == 1) {
                            settingsOpen = !wasOpen;
                            colorPicker = 0;
                        } else if (button == 0) {
                            settingsOpen = false;
                            colorPicker = 0;
                            toggle(candidate);
                        }
                        return true;
                    }
                    cursorY += 25;
                    if (settingsOpen && selectedCategory == i && selectedModule == candidate) {
                        cursorY += settingsRows(candidate) * 29 + (colorPicker == 0 ? 5 : 29);
                    }
                }
                return true;
            }
        }
        return super.mouseClicked(event,doubleClick);
    }

    private int[] inlineSettingsBounds(int category) {
        if (category < 0 || category >= 4 || selectedModule == null) return null;
        Module[] list = filteredModules(category);
        int cursor = winY[category] + 33;
        for (int n = scroll[category]; n < list.length; n++) {
            Module m = list[n];
            if (m == selectedModule && category == selectedCategory) {
                int top = cursor + 25;
                int fullHeight = settingsRows(m) * 29 + (colorPicker == 0 ? 5 : 29);
                int h = Math.max(1, Math.round(fullHeight * settingsProgress));
                return new int[]{winX[category], top, winW, h};
            }
            cursor += 25;
            if (settingsOpen && selectedCategory == category && m == selectedModule) {
                int fullHeight = settingsRows(m) * 29 + (colorPicker == 0 ? 5 : 29);
                cursor += Math.max(1, Math.round(fullHeight * settingsProgress));
            }
        }
        return null;
    }

    private void handleSettingClick(int mx,int my,int x,int y,int w) {
        int sy=y+36;
        int d=step(mx,x,w);
        if(selectedModule==Module.SPIDER) {
            if(row(mx,my,x,sy,w)){SpiderClient.cycleMode();return;} sy+=29;
            if(row(mx,my,x,sy,w)){SpiderClient.changeMotion(d*.05f);return;} sy+=29;
            if(row(mx,my,x,sy,w)) SpiderClient.changeJumpHeight(d*.02f);
        } else if(selectedModule==Module.FLY) {
            if(row(mx,my,x,sy,w)){SpiderClient.cycleFlyMode();return;} sy+=29;
            if(row(mx,my,x,sy,w)){SpiderClient.changeFlySpeed(d*.05);return;} sy+=29;
            if(row(mx,my,x,sy,w)) SpiderClient.changeVerticalSpeed(d*.05);
        } else if(selectedModule==Module.CLICKTP) {
            int[] offsets={0,29,58,87,116};
            for(int i=0;i<offsets.length;i++) if(row(mx,my,x,sy+offsets[i],w)) {
                switch(i){case 0->ClickTpController.changeRange(d*10);case 1->ClickTpController.changeCooldown(d*5);
                    case 2->ClickTpController.changeLagAfter(d*5);case 3->ClickTpController.changeJumps(d);case 4->ClickTpController.changeStartDelay(d);} return;
            }
        } else if(selectedModule==Module.THUNDER_CLICKTP) {
            if(row(mx,my,x,sy,w)){ThunderClickTpController.changeBlockOffset(d*.1f);return;} sy+=29;
            if(row(mx,my,x,sy,w)){ThunderClickTpController.changeSpoofs(d);return;} sy+=29;
            if(row(mx,my,x,sy,w)) ThunderClickTpController.toggleGround();
        } else if(selectedModule==Module.NAME_TAGS) {
            if(row(mx,my,x,sy,w)){VisualModules.toggleNameHealth();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleNameDistance();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.changeNameScale(d==0?.05f:d*.05f);return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.changeNameRange(d==0?8:d*8);return;} sy+=29;
            if(row(mx,my,x,sy,w)){colorPicker=1;return;} sy+=29;
            if(row(mx,my,x,sy,w)) colorPicker=2;
        } else if(selectedModule==Module.JUMP_CIRCLE) {
            if(row(mx,my,x,sy,w)){VisualModules.cycleJumpParticle();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.changeJumpCount(d==0?4:d*4);return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.changeJumpRadius(d==0?.1f:d*.1f);return;} sy+=29;
            if(row(mx,my,x,sy,w)) colorPicker=3;
        } else if(selectedModule==Module.PARTICLES) {
            if(row(mx,my,x,sy,w)){VisualModules.cycleParticleType();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.changeParticleDensity(d==0?1:d);return;} sy+=29;
            if(row(mx,my,x,sy,w)) VisualModules.changeParticleRadius(d==0?.1f:d*.1f);
        } else if(selectedModule==Module.STORAGE_ESP) {
            if(row(mx,my,x,sy,w)){VisualModules.changeStorageRadius(d==0?1:d);return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleStorageChests();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleStorageBarrels();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleStorageShulkers();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleStorageUtility();return;} sy+=29;
            if(row(mx,my,x,sy,w)) colorPicker=4;
        } else if(selectedModule==Module.WORLD_TWEAKS) {
            if(row(mx,my,x,sy,w)){VisualModules.changeWorldTime(d==0?1:d);return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.cycleWorldWeather();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleGammaOverride();return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.changeWorldGamma(d==0?.1:d*.1);return;} sy+=29;
            if(row(mx,my,x,sy,w)){VisualModules.toggleWorldTint();return;} sy+=29;
            if(row(mx,my,x,sy,w)){colorPicker=5;return;} sy+=29;
            if(row(mx,my,x,sy,w)) VisualModules.changeWorldTintStrength(d==0?.05f:d*.05f);
        } else if(selectedModule==Module.ANIMATIONS) {
            if(row(mx,my,x,sy,w)){VisualModules.toggleAnimationMainHand();return;} sy+=29;
            if(row(mx,my,x,sy,w)) VisualModules.toggleAnimationOffHand();
        } else if(selectedModule==Module.ASPECT_RATIO && row(mx,my,x,sy,w)) {
            VisualModules.changeRatio(d==0?.05f:d*.05f);
        }
    }
    private boolean row(int mx,int my,int x,int y,int w){return mx>=x+7&&mx<=x+w-7&&my>=y&&my<y+25;}
    private int step(int mx,int x,int w){
        if (mx >= x + w - 48 && mx < x + w - 25) return -1;
        if (mx >= x + w - 24) return 1;
        return 0;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (settingDragIndex >= 0 && settingsOpen && selectedCategory >= 0) {
            int[] bounds=inlineSettingsBounds(selectedCategory);
            if (bounds!=null) updateModuleSlider((int)event.x(),settingDragIndex,bounds[0],bounds[2]);
            return true;
        }
        if (dragging >= 0) {
            winX[dragging] = Math.max(0, Math.min(width - winW, (int) event.x() - dragOffsetX));
            winY[dragging] = Math.max(4, Math.min(height - 70, (int) event.y() - dragOffsetY));
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (dragging >= 0) SpiderClient.saveGuiState(winX, winY, scroll, collapsed);
        dragging=-1;
        settingDragIndex=-1;
        return super.mouseReleased(event);
    }
    @Override public void mouseMoved(double mx,double my) {
        if(dragging>=0){winX[dragging]=Math.max(0,Math.min(width-winW,(int)mx-dragOffsetX));winY[dragging]=Math.max(4,Math.min(height-70,(int)my-dragOffsetY));}
        super.mouseMoved(mx,my);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical) {
        for(int i=0;i<4;i++) if(!collapsed[i] && mx>=winX[i]&&mx<=winX[i]+winW&&my>=winY[i]+27&&my<=winY[i]+winH) {
            scroll[i]=Math.max(0,Math.min(Math.max(0,filteredModules(i).length-1),scroll[i]+(vertical<0?1:-1)));return true;
        }
        return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (bindingModule != null) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                bindingModule = null;
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_DELETE || event.key() == GLFW.GLFW_KEY_BACKSPACE) {
                SpiderClient.setModuleBind(bindId(bindingModule), GLFW.GLFW_KEY_UNKNOWN);
                bindingModule = null;
                return true;
            }
            if (event.key() != GLFW.GLFW_KEY_UNKNOWN) {
                SpiderClient.setModuleBind(bindId(bindingModule), event.key());
                bindingModule = null;
                return true;
            }
        }
        if (searchFocused) {
            if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
                if (!searchText.isEmpty()) searchText = searchText.substring(0, searchText.length() - 1);
                resetScroll();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                searchFocused = false;
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (searchFocused) {
            int cp = event.codepoint();
            if (Character.isValidCodePoint(cp) && !Character.isISOControl(cp) && searchText.length() < 40) {
                searchText += new String(Character.toChars(cp));
                resetScroll();
            }
            return true;
        }
        return super.charTyped(event);
    }

    private void resetScroll() {
        for (int i = 0; i < scroll.length; i++) scroll[i] = 0;
    }

    private Module[] filteredModules(int category) {
        Module[] all = modules(category);
        if (searchText.isBlank()) return all;
        String query = searchText.toLowerCase(java.util.Locale.ROOT);
        return java.util.Arrays.stream(all)
                .filter(m -> moduleName(m).toLowerCase(java.util.Locale.ROOT).contains(query)
                        || m.name().toLowerCase(java.util.Locale.ROOT).contains(query))
                .toArray(Module[]::new);
    }

    @Override public void removed() {
        SpiderClient.saveGuiState(winX, winY, scroll, collapsed);
        super.removed();
    }

    @Override public boolean isPauseScreen(){return false;}

    private Module[] modules(int i){return switch(CATEGORIES[i]){
        case MOVEMENT->new Module[]{Module.SPIDER,Module.FLY,Module.AIRWALK};
        case EXPLOIT->new Module[]{Module.CLICKTP,Module.THUNDER_CLICKTP};
        case RENDER->new Module[]{Module.ANIMATIONS,Module.ASPECT_RATIO,Module.JUMP_CIRCLE,Module.NAME_TAGS,Module.PARTICLES,Module.STORAGE_ESP};
        case WORLD->new Module[]{Module.WORLD_TWEAKS};};}
    private String categoryName(int i){return switch(CATEGORIES[i]){case MOVEMENT->"MOVEMENT";case EXPLOIT->"EXPLOIT";case RENDER->"RENDER";case WORLD->"WORLD";};}
    private String bindId(Module module) { return module.name().toLowerCase(java.util.Locale.ROOT); }
    private String moduleName(Module m){return switch(m){
        case SPIDER->"Spider";case FLY->"Fly";case AIRWALK->"AirWalk";case CLICKTP->"LB ClickTP";case THUNDER_CLICKTP->"Thunder ClickTP";
        case ANIMATIONS->"Animations";case ASPECT_RATIO->"AspectRatio";case JUMP_CIRCLE->"JumpCircle";case NAME_TAGS->"NameTags";case PARTICLES->"Particles";case STORAGE_ESP->"StorageESP";case WORLD_TWEAKS->"WorldTweaks";};}
    private String description(Module m){return switch(m){case AIRWALK->"AirWalk keeps the player above the surface.";case ANIMATIONS->"NoSwap item animation.";case JUMP_CIRCLE->"Particle ring on jump.";case NAME_TAGS->"Player name, health and distance.";case PARTICLES->"Particles around the player.";default->"No extra settings.";};}
    private boolean enabled(Module m){return switch(m){
        case SPIDER->SpiderClient.isEnabled();case FLY->SpiderClient.isFlyEnabled();case AIRWALK->SpiderClient.isAirWalkEnabled();
        case CLICKTP->SpiderClient.isClickTpEnabled();case THUNDER_CLICKTP->SpiderClient.isThunderClickTpEnabled();
        case ANIMATIONS->VisualModules.animations();case ASPECT_RATIO->VisualModules.aspectRatio();case JUMP_CIRCLE->VisualModules.jumpCircle();
        case NAME_TAGS->VisualModules.nameTags();case PARTICLES->VisualModules.particles();case STORAGE_ESP->VisualModules.storageEsp();case WORLD_TWEAKS->VisualModules.worldTweaks();};}
    private void toggle(Module m){switch(m){
        case SPIDER->SpiderClient.setEnabled(!SpiderClient.isEnabled());case FLY->SpiderClient.setFlyEnabled(!SpiderClient.isFlyEnabled());case AIRWALK->SpiderClient.setAirWalkEnabled(!SpiderClient.isAirWalkEnabled());
        case CLICKTP->SpiderClient.setClickTpEnabled(!SpiderClient.isClickTpEnabled());case THUNDER_CLICKTP->SpiderClient.setThunderClickTpEnabled(!SpiderClient.isThunderClickTpEnabled());
        case ANIMATIONS->VisualModules.toggle("animations");case ASPECT_RATIO->VisualModules.toggle("aspect");case JUMP_CIRCLE->VisualModules.toggle("jump");case NAME_TAGS->VisualModules.toggle("nametags");
        case PARTICLES->VisualModules.toggle("particles");case STORAGE_ESP->VisualModules.toggle("storage");case WORLD_TWEAKS->VisualModules.toggle("world");}}
    private String fmt(double n){return String.format(java.util.Locale.ROOT,"%.2f",n);}
}
