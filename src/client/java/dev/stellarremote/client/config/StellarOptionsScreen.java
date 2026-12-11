package dev.stellarremote.client.config;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

import java.util.function.DoubleConsumer;
import java.util.function.Function;

public final class StellarOptionsScreen extends Screen {
    private final Screen parent;
    private final ClientConfig config = ClientConfig.get();
    private boolean saveError;

    public StellarOptionsScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int column = Math.min(154, (width - 22) / 2);
        int left = width / 2 - column - 4;
        int right = width / 2 + 4;
        int y = Math.max(25, (height - 156) / 2);
        addDrawableChild(CyclingButtonWidget.<ClientConfig.Quality>builder(
            quality -> label("quality." + quality.name().toLowerCase(java.util.Locale.ROOT)))
            .values(ClientConfig.Quality.values()).initially(config.quality)
            .build(left, y, column, 20, label("quality"), (button, value) -> config.quality = value));
        toggle(right, y, column, "cinematic", config.cinematic, value -> config.cinematic = value);
        toggle(left, y + 23, column, "shake", config.cameraShake, value -> config.cameraShake = value);
        toggle(right, y + 23, column, "flash", config.brightFlashes, value -> config.brightFlashes = value);
        toggle(left, y + 46, column, "post", config.postProcessing, value -> config.postProcessing = value);
        slider(right, y + 46, column, "volume", config.volume, 0, 1, value -> config.volume = (float)value);
        slider(left, y + 69, column, "glow", config.glow, 0, 2, value -> config.glow = (float)value);
        slider(right, y + 69, column, "density", config.particleDensity, 0, 2, value -> config.particleDensity = (float)value);
        slider(left, y + 92, column, "size", config.effectSize, 0.5, 1.6, value -> config.effectSize = (float)value);
        slider(right, y + 92, column, "distance", config.renderDistance, 32, 256,
            value -> config.renderDistance = (int)Math.round(value));
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
            .dimensions(width / 2 - 60, y + 122, 120, 20).build());
    }

    private void toggle(int x, int y, int width, String key, boolean initial, java.util.function.Consumer<Boolean> setter) {
        addDrawableChild(CyclingButtonWidget.onOffBuilder(initial).build(x, y, width, 20, label(key),
            (button, value) -> setter.accept(value)));
    }

    private void slider(int x, int y, int width, String key, double initial, double min, double max, DoubleConsumer setter) {
        Function<Double, Text> format = v -> label(key).copy().append(" ")
            .append(key.equals("distance") ? Long.toString(Math.round(v)) : Math.round(v * 100) + "%");
        addDrawableChild(new SliderWidget(x, y, width, 20, format.apply(initial), (initial - min) / (max - min)) {
            @Override
            protected void updateMessage() { setMessage(format.apply(min + value * (max - min))); }

            @Override
            protected void applyValue() { setter.accept(min + value * (max - min)); }
        });
    }

    private static Text label(String key) {
        return Text.translatable("stellar_remote.options." + key);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2,
            Math.max(8, (height - 156) / 2 - 18), 0xECE2FF);
        super.render(context, mouseX, mouseY, delta);
        if (saveError) {
            context.drawCenteredTextWithShadow(textRenderer, label("save_error"), width / 2,
                Math.min(height - 10, Math.max(25, (height - 156) / 2) + 145), 0xFF8F9D);
        }
    }

    @Override
    public void close() {
        if (config.save() && client != null) {
            client.setScreen(parent);
        } else {
            saveError = true;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
