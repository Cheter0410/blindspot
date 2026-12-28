package com.cheter0410.blindspot.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Random;

/**
 * A busy client scene for profiling, enabled with {@code -Dblindspot.test.profile=<scene>}. It is not a pass/fail
 * test: it only builds the scene and keeps the client in it for {@code blindspot.test.profileTicks} ticks while a
 * profiler (for example {@code -Pprofile=out.jfr}) records.
 * <ul>
 *     <li>{@code town}: named mobs, armor stands, item frames, signs, chests, banners, dropped items and particles</li>
 *     <li>{@code hud}: boss bars, a long chat history, status effects, a full hotbar and the chat screen open</li>
 *     <li>{@code inventory}: the inventory open on a full survival-style inventory</li>
 *     <li>{@code maps}: a map art wall of 400 filled maps in item frames</li>
 *     <li>{@code mobs}: 300 animals and villagers walking around with their AI on</li>
 * </ul>
 */
public final class BlindspotProfileGameTest implements FabricClientGameTest {

    private static final Logger LOGGER = LoggerFactory.getLogger("blindspot-gametest");
    static final String SCENE = System.getProperty("blindspot.test.profile");
    private static final int TICKS = Integer.getInteger("blindspot.test.profileTicks", 1200);

    private final Random random = new Random(99);

    @Override
    public void runTest(ClientGameTestContext context) {
        if (SCENE == null) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.runOnClient(client -> {
                client.options.framerateLimit().set(260);
                client.options.enableVsync().set(false);
            });
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("gamerule spawn_mobs false");
            world.getServer().runCommand("gamerule advance_time false");
            world.getServer().runCommand("time set 6000");
            world.getConnection().waitForChunksRender();
            context.waitTicks(40);

            int[] p = new int[3];
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                p[0] = player.getBlockX();
                p[1] = player.getBlockY();
                p[2] = player.getBlockZ();
            });

            switch (SCENE) {
                case "town" -> town(world, p[0], p[1], p[2]);
                case "hud" -> hud(context, world);
                case "inventory" -> inventory(world);
                case "maps" -> mapWall(world, p[0], p[1], p[2], new java.util.ArrayList<>());
                case "mobs" -> mobs(world, p[0], p[1], p[2]);
                default -> throw new IllegalArgumentException("Unknown scene " + SCENE);
            }
            context.waitTicks(100);
            if (SCENE.equals("hud")) {
                context.getInput().pressKey(options -> options.keyChat);
            } else if (SCENE.equals("inventory")) {
                context.getInput().pressKey(options -> options.keyInventory);
            }
            context.waitTicks(40);
            context.takeScreenshot("blindspot_profile_" + SCENE);
            LOGGER.info("[profile] {} start", SCENE);
            context.runOnClient(client -> Timings.begin());
            context.waitTicks(TICKS);
            context.runOnClient(client -> Timings.end("profile_" + SCENE));
            LOGGER.info("[profile] {} end", SCENE);
        }
    }

    private void town(TestSingleplayerContext world, int x, int y, int z) {
        var server = world.getServer();
        String[] mobs = {"villager", "cow", "sheep", "pig", "chicken", "zombie", "skeleton", "iron_golem", "cat", "wolf"};
        for (int i = 0; i < 160; i++) {
            double mx = x - 20 + random.nextInt(40) + 0.5, mz = z + 6 + random.nextInt(30) + 0.5;
            server.runCommand(String.format(Locale.ROOT, "summon %s %.1f %d %.1f {NoAI:1b,PersistenceRequired:1b,CustomNameVisible:1b,CustomName:\"Mob %d\"}",
                    mobs[i % mobs.length], mx, y, mz, i));
        }
        for (int i = 0; i < 80; i++) {
            server.runCommand(String.format(Locale.ROOT, "summon armor_stand %d %d %d {CustomNameVisible:1b,CustomName:\"Stand %d\",ShowArms:1b,equipment:{head:{id:\"diamond_helmet\"},chest:{id:\"iron_chestplate\"},mainhand:{id:\"diamond_sword\"}}}",
                    x - 20 + (i % 40), y, z + 40 + (i / 40) * 2, i));
        }
        // A wall with item frames, signs and banners behind the mobs.
        server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d stone_bricks", x - 25, y, z + 46, x + 25, y + 8, z + 46));
        String[] items = {"diamond", "golden_apple", "enchanted_book", "diamond_pickaxe", "map", "compass", "clock", "ender_pearl"};
        for (int i = 0; i < 200; i++) {
            int fx = x - 25 + (i % 50), fy = y + 1 + (i / 50) * 2;
            server.runCommand(String.format(Locale.ROOT, "summon item_frame %d %d %d {Facing:2b,Item:{id:\"%s\",count:1}}", fx, fy, z + 45, items[i % items.length]));
        }
        for (int i = 0; i < 50; i++) {
            server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d oak_wall_sign[facing=north]{front_text:{messages:[\"Shop %d\",\"Price %d\",\"\",\"Sign\"]}}",
                    x - 25 + i, y + 2, z + 45, i, random.nextInt(100)));
            server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d red_wall_banner[facing=north]", x - 25 + i, y + 6, z + 45));
        }
        for (int i = 0; i < 60; i++) {
            server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d chest", x - 30 + i, y, z + 4));
        }
        for (int i = 0; i < 20; i++) {
            server.runCommand(String.format(Locale.ROOT, "setblock %d %d %d campfire", x - 20 + i * 2, y, z + 3));
        }
        for (int i = 0; i < 150; i++) {
            server.runCommand(String.format(Locale.ROOT, "summon item %.1f %d %.1f {Item:{id:\"%s\",count:1},PickupDelay:32767s,Age:-32768s}",
                    x - 10 + random.nextDouble() * 20, y, z + 2 + random.nextDouble() * 3, items[i % items.length]));
        }
    }

    private void hud(ClientGameTestContext context, TestSingleplayerContext world) {
        var server = world.getServer();
        for (int i = 0; i < 5; i++) {
            server.runCommand("bossbar add bench" + i + " \"Boss bar " + i + "\"");
            server.runCommand("bossbar set bench" + i + " players @a");
            server.runCommand("bossbar set bench" + i + " value " + (20 * i + 10));
        }
        String[] effects = {"speed", "haste", "strength", "jump_boost", "regeneration", "resistance", "fire_resistance", "water_breathing", "night_vision", "luck"};
        for (String effect : effects) {
            server.runCommand("effect give @a " + effect + " infinite 1 false");
        }
        String[] items = {"diamond_sword", "bow", "golden_apple", "torch", "cobblestone", "oak_log", "ender_pearl", "water_bucket", "enchanted_golden_apple"};
        for (int i = 0; i < items.length; i++) {
            server.runCommand("item replace entity @a hotbar." + i + " with " + items[i] + " " + (i == 4 ? 64 : 1));
        }
        context.runOnClient(client -> {
            for (int i = 0; i < 100; i++) {
                client.gui.hud.getChat().addClientSystemMessage(Component.literal("Chat line " + i + ": the quick brown fox jumps over the lazy dog " + i));
            }
        });
    }

    /** Builds a wall of 400 different maps in item frames, 12 blocks south, and moves the player in front of it. */
    static void mapWall(TestSingleplayerContext world, int x, int y, int z, java.util.List<net.minecraft.world.entity.decoration.ItemFrame> frames) {
        var server = world.getServer();
        server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d stone_bricks", x - 20, y, z + 12, x + 19, y + 9, z + 12));
        server.runOnServer(s -> {
            var level = s.overworld();
            for (int i = 0; i < 400; i++) {
                int fx = x - 20 + (i % 40), fy = y + (i / 40);
                var map = net.minecraft.world.item.MapItem.create(level, fx * 128, fy * 128, (byte) 0, false, false);
                var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, new net.minecraft.core.BlockPos(fx, fy, z + 11), net.minecraft.core.Direction.NORTH);
                frame.setItem(map, false);
                level.addFreshEntity(frame);
                frames.add(frame);
            }
        });
        server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 0", x, y + 4, z - 6));
    }

    private void mobs(TestSingleplayerContext world, int x, int y, int z) {
        var server = world.getServer();
        server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d oak_fence", x - 26, y, z - 26, x + 26, y, z + 26));
        server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d air", x - 25, y, z - 25, x + 25, y, z + 25));
        String[] mobs = {"villager", "cow", "sheep", "pig", "chicken", "horse", "cat", "wolf", "rabbit", "goat"};
        for (int i = 0; i < 300; i++) {
            server.runCommand(String.format(Locale.ROOT, "summon %s %.1f %d %.1f {PersistenceRequired:1b}",
                    mobs[i % mobs.length], x - 24 + random.nextDouble() * 48, y, z - 24 + random.nextDouble() * 48));
        }
        server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 30", x, y + 12, z - 30));
    }

    private void inventory(TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("gamemode survival @a");
        String[] items = {"diamond_sword", "bow", "golden_apple", "torch", "cobblestone", "oak_log", "ender_pearl", "water_bucket",
                "enchanted_golden_apple", "netherite_pickaxe", "elytra", "shulker_box", "potion", "filled_map", "player_head", "trident"};
        for (int i = 0; i < 36; i++) {
            server.runCommand("item replace entity @a container." + i + " with " + items[i % items.length] + " 1");
        }
    }
}
