package cz.drevorubec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Hráč se shiftem a sekerou pokácí celý strom najednou. Mod stačí jen na serveru. */
@Mod(DrevorubecMod.ID)
public final class DrevorubecMod {
    public static final String ID = "drevorubec";
    private static final int MOST = 300; // nejvíc kmenů najednou
    private static final int REACH = 10; // jak daleko do stran od místa kácení
    private static final int LEAVES = 4; // tolik přirozených listů musí strom mít, jinak je to stavba
    private static boolean felling;

    public DrevorubecMod() {
        MinecraftForge.EVENT_BUS.register(DrevorubecMod.class);
    }

    /** Až nakonec: když kácení zakáže ochrana města nebo cizího domova, sem se událost nedostane. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (felling || !(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!player.isShiftKeyDown() || !player.getMainHandItem().is(ItemTags.AXES) || !event.getState().is(BlockTags.LOGS)) return;
        Set<BlockPos> tree = tree(level, event.getPos(), event.getState());
        felling = true;
        try {
            for (BlockPos pos : tree) {
                ItemStack axe = player.getMainHandItem();
                // Poslední kus výdrže zůstane, sekera se kácením stromu nerozbije
                if (!axe.is(ItemTags.AXES) || axe.isDamageableItem() && axe.getMaxDamage() - axe.getDamageValue() <= 2) break;
                // Stejná cesta jako ruční kácení: platí ochrana pozemků, padá dřevo a opotřebuje se sekera
                player.gameMode.destroyBlock(pos);
            }
        } finally {
            felling = false;
        }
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
