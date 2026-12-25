package cz.survival;

import cz.survival.wood.StumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Drobnosti, které se nedají napsat přímo do bloků a předmětů. */
public final class Events {
    private Events() {}

    /** Recepty modu jsou v knize receptů hned, bez hledání surovin. */
    @SubscribeEvent
    public static void onLogin(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            player.awardRecipes(player.server.getRecipeManager().getRecipes().stream().filter(r -> r.id().getNamespace().equals(Survival.ID)).toList());
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        cz.survival.tool.OldMapItem.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        Player p = event.player;
        if (p.level().isClientSide || p.tickCount % 40 != 0 || !p.isInWater()) return;
        Block hot = Content.get("thermal_stone");
        for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-3, -3, -3), p.blockPosition().offset(3, 1, 3))) {
            if (!p.level().getBlockState(b).is(hot)) continue;
            if (!p.hasEffect(MobEffects.REGENERATION)) p.displayClientMessage(Component.translatable("survival.spring.feel"), true);
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, false, true));
            return;
        }
    }

    /** Až po všech ochranách pozemků: ty těžbu případně zruší dřív. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!Survival.STUMPS.get() || !(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level) || player.isShiftKeyDown()) return;
        BlockState state = event.getState();
        if (state.is(BlockTags.LOGS) && player.getMainHandItem().getItem() instanceof AxeItem && grown(level, event.getPos(), state)) stump(level, event.getPos(), state);
    }

    /** Pařez zůstane jen po spodním kmeni stromu, který opravdu vyrostl. */
    private static void stump(ServerLevel level, BlockPos pos, BlockState log) {
        if (!level.getBlockState(pos.below()).is(BlockTags.DIRT) || log.hasProperty(RotatedPillarBlock.AXIS) && log.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y) return;
        ResourceLocation name = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        Block stump = BuiltInRegistries.BLOCK.getOptional(Survival.id(name.getPath().replace("_log", "_stump"))).orElse(null);
        if (!(stump instanceof StumpBlock) || !level.getBlockState(pos.above()).is(BlockTags.LOGS)) return;
        BlockPos where = pos.immutable();
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
            if (level.getBlockState(where).isAir()) level.setBlock(where, stump.defaultBlockState(), 3);
        }));
    }

    /** Nese kmen živé listí? Po srubech a domech z klád tak pařezy nezůstávají. */
    private static boolean grown(ServerLevel level, BlockPos start, BlockState log) {
        int logs = 0;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        int leaves = 0;
        while (!queue.isEmpty() && logs < 220 && leaves < 4) {
            BlockPos p = queue.poll();
            logs++;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
                BlockState s = level.getBlockState(q);
                if (s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT)) leaves++;
                if (s.is(log.getBlock()) && Math.max(Math.abs(q.getX() - start.getX()), Math.abs(q.getZ() - start.getZ())) < 9 && seen.add(q.immutable())) queue.add(q.immutable());
            }
        }
        return leaves >= 4;
    }
}
