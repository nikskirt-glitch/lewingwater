package ru.livingwater.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.livingwater.ConfigStore;
import ru.livingwater.core.Settings;

public class SettingsScreen extends Screen {
    private final String page;

    public SettingsScreen(String page) {
        super(Component.translatable("screen.livingwater.title"));
        this.page = page;
    }

    @Override
    protected void init() {
        int tab = Math.min(80, (width - 20) / Settings.PAGES.size());
        int x = (width - tab * Settings.PAGES.size()) / 2;
        for (String name : Settings.PAGES) {
            Button button = Button.builder(Component.translatable("page.livingwater." + name),
                    b -> minecraft.setScreen(new SettingsScreen(name))).bounds(x, 24, tab - 2, 20).build();
            button.active = !name.equals(page);
            addRenderableWidget(button);
            x += tab;
        }

        int columnWidth = Math.min(180, (width - 30) / 2);
        int left = width / 2 - columnWidth - 4;
        int index = 0;
        for (Settings.Option option : Settings.OPTIONS) {
            if (!option.page().equals(page)) continue;
            int wx = left + (index % 2) * (columnWidth + 8);
            int wy = 52 + (index / 2) * 22;
            index++;
            if (option.toggle() || option.key().equals("waterColor")) {
                addRenderableWidget(Button.builder(label(option), b -> {
                    Settings settings = settingsFor(option);
                    int next = settings.get(option.key()) + 1;
                    apply(option, next > option.max() ? option.min() : next);
                    b.setMessage(label(option));
                }).bounds(wx, wy, columnWidth, 20).build());
            } else {
                addRenderableWidget(new Slider(wx, wy, columnWidth, option));
            }
        }

        int bottom = height - 26;
        int presetWidth = Math.min(90, (width - 20) / 5);
        int px = (width - presetWidth * 5) / 2;
        for (String preset : Settings.PRESETS) {
            addRenderableWidget(Button.builder(Component.translatable("preset.livingwater." + preset), b -> {
                command("livingwater preset " + preset);
                LivingWaterClient.SERVER.preset(preset);
                minecraft.setScreen(new SettingsScreen(page));
            }).bounds(px, bottom, presetWidth - 2, 20).build());
            px += presetWidth;
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(px, bottom, presetWidth - 2, 20).build());
    }

    private static Settings settingsFor(Settings.Option option) {
        return Settings.isClientOnly(option) ? LivingWaterClient.LOOK : LivingWaterClient.SERVER;
    }

    private static Component label(Settings.Option option) {
        int value = settingsFor(option).get(option.key());
        Component name = Component.translatable("option.livingwater." + option.key());
        Component shown;
        if (option.toggle()) {
            shown = Component.translatable(value != 0 ? "options.on" : "options.off");
        } else if (option.key().equals("waterColor")) {
            shown = Component.translatable("color.livingwater." + value);
        } else {
            shown = Component.literal(String.valueOf(value));
        }
        return Component.translatable("options.generic_value", name, shown);
    }

    private void command(String text) {
        if (minecraft.player != null && LivingWaterClient.serverHasMod) minecraft.player.connection.sendCommand(text);
    }

    private void apply(Settings.Option option, int value) {
        settingsFor(option).set(option.key(), value);
        if (Settings.isClientOnly(option)) {
            ConfigStore.save(LivingWaterClient.LOOK, LivingWaterClient.LOOK_CONFIG);
            minecraft.levelRenderer.allChanged();
        } else {
            command("livingwater set " + option.key() + " " + value);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        if (!LivingWaterClient.serverHasMod) {
            graphics.drawCenteredString(font, Component.translatable("screen.livingwater.no_server"),
                    width / 2, height - 38, 0xFF7777);
        }
    }

    private class Slider extends AbstractSliderButton {
        private final Settings.Option option;
        private int sent;

        Slider(int x, int y, int width, Settings.Option option) {
            super(x, y, width, 20, label(option),
                    (settingsFor(option).get(option.key()) - option.min()) / (double) (option.max() - option.min()));
            this.option = option;
            this.sent = settingsFor(option).get(option.key());
        }

        private int current() {
            return option.min() + (int) Math.round(value * (option.max() - option.min()));
        }

        @Override
        protected void updateMessage() {
            setMessage(label(option));
        }

        @Override
        protected void applyValue() {
            settingsFor(option).set(option.key(), current());
        }

        // Команду шлём один раз, когда ползунок отпустили
        private void flush() {
            if (current() != sent) {
                sent = current();
                apply(option, sent);
            }
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            flush();
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            boolean used = super.keyPressed(key, scan, modifiers);
            if (used) flush();
            return used;
        }
    }
}
