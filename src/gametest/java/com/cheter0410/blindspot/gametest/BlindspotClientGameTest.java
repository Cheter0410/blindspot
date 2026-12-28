package com.cheter0410.blindspot.gametest;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import com.cheter0410.blindspot.gametest.mixin.PlayerInfoUpdatePacketAccessor;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Drives the client through the situations Blindspot caches: a big scoreboard sidebar, a full tab list, a long tab
 * list header and footer, many boats and a wall of maps in item frames, each first unchanged and then while its inputs change. Every phase logs per-call timings ("[bench]").
 * <p>
 * Run it with {@code -Dblindspot.verifyCaches=true} to check every cache hit against vanilla, and with
 * {@code -Dblindspot.disable=all} for the vanilla baseline.
 * <ul>
 *     <li>{@code blindspot.test.scenarios}: comma separated subset of {@code sidebar,tablist,header,boat,maps} (default all)</li>
 *     <li>{@code blindspot.test.ticks}: ticks per phase (default 400)</li>
 *     <li>{@code blindspot.test.scores}, {@code blindspot.test.players}, {@code blindspot.test.boats}: scenario sizes</li>
 * </ul>
 */
public final class BlindspotClientGameTest implements FabricClientGameTest {

    private static final Logger LOGGER = LoggerFactory.getLogger("blindspot-gametest");

    private static final Set<String> SCENARIOS = Set.of(System.getProperty("blindspot.test.scenarios", "sidebar,tablist,header,boat,maps").split(","));
    private static final int TICKS = Integer.getInteger("blindspot.test.ticks", 400);
    private static final int SCORES = Integer.getInteger("blindspot.test.scores", 5000);
    private static final int PLAYERS = Integer.getInteger("blindspot.test.players", 150);
    private static final int BOATS = Integer.getInteger("blindspot.test.boats", 400);
    private static final String[] TEAM_COLORS = {"red", "blue", "green", "gold", "aqua", "light_purple", "yellow", "gray"};

    private final Random random = new Random(1234);

    @Override
    public void runTest(ClientGameTestContext context) {
        if (BlindspotProfileGameTest.SCENE != null) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("time set 6000");
            world.getClientLevel().waitForChunksRender();
            context.waitTicks(40);

            if (SCENARIOS.contains("sidebar")) {
                sidebar(context, world);
            }
            if (SCENARIOS.contains("tablist")) {
                tabList(context, world);
            }
            if (SCENARIOS.contains("header")) {
                header(context, world);
            }
            if (SCENARIOS.contains("maps")) {
                maps(context, world);
            }
            if (SCENARIOS.contains("boat")) {
                boats(context, world);
            }
        }
        LOGGER.info("[bench] done");
    }

    private void sidebar(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            Objective objective = scoreboard.addObjective("bench", ObjectiveCriteria.DUMMY, Component.literal("Bench"),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
            scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
            for (int i = 0; i < SCORES; i++) {
                scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("holder" + i), objective).set(random.nextInt(100_000));
            }
            for (int t = 0; t < TEAM_COLORS.length; t++) {
                PlayerTeam team = scoreboard.addPlayerTeam("team" + t);
                team.setPlayerPrefix(Component.literal("[" + t + "] "));
            }
            for (int i = 0; i < SCORES / 4; i++) {
                scoreboard.addPlayerToTeam("holder" + i, scoreboard.getPlayerTeam("team" + (i % TEAM_COLORS.length)));
            }
        });
        colorTeams(world, "team");
        context.waitTicks(40);
        context.takeScreenshot("blindspot_sidebar");

        measure(context, "sidebar_static", TICKS, tick -> { });
        // Many servers keep objectives that are never displayed but change every tick (timers, play time,
        // cooldowns), and players switch teams. Neither changes what the sidebar shows.
        world.getServer().runOnServer(server -> server.getScoreboard().addObjective("timer", ObjectiveCriteria.DUMMY,
                Component.literal("Timer"), ObjectiveCriteria.RenderType.INTEGER, false, null));
        measure(context, "sidebar_hidden_objectives", TICKS, tick -> world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            Objective timer = scoreboard.getObjective("timer");
            for (int i = 0; i < 200; i++) {
                scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("holder" + i), timer).add(1);
            }
            if (tick % 10 == 0) {
                scoreboard.addPlayerToTeam("holder" + random.nextInt(SCORES), scoreboard.getPlayerTeam("team" + random.nextInt(TEAM_COLORS.length)));
            }
        }));
        measure(context, "sidebar_changing", TICKS, tick -> world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            Objective objective = scoreboard.getObjective("bench");
            // A typical minigame: a few scores move every tick, now and then someone switches team or a score is reset.
            for (int i = 0; i < 3; i++) {
                scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("holder" + random.nextInt(SCORES)), objective).add(random.nextInt(50));
            }
            if (tick % 10 == 0) {
                scoreboard.addPlayerToTeam("holder" + random.nextInt(SCORES), scoreboard.getPlayerTeam("team" + random.nextInt(TEAM_COLORS.length)));
            }
            if (tick % 25 == 0) {
                scoreboard.resetSinglePlayerScore(ScoreHolder.forNameOnly("holder" + random.nextInt(SCORES)), objective);
            }
            if (tick % 40 == 0) {
                scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly("holder" + random.nextInt(SCORES)), objective).set(1_000_000 + tick);
            }
        }));

        world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            scoreboard.removeObjective(scoreboard.getObjective("bench"));
            scoreboard.removeObjective(scoreboard.getObjective("timer"));
            for (int t = 0; t < TEAM_COLORS.length; t++) {
                scoreboard.removePlayerTeam(scoreboard.getPlayerTeam("team" + t));
            }
        });
        context.waitTicks(20);
    }

    private void tabList(ClientGameTestContext context, TestSingleplayerContext world) {
        List<Bot> bots = new ArrayList<>();
        for (int i = 0; i < PLAYERS; i++) {
            String name = String.format(Locale.ROOT, "Bot%03d", i);
            bots.add(new Bot(new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name)));
        }
        world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            for (int t = 0; t < TEAM_COLORS.length; t++) {
                scoreboard.addPlayerTeam("tab" + t);
            }
            for (int i = 0; i < PLAYERS; i += 2) {
                scoreboard.addPlayerToTeam(bots.get(i).profile.name(), scoreboard.getPlayerTeam("tab" + (i % TEAM_COLORS.length)));
            }
            Objective list = scoreboard.addObjective("benchlist", ObjectiveCriteria.DUMMY, Component.literal("List"),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
            scoreboard.setDisplayObjective(DisplaySlot.LIST, list);
            for (Bot bot : bots) {
                scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly(bot.profile.name()), list).set(random.nextInt(1000));
                bot.latency = random.nextInt(300);
                bot.gameMode = random.nextInt(10) == 0 ? GameType.SPECTATOR : GameType.SURVIVAL;
                bot.listOrder = random.nextInt(10) == 0 ? random.nextInt(3) : 0;
            }
            send(server, playerInfo(INITIALIZE, bots));
        });
        colorTeams(world, "tab");
        context.waitTicks(20);
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(20);
        context.takeScreenshot("blindspot_tablist");

        measure(context, "tablist_static", TICKS, tick -> { });
        measure(context, "tablist_changing", TICKS, tick -> world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            // Latency updates arrive all the time and never change the order. Team, game mode and list order
            // changes and players joining or leaving do.
            if (tick % 5 == 0) {
                bots.forEach(bot -> bot.latency = random.nextInt(300));
                send(server, playerInfo(EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LATENCY), bots));
            }
            if (tick % 20 == 0) {
                Bot bot = bots.get(random.nextInt(bots.size()));
                scoreboard.addPlayerToTeam(bot.profile.name(), scoreboard.getPlayerTeam("tab" + random.nextInt(TEAM_COLORS.length)));
            }
            if (tick % 30 == 0) {
                Bot bot = bots.get(random.nextInt(bots.size()));
                bot.gameMode = bot.gameMode == GameType.SPECTATOR ? GameType.SURVIVAL : GameType.SPECTATOR;
                send(server, playerInfo(EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE), List.of(bot)));
            }
            if (tick % 45 == 0) {
                Bot bot = bots.get(random.nextInt(bots.size()));
                bot.listOrder = random.nextInt(3);
                send(server, playerInfo(EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LIST_ORDER), List.of(bot)));
            }
            if (tick % 50 == 0) {
                Bot bot = bots.get(random.nextInt(bots.size()));
                send(server, new ClientboundPlayerInfoRemovePacket(List.of(bot.profile.id())));
                send(server, playerInfo(INITIALIZE, List.of(bot)));
            }
            if (tick % 70 == 0) {
                Bot bot = bots.get(random.nextInt(bots.size()));
                bot.listed = !bot.listed;
                send(server, playerInfo(EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED), List.of(bot)));
            }
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly(bots.get(random.nextInt(bots.size())).profile.name()),
                    scoreboard.getObjective("benchlist")).add(1);
        }));
        context.getInput().releaseKey(options -> options.keyPlayerList);

        world.getServer().runOnServer(server -> {
            send(server, new ClientboundPlayerInfoRemovePacket(bots.stream().map(bot -> bot.profile.id()).toList()));
            Scoreboard scoreboard = server.getScoreboard();
            scoreboard.removeObjective(scoreboard.getObjective("benchlist"));
            for (int t = 0; t < TEAM_COLORS.length; t++) {
                scoreboard.removePlayerTeam(scoreboard.getPlayerTeam("tab" + t));
            }
        });
        context.waitTicks(20);
    }

    private static final EnumSet<ClientboundPlayerInfoUpdatePacket.Action> INITIALIZE = EnumSet.of(
            ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
            ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE,
            ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED,
            ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LATENCY,
            ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LIST_ORDER);

    private static ClientboundPlayerInfoUpdatePacket playerInfo(EnumSet<ClientboundPlayerInfoUpdatePacket.Action> actions, List<Bot> bots) {
        ClientboundPlayerInfoUpdatePacket packet = new ClientboundPlayerInfoUpdatePacket(actions, List.of());
        ((PlayerInfoUpdatePacketAccessor) packet).blindspotTest$setEntries(bots.stream().map(Bot::entry).toList());
        return packet;
    }

    private static final class Bot {
        final GameProfile profile;
        boolean listed = true;
        int latency;
        GameType gameMode = GameType.SURVIVAL;
        int listOrder;

        Bot(GameProfile profile) {
            this.profile = profile;
        }

        ClientboundPlayerInfoUpdatePacket.Entry entry() {
            return new ClientboundPlayerInfoUpdatePacket.Entry(profile.id(), profile, listed, latency, gameMode, null, true, listOrder, null);
        }
    }

    private void header(ClientGameTestContext context, TestSingleplayerContext world) {
        // The tab list only opens in singleplayer if it has something to show.
        world.getServer().runOnServer(server -> {
            Scoreboard scoreboard = server.getScoreboard();
            Objective list = scoreboard.addObjective("benchlist", ObjectiveCriteria.DUMMY, Component.literal("List"),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
            scoreboard.setDisplayObjective(DisplaySlot.LIST, list);
            send(server, header(0));
        });
        context.waitTicks(20);
        context.getInput().holdKey(options -> options.keyPlayerList);
        context.waitTicks(20);
        context.takeScreenshot("blindspot_header");

        measure(context, "header_static", TICKS, tick -> { });
        measure(context, "header_changing", TICKS, tick -> {
            if (tick % 10 == 0) {
                world.getServer().runOnServer(server -> send(server, header(tick)));
            }
            // Everything else the line breaks depend on.
            if (tick % 40 == 20) {
                context.runOnClient(client -> client.options.forceUnicodeFont().set(!client.options.forceUnicodeFont().get()));
            }
            if (tick % 60 == 30) {
                context.runOnClient(client -> {
                    client.options.guiScale().set(client.options.guiScale().get() == 1 ? 2 : 1);
                });
            }
            if (tick % 50 == 25) {
                context.runOnClient(client -> client.options.keyJump.setKey(com.mojang.blaze3d.platform.InputConstants.getKey(tick % 100 == 25 ? "key.keyboard.j" : "key.keyboard.space")));
            }
        });
        for (String language : List.of("de_de", "ar_sa", "en_us")) {
            context.runOnClient(client -> {
                client.getLanguageManager().setSelected(language);
                client.options.languageCode = language;
            });
            reloadResources(context);
            measure(context, "header_" + language, 40, tick -> { });
            context.takeScreenshot("blindspot_header_" + language);
        }
        context.getInput().releaseKey(options -> options.keyPlayerList);
        world.getServer().runOnServer(server -> {
            send(server, new ClientboundTabListPacket(Component.empty(), Component.empty()));
            server.getScoreboard().removeObjective(server.getScoreboard().getObjective("benchlist"));
        });
        context.waitTicks(20);
    }

    /** What big servers send: several colored lines, a counter that changes, translated text and now and then a key name. */
    private static ClientboundTabListPacket header(int tick) {
        MutableComponent header = Component.empty();
        for (int i = 0; i < 6; i++) {
            header.append(Component.literal("Welcome to the Blindspot test network ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Component.literal("a long line that has to be wrapped because it is wider than the screen leaves room for, line " + i + "\n").withStyle(ChatFormatting.GRAY));
        }
        MutableComponent footer = Component.literal("Tick " + tick + "\n").withStyle(ChatFormatting.GREEN)
                .append(Component.translatable("multiplayer.player.list.narration", Component.translatable("block.minecraft.stone").withStyle(ChatFormatting.AQUA)))
                .append("\nplay.example.com store.example.com discord.example.com".repeat(3));
        if (tick % 40 == 0 && tick > 0) {
            footer.append(Component.keybind("key.jump"));
        }
        return new ClientboundTabListPacket(header, footer);
    }

    private void maps(ClientGameTestContext context, TestSingleplayerContext world) {
        int[] origin = new int[3];
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            origin[0] = player.getBlockX();
            origin[1] = player.getBlockY();
            origin[2] = player.getBlockZ();
        });
        int x = origin[0], y = origin[1], z = origin[2];
        List<ItemFrame> frames = new ArrayList<>();
        BlindspotProfileGameTest.mapWall(world, x, y, z, frames);
        context.waitTicks(60);
        context.takeScreenshot("blindspot_maps");

        measure(context, "maps_static", TICKS, tick -> { });
        // Frames change between map, item and empty, are turned, become invisible or are swapped for glowing ones.
        measure(context, "maps_changing", TICKS, tick -> world.getServer().runOnServer(server -> {
            int index = random.nextInt(frames.size());
            ItemFrame frame = frames.get(index);
            switch (tick % 5) {
                case 0 -> frame.setItem(new ItemStack(Items.DIAMOND), true);
                case 1 -> frame.setItem(ItemStack.EMPTY, true);
                case 2 -> frame.setRotation(random.nextInt(8));
                case 3 -> frame.setInvisible(!frame.isInvisible());
                default -> {
                    ItemStack item = frame.getItem().copy();
                    BlockPos pos = frame.getPos();
                    frame.discard();
                    ItemFrame glowing = new GlowItemFrame(server.overworld(), pos, frame.getDirection());
                    glowing.setItem(item, false);
                    server.overworld().addFreshEntity(glowing);
                    frames.set(index, glowing);
                }
            }
        }));
        reloadResources(context);
        measure(context, "maps_reloaded", 40, tick -> { });
        world.getServer().runOnServer(server -> frames.forEach(ItemFrame::discard));
        world.getServer().runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d air", x - 20, y, z + 12, x + 19, y + 9, z + 12));
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 0", x, y, z));
        context.waitTicks(20);
    }

    private void boats(ClientGameTestContext context, TestSingleplayerContext world) {
        int[] origin = new int[3];
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            origin[0] = player.getBlockX();
            origin[1] = player.getBlockY();
            origin[2] = player.getBlockZ();
        });
        int x = origin[0], y = origin[1], z = origin[2];
        int side = (int) Math.ceil(Math.sqrt(BOATS / 2.0)) * 2;

        // A pool in front of the player and dry land beside it, with a piston row along the shore.
        world.getServer().runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d water", x + 4, y - 1, z - side / 2, x + 4 + side, y - 1, z + side / 2));
        world.getServer().runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d stone", x - 4 - side, y - 1, z - side / 2, x - 4, y - 1, z + side / 2));
        world.getServer().runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d piston[facing=up]", x - 4 - side, y - 1, z + side / 2 + 1, x - 4, y - 1, z + side / 2 + 1));
        int spawned = 0;
        for (int i = 0; spawned < BOATS; i++) {
            int col = i % (side / 2), row = i / (side / 2);
            boolean water = (i & 1) == 0;
            double bx = water ? x + 5 + col * 2 : x - 5 - col * 2;
            double bz = z - side / 2.0 + row * 2 + 0.5;
            world.getServer().runCommand(String.format(Locale.ROOT, "summon oak_boat %.1f %d %.1f", bx + 0.5, y, bz));
            spawned++;
        }
        context.waitTicks(60);
        context.runOnClient(client -> client.player.setXRot(30));
        context.takeScreenshot("blindspot_boats");

        measure(context, "boat_static", TICKS, tick -> { });
        measure(context, "boat_changing", TICKS, tick -> {
            // Blocks change near the boats all the time: a block appears and disappears at the shore, pistons
            // under the shore row extend and retract.
            int bz = z - side / 2 + random.nextInt(side);
            world.getServer().runCommand(String.format(Locale.ROOT, "setblock %d %d %d %s", x + 3, y, bz, tick % 2 == 0 ? "stone" : "air"));
            if (tick % 20 == 0) {
                world.getServer().runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d %s", x - 4 - side, y - 2, z + side / 2 + 1, x - 4, y - 2, z + side / 2 + 1,
                        tick % 40 == 0 ? "redstone_block" : "stone"));
            }
        });
    }

    private static void colorTeams(TestSingleplayerContext world, String prefix) {
        for (int t = 0; t < TEAM_COLORS.length; t++) {
            world.getServer().runCommand("team modify " + prefix + t + " color " + TEAM_COLORS[t]);
        }
    }

    private static void reloadResources(ClientGameTestContext context) {
        // Waiting has to go through the context, the reload needs client ticks to finish.
        CompletableFuture<Void> reload = context.computeOnClient(client -> client.reloadResourcePacks());
        context.waitFor(client -> reload.isDone() && client.getOverlay() == null, 1200);
    }

    private static void send(MinecraftServer server, net.minecraft.network.protocol.Packet<?> packet) {
        server.getPlayerList().getPlayers().getFirst().connection.send(packet);
    }

    private static void measure(ClientGameTestContext context, String phase, int ticks, TickAction action) {
        context.waitTicks(20);
        context.runOnClient(client -> Timings.begin());
        for (int tick = 0; tick < ticks; tick++) {
            action.run(tick);
            context.waitTick();
        }
        context.runOnClient(client -> Timings.end(phase));
    }

    @FunctionalInterface
    private interface TickAction {
        void run(int tick);
    }
}
