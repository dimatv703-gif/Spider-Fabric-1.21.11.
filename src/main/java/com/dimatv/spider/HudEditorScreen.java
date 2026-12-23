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
        g.fill(0, 0, width, height, 0x70060810);
        for (int x = 0; x < width; x += 40) g.fill(x, 0, x + 1, height, 0x0CFFFFFF);
        for (int y = 0; y < height; y += 40) g.fill(0, y, width, y + 1, 0x0CFFFFFF);
        BanGuiRender.roundedRect(g, 12, 13, width - 24, 34, 10, 0x45000000);
        BanGuiRender.roundedRect(g, 12, 10, width - 24, 34, 10, 0xE20C101A);
        BanGuiRender.roundedRect(g, 22, 10, 34, 2, 1, 0xFF9B7BFF);
        BanGuiRender.roundedRect(g, 22, 18, 7, 18, 3, 0xFF00C8FF);
        g.drawString(font, "BanClient  /  HUD EDITOR", 38, 22, 0xFFFFFFFF, false);
        g.drawString(font, "ЛКМ - двигать   /   ПКМ - вкл/выкл   /   Колесо - размер   /   ESC - выход",
                Math.max(220, width - 350), 22, 0xFF9090A8, false);
        HudManager.renderEditor(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 1 && HudManager.toggleAt(event.x(), event.y())) return true;
        if (event.button() == 0 && HudManager.beginDrag(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        HudManager.dragTo(event.x(), event.y(), width, height);
        return true;
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (HudManager.resizeAt(mouseX, mouseY, verticalAmount)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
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
