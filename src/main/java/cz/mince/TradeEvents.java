package cz.mince;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class TradeEvents {
    private TradeEvents() {}

    // LOWEST: převedou se i nabídky, které přidaly jiné mody
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVillagerTrades(VillagerTradesEvent event) {
        event.getTrades().values().forEach(listings -> listings.replaceAll(CoinTrades::wrap));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWandererTrades(WandererTradesEvent event) {
        event.getGenericTrades().replaceAll(CoinTrades::wrap);
        event.getRareTrades().replaceAll(CoinTrades::wrap);
    }

    /** Vesničané, kteří ve světě byli už před instalací modu, mají uložené staré nabídky. */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide() && event.getTarget() instanceof AbstractVillager villager
                && villager.isAlive() && !villager.isBaby() && !villager.isTrading()) {
            villager.getOffers().replaceAll(CoinTrades::convert);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob instanceof Enemy) || !event.isRecentlyHit()
                || !mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
                || mob.getRandom().nextDouble() >= Config.DROP_CHANCE.get()) {
            return;
        }
        int count = 1 + mob.getRandom().nextInt(Config.DROP_MAX.get());
        ItemEntity drop = new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(),
                new ItemStack(MinceMod.BRONZE_COIN.get(), count));
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }
}
