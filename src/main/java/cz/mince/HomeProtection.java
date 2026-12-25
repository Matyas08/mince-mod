package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Na pozemku kolem domova smí cokoliv dělat jen majitel a jeho kamarádi. */
public final class HomeProtection {
    private HomeProtection() {}

    private static UUID owner(LevelAccessor level, BlockPos pos, int margin) {
        return level instanceof ServerLevel server ? HomeData.get(server.getServer()).ownerAt(server, pos, margin) : null;
    }

    private static boolean denied(Player player, BlockPos pos, int margin) {
        UUID owner = owner(player.level(), pos, margin);
        if (owner == null || HomeData.get(player.getServer()).allows(owner, player.getUUID())) return false;
        // Správce si může pomoct jen v kreativním režimu, při běžném hraní platí pravidla i pro něj
        return !(player.isCreative() && player.hasPermissions(2));
    }

    private static boolean deny(Player player, BlockPos pos, int margin) {
        if (!denied(player, pos, margin)) return false;
        HomeData data = HomeData.get(player.getServer());
        player.displayClientMessage(Component.translatable("mince.home.protected", data.of(data.ownerAt(player.level(), pos, margin)).owner()).withStyle(ChatFormatting.RED), true);
        return true;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (deny(event.getPlayer(), event.getPos(), 0)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && deny(player, event.getPos(), 0)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide() || !deny(event.getEntity(), event.getPos(), 0)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        // Kbelík míří na dálku, proto okraj navíc
        if (!event.getLevel().isClientSide() && event.getItemStack().getItem() instanceof BucketItem
                && deny(event.getEntity(), event.getEntity().blockPosition(), 6)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBucket(FillBucketEvent event) {
        if (event.getTarget() instanceof BlockHitResult hit && deny(event.getEntity(), hit.getBlockPos(), 1)) event.setCanceled(true);
    }

    /** Hráči a monstra pod ochranu pozemku nepatří, všechno ostatní ano. */
    private static boolean belongs(Entity target) {
        return !(target instanceof Player) && !(target instanceof Enemy);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (belongs(event.getTarget()) && deny(event.getEntity(), event.getTarget().blockPosition(), 0)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (belongs(event.getTarget()) && deny(event.getEntity(), event.getTarget().blockPosition(), 0)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHit(AttackEntityEvent event) {
        if (belongs(event.getTarget()) && deny(event.getEntity(), event.getTarget().blockPosition(), 0)) event.setCanceled(true);
    }

    /** Šípy a jiné střely. */
    @SubscribeEvent
    public static void onHurt(LivingAttackEvent event) {
        if (event.getSource().getEntity() instanceof Player player && belongs(event.getEntity())
                && denied(player, event.getEntity().blockPosition(), 0)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getEntity() instanceof Player player && deny(player, event.getPos(), 0)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        HomeData data = HomeData.get(level.getServer());
        Entity cause = event.getExplosion().getIndirectSourceEntity();
        java.util.function.Predicate<BlockPos> safe = pos -> {
            UUID owner = data.ownerAt(level, pos, 0);
            return owner != null && !(cause instanceof Player player && data.allows(owner, player.getUUID()));
        };
        event.getAffectedBlocks().removeIf(safe);
        event.getAffectedEntities().removeIf(e -> belongs(e) && safe.test(e.blockPosition()));
    }

    /** Monstra na pozemku nic nerozbijí ani neodnesou; vesničan na záhonu pracuje dál. */
    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity() instanceof Enemy && owner(event.getEntity().level(), event.getEntity().blockPosition(), 3) != null) event.setResult(Event.Result.DENY);
    }

    /** Pístem zvenku se nedá tlačit ani tahat přes hranici pozemku. */
    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || owner(level, event.getPos(), 14) == null) return;
        UUID mine = owner(level, event.getPos(), 0);
        var structure = event.getStructureHelper();
        if (structure == null || !structure.resolve()) return;
        Direction push = event.getPistonMoveType().isExtend ? event.getDirection() : event.getDirection().getOpposite();
        List<BlockPos> touched = new ArrayList<>(structure.getToDestroy());
        touched.add(event.getFaceOffsetPos());
        for (BlockPos p : structure.getToPush()) {
            touched.add(p);
            touched.add(p.relative(push));
        }
        for (BlockPos p : touched) {
            UUID theirs = owner(level, p, 0);
            if (theirs != null && !theirs.equals(mine)) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
