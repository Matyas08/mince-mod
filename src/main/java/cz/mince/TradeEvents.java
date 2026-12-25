package cz.mince;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
            Merchants.restockIfDue(villager);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob instanceof Enemy) || !event.isRecentlyHit() || !(mob.getKillCredit() instanceof Player player)
                || !mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            return;
        }
        int boss = bossGold(mob);
        if (boss > 0) {
            drop(event, MinceMod.GOLD_COIN.get(), boss);
            return;
        }
        // Farmy na spawnerech by jinak tiskly peníze bez konce
        if (mob instanceof Mob m && (m.getSpawnType() == MobSpawnType.SPAWNER || m.getSpawnType() == MobSpawnType.TRIAL_SPAWNER)) {
            return;
        }
        // Šavle krále banditů vyrazí mince pokaždé a trojnásobně, denní strop ale platí dál
        boolean saber = player.getMainHandItem().is(cz.mince.boss.Bosses.SABER.get());
        if (!saber && mob.getRandom().nextDouble() >= Config.DROP_CHANCE.get()) {
            return;
        }
        int count = (1 + mob.getRandom().nextInt(Config.DROP_MAX.get())) * (saber ? 3 : 1);
        int limit = Config.DROP_DAILY.get();
        if (limit > 0) {
            count = Math.min(count, limit - PlayerStore.get(player, "zMobu"));
            if (count <= 0) return;
            PlayerStore.add(player, "zMobu", count);
        }
        drop(event, MinceMod.BRONZE_COIN.get(), count);
    }

    private static int bossGold(LivingEntity mob) {
        if (mob.getType() == EntityType.WITHER || mob.getType() == EntityType.WARDEN) return 5;
        return mob.getType() == EntityType.ELDER_GUARDIAN ? 2 : 0;
    }

    private static void drop(LivingDropsEvent event, Item item, int count) {
        LivingEntity mob = event.getEntity();
        ItemEntity drop = new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), new ItemStack(item, count));
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }
}
