package dev.clown.giveaway;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

class ArenaScreen extends Screen {
    ArenaScreen() { super(Component.literal("Giveaway")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Game game = Mod.game;
        int w = width, h = height, top = 16;
        double sx = w / 1000.0, sy = (h - top) / 500.0;
        g.fill(0, 0, w, top, 0xFF120818);
        g.fill(0, top, w, h, Menu.FLOORS[Mod.config.theme % 4]);
        int[] tiles = {0xFFB83A3A, 0xFF3A62B8, 0xFF3AA04A, 0xFFC9B52E};
        for (int i = 0; i < 1000; i += 20) for (int j = 0; j < 500; j += 20) {
            int color = game.mode.equals("colors") && !game.entries ? tiles[Game.tile(i, j)]
                : game.running && game.zone() && game.outside(i + 10, j + 10) ? 0xFF8A2A14 : 0;
            if (color != 0) g.fill((int) (i * sx), top + (int) (j * sy),
                (int) Math.ceil((i + 20) * sx), top + (int) Math.ceil((j + 20) * sy), color);
        }
        for (Game.Hazard z : game.hazards)
            g.fill((int) ((z.x - z.w) * sx), Math.max(top, top + (int) ((z.y - z.h) * sy)),
                   (int) ((z.x + z.w) * sx), top + (int) ((z.y + z.h) * sy), z.timer < 0 ? 0xFF222222 : 0x80FF2020);
        if (game.mode.equals("colors") && game.running) {
            String[] names = {"RED", "BLUE", "GREEN", "YELLOW"};
            g.centeredText(font, "Stand on " + names[game.safeColor], w / 2, top + 6, 0xFFFFFFFF);
        }
        String head = Mod.config.title;
        g.text(font, head, 6, 4, 0xFF22E5E5);
        g.text(font, game.mode.toUpperCase(), 14 + font.width(head), 4, 0xFFFFFFFF);
        String info = game.alive().size() + " alive, " + game.monsters.size() + " monsters   Prize: "
            + Mod.config.prize + "   " + game.players.size() + " players";
        g.text(font, info, w - font.width(info) - 6, 4, 0xFFFFFFFF);

        for (Game.Dot p : game.players) {
            int x = (int) (p.x * sx), y = top + (int) (p.y * sy);
            if (!p.alive) { g.fill(x - 4, y - 2, x + 4, y + 2, 0xFF7A1010); continue; }
            int k = Mod.config.size;
            g.fill(x - 3 * k, y - 6 * k, x + 3 * k, y, 0xFFC68E6E);
            g.fill(x - 3 * k, y, x + 3 * k, y + 8 * k, p.color);
            if (p == game.pick) g.fill(x - 6, y + 9, x + 6, y + 11, 0xFFFFFF00);
            if (Mod.config.showNames) g.centeredText(font, p.name, x, y - 6 * k - 10, 0xFFFFFFFF);
        }
        for (Game.Dot m : game.monsters) {
            int x = (int) (m.x * sx), y = top + (int) (m.y * sy);
            g.fill(x - 4, y - 14, x + 4, y - 6, 0xFF0B0B0B);
            g.fill(x - 3, y - 11, x + 3, y - 9, 0xFFE01010);
            g.fill(x - 2, y - 6, x + 2, y + 12, 0xFF0B0B0B);
        }
        if (game.entries) g.centeredText(font, "Type !join YourName in chat", w / 2, h - 14, 0xFFFFFF55);
        if (game.winner != null) {
            g.fill(0, h / 2 - 14, w, h / 2 + 14, 0xE0000000);
            g.centeredText(font, "WINNER: " + game.winner.name, w / 2, h / 2 - 4, 0xFFFFD700);
        }
    }
}
