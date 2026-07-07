package net.samplecraft.superwars.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

import java.util.*;

/** Schedules block removal after a given tick count (used by Ice Barrier, etc.). */
public class ScheduledBlockRemover {

    private record ScheduledRemoval(ServerLevel world, BlockPos pos, int ticksRemaining) {}
    private static final List<ScheduledRemoval> SCHEDULED = Collections.synchronizedList(new ArrayList<>());

    public static void schedule(ServerLevel world, BlockPos pos, int ticks) {
        SCHEDULED.add(new ScheduledRemoval(world, pos, ticks));
    }

    public static void clearAll() { SCHEDULED.clear(); }

    public static void tick() {
        List<ScheduledRemoval> toRemove = new ArrayList<>();
        for (ScheduledRemoval sr : SCHEDULED) {
            // Decrement
            ScheduledRemoval updated = new ScheduledRemoval(sr.world(), sr.pos(), sr.ticksRemaining() - 1);
            if (updated.ticksRemaining() <= 0) {
                // Remove the block
                if (sr.world().getBlockState(sr.pos()).is(net.minecraft.world.level.block.Blocks.ICE)
                    || sr.world().getBlockState(sr.pos()).is(net.minecraft.world.level.block.Blocks.PACKED_ICE)
                    || sr.world().getBlockState(sr.pos()).is(net.minecraft.world.level.block.Blocks.GLASS)) {
                    sr.world().setBlock(sr.pos(), Blocks.AIR.defaultBlockState(), 3);
                }
                toRemove.add(sr);
            }
        }
        SCHEDULED.removeAll(toRemove);
        // Update remaining
        SCHEDULED.replaceAll(sr -> new ScheduledRemoval(sr.world(), sr.pos(), sr.ticksRemaining() - 1));
    }
}
