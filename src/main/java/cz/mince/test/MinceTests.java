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
import net.minecraft.world.item.Item;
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
        var iron = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, 5), 0, 0, 0);
        h.getLevel().addFreshEntity(iron);
        h.runAfterDelay(25, () -> {
            h.assertTrue(iron.getItem().getCount() == 3, "stroj si vzal " + (5 - iron.getItem().getCount()));
            h.assertBlockProperty(pos, cz.mince.VoidMachineBlock.ACTIVE, true);
        });
        h.runAfterDelay(185, () -> {
            h.assertTrue(iron.isAlive() && iron.getItem().getCount() == 1, "posledni kus mel zbyt, jeden nestaci");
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
        var c = new net.minecraft.core.BlockPos(1000, 40, 1000);
        // zvlněný ostrov, aby se zkoušelo i napojení na krajinu
        for (int x = -66; x <= 66; x++) for (int z = -66; z <= 152; z++) {
            int top = c.getY() + (int) Math.round(3 * Math.sin(x / 11.0) + 4 * Math.sin(z / 17.0));
            for (int y = c.getY() - 14; y <= top; y++) level.setBlock(new net.minecraft.core.BlockPos(c.getX() + x, y, c.getZ() + z), (y == top ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 18);
        }
        var chest = c.offset(5, 0, 5);
        var min = c.offset(-66, -12, -66);
        var max = c.offset(66, 35, 152);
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
        var m = cz.mince.SpawnData.get(level).market();
        h.assertTrue(m != null && level.getBlockState(m.offset(0, 0, 0)).isSolid(), "chybi namesti");
        // po cestě se dá přejít: nikde není schod vyšší než půl bloku
        for (int d = 42, last = 0; d <= 41 + 34; d++) {
            var step = c.relative(net.minecraft.core.Direction.SOUTH, d);
            double top = -99;
            for (int y = -14; y <= 14; y++) {
                var shape = level.getBlockState(step.above(y)).getCollisionShape(level, step.above(y));
                if (!shape.isEmpty() && y < 3) top = Math.max(top, step.getY() + y + shape.max(net.minecraft.core.Direction.Axis.Y));
            }
            int halves = (int) Math.round(top * 2);
            if (d > 42) h.assertTrue(Math.abs(halves - last) <= 1, "schod na ceste " + d + ": " + halves + " po " + last);
            last = halves;
        }
        var sp = level.getSharedSpawnPos();
        h.assertTrue(sp.equals(c.offset(0, 1, 11)) && level.isEmptyBlock(sp) && level.isEmptyBlock(sp.above()) && !level.isEmptyBlock(sp.below()), "spatne misto spawnu");

        // ochrana
        var ground = c.offset(9, 0, 0);
        var stranger = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var br = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, ground, level.getBlockState(ground), stranger);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(br);
        h.assertTrue(br.isCanceled(), "cizi hrac muze bourat");
        var far = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, c.offset(41 + 16, 0, 0), level.getBlockState(ground), stranger);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(far);
        h.assertFalse(far.isCanceled(), "ochrana presahuje spawn");
        for (var q : new net.minecraft.core.BlockPos[]{c.offset(41 + 15, 0, 0), m.offset(25 + 15, 0, 0), c.offset(5 + 15, 0, 58)}) {
            var near = new net.minecraftforge.event.level.BlockEvent.BreakEvent(level, q, level.getBlockState(ground), stranger);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(near);
            h.assertTrue(near.isCanceled(), "okoli neni chranene: " + q.subtract(c));
        }
        level.explode(null, c.getX(), c.getY() + 1, c.getZ() + 9, 8, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        h.assertFalse(level.isEmptyBlock(c.offset(0, 0, 9)), "vybuch znicil spawn");
        h.assertTrue(EntityType.ZOMBIE.spawn(level, c.offset(0, 1, 9), net.minecraft.world.entity.MobSpawnType.NATURAL) == null
                || level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, new net.minecraft.world.phys.AABB(c).inflate(36)).isEmpty(), "zombie na spawnu");

        // entity se po nacteni chunku objevi az za chvili
        level.setChunkForced(c.getX() >> 4, c.getZ() >> 4, true); // spawn i náměstí
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 9; z++) level.setChunkForced((c.getX() >> 4) + x, (c.getZ() >> 4) + z, true);
        h.runAfterDelay(60, () -> {
            var box = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(c.offset(-45, -15, -45), c.offset(45, 35, 132));
            var merchants = level.getEntitiesOfClass(Villager.class, box);
            h.assertTrue(merchants.size() == 13, "obchodniku je " + merchants.size());
            for (Villager v : merchants) {
                h.assertTrue(level.noCollision(v), "postava je zazdena: " + v.getName().getString());
                h.assertTrue(v.hasCustomName() && v.isCustomNameVisible(), "postava bez jmena");
                if (v.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof cz.mince.HatItem) continue;
                h.assertTrue(v.getOffers().size() >= 7, "malo nabidek: " + v.getVillagerData().getProfession() + " " + v.getOffers().size());
                v.getOffers().forEach(o -> check(h, o, "trh"));
                h.assertTrue(level.noCollision(v), "obchodnik je zazdeny: " + v.getVillagerData().getProfession());
            }
            Villager v = merchants.stream().filter(q -> !q.getOffers().isEmpty()).findFirst().get();
            MerchantOffer o = v.getOffers().get(0);
            o.setToOutOfStock();
            v.getPersistentData().putLong("mince_doplneno", level.getGameTime() - 24000);
            ServerPlayer p = h.makeMockServerPlayerInLevel();
            p.moveTo(v.position());
            p.interactOn(v, InteractionHand.MAIN_HAND);
            h.assertTrue(p.containerMenu instanceof MerchantMenu && !v.getOffers().get(0).isOutOfStock(), "zbozi se nedoplnilo");
            p.closeContainer();
            p.getServer().getPlayerList().remove(p);

            // popisky a velké kolo
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, box).size() == 12, "chybi popisky");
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

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.getInventory().clearContent();
        p.addTag("mince_test");
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1, 2.5)));
        return p;
    }

    /** Opravdu zranitelný hráč; ten z herních testů je napevno v kreativu. */
    private static ServerPlayer survivor(GameTestHelper h) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "bojovnik"), false);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1, 2.5)));
        return p;
    }

    private static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    @GameTest(template = "mince:empty", timeoutTicks = 500, batch = "homes")
    public static void homes(GameTestHelper h) {
        ServerPlayer p = player(h);
        var home = p.position();
        h.assertFalse(cz.mince.Homes.go(p), "teleport bez domova");
        h.assertTrue(cz.mince.Homes.set(p) && !cz.mince.Homes.go(p), "teleport bez penez");
        cz.mince.Wallet.give(p, 13 * 81);
        p.moveTo(home.add(0, 0, 40));
        h.assertTrue(cz.mince.Homes.go(p), "teleport nezacal");
        h.runAfterDelay(20, () -> p.moveTo(home.add(0, 0, 45)));
        h.runAfterDelay(110, () -> {
            h.assertTrue(p.position().distanceTo(home) > 30 && cz.mince.Wallet.balance(p) == 13 * 81, "pohyb nezrusil teleport");
            cz.mince.Homes.go(p);
        });
        h.runAfterDelay(220, () -> {
            h.assertTrue(p.position().distanceTo(home) < 0.1, "hrac neni doma");
            h.assertTrue(cz.mince.Wallet.balance(p) == 12 * 81 && cz.mince.Homes.left(p) == 1, "spatne zaplaceno");
            h.assertTrue(cz.mince.Homes.upgrade(p) && cz.mince.Homes.upgrade(p) && !cz.mince.Homes.upgrade(p), "vylepseni");
            h.assertTrue(cz.mince.Wallet.balance(p) == 3 * 81 && cz.mince.HomeData.get(p.getServer()).of(p.getUUID()).radius() == 75, "cena vylepseni nebo pozemek");
            p.moveTo(home.add(0, 0, 40));
            cz.mince.Homes.go(p);
        });
        h.runAfterDelay(270, () -> {
            h.assertTrue(p.position().distanceTo(home) < 0.1 && cz.mince.Homes.left(p) == 0, "druhy teleport");
            h.assertFalse(cz.mince.Homes.go(p), "treti teleport za den");
            p.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), "zrusit domov");
            h.assertTrue(cz.mince.HomeData.get(p.getServer()).of(p.getUUID()) == null && !cz.mince.Homes.remove(p), "domov nezrusen");
            h.assertTrue(cz.mince.Homes.level(p) == 3, "zruseni vzalo vylepseni");
            leave(p);
            h.succeed();
        });
    }

    private static boolean canBreak(ServerPlayer p, net.minecraft.core.BlockPos pos) {
        var e = new net.minecraftforge.event.level.BlockEvent.BreakEvent(p.level(), pos, p.level().getBlockState(pos), p);
        return !net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(e);
    }

    private static boolean canUse(ServerPlayer p, net.minecraft.core.BlockPos pos) {
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        boolean open = p.containerMenu != p.inventoryMenu;
        p.closeContainer();
        return open;
    }

    @GameTest(template = "mince:empty", timeoutTicks = 200, batch = "homes2")
    public static void homeBelongsToOwner(GameTestHelper h) {
        ServerPlayer p = player(h), other = player(h);
        var data = cz.mince.HomeData.get(p.getServer());
        other.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var chest = new net.minecraft.core.BlockPos(2, 1, 3);
        h.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST);
        var at = h.absolutePos(chest);
        h.assertTrue(canBreak(other, at) && canUse(other, at), "chranene i bez domova");
        // menší pozemek z verze 1.6.0 se po připojení zvětší
        h.assertTrue(cz.mince.Homes.set(p), "domov");
        try {
            var put = cz.mince.HomeData.class.getDeclaredMethod("put", java.util.UUID.class, cz.mince.HomeData.Claim.class);
            put.setAccessible(true);
            var old = data.of(p.getUUID());
            put.invoke(data, p.getUUID(), new cz.mince.HomeData.Claim(old.owner(), old.dim(), old.center(), 16));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        cz.mince.Homes.onLogin(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(data.of(p.getUUID()).radius() == 50, "stary pozemek se nezvetsil");
        h.assertTrue(canBreak(p, at) && canUse(p, at), "majitel nemuze doma nic");
        h.assertFalse(canBreak(other, at) || canUse(other, at), "cizi hrac muze doma vsechno");
        int r = 50;
        h.assertTrue(!canBreak(other, p.blockPosition().offset(r, 5, -r)) && canBreak(other, p.blockPosition().offset(r + 1, 0, 0)), "spatna hranice pozemku");
        h.assertFalse(cz.mince.Homes.set(other), "domov v cizim domove");
        // zvíře chráněné je, monstrum ne
        var cow = h.spawn(EntityType.COW, new net.minecraft.core.BlockPos(1, 1, 1));
        var zombie = h.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(3, 1, 1));
        h.assertTrue(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.AttackEntityEvent(other, cow)), "cizi hrac zabije kravu");
        h.assertFalse(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.player.AttackEntityEvent(other, zombie)), "nejde se branit");
        cow.discard();
        zombie.discard();
        h.getLevel().explode(null, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        h.assertBlockPresent(net.minecraft.world.level.block.Blocks.CHEST, chest);
        // kamarád
        data.friends(p.getUUID());
        h.assertFalse(cz.mince.Homes.friend(p, "NikdoTakovy", true), "neznamy kamarad");
        String name = other.getGameProfile().getName();
        if (!name.equals(p.getGameProfile().getName())) throw new IllegalStateException("zkusebni hraci maji ruzna jmena, uprav test");
        try {
            var add = cz.mince.HomeData.class.getDeclaredMethod("befriend", java.util.UUID.class, java.util.UUID.class, String.class);
            add.setAccessible(true);
            add.invoke(data, p.getUUID(), other.getUUID(), "Kamos");
            var load = cz.mince.HomeData.class.getDeclaredMethod("load", net.minecraft.nbt.CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
            load.setAccessible(true);
            var again = (cz.mince.HomeData) load.invoke(null, data.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
            h.assertTrue(p.getUUID().equals(again.ownerAt(h.getLevel(), at, 0)) && again.allows(p.getUUID(), other.getUUID()), "pozemek neprezil ulozeni");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        h.assertTrue(canBreak(other, at) && canUse(other, at), "kamarad nemuze pomahat");
        p.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), "kamarad odebrat Kamos");
        h.assertFalse(canBreak(other, at), "odebrany kamarad porad muze");
        cz.mince.Homes.remove(p);
        h.assertTrue(canBreak(other, at), "chranene i po zruseni");
        leave(p);
        leave(other);
        h.succeed();
    }

    /** Každý útok bosse hráče opravdu zasáhne a skončí. */
    @GameTest(template = "mince:empty", timeoutTicks = 900, batch = "boss")
    public static void bossMovesHurt(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        var tests = new Object[][]{{0, cz.mince.boss.Raider.Move.SWING, 2.0}, {0, cz.mince.boss.Raider.Move.DASH, 6.0}, {1, cz.mince.boss.Raider.Move.WHIRL, 2.5},
                {1, cz.mince.boss.Raider.Move.FANGS, 6.0}, {2, cz.mince.boss.Raider.Move.SLAM, 4.0}, {2, cz.mince.boss.Raider.Move.THROW, 8.0}, {0, cz.mince.boss.Raider.Move.SUMMON, 9.0}};
        var level = h.getLevel();
        for (int i = 0; i < 65; i++) p.tick();
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, -1, -40)));
        var middle = p.chunkPosition();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(middle.x + x, middle.z + z, true);
        for (int i = 0; i < tests.length; i++) {
            Object[] t = tests[i];
            var boss = new cz.mince.boss.Raider[1];
            h.runAfterDelay(70 + i * 100, () -> {
                p.setHealth(20);
                p.getFoodData().setFoodLevel(10);
                // Venku na trávě, kolem zkušebního místa stojí neviditelná zeď
                p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, -1, -40)));
                p.setDeltaMovement(0, 0, 0);
                p.setOnGround(true);
                var r = boss[0] = cz.mince.boss.Bosses.RAIDER.get().create(level);
                r.setKind(cz.mince.boss.Raider.Kind.values()[(int) t[0]]);
                r.moveTo(p.getX() + (double) t[2], p.getY(), p.getZ(), 90, 0);
                r.setTarget(p);
                level.addFreshEntity(r);
                r.perform((cz.mince.boss.Raider.Move) t[1]);
            });
            h.runAfterDelay(70 + i * 100 + ((cz.mince.boss.Raider.Move) t[1]).length + 3, () -> {
                int around = level.getEntitiesOfClass(cz.mince.boss.Raider.class, boss[0].getBoundingBox().inflate(15)).size();
                if (t[1] == cz.mince.boss.Raider.Move.SUMMON) h.assertTrue(around >= 3, "nikoho neprivolal");
                else h.assertTrue(p.getHealth() < 20, t[1] + " nezasahl");
                boss[0].kill();
                level.getEntitiesOfClass(cz.mince.boss.Raider.class, boss[0].getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::kill);
            });
        }
        h.runAfterDelay(70 + tests.length * 100, () -> {
            leave(p);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(middle.x + x, middle.z + z, false);
            h.killAllEntities();
            h.succeed();
        });
    }

    /** Celá výprava: stavba, zamčená truhla, ochrana, vítězství, odměna a návrat krajiny do posledního bloku. */
    @GameTest(template = "mince:empty", timeoutTicks = 200, batch = "expedition")
    public static void expeditionLeavesNoTrace(GameTestHelper h) {
        var level = h.getLevel();
        var data = cz.mince.ExpeditionData.get(level);
        ServerPlayer p = survivor(h);
        for (int kind = 0; kind < 3; kind++) {
            var c = h.absolutePos(new net.minecraft.core.BlockPos(300 + kind * 100, 0, 0));
            c = c.atY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, c.getX(), c.getZ()) - 1);
            // Kopec, strom na okraji a květiny, ať je co vracet
            for (int x = -25; x <= 0; x++) for (int z = 5; z < 24; z++) for (int y = 1; y <= 4 - Math.abs(z - 14) / 3; y++) level.setBlockAndUpdate(c.offset(x, y, z), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
            for (int y = 1; y <= 6; y++) level.setBlockAndUpdate(c.offset(18, y, -8), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
            level.setBlockAndUpdate(c.offset(3, 1, -6), net.minecraft.world.level.block.Blocks.POPPY.defaultBlockState());
            var min = c.offset(-34, -4, -34);
            var max = c.offset(34, 30, 34);
            var before = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
            for (var b : net.minecraft.core.BlockPos.betweenClosed(min, max)) before.add(level.getBlockState(b));

            long time = System.currentTimeMillis();
            h.assertTrue(cz.mince.Expeditions.open(level, c, kind), "misto se nepostavilo");
            System.out.println("MINCE-TEST vyprava " + kind + " za " + (System.currentTimeMillis() - time) + " ms");
            h.assertFalse(cz.mince.Expeditions.open(level, c, kind), "dve vypravy najednou");
            var chest = c.offset(0, 2, -13);
            h.assertTrue(level.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity, "chybi truhla");
            for (int z = 0; z <= 19; z++) for (int y = 1; y <= 2; y++) {
                if (z != 5) h.assertTrue(level.getBlockState(c.offset(0, y, z)).getCollisionShape(level, c.offset(0, y, z)).isEmpty(), "kind " + kind + ": zatarasena cesta v " + y + "," + z);
            }
            p.moveTo(chest.getX() + 0.5, chest.getY(), chest.getZ() + 2.5);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(chest), net.minecraft.core.Direction.SOUTH, chest, false);
            p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(p.containerMenu == p.inventoryMenu, "truhla jde otevrit pred vyhrou");
            h.assertFalse(p.gameMode.destroyBlock(chest.below()), "misto jde rozebrat");

            var boss = cz.mince.Expeditions.spawnBoss(level, data);
            h.assertTrue(boss != null && level.noCollision(boss), "boss stoji ve zdi, druh " + kind);
            p.getInventory().clearContent();
            for (int i = 0; i < 400 && boss.isAlive(); i++) {
                boss.invulnerableTime = 0;
                boss.hurt(level.damageSources().playerAttack(p), 20);
            }
            h.assertTrue(!boss.isAlive() && data.defeated(), "vyhra se nezapocitala");
            h.assertTrue(p.getInventory().countItem(MinceMod.GOLD_COIN.get()) == 2, "bez odmeny");
            p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, "truhla zustala zamcena");
            h.assertTrue(p.containerMenu.slots.subList(0, 27).stream().anyMatch(s -> s.getItem().is(MinceMod.GOLD_COIN.get())), "prazdna truhla");
            p.closeContainer();

            h.assertTrue(cz.mince.Expeditions.finish(level) && data.center() == null, "misto se neuklidilo");
            int i = 0, wrong = 0;
            for (var b : net.minecraft.core.BlockPos.betweenClosed(min, max)) if (level.getBlockState(b) != before.get(i++)) wrong++;
            h.assertTrue(wrong == 0, "po vyprave " + kind + " zustalo jinak " + wrong + " bloku");
        }
        // Smůla má strop: zbraň přijde nejpozději napotřetí
        var store = p.getPersistentData();
        p.getInventory().clearContent();
        for (int i = 0; i < 3; i++) {
            store.getCompound("PlayerPersisted").getCompound("mince_data").putInt("vyprava1", 1);
            cz.mince.Expeditions.reward(p);
        }
        h.assertTrue(p.getInventory().countItem(cz.mince.boss.Bosses.BLADE.get()) >= 1, "ani napotreti zadna zbran");
        var v = new net.minecraft.world.phys.Vec3(0, 0, 10);
        h.assertTrue(cz.mince.Expeditions.arrow(v, 0).equals("⬆") && cz.mince.Expeditions.arrow(v, 90).equals("⬅") && cz.mince.Expeditions.arrow(v, 180).equals("⬇"), "sipka ukazuje spatne");
        leave(p);
        h.succeed();
    }

    /** Obyvatel dojde, kam má, nic mu neublíží, mluví a neukládá se se světem. */
    @GameTest(template = "mince:empty", timeoutTicks = 200)
    public static void townsfolkWalk(GameTestHelper h) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(x, 0, z, net.minecraft.world.level.block.Blocks.STONE_BRICKS);
        var type = cz.mince.town.TownLife.TOWNSPERSON.get();
        var who = h.spawn(type, new net.minecraft.core.BlockPos(0, 1, 0));
        who.setLook(2);
        h.assertFalse(type.canSerialize(), "obyvatele by zustali ve svete");
        h.assertFalse(who.hurt(h.getLevel().damageSources().generic(), 5), "jde mu ublizit");
        h.assertTrue(who.hasCustomName() && who.getWalkTargetValue(who.blockPosition()) > 5, "nepozna dlazbu");
        who.goalSelector.removeAllGoals(g -> true);
        var to = h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 4.5));
        // Cestu si umí najít, až když stojí na zemi
        h.runAfterDelay(10, () -> h.assertTrue(who.getNavigation().moveTo(to.x, to.y, to.z, 1), "nenasel cestu"));
        h.succeedWhen(() -> {
            h.assertTrue(who.position().distanceTo(to) < 1, "nedosel");
            who.discard();
        });
    }

    /** Každý úkol se splní skutečnou činností ve hře, v přežití i v kreativním režimu. */
    @GameTest(template = "mince:empty", timeoutTicks = 200, batch = "quests")
    public static void everyQuestCountsRealActions(GameTestHelper h) throws Exception {
        for (var mode : java.util.List.of(net.minecraft.world.level.GameType.SURVIVAL, net.minecraft.world.level.GameType.CREATIVE)) {
            var missing = new java.util.HashSet<>(java.util.List.of(cz.mince.Quests.Task.values()));
            for (int tries = 0; !missing.isEmpty(); tries++) {
                h.assertTrue(tries < 60, "nevylosovane ukoly " + missing);
                ServerPlayer p = player(h);
                p.removeTag("mince_test");
                p.setGameMode(mode);
                for (var task : cz.mince.Quests.today(p)) {
                    if (!missing.remove(task)) continue;
                    act(h, p, task);
                    h.assertTrue(cz.mince.Quests.done(p, task) == 1, mode + ": nezapocital se ukol " + task + ", je " + cz.mince.Quests.done(p, task));
                }
                leave(p);
            }
        }
        h.killAllEntities();
        h.succeed();
    }

    private static void act(GameTestHelper h, ServerPlayer p, cz.mince.Quests.Task task) throws Exception {
        var level = h.getLevel();
        var pos = new net.minecraft.core.BlockPos(2, 2, 3);
        var at = h.absolutePos(pos);
        switch (task) {
            case ORE, LOGS -> {
                boolean ore = task == cz.mince.Quests.Task.ORE;
                h.setBlock(pos, ore ? net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE : net.minecraft.world.level.block.Blocks.BIRCH_LOG);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ore ? Items.IRON_PICKAXE : Items.IRON_AXE));
                h.assertTrue(p.gameMode.destroyBlock(at), "nejde vytezit");
            }
            case CROPS -> {
                h.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.FARMLAND);
                h.setBlock(pos, net.minecraft.world.level.block.Blocks.BEETROOTS.defaultBlockState().setValue(net.minecraft.world.level.block.BeetrootBlock.AGE, 3));
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                h.assertTrue(p.gameMode.destroyBlock(at), "nejde sklidit");
            }
            case KILL -> h.spawn(EntityType.ZOMBIE, pos).hurt(level.damageSources().playerAttack(p), 1000);
            case BREED -> {
                var a = h.spawn(EntityType.COW, pos);
                var b = h.spawn(EntityType.COW, pos);
                a.setInLove(p);
                b.setInLove(p);
                a.spawnChildFromBreeding(level, b);
            }
            case TRADE -> {
                Villager v = villager(h);
                var o = new MerchantOffer(new net.minecraft.world.item.trading.ItemCost(MinceMod.SILVER_COIN.get()), new ItemStack(Items.BREAD), 5, 1, 0);
                v.setOffers(new net.minecraft.world.item.trading.MerchantOffers());
                v.getOffers().add(o);
                p.getInventory().clearContent();
                p.getInventory().add(new ItemStack(MinceMod.SILVER_COIN.get(), 1));
                v.setTradingPlayer(p);
                p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, who) -> new MerchantMenu(id, inv, v), v.getDisplayName()));
                ((MerchantMenu) p.containerMenu).tryMoveItems(0);
                p.containerMenu.clicked(2, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, p);
                p.closeContainer();
                v.discard();
            }
            case FISH -> {
                var rod = new ItemStack(Items.FISHING_ROD);
                p.setItemInHand(InteractionHand.MAIN_HAND, rod);
                var hook = new net.minecraft.world.entity.projectile.FishingHook(p, level, 0, 0);
                level.addFreshEntity(hook);
                var nibble = net.minecraft.world.entity.projectile.FishingHook.class.getDeclaredField("nibble");
                nibble.setAccessible(true);
                nibble.setInt(hook, 20);
                hook.retrieve(rod);
            }
        }
    }

    /** Každá hláška má text i zvuk a mluví ten, kdo má. */
    @GameTest(template = "mince:empty")
    public static void villagersTalk(GameTestHelper h) throws Exception {
        try (var in = MinceMod.class.getResourceAsStream("/assets/mince/sounds.json"); var lang = MinceMod.class.getResourceAsStream("/assets/mince/lang/en_us.json")) {
            var sounds = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
            var texts = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(lang)).getAsJsonObject();
            int n = 0;
            for (var list : cz.mince.Voices.LINES.values()) for (var line : list) {
                String id = line.getId().getPath();
                h.assertTrue(sounds.has(id) && texts.has(sounds.getAsJsonObject(id).get("subtitle").getAsString()) && MinceMod.class.getResource("/assets/mince/sounds/" + id.replace('.', '/') + ".ogg") != null, "chybi hlaska " + id);
                n++;
            }
            h.assertTrue(n == sounds.size() && n == 148, "hlasek je " + n);
        }
        Villager v = villager(h);
        h.assertTrue(cz.mince.Voices.speak(v) && !cz.mince.Voices.speak(v), "vesnican nemluvi nebo skace sam sobe do reci");
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void raritiesCostGold(GameTestHelper h) {
        var random = h.getLevel().random;
        Villager v = villager(h);
        int seen = 0;
        for (var levels : VillagerTrades.TRADES.values()) for (var pool : levels.values()) for (var l : pool) for (int i = 0; i < 10; i++) {
            MerchantOffer o = l.getOffer(v, random);
            if (o == null || !cz.mince.CoinTrades.rare(o.getResult())) continue;
            seen++;
            h.assertTrue(o.getBaseCostA().is(MinceMod.GOLD_COIN.get()) && o.getMaxUses() <= 2, "vzacnost za drobne: " + o.getResult() + " za " + o.getBaseCostA());
            MerchantOffer again = cz.mince.CoinTrades.convert(o);
            h.assertTrue(again.getBaseCostA().getCount() == o.getBaseCostA().getCount(), "cena roste pri kazdem otevreni");
            if (i == 0) System.out.println("MINCE-TEST cena " + o.getResult() + " = " + o.getBaseCostA());
        }
        h.assertTrue(seen > 100, "vzacnosti je malo: " + seen);
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void questsAndTreasure(GameTestHelper h) {
        ServerPlayer p = player(h);
        var tasks = cz.mince.Quests.today(p);
        h.assertTrue(new java.util.HashSet<>(tasks).size() == 3 && tasks.equals(cz.mince.Quests.today(p)), "ukoly");
        cz.mince.Quests.progress(p, tasks.get(0), 1000);
        cz.mince.Quests.progress(p, tasks.get(0), 1000);
        h.assertTrue(cz.mince.Wallet.balance(p) == 18, "odmena za lehky ukol: " + cz.mince.Wallet.balance(p));
        int goal = cz.mince.Quests.goal(tasks.get(2), 2);
        cz.mince.Quests.progress(p, tasks.get(2), goal - 1);
        h.assertTrue(cz.mince.Quests.waitingMaps(p) == 0, "mapa moc brzo");
        cz.mince.Quests.progress(p, tasks.get(2), 1);
        cz.mince.Quests.progress(p, tasks.get(2), 1);
        h.assertTrue(cz.mince.Quests.waitingMaps(p) == 1, "mapa neceka");
        cz.mince.Quests.claim(p);
        h.assertTrue(cz.mince.Quests.waitingMaps(p) == 0 && p.getInventory().countItem(Items.FILLED_MAP) == 1, "mapa nevydana");
        var deco = p.getInventory().items.stream().filter(s -> s.is(Items.FILLED_MAP)).findFirst().get()
                .get(net.minecraft.core.component.DataComponents.MAP_DECORATIONS).decorations().get("+");
        var level = h.getLevel();
        var column = net.minecraft.core.BlockPos.containing(deco.x(), level.getMinBuildHeight(), deco.z());
        int found = 0;
        for (int y = 0; y < 20; y++) if (level.getBlockEntity(column.above(y)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) {
            c.unpackLootTable(p);
            for (int i = 0; i < 27; i++) if (!c.getItem(i).isEmpty()) found++;
        }
        h.assertTrue(found >= 6, "v pokladu je stohu: " + found);
        leave(p);
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void starterKitOnce(GameTestHelper h) {
        ServerPlayer p = player(h);
        cz.mince.StarterKit.open(p);
        int special = 0;
        for (Item item : java.util.List.of(Items.DIAMOND_SWORD, Items.FLINT_AND_STEEL, Items.SADDLE, Items.BOW, Items.SPYGLASS)) special += p.getInventory().countItem(item);
        h.assertTrue(special == 1 && p.getInventory().countItem(Items.BREAD) == 16, "specialnich veci je " + special);
        h.assertTrue(p.getInventory().countItem(Items.ARROW) == 5 * p.getInventory().countItem(Items.BOW), "sipy");
        cz.mince.StarterKit.open(p);
        h.assertTrue(p.getInventory().countItem(Items.BREAD) == 16, "vybava podruhe");
        h.assertFalse(cz.mince.StarterKit.give(p, 0), "vybava podruhe");
        leave(p);
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void postOffice(GameTestHelper h) {
        ServerPlayer p = player(h);
        var friend = java.util.UUID.randomUUID();
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        h.assertFalse(cz.mince.PostOffice.send(p, friend, "X", java.util.List.of(sword)), "posta zdarma");
        cz.mince.Wallet.give(p, 9);
        h.assertTrue(cz.mince.PostOffice.send(p, p.getUUID(), "X", java.util.List.of(sword, new ItemStack(Items.BREAD, 5))), "neposlano");
        var post = cz.mince.PostOffice.get(p.getServer());
        h.assertTrue(post.count(p.getUUID()) == 1 && cz.mince.Wallet.balance(p) == 6, "balik nebo postovne");
        // uložit a načíst
        try {
            var load = cz.mince.PostOffice.class.getDeclaredMethod("load", net.minecraft.nbt.CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
            load.setAccessible(true);
            var again = (cz.mince.PostOffice) load.invoke(null, post.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
            h.assertTrue(again.count(p.getUUID()) == 1, "balik neprezil ulozeni");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        cz.mince.PostOffice.collect(p);
        for (int i = 0; i < 2; i++) p.containerMenu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, p);
        h.assertTrue(p.getInventory().countItem(Items.DIAMOND_SWORD) == 1 && p.getInventory().countItem(Items.BREAD) == 5 && post.count(p.getUUID()) == 0, "balik nevyzvednut spravne");
        leave(p);
        h.succeed();
    }

    @GameTest(template = "mince:empty", timeoutTicks = 900)
    public static void petsSleepAndEat(GameTestHelper h) {
        h.getLevel().setDayTime(18000);
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(x, 0, z, net.minecraft.world.level.block.Blocks.STONE);
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) for (int y = 1; y < 3; y++) {
            if (x == 0 || z == 0 || x == 4 || z == 4) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.GLASS);
        }
        var bed = new net.minecraft.core.BlockPos(1, 1, 1);
        var bowl = new net.minecraft.core.BlockPos(3, 1, 3);
        h.setBlock(bed, cz.mince.furniture.Furniture.get("red_pet_bed"));
        h.setBlock(bowl, cz.mince.furniture.Furniture.get("food_bowl").defaultBlockState().setValue(cz.mince.pets.FoodBowlBlock.FOOD, 4));
        var wolf = h.spawn(EntityType.WOLF, new net.minecraft.core.BlockPos(3, 1, 1));
        wolf.setTame(true, true);
        wolf.setHealth(20);
        ServerPlayer owner = player(h); // bez majitele ve hře pes jen sedí
        wolf.setOwnerUUID(owner.getUUID());
        h.succeedWhen(() -> {
            h.assertTrue(h.getBlockState(bowl).getValue(cz.mince.pets.FoodBowlBlock.FOOD) < 4, "pes nejedl");
            h.assertTrue(wolf.isInSittingPose() && wolf.blockPosition().equals(h.absolutePos(bed)), "pes nespi v pelisku");
            leave(owner);
        });
    }

    @GameTest(template = "mince:empty", timeoutTicks = 100)
    public static void displayKeepsItems(GameTestHelper h) {
        var pos = new net.minecraft.core.BlockPos(2, 1, 2);
        ServerPlayer p = player(h);
        for (String name : java.util.List.of("pedestal", "jar")) {
            h.setBlock(pos, cz.mince.furniture.Furniture.get(name));
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE, 10));
            h.useBlock(pos, p);
            var be = (cz.mince.furniture.DisplayBlockEntity) h.getBlockEntity(pos);
            h.assertTrue(be.item().getCount() == (name.equals("jar") ? 10 : 1), name + " ma " + be.item());
            h.destroyBlock(pos);
            h.assertItemEntityPresent(Items.COOKIE, pos, 2);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
        leave(p);
        h.succeed();
    }
}
