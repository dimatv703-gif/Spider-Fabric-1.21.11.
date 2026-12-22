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
        int center = this.width / 2;
        int top = this.height / 2 - 54;

        addRenderableWidget(Button.builder(statusText(), button -> {
            SpiderClient.setEnabled(!SpiderClient.isEnabled());
            button.setMessage(statusText());
        }).bounds(center - 90, top, 180, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Скорость −"), button -> {
            SpiderClient.changeSpeed(-0.02f);
        }).bounds(center - 90, top + 27, 85, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Скорость +"), button -> {
            SpiderClient.changeSpeed(0.02f);
        }).bounds(center + 5, top + 27, 85, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(center - 90, top + 62, 180, 20).build());
    }

    private static Component statusText() {
        return Component.literal("Spider: " + (SpiderClient.isEnabled() ? "ВКЛ" : "ВЫКЛ"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(this.font, "SPIDER", this.width / 2, this.height / 2 - 78, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
                String.format(java.util.Locale.ROOT, "Скорость подъёма: %.2f", SpiderClient.getClimbSpeed()),
                this.width / 2, this.height / 2 + 1, 0xBDBDFF);
        graphics.drawCenteredString(this.font, "B — меню    G — включить/выключить", this.width / 2,
                this.height / 2 + 92, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
