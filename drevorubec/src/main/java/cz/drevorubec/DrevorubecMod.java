package cz.drevorubec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Hráč se shiftem a sekerou pokácí celý strom najednou, s lopatou vykope 3×3 bloky hlíny. Mod stačí jen na serveru. */
@Mod(DrevorubecMod.ID)
public final class DrevorubecMod {
    public static final String ID = "drevorubec";
    private static final int MOST = 300; // nejvíc kmenů najednou
    private static final int REACH = 10; // jak daleko do stran od místa kácení
    private static final int LEAVES = 4; // tolik přirozených listů musí strom mít, jinak je to stavba
    private static boolean felling;

    public DrevorubecMod() {
        MinecraftForge.EVENT_BUS.register(DrevorubecMod.class);
        MinecraftForge.EVENT_BUS.register(Harvest.class);
    }

    /** Až nakonec: když kácení zakáže ochrana města nebo cizího domova, sem se událost nedostane. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (felling || !(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!player.isShiftKeyDown()) return;
        ItemStack held = player.getMainHandItem();
        if (held.is(ItemTags.AXES) && event.getState().is(BlockTags.LOGS)) {
            breakAll(player, ItemTags.AXES, tree(level, event.getPos(), event.getState()));
        } else if (held.is(ItemTags.SHOVELS) && soil(event.getState())) {
            breakAll(player, ItemTags.SHOVELS, square(player, level, event.getPos()));
        }
    }

    private static void breakAll(ServerPlayer player, TagKey<Item> kind, Set<BlockPos> blocks) {
        felling = true;
        try {
            for (BlockPos pos : blocks) {
                ItemStack tool = player.getMainHandItem();
                // Poslední kus výdrže zůstane, nástroj se tím nerozbije
                if (!tool.is(kind) || tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() <= 2) break;
                // Stejná cesta jako ruční kopání: platí ochrana pozemků, věci padají a nástroj se opotřebuje
                player.gameMode.destroyBlock(pos);
            }
        } finally {
            felling = false;
        }
    }

    /** Hlína, tráva, písek, štěrk, jíl a podobně; ne pole, cestičky a podezřelý písek s pokladem. */
    private static boolean soil(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_SHOVEL) && !state.is(Blocks.FARMLAND) && !state.is(Blocks.DIRT_PATH) && !state.hasBlockEntity();
    }

    /** Zbytek plochy 3×3 podle strany, do které hráč kope: shora dolů naležato, ze strany nastojato. */
    private static Set<BlockPos> square(ServerPlayer player, ServerLevel level, BlockPos at) {
        Direction.Axis axis = player.pick(player.blockInteractionRange() + 1, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(at) ? hit.getDirection().getAxis() : Direction.orderedByNearest(player)[0].getAxis();
        int x = axis == Direction.Axis.X ? 0 : 1, y = axis == Direction.Axis.Y ? 0 : 1, z = axis == Direction.Axis.Z ? 0 : 1;
        Set<BlockPos> found = new LinkedHashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-x, -y, -z), at.offset(x, y, z))) {
            if (!p.equals(at) && level.isLoaded(p) && soil(level.getBlockState(p))) found.add(p.immutable());
        }
        return found;
    }

    /** Ostatní kmeny stromu od místa kácení nahoru; prázdné, když to není přirozený strom. */
    private static Set<BlockPos> tree(ServerLevel level, BlockPos start, BlockState log) {
        Set<BlockPos> logs = new LinkedHashSet<>(), leaves = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        logs.add(start);
        todo.add(start);
        while (!todo.isEmpty() && logs.size() < MOST) {
            BlockPos at = todo.poll();
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (p.getY() < start.getY() || Math.abs(p.getX() - start.getX()) > REACH || Math.abs(p.getZ() - start.getZ()) > REACH
                        || !level.isLoaded(p)) continue;
                BlockState state = level.getBlockState(p);
                if (state.is(log.getBlock())) {
                    BlockPos next = p.immutable();
                    if (logs.add(next)) todo.add(next);
                } else if (state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)) {
                    leaves.add(p.immutable());
                }
            }
        }
        logs.remove(start);
        return leaves.size() >= LEAVES ? logs : Set.of();
    }
}
