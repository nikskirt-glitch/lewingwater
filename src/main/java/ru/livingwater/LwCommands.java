package ru.livingwater;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import ru.livingwater.core.Regions;
import ru.livingwater.core.Settings;

import java.util.List;

public final class LwCommands {
    private LwCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2) || source.getServer().isSingleplayer())
                .executes(LwCommands::info)
                .then(Commands.literal("set")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        Settings.OPTIONS.stream().filter(o -> !Settings.isClientOnly(o)).map(Settings.Option::key), b))
                                .then(Commands.argument("value", StringArgumentType.word()).executes(LwCommands::set))))
                .then(Commands.literal("preset")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Settings.PRESETS, b))
                                .executes(LwCommands::preset)))
                .then(Commands.literal("zone")
                        .then(Commands.literal("add")
                                .then(Commands.argument("from", BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", BlockPosArgument.blockPos()).executes(LwCommands::zoneAdd))))
                        .then(Commands.literal("remove").executes(LwCommands::zoneRemove))
                        .then(Commands.literal("list").executes(LwCommands::zoneList)))
                .then(Commands.literal("spring")
                        .then(Commands.literal("water").executes(c -> springAdd(c, false)))
                        .then(Commands.literal("lava").executes(c -> springAdd(c, true)))
                        .then(Commands.literal("remove").executes(LwCommands::springRemove)))
                .then(Commands.literal("cube")
                        .then(Commands.argument("size", IntegerArgumentType.integer(1, 12))
                                .executes(c -> cube(c, false))
                                .then(Commands.literal("lava").executes(c -> cube(c, true)))))
                .then(Commands.literal("drain")
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 24)).executes(LwCommands::drain)));
    }

    private static void reply(CommandContext<CommandSourceStack> c, String key, Object... args) {
        c.getSource().sendSuccess(() -> Component.translatable(key, args), false);
    }

    private static String dim(CommandContext<CommandSourceStack> c) {
        return c.getSource().getLevel().dimension().location().toString();
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        StringBuilder text = new StringBuilder();
        LivingWater.SETTINGS.values().forEach((key, value) -> {
            Settings.Option option = Settings.find(key);
            if (option != null && !Settings.isClientOnly(option)) text.append(key).append('=').append(value).append("  ");
        });
        reply(c, "command.livingwater.info", text.toString());
        return 1;
    }

    private static void changed(CommandContext<CommandSourceStack> c) {
        ConfigStore.save(LivingWater.SETTINGS, LivingWater.CONFIG);
        LivingWater.syncAll(c.getSource().getServer());
    }

    private static int set(CommandContext<CommandSourceStack> c) {
        String key = StringArgumentType.getString(c, "key");
        String raw = StringArgumentType.getString(c, "value");
        Settings.Option option = Settings.find(key);
        Integer value = switch (raw.toLowerCase(java.util.Locale.ROOT)) {
            case "true", "on" -> 1;
            case "false", "off" -> 0;
            default -> {
                try {
                    yield Integer.parseInt(raw);
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
        };
        if (option == null || Settings.isClientOnly(option) || value == null) {
            c.getSource().sendFailure(Component.translatable("command.livingwater.bad"));
            return 0;
        }
        LivingWater.SETTINGS.set(option.key(), value);
        changed(c);
        reply(c, "command.livingwater.set", option.key(), LivingWater.SETTINGS.get(option.key()));
        return 1;
    }

    private static int preset(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "name");
        if (!LivingWater.SETTINGS.preset(name)) {
            c.getSource().sendFailure(Component.translatable("command.livingwater.bad"));
            return 0;
        }
        changed(c);
        reply(c, "command.livingwater.preset", name);
        return 1;
    }

    private static int zoneAdd(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        BlockPos a = BlockPosArgument.getBlockPos(c, "from");
        BlockPos b = BlockPosArgument.getBlockPos(c, "to");
        LivingWater.regions.zones.add(new Regions.Zone(dim(c), a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()));
        ConfigStore.saveRegions(c.getSource().getServer(), LivingWater.regions);
        reply(c, "command.livingwater.zone_added");
        return 1;
    }

    private static int zoneRemove(CommandContext<CommandSourceStack> c) {
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        String dimension = dim(c);
        boolean removed = LivingWater.regions.zones.removeIf(z -> z.contains(dimension, pos.getX(), pos.getY(), pos.getZ()));
        ConfigStore.saveRegions(c.getSource().getServer(), LivingWater.regions);
        reply(c, removed ? "command.livingwater.zone_removed" : "command.livingwater.zone_none");
        return removed ? 1 : 0;
    }

    private static int zoneList(CommandContext<CommandSourceStack> c) {
        List<Regions.Zone> zones = LivingWater.regions.zones;
        if (zones.isEmpty()) reply(c, "command.livingwater.zone_none");
        for (Regions.Zone z : zones) {
            String line = z.dim + ": " + z.x1 + " " + z.y1 + " " + z.z1 + " -> " + z.x2 + " " + z.y2 + " " + z.z2;
            c.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return zones.size();
    }

    private static int springAdd(CommandContext<CommandSourceStack> c, boolean lava) {
        BlockPos pos = BlockPos.containing(c.getSource().getPosition()).above(2);
        LivingWater.regions.springs.add(new Regions.Spring(dim(c), pos.getX(), pos.getY(), pos.getZ(), lava));
        ConfigStore.saveRegions(c.getSource().getServer(), LivingWater.regions);
        reply(c, "command.livingwater.spring_added", pos.getX(), pos.getY(), pos.getZ());
        return 1;
    }

    private static int springRemove(CommandContext<CommandSourceStack> c) {
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        String dimension = dim(c);
        int before = LivingWater.regions.springs.size();
        LivingWater.regions.springs.removeIf(s -> s.dim.equals(dimension)
                && pos.distSqr(new BlockPos(s.x, s.y, s.z)) <= 36);
        int removed = before - LivingWater.regions.springs.size();
        ConfigStore.saveRegions(c.getSource().getServer(), LivingWater.regions);
        reply(c, "command.livingwater.spring_removed", removed);
        return removed;
    }

    private static int cube(CommandContext<CommandSourceStack> c, boolean lava) {
        int size = IntegerArgumentType.getInteger(c, "size");
        ServerLevel level = c.getSource().getLevel();
        BlockPos base = BlockPos.containing(c.getSource().getPosition()).above(4).offset(-size / 2, 0, -size / 2);
        LevelGrid grid = new LevelGrid(level, lava);
        int placed = 0;
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(size - 1, size - 1, size - 1))) {
            if (grid.amount(p.getX(), p.getY(), p.getZ()) == 0) {
                grid.set(p.getX(), p.getY(), p.getZ(), 8);
                placed++;
            }
        }
        reply(c, "command.livingwater.placed", placed);
        return placed;
    }

    private static int drain(CommandContext<CommandSourceStack> c) {
        int r = IntegerArgumentType.getInteger(c, "radius");
        ServerLevel level = c.getSource().getLevel();
        BlockPos center = BlockPos.containing(c.getSource().getPosition());
        LevelGrid water = new LevelGrid(level, false);
        LevelGrid lava = new LevelGrid(level, true);
        int removed = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (level.getFluidState(p).isEmpty()) continue;
            for (LevelGrid grid : new LevelGrid[]{water, lava}) {
                if (grid.amount(p.getX(), p.getY(), p.getZ()) > 0) {
                    grid.set(p.getX(), p.getY(), p.getZ(), 0);
                    removed++;
                }
            }
        }
        reply(c, "command.livingwater.drained", removed);
        return removed;
    }
}
