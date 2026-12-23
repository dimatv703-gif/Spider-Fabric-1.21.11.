package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class HudEditorScreen extends Screen {
    public HudEditorScreen() { super(Component.literal("Banclient beta")); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderTransparentBackground(g);
        g.fill(0, 0, width, height, 0x99060910);
        g.fill(10, 8, width - 10, 31, 0xE61A1525);
        g.fill(10, 8, 13, 31, 0xFFB68CFF);
        g.drawString(font, "Banclient beta  /  HUD", 22, 16, 0xFFF3EFFF, false);
        g.drawString(font, "ЛКМ — перемещение · колесо над виджетом — размер · ESC — выход", 120, 16, 0xFFB7AFC5, false);
        HudManager.renderEditor(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && HudManager.beginDrag(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        HudManager.dragTo(event.x(), event.y(), width, height);
        return true;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {\n        if (HudManager.resizeAt(mouseX, mouseY, verticalAmount)) return true;\n        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);\n    }\n\n    @Override public boolean mouseReleased(MouseButtonEvent event) {
        HudManager.endDrag();
        return super.mouseReleased(event);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { HudManager.endDrag(); onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override public void onClose() {
        HudManager.endDrag();
        super.onClose();
    }

    @Override public boolean isPauseScreen() { return false; }
}
