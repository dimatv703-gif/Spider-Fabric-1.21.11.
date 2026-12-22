package com.dimatv.spider;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SpiderScreen extends Screen {
    public SpiderScreen() {
        super(Component.literal("Spider"));
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(240, this.width - 24);
        int left = (this.width - buttonWidth) / 2;
        int top = Math.max(12, this.height / 2 - 88);
        int gap = 25;

        addRenderableWidget(Button.builder(statusText(), button -> {
            SpiderClient.setEnabled(!SpiderClient.isEnabled());
            button.setMessage(statusText());
        }).bounds(left, top, buttonWidth, 22).build());

        addRenderableWidget(Button.builder(SpiderClient.modeText(), button -> {
            SpiderClient.cycleMode();
            button.setMessage(SpiderClient.modeText());
        }).bounds(left, top + gap, buttonWidth, 22).build());

        int half = (buttonWidth - 8) / 2;
        addRenderableWidget(Button.builder(Component.literal("Motion −"), button ->
                SpiderClient.changeMotion(-0.05f))
                .bounds(left, top + gap * 2, half, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Motion +"), button ->
                SpiderClient.changeMotion(0.05f))
                .bounds(left + half + 8, top + gap * 2, half, 22).build());

        addRenderableWidget(Button.builder(Component.literal("JumpHeight −"), button ->
                SpiderClient.changeJumpHeight(-0.02f))
                .bounds(left, top + gap * 3, half, 22).build());
        addRenderableWidget(Button.builder(Component.literal("JumpHeight +"), button ->
                SpiderClient.changeJumpHeight(0.02f))
                .bounds(left + half + 8, top + gap * 3, half, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(left, top + gap * 4 + 5, buttonWidth, 22).build());
    }

    private static Component statusText() {
        return Component.literal("Spider: " + (SpiderClient.isEnabled() ? "ВКЛ" : "ВЫКЛ"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderTransparentBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);
        int center = this.width / 2;
        int top = Math.max(12, this.height / 2 - 112);
        graphics.drawCenteredString(this.font, "SPIDER", center, top, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
                String.format(java.util.Locale.ROOT, "Motion: %.2f   JumpHeight: %.2f",
                        SpiderClient.getMotion(), SpiderClient.getJumpHeight()),
                center, top + 12, 0xBDBDFF);
        graphics.drawCenteredString(this.font, "B — меню | G — включить/выключить",
                center, Math.min(this.height - 14, top + 155), 0xAAAAAA);
        graphics.drawCenteredString(this.font, "Управление также доступно касанием",
                center, Math.min(this.height - 26, top + 143), 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
