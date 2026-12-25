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
    public static void wheelPrizes(GameTestHelper h) {
        int weight = 0, value = 0;
        for (var p : cz.mince.Prize.values()) {
            weight += p.weight;
            value += p.weight * p.bronze;
            h.assertTrue(cz.mince.Prize.SEGMENTS.contains(p), "vyhra bez policka: " + p);
        }
        System.out.println("MINCE-TEST kolo da prumerne " + value / 900.0 + " stribrne");
        h.assertTrue(weight == 100 && cz.mince.Prize.SEGMENTS.size() == 16, "spatne kolo");
        h.succeed();
    }

    @GameTest(template = "mince:empty", timeoutTicks = 260)
    public static void wheelCooldown(GameTestHelper h) {
        var pos = new net.minecraft.core.BlockPos(2, 1, 2);
        h.setBlock(pos, MinceMod.FORTUNE_WHEEL.get());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.getInventory().clearContent();
        h.useBlock(pos, p);
        h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, true);
        var saved = p.getPersistentData().getCompound("PlayerPersisted");
        long hours = Math.round((saved.getLong("mince_kolo") - System.currentTimeMillis()) / 3_600_000.0);
        h.assertTrue(hours == 3, "cekani je " + hours + " h");
        h.runAfterDelay(110, () -> {
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, false);
            h.useBlock(pos, p);
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, false);
            p.getPersistentData().getCompound("PlayerPersisted").putLong("mince_kolo", System.currentTimeMillis() - 1);
            h.useBlock(pos, p);
            h.assertBlockProperty(pos, cz.mince.FortuneWheelBlock.SPINNING, true);
            p.getServer().getPlayerList().remove(p);
            h.succeed();
        });
    }

    @GameTest(template = "mince:empty", timeoutTicks = 200)
    public static void voidMachines(GameTestHelper h) {
        var pos = new net.minecraft.core.BlockPos(2, 1, 2);
        for (var b : java.util.List.of(MinceMod.VOID_IRON, MinceMod.VOID_GOLD, MinceMod.VOID_DIAMOND)) {
            var counts = new java.util.TreeMap<String, Integer>();
            int nothing = 0;
            for (int i = 0; i < 4000; i++) {
                var prizes = ((cz.mince.VoidMachineBlock) b.get()).roll(h.getLevel());
                if (prizes.isEmpty()) nothing++;
                for (ItemStack st : prizes) {
                    h.assertTrue(!st.isEmpty() && st.getCount() <= st.getMaxStackSize(), "vadna vyhra");
                    counts.merge(st.getItem().toString().replace("minecraft:", ""), 1, Integer::sum);
                    if (b == MinceMod.VOID_GOLD && st.isDamageableItem()) h.assertTrue(st.isDamaged() && st.isEnchanted(), "zlato dalo novou nebo neocarovanou vec: " + st);
                }
            }
            System.out.println("MINCE-TEST " + b.getId().getPath() + " nic=" + nothing / 40 + "% " + counts);
        }
        h.setBlock(pos, MinceMod.VOID_IRON.get());
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2.2, 2.5));
        var iron = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, 3), 0, 0, 0);
        h.getLevel().addFreshEntity(iron);
        h.runAfterDelay(25, () -> {
            h.assertTrue(iron.getItem().getCount() == 2, "stroj si vzal " + (3 - iron.getItem().getCount()));
            h.assertBlockProperty(pos, cz.mince.VoidMachineBlock.ACTIVE, true);
        });
        h.runAfterDelay(185, () -> {
            h.assertFalse(iron.isAlive(), "stroj nespotreboval vsechno");
            h.assertBlockProperty(pos, cz.mince.VoidMachineBlock.ACTIVE, false);
            h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds().inflate(2)).forEach(net.minecraft.world.entity.Entity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "mince:empty")
    public static void voidMachineIgnoresOtherItems(GameTestHelper h) {
        var pos = new net.minecraft.core.BlockPos(2, 1, 2);
        h.setBlock(pos, MinceMod.VOID_DIAMOND.get());
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2.2, 2.5));
        var dirt = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.DIRT, 3), 0, 0, 0);
        h.getLevel().addFreshEntity(dirt);
        h.runAfterDelay(30, () -> {
            h.assertTrue(dirt.isAlive() && dirt.getItem().getCount() == 3, "stroj sezral hlinu");
            h.assertBlockProperty(pos, cz.mince.VoidMachineBlock.ACTIVE, false);
            h.succeed();
        });
    }

    /** Postaví spawn daleko od ostatních testů, vypíše ho pro náhled a zase vrátí. */
    @GameTest(template = "mince:empty", timeoutTicks = 600)
    public static void spawnBuildAndUndo(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var c = new net.minecraft.core.BlockPos(1000, 80, 1000);
        var chest = c.offset(5, 0, 5);
        var min = c.offset(-33, -9, -33);
        var max = c.offset(33, 35, 33);
        level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        ((net.minecraft.world.Container) level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.DIAMOND, 7));
        var before = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
        for (var p : net.minecraft.core.BlockPos.betweenClosed(min, max)) before.add(level.getBlockState(p));
        var oldSpawn = level.getSharedSpawnPos();

        long t = System.currentTimeMillis();
        String built = cz.mince.SpawnManager.build(level, c);
        System.out.println("MINCE-TEST spawn " + built + " za " + (System.currentTimeMillis() - t) + " ms");
        h.assertTrue(built.equals("mince.spawn.ok.built"), built);
        h.assertTrue(cz.mince.SpawnManager.build(level, c).equals("mince.spawn.exists"), "postavil se dvakrat");
        try (var out = new java.io.PrintWriter("spawn-dump.txt")) {
            for (var p : net.minecraft.core.BlockPos.betweenClosed(min, max)) {
                var s = level.getBlockState(p);
                if (!s.isAir()) out.println((p.getX() - c.getX()) + " " + (p.getY() - c.getY()) + " " + (p.getZ() - c.getZ()) + " " + s.toString().replace("Block{minecraft:", "").replace("Block{", "").replace("}", ""));
            }
        }
        var sp = level.getSharedSpawnPos();
        h.assertTrue(sp.equals(c.offset(0, 1, 11)) && level.isEmptyBlock(sp) && level.isEmptyBlock(sp.above()) && !level.isEmptyBlock(sp.below()), "spatne misto spawnu");

        // ochrana
        var ground = c.offset(9, 0, 0);
        var stranger = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var br = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, ground, level.getBlockState(ground), stranger);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(br);
        h.assertTrue(br.isCanceled(), "cizi hrac muze bourat");
        var far = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, c.offset(33, 0, 0), level.getBlockState(ground), stranger);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(far);
        h.assertFalse(far.isCanceled(), "ochrana presahuje spawn");
        level.explode(null, c.getX(), c.getY() + 1, c.getZ() + 9, 8, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        h.assertFalse(level.isEmptyBlock(c.offset(0, 0, 9)), "vybuch znicil spawn");
        h.assertTrue(EntityType.ZOMBIE.spawn(level, c.offset(0, 1, 9), net.minecraft.world.entity.MobSpawnType.NATURAL) == null
                || level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(36)).isEmpty(), "zombie na spawnu");

        // entity se po nacteni chunku objevi az za chvili
        level.setChunkForced(c.getX() >> 4, c.getZ() >> 4, true);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, true);
        h.runAfterDelay(60, () -> {
            var box = new net.minecraft.world.phys.AABB(c).inflate(36);
            var merchants = level.getEntitiesOfClass(Villager.class, box);
            h.assertTrue(merchants.size() == 8, "obchodniku je " + merchants.size());
            for (Villager v : merchants) {
                h.assertTrue(v.getOffers().size() >= 7, "malo nabidek: " + v.getVillagerData().getProfession() + " " + v.getOffers().size());
                v.getOffers().forEach(o -> check(h, o, "trh"));
                h.assertTrue(level.noCollision(v), "obchodnik je zazdeny: " + v.getVillagerData().getProfession());
            }
            Villager v = merchants.get(0);
            MerchantOffer o = v.getOffers().get(0);
            o.setToOutOfStock();
            v.getPersistentData().putLong("mince_doplneno", level.getGameTime() - 12000);
            ServerPlayer p = h.makeMockServerPlayerInLevel();
            p.moveTo(v.position());
            p.interactOn(v, InteractionHand.MAIN_HAND);
            h.assertTrue(p.containerMenu instanceof MerchantMenu && !v.getOffers().get(0).isOutOfStock(), "zbozi se nedoplnilo");
            p.closeContainer();
            p.getServer().getPlayerList().remove(p);

            // popisky a velké kolo
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, box).size() == 5, "chybi popisky");
            long wheels = net.minecraft.core.BlockPos.betweenClosedStream(min, max).filter(q -> level.getBlockState(q).is(MinceMod.FORTUNE_WHEEL.get())).count();
            h.assertTrue(wheels == 1, "kol je " + wheels);
            ServerPlayer w = h.makeMockServerPlayerInLevel();
            var control = c.offset(0, 2, 4);
            level.getBlockState(control).useWithoutItem(level, w, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(control), net.minecraft.core.Direction.SOUTH, control, false));
            h.assertTrue(lit(level, min, max, true) >= 27, "obvod se nerozsvitil: " + lit(level, min, max, true));
            h.runAfterDelay(110, () -> {
            h.assertTrue(lit(level, min, max, false) == 1, "sviti lamp: " + lit(level, min, max, false));
            h.assertTrue(lit(level, min, max, true) == 0, "obvod nezhasl");
            w.getServer().getPlayerList().remove(w);

            String undone = cz.mince.SpawnManager.undo(level);
            h.assertTrue(undone.equals("mince.spawn.ok.undone"), undone);
            int i = 0, bad = 0;
            for (var q : net.minecraft.core.BlockPos.betweenClosed(min, max)) if (level.getBlockState(q) != before.get(i++)) bad++;
            h.assertTrue(bad == 0, "nevraceno bloku: " + bad);
            h.assertTrue(((net.minecraft.world.Container) level.getBlockEntity(chest)).getItem(3).getCount() == 7, "obsah truhly je pryc");
            h.assertTrue(level.getEntitiesOfClass(Villager.class, box).isEmpty() && level.getSharedSpawnPos().equals(oldSpawn), "zustali obchodnici nebo spawn");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, box).isEmpty(), "zustaly popisky");
            undoFromOldVersion(h, c);
            h.succeed();
            });
        });
    }

    private static int lit(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos min, net.minecraft.core.BlockPos max, boolean wires) {
        int n = 0;
        for (var q : net.minecraft.core.BlockPos.betweenClosed(min, max)) {
            var st = level.getBlockState(q);
            if (wires ? st.is(net.minecraft.world.level.block.Blocks.REDSTONE_WIRE) && st.getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER) == 15
                    : st.is(net.minecraft.world.level.block.Blocks.REDSTONE_LAMP) && st.getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT)) n++;
        }
        return n;
    }

    /** Spawn z verze 1.3: poloměr 25 a v uložených datech bez údaje o velikosti. */
    private static void undoFromOldVersion(GameTestHelper h, net.minecraft.core.BlockPos c) {
        var level = h.getLevel();
        try {
            var corner = c.offset(-25, -8, -25);
            var size = new net.minecraft.core.Vec3i(51, 33, 51);
            level.setBlockAndUpdate(corner, net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK.defaultBlockState());
            var t = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
            t.fillFromWorld(level, corner, size, false, null);
            net.minecraft.nbt.NbtIo.writeCompressed(t.save(new net.minecraft.nbt.CompoundTag()),
                    level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data/mince_spawn_zaloha.nbt"));
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putLong("stred", c.asLong());
            tag.putLong("puvodniSpawn", level.getSharedSpawnPos().asLong());
            tag.putInt("puvodniRozptyl", 10);
            var load = cz.mince.SpawnData.class.getDeclaredMethod("load", net.minecraft.nbt.CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
            load.setAccessible(true);
            level.getDataStorage().set("mince_spawn", (cz.mince.SpawnData) load.invoke(null, tag, level.registryAccess()));
            h.assertTrue(cz.mince.SpawnData.isProtected(level, c.offset(25, 0, 0), 0) && !cz.mince.SpawnData.isProtected(level, c.offset(26, 0, 0), 0), "spatna ochrana stareho spawnu");
            level.setBlockAndUpdate(corner, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            h.assertTrue(cz.mince.SpawnManager.undo(level).equals("mince.spawn.ok.undone"), "stary spawn nejde vratit");
            h.assertTrue(level.getBlockState(corner).is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK), "stary spawn se vratil jinam");
        } catch (java.io.IOException | ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
