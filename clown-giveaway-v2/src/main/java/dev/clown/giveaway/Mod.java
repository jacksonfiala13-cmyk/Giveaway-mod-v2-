package dev.clown.giveaway;

import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import java.nio.file.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;

public class Mod implements ClientModInitializer {
    public static class Config {
        public String title = "THECLOWN4964", prize = "1 ELYTRA";
        public String twitchChannel = "", youtubeApiKey = "", youtubeVideoId = "";
        public String mode = "backrooms";
        public int theme = 0, size = 1, speed = 1, maxPlayers = 1000;
        public boolean showNames = true;
    }
    static Config config = new Config();
    static final Game game = new Game();
    static final Chat chat = new Chat();
    static net.minecraft.client.gui.screens.Screen show;

    static void save() {
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("clowngiveaway.json"),
                new GsonBuilder().setPrettyPrinting().create().toJson(config));
        } catch (Exception e) { e.printStackTrace(); }
    }
    static void open(String mode) { save(); game.open(mode); chat.connect(config); }
    static boolean start() {
        if (!game.start()) return false;
        chat.close(); save(); show = new ArenaScreen(); return true;
    }
    static void bots(int n) {
        for (int i = 0; i < n; i++) game.join("test:" + i + ":" + System.nanoTime(), "Bot" + (game.players.size() + 1));
    }

    static void load() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("clowngiveaway.json");
        var gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(p)) config = gson.fromJson(Files.readString(p), Config.class);
            else Files.writeString(p, gson.toJson(config));
        } catch (Exception e) { e.printStackTrace(); }
    }

    public void onInitializeClient() {
        load();
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(literal("giveaway")
            .executes(c -> { show = new Menu(); return 1; })
            .then(literal("open").then(argument("mode", StringArgumentType.word())
                .suggests((c, b) -> { for (String x : Game.MODES) b.suggest(x); return b.buildFuture(); })
                .executes(c -> {
                    load(); config.mode = StringArgumentType.getString(c, "mode");
                    open(config.mode); show = new ArenaScreen(); return 1;
                })))
            .then(literal("start").executes(c -> {
                if (!start()) c.getSource().sendFeedback(Component.literal("Open a giveaway and get 2+ entries first."));
                return 1;
            }))
            .then(literal("show").executes(c -> { show = new ArenaScreen(); return 1; }))
            .then(literal("stop").executes(c -> { chat.close(); game.reset(); return 1; }))
            .then(literal("test").then(argument("n", IntegerArgumentType.integer(1, 500)).executes(c -> {
                bots(IntegerArgumentType.getInteger(c, "n"));
                return 1;
            })))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (String[] e; (e = chat.queue.poll()) != null; ) game.join(e[0], e[1]);
            for (int i = 0; i < config.speed; i++) game.tick();
            if (show != null) { client.gui.setScreen(show); show = null; }
        });
    }
}
