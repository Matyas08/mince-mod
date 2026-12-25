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
import cz.mince.furniture.DisplayBlock;
import cz.mince.pets.FoodBowlBlock;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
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

/** Na spawnu, náměstí a v okolí podle nastavení mohou stavět a bourat jen operátoři. */
public final class SpawnProtection {
    private SpawnProtection() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        SpawnManager.register(event.getDispatcher());
    }

    private static boolean stubborn;

    /**
     * Ochrana z Minecraftu (spawn-protection v server.properties) by do 16 bloků od spawnu pustila ke kolu štěstí jen operátory.
     * Město si mod chrání sám, proto ji v paměti vypne; soubor s nastavením se nemění a bez města platí dál.
     */
    @SubscribeEvent
    public static void onTick(net.minecraftforge.event.TickEvent.ServerTickEvent.Post event) {
        var server = event.getServer();
        if (stubborn || server.getTickCount() % 100 != 0 || !server.isDedicatedServer() || server.getSpawnProtectionRadius() <= 0) return;
        if (SpawnData.get(server.overworld()).center == null) return;
        try {
            var properties = ((net.minecraft.server.dedicated.DedicatedServer) server).getProperties();
            var field = net.minecraft.server.dedicated.DedicatedServerProperties.class.getDeclaredField("spawnProtection");
            field.setAccessible(true);
            field.setInt(properties, 0);
        } catch (ReflectiveOperationException | RuntimeException e) {
            stubborn = true;
            com.mojang.logging.LogUtils.getLogger().warn("Kolo stesti by na spawnu fungovalo jen operatorum, nastavte v server.properties spawn-protection=0", e);
        }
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
        if (denied(event.getPlayer(), event.getPos(), Config.PROTECTION.get())) {
            event.setCanceled(true);
            tell(event.getPlayer());
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!inside(event.getLevel(), event.getPos(), Config.PROTECTION.get())) return;
        if (!(event.getEntity() instanceof Player player) || !player.hasPermissions(2)) event.setCanceled(true);
    }

    /** Kolo, dveře a pracovní stoly fungují dál, zakázané je jen použití předmětu na blok. */
    @SubscribeEvent
    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        // Vystavenou elytru a totem u Nugetky nevezme ani operátor, jen správce v kreativu
        if (event.getLevel() instanceof ServerLevel && !event.getEntity().isCreative() && inside(event.getLevel(), event.getPos(), 0)
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof DisplayBlock) {
            event.setUseBlock(Event.Result.DENY);
            event.setUseItem(Event.Result.DENY);
            tell(event.getEntity());
            return;
        }
        if (!denied(event.getEntity(), event.getPos(), Config.PROTECTION.get() + 1)) return;
        if (!event.getItemStack().isEmpty()) event.setUseItem(Event.Result.DENY);
        // Výzdoba by se jinak dala rozebrat holýma rukama
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (block instanceof DisplayBlock || block instanceof FlowerPotBlock || block instanceof DiodeBlock || block instanceof RedStoneWireBlock
                || block instanceof CandleBlock || block instanceof AbstractCauldronBlock || block instanceof ChiseledBookShelfBlock || block instanceof FoodBowlBlock
                || block instanceof cz.mince.picture.PictureBlock) {
            event.setUseBlock(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        // Kbelík míří na dálku, proto okraj navíc
        if (event.getItemStack().getItem() instanceof BucketItem && denied(event.getEntity(), event.getEntity().blockPosition(), Config.PROTECTION.get() + 6)) {
            event.setCanceled(true);
            tell(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(pos -> inside(event.getLevel(), pos, Config.PROTECTION.get()));
    }

    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (!(event.getEntity() instanceof Player) && event.getEntity() != null
                && inside(event.getEntity().level(), event.getEntity().blockPosition(), Config.PROTECTION.get() + 3)) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void onMobSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        MobSpawnType type = event.getSpawnType();
        if (mob instanceof Enemy && type != MobSpawnType.COMMAND && type != MobSpawnType.SPAWN_EGG
                && inside(mob.level(), BlockPos.containing(event.getX(), event.getY(), event.getZ()), Config.PROTECTION.get())) event.setSpawnCancelled(true);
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
