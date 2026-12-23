package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Mojang-mappings port of the ThunderHack Recode ClickGUI component model.
 *
 * The original project uses the ClickGUI -> Category -> ModuleButton ->
 * AbstractElement hierarchy. This class keeps that hierarchy while replacing
 * ThunderHack's ModuleManager, Setting and Render2DEngine dependencies with
 * small BanClient-facing adapters and 1.21.11 GuiGraphics calls.
 *
 * Adapted for BanClient from ThunderHack Recode (GPL-3.0):
 * https://github.com/Pan4ur/ThunderHack-Recode
 */
final class ThunderHackGuiPort {
    private ThunderHackGuiPort() {}

    interface ModuleAccess {
        String name();
        String description();
        boolean enabled();
        void toggle();
        String bindName();
        void bind(int keyCode);
    }

    interface SettingAccess {
        String name();
        boolean visible();
    }

    abstract static class AbstractElement {
        protected final SettingAccess setting;
        protected float x, y, width, height = 16;
        protected boolean hovered;

        AbstractElement(SettingAccess setting) {
            this.setting = Objects.requireNonNull(setting);
        }

        final void layout(float x, float y, float width) {
            this.x = x;
            this.y = y;
            this.width = width;
        }

        float height() { return setting.visible() ? height : 0; }

        void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
            hovered = setting.visible() && mouseX >= x && mouseX <= x + width
                    && mouseY >= y && mouseY <= y + height;
            if (setting.visible()) {
                BanGuiRender.roundedRect(g, (int)x, (int)y, (int)width, (int)height, 3,
                        hovered ? 0xB8283346 : 0x94171D29);
                BanGuiRender.roundedRect(g, (int)x + 2, (int)y + (int)height - 2,
                        (int)width - 4, 1, 1, 0xA8303C50);
                BanGuiRender.drawString(g, font, setting.name(), (int)x + 7, (int)y + 4, 0xFFE0E7F1, false);
            }
        }

        boolean mouseClicked(double mouseX, double mouseY, int button) { return false; }
        void mouseReleased(double mouseX, double mouseY, int button) {}
    }

    static final class BooleanElement extends AbstractElement {
        private final Supplier<Boolean> getter;
        private final Consumer<Boolean> setter;

        BooleanElement(SettingAccess setting, Supplier<Boolean> getter, Consumer<Boolean> setter) {
            super(setting); this.getter = getter; this.setter = setter;
        }

        @Override void render(GuiGraphics g, Font font, int mx, int my) {
            super.render(g, font, mx, my);
            if (!setting.visible()) return;
            boolean value = getter.get();
            int sx = (int)(x + width - 34), sy = (int)y + 3;
            BanGuiRender.roundedRect(g, sx, sy, 26, 12, 3, value ? 0xFF7956A5 : 0xFF514D5A);
            BanGuiRender.roundedRect(g, sx + (value ? 14 : 2), sy + 2, 10, 8, 3, 0xFFF4EEFF);
        }

        @Override boolean mouseClicked(double mx, double my, int button) {
            if (button != 0 || !hovered) return false;
            setter.accept(!getter.get());
            return true;
        }
    }

    static final class SliderElement extends AbstractElement {
        private final DoubleSupplier getter;
        private final DoubleConsumer setter;
        private final double min, max;
        private boolean dragging;

        SliderElement(SettingAccess setting, DoubleSupplier getter, DoubleConsumer setter, double min, double max) {
            super(setting); this.getter = getter; this.setter = setter;
            this.min = min; this.max = max;
        }

        private void update(double mx) {
            double left = x + width - 78, right = x + width - 9;
            double p = Math.max(0, Math.min(1, (mx - left) / Math.max(1, right - left)));
            setter.accept(min + p * (max - min));
        }

        @Override void render(GuiGraphics g, Font font, int mx, int my) {
            super.render(g, font, mx, my);
            if (!setting.visible()) return;
            double value = Math.max(min, Math.min(max, getter.getAsDouble()));
            double p = (value - min) / (max - min);
            String label = String.format(java.util.Locale.ROOT, "%.2f", value);
            BanGuiRender.drawString(g, font, label, (int)(x + width - 76), (int)y + 2, 0xFFE9DFFF, false);
            int left = (int)(x + width - 78), right = (int)(x + width - 9), ty = (int)y + 13;
            int knob = left + (int)Math.round((right - left) * p);
            BanGuiRender.roundedRect(g, left, ty, Math.max(1, right - left), 2, 1, 0xFF514D5A);
            BanGuiRender.roundedRect(g, left, ty, Math.max(1, knob - left), 2, 1, 0xFFB68CFF);
            BanGuiRender.roundedRect(g, knob - 2, ty - 2, 5, 6, 2, 0xFFEAD9FF);
            if (dragging) update(mx);
        }

        @Override boolean mouseClicked(double mx, double my, int button) {
            if (button != 0 || !hovered || mx < x + width - 82) return false;
            dragging = true; update(mx); return true;
        }

        @Override void mouseReleased(double mx, double my, int button) { if (button == 0) dragging = false; }
    }

    static final class ModeElement extends AbstractElement {
        private final Supplier<String> getter;
        private final Runnable cycle;

        ModeElement(SettingAccess setting, Supplier<String> getter, Runnable cycle) {
            super(setting); this.getter = getter; this.cycle = cycle;
        }

        @Override void render(GuiGraphics g, Font font, int mx, int my) {
            super.render(g, font, mx, my);
            if (setting.visible()) BanGuiRender.drawString(g, font, getter.get() + "  ›",
                    (int)(x + width - 75), (int)y + 5, 0xFFE9DFFF, false);
        }

        @Override boolean mouseClicked(double mx, double my, int button) {
            if (button != 0 || !hovered) return false;
            cycle.run(); return true;
        }
    }

    static final class ColorElement extends AbstractElement {
        private final Supplier<Integer> getter;
        private final Consumer<Integer> setter;
        private boolean open, draggingSv, draggingHue;
        private float hue, saturation = 1f, brightness = 1f;

        ColorElement(SettingAccess setting, Supplier<Integer> getter, Consumer<Integer> setter) {
            super(setting); this.getter = getter; this.setter = setter;
        }

        private static float[] rgbToHsv(int color) {
            float r = ((color >> 16) & 255) / 255f;
            float g = ((color >> 8) & 255) / 255f;
            float b = (color & 255) / 255f;
            float max = Math.max(r, Math.max(g, b));
            float min = Math.min(r, Math.min(g, b));
            float delta = max - min;
            float h = 0f;
            if (delta != 0f) {
                if (max == r) h = ((g - b) / delta) % 6f;
                else if (max == g) h = (b - r) / delta + 2f;
                else h = (r - g) / delta + 4f;
                h /= 6f;
                if (h < 0f) h += 1f;
            }
            return new float[]{h, max == 0f ? 0f : delta / max, max};
        }

        private static int hsvToRgb(float h, float s, float v) {
            float scaled = (h - (float)Math.floor(h)) * 6f;
            int sector = (int)scaled;
            float f = scaled - sector;
            float p = v * (1f - s), q = v * (1f - f * s), t = v * (1f - (1f - f) * s);
            float r, g, b;
            switch (sector % 6) {
                case 0 -> { r = v; g = t; b = p; }
                case 1 -> { r = q; g = v; b = p; }
                case 2 -> { r = p; g = v; b = t; }
                case 3 -> { r = p; g = q; b = v; }
                case 4 -> { r = t; g = p; b = v; }
                default -> { r = v; g = p; b = q; }
            }
            return 0xFF000000 | ((int)(r * 255f) << 16) | ((int)(g * 255f) << 8) | (int)(b * 255f);
        }

        @Override float height() { return setting.visible() ? (open ? 72 : 16) : 0; }

        private void syncFromColor() {
            int color = getter.get();
            float[] hsb = rgbToHsv(color);
            hue = hsb[0]; saturation = hsb[1]; brightness = hsb[2];
        }

        private void applyColor() {
            setter.accept(hsvToRgb(hue, saturation, brightness) | 0xFF000000);
        }

        private void updatePicker(double mx, double my) {
            int squareRight = (int)(x + width - 30);
            int squareBottom = (int)y + 64;
            if (mx >= x + 6 && mx <= squareRight && my >= y + 20 && my <= squareBottom) {
                saturation = (float)Math.max(0, Math.min(1, (mx - (x + 6)) / Math.max(1, squareRight - (x + 6))));
                brightness = 1f - (float)Math.max(0, Math.min(1, (my - (y + 20)) / 44.0));
                applyColor();
            } else if (mx >= x + width - 22 && mx <= x + width - 10 && my >= y + 20 && my <= squareBottom) {
                hue = 1f - (float)Math.max(0, Math.min(1, (my - (y + 20)) / 44.0));
                applyColor();
            }
        }

        @Override void render(GuiGraphics g, Font font, int mx, int my) {
            float oldHeight = height;
            height = 16;
            super.render(g, font, mx, my);
            height = oldHeight;
            if (!setting.visible()) return;
            BanGuiRender.roundedRect(g, (int)(x + width - 24), (int)y + 2, 14, 13, 3, getter.get());
            BanGuiRender.drawString(g, font, open ? "▴" : "▾", (int)(x + width - 39), (int)y + 4, 0xFFBBA9D7, false);
            if (!open) return;

            int sx = (int)x + 6, sy = (int)y + 20;
            int right = (int)(x + width - 30), bottom = sy + 44;
            int cellsX = Math.max(1, right - sx);
            for (int ix = 0; ix < cellsX; ix += 3) {
                float sat = (float)(ix / (double)Math.max(1, cellsX));
                for (int iy = 0; iy < 44; iy += 3) {
                    float bri = 1f - iy / 44f;
                    g.fill(sx + ix, sy + iy, Math.min(right, sx + ix + 3), Math.min(bottom, sy + iy + 3),
                            hsvToRgb(hue, sat, bri) | 0xFF000000);
                }
            }
            int hx = (int)(x + width - 22);
            for (int iy = 0; iy < 44; iy += 2) {
                float h = 1f - iy / 44f;
                g.fill(hx, sy + iy, hx + 12, Math.min(bottom, sy + iy + 2),
                        hsvToRgb(h, 1f, 1f) | 0xFF000000);
            }
            int markerX = sx + Math.round(saturation * (right - sx));
            int markerY = sy + Math.round((1f - brightness) * 44);
            g.fill(markerX - 2, markerY - 2, markerX + 3, markerY + 3, 0xFFFFFFFF);
            g.fill(hx - 1, sy + Math.round((1f - hue) * 44) - 1, hx + 13,
                    sy + Math.round((1f - hue) * 44) + 2, 0xFFFFFFFF);
            if (draggingSv || draggingHue) updatePicker(mx, my);
        }

        @Override boolean mouseClicked(double mx, double my, int button) {
            if (button != 0 || !setting.visible()) return false;
            if (!open && hovered) {
                syncFromColor(); open = true; height = 72; return true;
            }
            if (open && mx >= x && mx <= x + width && my >= y + 18 && my <= y + 66) {
                if (mx >= x + width - 24) draggingHue = true; else draggingSv = true;
                updatePicker(mx, my); return true;
            }
            if (open && hovered) { open = false; height = 16; return true; }
            return false;
        }

        @Override void mouseReleased(double mx, double my, int button) {
            if (button == 0) { draggingSv = false; draggingHue = false; }
        }
    }

    static final class ModuleButton {
        private final ModuleAccess module;
        private final List<AbstractElement> elements = new ArrayList<>();
        private boolean open, binding, visibleOnScreen;
        private float x, y, width, rowHeight = 44;

        ModuleButton(ModuleAccess module) { this.module = Objects.requireNonNull(module); }
        boolean matches(String query) { return module.name().toLowerCase(java.util.Locale.ROOT).contains(query); }
        ModuleButton add(AbstractElement element) { elements.add(element); return this; }
        float height() {
            if (!open) return rowHeight;
            float result = rowHeight;
            for (AbstractElement element : elements) result += element.height() + 3;
            return result;
        }

        void render(GuiGraphics g, Font font, int mx, int my, float x, float y, float width) {
            this.x=x; this.y=y; this.width=width; this.visibleOnScreen = true;
            boolean hover = mx >= x && mx <= x + width && my >= y && my <= y + rowHeight;
            boolean active = module.enabled();
            // Flat, quiet module rows: state is communicated by a slim accent and switch,
            // not by nested outlines or glowing 2010s-style cards.
            int ix = (int)x, iy = (int)y, iw = (int)width;
            BanGuiRender.roundedRect(g, ix, iy, iw, (int)rowHeight, 9,
                    active ? 0xE51A1C2A : hover ? 0xC9161924 : 0xA910121B);
            if (active) BanGuiRender.roundedRect(g, ix, iy + 8, 2, (int)rowHeight - 16, 1, 0xFF9B7BFF);
            BanGuiRender.drawString(g, font, module.name(), ix + 13, iy + 8,
                    active ? 0xFFF7F4FF : 0xFFE0E2EC, false);
            String desc = module.description();
            int maxDesc = Math.max(12, iw - 78);
            while (font.width(desc) > maxDesc && desc.length() > 5) desc = desc.substring(0, desc.length() - 2) + "…";
            BanGuiRender.drawString(g, font, desc, ix + 13, iy + 23, 0xFF858DA2, false);
            String bind = binding ? "PRESS KEY" : module.bindName();
            if (!bind.isBlank() && !"—".equals(bind))
                BanGuiRender.drawString(g, font, bind, ix + 13, iy + 35, 0xFF777F94, false);

            int sx = ix + iw - 43, sy = iy + 12;
            BanGuiRender.roundedRect(g, sx, sy, 32, 18, 9, active ? 0xFF8C6AE8 : 0xFF343846);
            BanGuiRender.roundedRect(g, sx + (active ? 17 : 3), sy + 3, 12, 12, 6,
                    active ? 0xFFFFFFFF : 0xFF9AA1B2);

            if (open) {
                float ey = y + rowHeight + 5;
                BanGuiRender.roundedRect(g, ix + 4, (int)ey, iw - 8,
                        Math.max(1, (int)(height() - rowHeight - 5)), 8, 0xB9121520);
                ey += 5;
                for (AbstractElement element : elements) {
                    if (!element.setting.visible()) continue;
                    element.layout(x + 9, ey, width - 18);
                    element.render(g, font, mx, my);
                    ey += element.height() + 4;
                }
            }
        }

        boolean mouseClicked(double mx, double my, int button) {
            if (!visibleOnScreen) return false;
            if (mx >= x && mx <= x + width && my >= y && my <= y + rowHeight) {
                if (button == 0) module.toggle();
                else if (button == 1) open = !open;
                else if (button == 2) binding = true;
                return true;
            }
            if (open) for (AbstractElement element : elements)
                if (element.mouseClicked(mx, my, button)) return true;
            return false;
        }

        boolean keyPressed(int keyCode) {
            if (!binding) return false;
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { binding = false; return true; }
            module.bind((keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE)
                    ? GLFW.GLFW_KEY_UNKNOWN : keyCode);
            binding = false; return true;
        }

        void mouseReleased(double mx, double my, int button) {
            for (AbstractElement element : elements) element.mouseReleased(mx, my, button);
        }
    }

    static final class Category {
        private final String name;
        private final List<ModuleButton> modules = new ArrayList<>();
        private float x, y, width, height, scroll, contentHeight;
        private float viewTop, viewBottom, viewHeight;
        private int trackTop, trackBottom, thumbHeight;
        private boolean draggingScroll;
        private String searchQuery = "";

        Category(String name, float x, float y, float width, float height) {
            this.name = name; this.x = x; this.y = y; this.width = width; this.height = height;
        }
        Category add(ModuleButton module) { modules.add(module); return this; }
        void setBounds(float x, float y, float width, float height) {
            this.x=x; this.y=y; this.width=width; this.height=height;
        }
        void setSearchQuery(String query) {
            String next = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
            if (!next.equals(searchQuery)) { searchQuery = next; scroll = 0; }
        }
        private List<ModuleButton> filtered() {
            if (searchQuery.isEmpty()) return modules;
            List<ModuleButton> result = new ArrayList<>();
            for (ModuleButton module : modules) if (module.matches(searchQuery)) result.add(module);
            return result;
        }
        void render(GuiGraphics g, Font font, int mx, int my) {
            viewTop = y; viewBottom = y + height;
            viewHeight = Math.max(1, viewBottom - viewTop);
            List<ModuleButton> visible = filtered();
            boolean twoColumns = width >= 390;
            int columns = twoColumns ? 2 : 1;
            float gap = 10;
            float cardWidth = (width - gap * (columns - 1)) / columns;
            contentHeight = 0;
            for (int i=0; i<visible.size(); i+=columns) {
                float rowHeight = 0;
                for (int col=0; col<columns && i+col<visible.size(); col++)
                    rowHeight = Math.max(rowHeight, visible.get(i+col).height());
                contentHeight += rowHeight + 10;
            }
            if (visible.isEmpty()) contentHeight = 0;
            scroll = Math.max(0, Math.min(Math.max(0, contentHeight - viewHeight), scroll));
            g.enableScissor((int)x, (int)viewTop, (int)(x+width), (int)viewBottom);
            float cy = viewTop - scroll;
            for (int i=0; i<visible.size(); i+=columns) {
                float rowHeight = 0;
                for (int col=0; col<columns && i+col<visible.size(); col++)
                    rowHeight = Math.max(rowHeight, visible.get(i+col).height());
                for (int col=0; col<columns && i+col<visible.size(); col++) {
                    ModuleButton module = visible.get(i+col);
                    float cx = x + col*(cardWidth+gap);
                    module.render(g, font, mx, my, cx, cy, cardWidth);
                }
                cy += rowHeight + 10;
            }
            g.disableScissor();
            if (visible.isEmpty()) {
                BanGuiRender.drawCenteredString(g, font, "Ничего не найдено",
                        (int)(x+width/2), (int)(y+height/2-4), 0xFF77778F);
            }
            if (contentHeight > viewHeight) {
                int trackX=(int)(x+width-3);
                trackTop=(int)viewTop; trackBottom=(int)viewBottom;
                int trackHeight=trackBottom-trackTop;
                thumbHeight=Math.max(22,(int)(trackHeight*viewHeight/contentHeight));
                int thumbY=trackTop+(int)((trackHeight-thumbHeight)*(scroll/Math.max(1,contentHeight-viewHeight)));
                BanGuiRender.roundedRect(g,trackX,trackTop,2,trackHeight,1,0x337A50FF);
                BanGuiRender.roundedRect(g,trackX,thumbY,2,thumbHeight,1,0xCC7A50FF);
            }
        }
        boolean mouseClicked(double mx,double my,int button) {
            if (button==0 && contentHeight>viewHeight && mx>=x+width-9 && mx<=x+width
                    && my>=trackTop && my<=trackBottom) {
                draggingScroll=true; updateScrollFromMouse(my); return true;
            }
            if (mx<x || mx>x+width || my<viewTop || my>viewBottom) return false;
            for (ModuleButton module:filtered()) if (module.mouseClicked(mx,my,button)) return true;
            return false;
        }
        private void updateScrollFromMouse(double my) {
            float travel=Math.max(1,(trackBottom-trackTop)-thumbHeight);
            float top=(float)Math.max(trackTop,Math.min(trackBottom-thumbHeight,my-thumbHeight/2.0));
            scroll=(top-trackTop)/travel*Math.max(0,contentHeight-viewHeight);
        }
        void mouseDragged(double mx,double my) { if(draggingScroll) updateScrollFromMouse(my); }
        void mouseReleased(double mx,double my,int button) {
            if(button==0) draggingScroll=false;
            for(ModuleButton module:modules) module.mouseReleased(mx,my,button);
        }
        boolean keyPressed(int keyCode) {
            for(ModuleButton module:modules) if(module.keyPressed(keyCode)) return true;
            return false;
        }
        boolean contains(double mx,double my) {
            return mx>=x && mx<=x+width && my>=y && my<=y+height;
        }
        void scroll(double amount) {
            scroll=Math.max(0,Math.min(Math.max(0,contentHeight-viewHeight),scroll-(float)amount*34f));
        }
    }
}