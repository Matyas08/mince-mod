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
        h.assertTrue(m.getSlot(2).getItem().is(MinceMod.BRONZE_COIN.get()) && m.getSlot(2).getItem().getCount() == 6, "spatny vykup");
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

    private static int coins(GameTestHelper h, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds().inflate(1))) {
            if (e.getItem().is(item)) n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }

    @GameTest(template = "mince:empty")
    public static void dropLimits(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var src = h.getLevel().damageSources().playerAttack(player);
        for (int i = 0; i < 700; i++) h.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 2).hurt(src, 1000);
        h.assertTrue(coins(h, MinceMod.BRONZE_COIN.get()) == 128, "denni limit neplati");
        var other = h.getLevel().damageSources().playerAttack(h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));
        for (int i = 0; i < 60; i++) {
            var z = EntityType.ZOMBIE.spawn(h.getLevel(), h.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2)), net.minecraft.world.entity.MobSpawnType.SPAWNER);
            z.hurt(other, 1000);
        }
        h.assertTrue(coins(h, MinceMod.BRONZE_COIN.get()) == 0, "spawner dava mince");
        h.spawnWithNoFreeWill(EntityType.ELDER_GUARDIAN, 2, 1, 2).hurt(src, 1000);
        h.assertTrue(coins(h, MinceMod.GOLD_COIN.get()) == 2, "boss nedal zlato");
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void walletMakesChange(GameTestHelper h) {
        var p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertFalse(cz.mince.Wallet.pay(p, 1), "plati bez penez");
        for (int start = 1; start <= 200; start += 7)
            for (int price = 0; price <= start; price += 5) {
                p.getInventory().clearContent();
                cz.mince.Wallet.give(p, start);
                h.assertTrue(cz.mince.Wallet.balance(p) == start && cz.mince.Wallet.pay(p, price)
                        && cz.mince.Wallet.balance(p) == start - price, "spatne vraceni " + start + "-" + price);
            }
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void prizesFavourTheHouse(GameTestHelper h) {
        int weight = 0, value = 0;
        for (var p : cz.mince.Prize.values()) { weight += p.weight; value += p.weight * p.bronze; }
        System.out.println("MINCE-TEST kolo vraci " + value / 9.0 + " % v mincich");
        h.assertTrue(weight == 100 && value < 900, "nevyvazene vyhry");
        h.succeed();
    }

    @GameTest(template = "mince:empty", timeoutTicks = 260)
    public static void wheelSpins(GameTestHelper h) {
        var pos = new net.minecraft.core.BlockPos(2, 1, 2);
        h.setBlock(pos, MinceMod.FORTUNE_WHEEL.get());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.getInventory().clearContent();
        h.useBlock(pos, p);
        h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, true);
        h.runAfterDelay(70, () -> {
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, false);
            p.getInventory().clearContent();
            h.useBlock(pos, p); // zdarma uz bylo, bez penez se nic nestane
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, false);
            cz.mince.Wallet.give(p, 81);
            h.useBlock(pos, p);
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, true);
            h.assertTrue(cz.mince.Wallet.balance(p) == 72, "nestrhla se cena");
            h.useBlock(pos, p); // dvojklik nesmi strhnout podruhe
            h.assertTrue(cz.mince.Wallet.balance(p) == 72, "strzeno dvakrat");
        });
        h.runAfterDelay(140, () -> {
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, false);
            h.assertTrue(cz.mince.Wallet.balance(p) >= 72, "ztracene mince");
            p.getServer().getPlayerList().remove(p);
            h.succeed();
        });
    }
}
