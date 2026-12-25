package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/** Obchodníci na tržišti. Stojí na místě, jsou nezranitelní a zboží doplňují podle času. */
public final class Merchants {
    public static final String TAG = "mince_spawn";
    private static final String RESTOCKED = "mince_doplneno";
    private static final long RESTOCK_TICKS = 12000; // půl herního dne

    record Stall(int x, int z, VillagerProfession profession, Block workstation, Block color) {}

    static final List<Stall> STALLS = List.of(
            new Stall(-13, 16, VillagerProfession.FARMER, Blocks.COMPOSTER, Blocks.YELLOW_WOOL),
            new Stall(-21, 16, VillagerProfession.BUTCHER, Blocks.SMOKER, Blocks.RED_WOOL),
            new Stall(-13, 23, VillagerProfession.LIBRARIAN, Blocks.LECTERN, Blocks.BLUE_WOOL),
            new Stall(-21, 23, VillagerProfession.CLERIC, Blocks.BREWING_STAND, Blocks.PURPLE_WOOL),
            new Stall(13, 16, VillagerProfession.TOOLSMITH, Blocks.SMITHING_TABLE, Blocks.ORANGE_WOOL),
            new Stall(21, 16, VillagerProfession.WEAPONSMITH, Blocks.GRINDSTONE, Blocks.BLACK_WOOL),
            new Stall(13, 23, VillagerProfession.ARMORER, Blocks.BLAST_FURNACE, Blocks.LIGHT_BLUE_WOOL),
            new Stall(21, 23, VillagerProfession.FLETCHER, Blocks.FLETCHING_TABLE, Blocks.LIME_WOOL));

    private Merchants() {}

    static void spawnAll(ServerLevel level, BlockPos center) {
        for (Stall stall : STALLS) {
            Villager v = EntityType.VILLAGER.create(level);
            if (v == null) continue;
            v.moveTo(center.getX() + stall.x + 0.5, center.getY() + 1, center.getZ() + stall.z + 0.5, 180, 0);
            v.setYHeadRot(180);
            v.setYBodyRot(180);
            v.setVillagerData(new VillagerData(VillagerType.PLAINS, stall.profession, VillagerData.MAX_VILLAGER_LEVEL));
            v.setVillagerXp(VillagerData.getMinXpPerLevel(VillagerData.MAX_VILLAGER_LEVEL));
            v.setOffers(offers(v, stall.profession));
            v.setNoAi(true);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistenceRequired();
            v.addTag(TAG);
            v.getPersistentData().putLong(RESTOCKED, level.getGameTime());
            level.addFreshEntity(v);
        }
    }

    /** Bez umělé inteligence vesničan nezíská úrovně, proto dostane nabídky všech pěti rovnou. */
    private static MerchantOffers offers(Villager villager, VillagerProfession profession) {
        MerchantOffers offers = new MerchantOffers();
        var levels = VillagerTrades.TRADES.get(profession);
        for (int lvl = VillagerData.MIN_VILLAGER_LEVEL; lvl <= VillagerData.MAX_VILLAGER_LEVEL; lvl++) {
            List<VillagerTrades.ItemListing> pool = new ArrayList<>(List.of(levels.get(lvl)));
            for (int added = 0; added < 2 && !pool.isEmpty(); ) {
                MerchantOffer offer = pool.remove(villager.getRandom().nextInt(pool.size())).getOffer(villager, villager.getRandom());
                if (offer != null) {
                    offers.add(CoinTrades.convert(offer));
                    added++;
                }
            }
        }
        return offers;
    }

    static boolean isMerchant(net.minecraft.world.entity.Entity entity) {
        return entity instanceof AbstractVillager && entity.getTags().contains(TAG);
    }

    static void restockIfDue(AbstractVillager villager) {
        long now = villager.level().getGameTime();
        if (villager instanceof Villager v && isMerchant(v) && now - v.getPersistentData().getLong(RESTOCKED) >= RESTOCK_TICKS) {
            v.restock();
            v.getPersistentData().putLong(RESTOCKED, now);
        }
    }
}
