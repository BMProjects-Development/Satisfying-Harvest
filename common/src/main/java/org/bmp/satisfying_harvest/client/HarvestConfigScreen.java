package org.bmp.satisfying_harvest.client;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.bmp.satisfying_harvest.config.HarvestConfig;

public final class HarvestConfigScreen extends Screen {
    private final Screen parent;
    private boolean changed;

    public HarvestConfigScreen(Screen parent) {
        super(Component.translatable("screen.satisfyingharvest.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        HarvestConfig config = HarvestClient.config();
        int top = Math.max(32, (height - 224) / 2);
        toggle("enabled", () -> config.enabled, value -> config.enabled = value, top);
        toggle("planting", () -> config.planting, value -> config.planting = value, top + 24);
        toggle("harvesting", () -> config.harvesting, value -> config.harvesting = value, top + 48);
        toggle("boneMeal", () -> config.boneMeal, value -> config.boneMeal = value, top + 72);
        toggle("tilling", () -> config.tilling, value -> config.tilling = value, top + 96);
        toggle("growth", () -> config.growth, value -> config.growth = value, top + 120);
        addRenderableWidget(Button.builder(intensityLabel(), button -> {
            HarvestConfig.Intensity[] values = HarvestConfig.Intensity.values();
            config.intensity = values[(config.intensity.ordinal() + 1) % values.length];
            changed = true;
            button.setMessage(intensityLabel());
        }).bounds(width / 2 - 140, top + 144, 280, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.satisfyingharvest.reload"), button -> {
            HarvestClient.reload();
            if (HarvestClient.canSaveConfig()) changed = false;
            rebuildWidgets();
        }).bounds(width / 2 - 140, top + 176, 136, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 + 4, top + 176, 136, 20).build());
    }

    private void toggle(String key, BooleanSupplier getter, Consumer<Boolean> setter, int y) {
        addRenderableWidget(Button.builder(toggleLabel(key, getter.getAsBoolean()), button -> {
            setter.accept(!getter.getAsBoolean());
            changed = true;
            button.setMessage(toggleLabel(key, getter.getAsBoolean()));
        }).bounds(width / 2 - 140, y, 280, 20).build());
    }

    private Component toggleLabel(String key, boolean enabled) {
        return Component.translatable("option.satisfyingharvest." + key).append(": ")
                .append(enabled ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    private Component intensityLabel() {
        return Component.translatable("option.satisfyingharvest.intensity").append(": ")
                .append(Component.translatable("intensity.satisfyingharvest." + HarvestClient.config().intensity.name().toLowerCase(java.util.Locale.ROOT)));
    }

    @Override
    //#if 26.4
    //| public void extractRenderState(GuiGraphics graphics) {
        //| super.extractRenderState(graphics);
    //#elif 26.1
    //| public void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        //| super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    //#else
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
    //#endif
        boolean loaded = HarvestClient.canSaveConfig();
        Component heading = loaded ? title : Component.translatable("screen.satisfyingharvest.read_error");
        graphics.drawCenteredString(font, heading, width / 2, Math.max(12, (height - 224) / 2 - 20),
                loaded ? 0xFFFFFFFF : 0xFFFFAA55);
    }

    @Override
    public void onClose() {
        if (changed) HarvestClient.save();
        //#if 26.2
        //| minecraft.gui.setScreen(parent);
        //#else
        minecraft.setScreen(parent);
        //#endif
    }
}
