package kg.muras;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/** Server-side player compass. No IP collection or account restrictions. */
public final class MurasGuard implements ModInitializer {
    private static final int DEFAULT_INTERVAL_MINUTES = 30;
    private static final int MIN_INTERVAL_MINUTES = 1;
    private static final int MAX_INTERVAL_MINUTES = 10_080; // 7 days

    private final Set<UUID> excludedPlayers = new HashSet<>();
    private Path configFile;
    private int updateIntervalMinutes = DEFAULT_INTERVAL_MINUTES;
    private long ticksSinceUpdate;

    @Override
    public void onInitialize() {
        loadConfig();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> refreshAllCompasses(server));
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, environment) ->
            dispatcher.register(Commands.literal("murasguard")
                .requires(source -> source.permissions().hasPermission(
                    new Permission.HasCommandLevel(PermissionLevel.byId(2))))
                .then(Commands.literal("exclude")
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> {
                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                            boolean added = excludedPlayers.add(player.getUUID());
                            saveConfig();
                            context.getSource().sendSuccess(() -> Component.literal(
                                added ? player.getName().getString() + " исключён из локатора."
                                      : player.getName().getString() + " уже исключён из локатора."), false);
                            return 1;
                        })))
                .then(Commands.literal("include")
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> {
                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                            boolean removed = excludedPlayers.remove(player.getUUID());
                            saveConfig();
                            context.getSource().sendSuccess(() -> Component.literal(
                                removed ? player.getName().getString() + " снова доступен для локатора."
                                        : player.getName().getString() + " не был исключён."), false);
                            return 1;
                        })))
                .then(Commands.literal("interval")
                    .then(Commands.argument("minutes", IntegerArgumentType.integer(
                            MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES))
                        .executes(context -> {
                            updateIntervalMinutes = IntegerArgumentType.getInteger(context, "minutes");
                            ticksSinceUpdate = 0;
                            saveConfig();
                            int minutes = updateIntervalMinutes;
                            context.getSource().sendSuccess(() -> Component.literal(
                                "Интервал обновления компасов установлен: " + minutes + " мин."), true);
                            return 1;
                        })))
                .then(Commands.literal("status").executes(context -> {
                    int minutes = updateIntervalMinutes;
                    int excluded = excludedPlayers.size();
                    context.getSource().sendSuccess(() -> Component.literal(
                        "Интервал: " + minutes + " мин. | Исключённых игроков: " + excluded), false);
                    return 1;
                }))));
    }

    private void onServerTick(MinecraftServer server) {
        long intervalTicks = (long) updateIntervalMinutes * 60L * 20L;
        if (++ticksSinceUpdate >= intervalTicks) {
            ticksSinceUpdate = 0;
            refreshAllCompasses(server);
        }
    }

    private void refreshAllCompasses(MinecraftServer server) {
        for (ServerPlayer holder : server.getPlayerList().getPlayers()) {
            updateCompasses(holder, findNearestTarget(server, holder));
        }
    }

    private ServerPlayer findNearestTarget(MinecraftServer server, ServerPlayer holder) {
        ServerPlayer nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate == holder || candidate.isSpectator() || candidate.isInvisible()
                    || excludedPlayers.contains(candidate.getUUID())) {
                continue;
            }
            if (candidate.level().dimension() != holder.level().dimension()) {
                continue;
            }

            double distance = holder.distanceToSqr(candidate);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    private void updateCompasses(ServerPlayer holder, ServerPlayer target) {
        for (int slot = 0; slot < holder.getInventory().getContainerSize(); slot++) {
            ItemStack stack = holder.getInventory().getItem(slot);
            if (!isMurasCompass(stack)) continue;

            if (target == null) {
                stack.set(DataComponents.LODESTONE_TRACKER,
                    new LodestoneTracker(Optional.empty(), false));
            } else {
                GlobalPos targetPosition = GlobalPos.of(
                    target.level().dimension(), target.blockPosition());
                stack.set(DataComponents.LODESTONE_TRACKER,
                    new LodestoneTracker(Optional.of(targetPosition), false));
            }
        }
    }

    private boolean isMurasCompass(ItemStack stack) {
        if (!stack.is(Items.COMPASS)) return false;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return false;
        CompoundTag tag = customData.copyTag();
        return tag.contains("murasguard");
    }

    private void loadConfig() {
        configFile = net.fabricmc.loader.api.FabricLoader.getInstance()
            .getConfigDir().resolve("murasguard.properties");
        if (!Files.exists(configFile)) {
            saveConfig();
            return;
        }

        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(configFile)) {
            properties.load(reader);
            updateIntervalMinutes = clampInterval(Integer.parseInt(
                properties.getProperty("update_interval_minutes", "30")));
            String excluded = properties.getProperty("excluded_players", "").trim();
            if (!excluded.isEmpty()) {
                for (String value : excluded.split(",")) {
                    try { excludedPlayers.add(UUID.fromString(value.trim())); }
                    catch (IllegalArgumentException ignored) { }
                }
            }
        } catch (IOException | NumberFormatException exception) {
            System.err.println("[MurasGuard] Не удалось прочитать конфиг: " + exception.getMessage());
        }
    }

    private void saveConfig() {
        if (configFile == null) return;
        Properties properties = new Properties();
        properties.setProperty("update_interval_minutes", Integer.toString(updateIntervalMinutes));
        properties.setProperty("excluded_players", String.join(",",
            excludedPlayers.stream().map(UUID::toString).toList()));
        try {
            Files.createDirectories(configFile.getParent());
            try (var writer = Files.newBufferedWriter(configFile)) {
                properties.store(writer, "MurasGuard settings");
            }
        } catch (IOException exception) {
            System.err.println("[MurasGuard] Не удалось сохранить конфиг: " + exception.getMessage());
        }
    }

    private int clampInterval(int value) {
        return Math.max(MIN_INTERVAL_MINUTES, Math.min(MAX_INTERVAL_MINUTES, value));
    }
}
