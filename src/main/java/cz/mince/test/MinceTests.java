package cz.mince.test;

import cz.mince.MinceMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.GameTestDontPrefix;

import java.util.List;
import java.util.Optional;

@GameTestHolder(namespace = MinceMod.MODID)
@GameTestDontPrefix
public final class MinceTests {
    private static Villager villager(GameTestHelper h) {
        Villager v = h.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 2);
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 1));
        return v;
    }

    private static void check(GameTestHelper h, MerchantOffer o, String where) {
        h.assertFalse(o.getBaseCostA().is(Items.EMERALD) || o.getCostB().is(Items.EMERALD) || o.getResult().is(Items.EMERALD),
                "smaragd v nabidce: " + where);
        if (o.getBaseCostA().is(MinceMod.SILVER_COIN.get()))
            h.assertTrue(o.getCostB().isEmpty(), "nakup chce i surovinu: " + where);
    }

    @GameTest(template = "mince:empty")
    public static void allTradesUseCoins(GameTestHelper h) {
        Villager v = villager(h);
        int[] n = new int[3];
        VillagerTrades.TRADES.forEach((prof, levels) -> levels.forEach((lvl, listings) -> {
            for (var l : listings) {
                MerchantOffer o = l.getOffer(v, v.getRandom());
                if (o == null) { n[2]++; continue; }
                check(h, o, prof + " " + lvl);
                n[0]++;
            }
        }));
        VillagerTrades.WANDERING_TRADER_TRADES.forEach((lvl, listings) -> {
            for (var l : listings) { check(h, l.getOffer(v, v.getRandom()), "trader " + lvl); n[1]++; }
        });
        System.out.println("MINCE-TEST vesnicane=" + n[0] + " trader=" + n[1] + " bezNabidky=" + n[2]);
        h.assertTrue(n[0] > 100 && n[1] > 20, "malo nabidek");
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void oldVillagerBuyAndSell(GameTestHelper h) {
        Villager v = villager(h);
        MerchantOffers old = new MerchantOffers();
        old.add(new MerchantOffer(new ItemCost(Items.EMERALD, 5), Optional.of(new ItemCost(Items.BOOK)), new ItemStack(Items.BOOKSHELF), 3, 12, 1, 0.05f));
        old.add(new MerchantOffer(new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD), 16, 2, 0.05f));
        v.setOffers(old);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(v.position());
        p.interactOn(v, InteractionHand.MAIN_HAND);
        h.assertTrue(p.containerMenu instanceof MerchantMenu, "obchod se neotevrel");
        MerchantMenu m = (MerchantMenu) p.containerMenu;
        h.assertTrue(m.getOffers().get(0).getUses() == 3, "ztraceny pocet pouziti");

        m.getSlot(0).set(new ItemStack(Items.EMERALD, 64));
        h.assertTrue(m.getSlot(2).getItem().isEmpty(), "smaragdy porad plati");
        m.getSlot(0).set(new ItemStack(MinceMod.SILVER_COIN.get(), 5));
        h.assertTrue(m.getSlot(2).getItem().isEmpty(), "prodal pod cenou");
        m.getSlot(0).set(new ItemStack(MinceMod.SILVER_COIN.get(), 10));
        h.assertTrue(m.getSlot(2).getItem().is(Items.BOOKSHELF), "mince nefunguji");
        m.getSlot(2).onTake(p, m.getSlot(2).remove(1));
        h.assertTrue(m.getSlot(0).getItem().getCount() == 4, "spatne odecteno: " + m.getSlot(0).getItem());

        m.getSlot(0).set(new ItemStack(Items.PAPER, 24));
        m.setSelectionHint(1);
        h.assertTrue(m.getSlot(2).getItem().is(MinceMod.SILVER_COIN.get()), "za papir nejsou mince");
        p.closeContainer();
        p.getServer().getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void recipesLoaded(GameTestHelper h) {
        for (String r : List.of("silver_from_bronze", "bronze_from_silver", "gold_from_silver", "silver_from_gold", "silver_from_emerald", "gold_from_emerald_block"))
            h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("mince", r)).isPresent(), "chybi recept " + r);
        h.succeed();
    }

    private static int killZombies(GameTestHelper h, boolean byPlayer) {
        var box = h.getBounds().inflate(1);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (int i = 0; i < 80; i++) {
            var z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 2);
            z.hurt(byPlayer ? h.getLevel().damageSources().playerAttack(player) : h.getLevel().damageSources().generic(), 1000);
        }
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
            if (e.getItem().is(MinceMod.BRONZE_COIN.get())) n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }

    @GameTest(template = "mince:empty")
    public static void monstersDropCoins(GameTestHelper h) {
        int player = killZombies(h, true), other = killZombies(h, false);
        System.out.println("MINCE-TEST minci z 80 zombie: hrac=" + player + " jinak=" + other + " mobLoot=" + h.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT));
        h.assertTrue(player > 10 && player < 90 && other == 0, "drop: " + player + "/" + other);
        h.succeed();
    }
}
