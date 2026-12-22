package dev.clown.giveaway;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.*;

class Menu extends Screen {
    static final String[] THEMES = {"Backrooms", "Grass", "Night", "Snow"};
    static final int[] FLOORS = {0xFFC2A865, 0xFF4E8F3A, 0xFF23233A, 0xFFDDE8EE};

    Menu() { super(Component.literal("Giveaway settings")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        Mod.Config c = Mod.config;
        int l = width / 2 - 155, r = width / 2 + 5;
        field(l, 30, "Title", c.title, v -> c.title = v);
        field(r, 30, "Prize", c.prize, v -> c.prize = v);
        field(l, 62, "Twitch channel", c.twitchChannel, v -> c.twitchChannel = v);
        field(r, 62, "YouTube video ID", c.youtubeVideoId, v -> c.youtubeVideoId = v);
        field(l, 94, "New YouTube API key (hide stream!)", "", v -> { if (!v.isBlank()) c.youtubeApiKey = v; });
        cycle(r, 94, () -> "Mode: " + c.mode, () ->
            c.mode = Game.MODES[(java.util.Arrays.asList(Game.MODES).indexOf(c.mode) + 1) % Game.MODES.length]);
        cycle(l, 118, () -> "Theme: " + THEMES[c.theme % 4], () -> c.theme = (c.theme + 1) % 4);
        cycle(r, 118, () -> "Player size: " + c.size, () -> c.size = c.size % 3 + 1);
        cycle(l, 140, () -> "Game speed: " + c.speed + "x", () -> c.speed = c.speed % 3 + 1);
        cycle(r, 140, () -> "Names: " + (c.showNames ? "on" : "off"), () -> c.showNames = !c.showNames);
        cycle(l, 162, () -> "Max players: " + c.maxPlayers, () -> c.maxPlayers = c.maxPlayers >= 1000 ? 100 : c.maxPlayers + 100);
        cycle(r, 162, () -> "Add 50 bots (" + Mod.game.players.size() + ")", () -> Mod.bots(50));
        button(l, 190, 96, "Open entries", () -> Mod.open(c.mode));
        button(l + 107, 190, 96, "Start", () -> Mod.start());
        button(l + 214, 190, 96, "Show arena", () -> { Mod.save(); Mod.show = new ArenaScreen(); });
    }

    private void field(int x, int y, String label, String value, Consumer<String> set) {
        EditBox box = new EditBox(font, x, y, 150, 18, Component.literal(label));
        box.setMaxLength(100);
        box.setValue(value);
        box.setHint(Component.literal(label));
        box.setResponder(set);
        addRenderableWidget(box);
    }

    private Button button(int x, int y, int w, String text, Runnable run) {
        return addRenderableWidget(Button.builder(Component.literal(text), b -> run.run()).bounds(x, y, w, 20).build());
    }

    private void cycle(int x, int y, Supplier<String> text, Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(text.get()), b -> {
            run.run();
            b.setMessage(Component.literal(text.get()));
        }).bounds(x, y, 150, 20).build());
    }

    @Override public void removed() { Mod.save(); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, "Giveaway settings", width / 2, 12, 0xFFFFFFFF);
    }
}
