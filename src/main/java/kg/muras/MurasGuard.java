package kg.muras;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;

import java.util.Optional;

/**
 * MurasGuard rebuilt as a clean, compass-only server mod for Minecraft 26.3.
 * It contains no IP collection, account limits, or connection-kick logic.
 */
public final class MurasGuard implements ModInitializer {
    private static final int UPDATE_INTERVAL_TICKS = 20;
    private int tickCounter;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
    }

    private void onServerTick(MinecraftServer server) {
        if (++tickCounter < UPDATE_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        for (ServerPlayer holder : server.getPlayerList().getPlayers()) {
            ServerPlayer target = findNearestTarget(server, holder);
            updateCompasses(holder, target);
        }
    }

    private ServerPlayer findNearestTarget(MinecraftServer server, ServerPlayer holder) {
        ServerPlayer nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate == holder || candidate.isSpectator() || candidate.isInvisible()) {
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
            if (!isMurasCompass(stack)) {
                continue;
            }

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
        if (!stack.is(Items.COMPASS)) {
            return false;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }
        CompoundTag tag = customData.copyTag();
        return tag.contains("murasguard");
    }
}
