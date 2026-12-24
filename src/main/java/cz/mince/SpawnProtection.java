package cz.mince;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.core.BlockPos;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Na spawnu mohou stavět a bourat jen operátoři. */
public final class SpawnProtection {
    private SpawnProtection() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        SpawnManager.register(event.getDispatcher());
    }

    private static boolean inside(LevelAccessor level, BlockPos pos, int margin) {
        return level instanceof ServerLevel server && SpawnData.isProtected(server, pos, margin);
    }

    private static boolean denied(Player player, BlockPos pos, int margin) {
        return !player.hasPermissions(2) && inside(player.level(), pos, margin);
    }

    private static void tell(Player player) {
        player.displayClientMessage(Component.translatable("mince.spawn.protected"), true);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (denied(event.getPlayer(), event.getPos(), 0)) {
            event.setCanceled(true);
            tell(event.getPlayer());
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!inside(event.getLevel(), event.getPos(), 0)) return;
        if (!(event.getEntity() instanceof Player player) || !player.hasPermissions(2)) event.setCanceled(true);
    }

    /** Kolo, dveře a pracovní stoly fungují dál, zakázané je jen použití předmětu na blok. */
    @SubscribeEvent
    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().isEmpty() && denied(event.getEntity(), event.getPos(), 1)) event.setUseItem(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        // Kbelík míří na dálku, proto okraj navíc
        if (event.getItemStack().getItem() instanceof BucketItem && denied(event.getEntity(), event.getEntity().blockPosition(), 6)) {
            event.setCanceled(true);
            tell(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(pos -> inside(event.getLevel(), pos, 0));
    }

    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (!(event.getEntity() instanceof Player) && event.getEntity() != null
                && inside(event.getEntity().level(), event.getEntity().blockPosition(), 3)) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onMobSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        MobSpawnType type = event.getSpawnType();
        if (mob instanceof Enemy && type != MobSpawnType.COMMAND && type != MobSpawnType.SPAWN_EGG
                && inside(mob.level(), BlockPos.containing(event.getX(), event.getY(), event.getZ()), 0)) event.setSpawnCancelled(true);
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof Player victim && event.getSource().getEntity() instanceof Player attacker
                && victim != attacker && inside(victim.level(), victim.blockPosition(), 0)) event.setCanceled(true);
    }

    /** Blesk by z obchodníka udělal čarodějnici. */
    @SubscribeEvent
    public static void onLightning(EntityStruckByLightningEvent event) {
        if (Merchants.isMerchant(event.getEntity())) event.setCanceled(true);
    }
}
