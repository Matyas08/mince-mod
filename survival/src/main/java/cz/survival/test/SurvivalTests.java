package cz.survival.test;

import cz.survival.Content;
import cz.survival.Survival;
import cz.survival.animal.Animals;
import cz.survival.animal.Critter;
import cz.survival.animal.Kind;
import cz.survival.camp.CampingPackItem;
import cz.survival.camp.FirePitBlock;
import cz.survival.camp.SleepingBagBlock;
import cz.survival.camp.TentBlock;
import cz.survival.camp.ZiplinePostBlock;
import cz.survival.plant.FruitBushBlock;
import cz.survival.wood.StumpBlock;
import cz.survival.world.Trees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** Zkoušky na opravdovém serveru: ./gradlew runGameTestServer. Do hotového modu se nebalí. */
@GameTestHolder(Survival.ID)
public final class SurvivalTests {
    private static final String T = "survival:empty";

    /** Místo venku na trávě, daleko od ostatních zkoušek. */
    private static BlockPos field(GameTestHelper h, int x, int z, int chunks) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(x, 0, z));
        for (int a = -chunks; a <= chunks; a++) for (int b = -chunks; b <= chunks; b++) level.setChunkForced((p.getX() >> 4) + a, (p.getZ() >> 4) + b, true);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p);
    }

    private static ServerPlayer survivor(GameTestHelper h, BlockPos at) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "zalesak"), false);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        h.getLevel().getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.moveTo(Vec3.atBottomCenterOf(at));
        return p;
    }

    private static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    private static InteractionResult use(ServerPlayer p, ItemStack stack, BlockPos on, Direction side) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on), side, on, false));
    }

    private static int count(ServerLevel level, BlockPos at, double r, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(r)).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Každý blok má kořist, každý předmět český název a každý recept existující výsledek. */
    @GameTest(template = T)
    public static void everythingIsComplete(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        var names = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(SurvivalTests.class.getResourceAsStream("/assets/survival/lang/cs_cz.json"), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        var tables = h.getLevel().getServer().reloadableRegistries();
        for (var e : ForgeRegistries.BLOCKS.getEntries()) if (e.getKey().location().getNamespace().equals(Survival.ID)) {
            if (e.getValue().getLootTable() != net.minecraft.world.level.storage.loot.BuiltInLootTables.EMPTY && tables.getLootTable(e.getValue().getLootTable()) == LootTable.EMPTY) bad.add("korist " + e.getKey().location());
        }
        for (var e : ForgeRegistries.ITEMS.getEntries()) if (e.getKey().location().getNamespace().equals(Survival.ID) && !names.has(e.getValue().getDescriptionId())) bad.add("nazev " + e.getKey().location());
        for (Kind k : Kind.values()) {
            if (tables.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Survival.id("entities/" + k.id()))) == LootTable.EMPTY && k != Kind.HEDGEHOG && k != Kind.SALAMANDER && k != Kind.DRAGONFLY) bad.add("korist zvirete " + k);
            if (!names.has(Animals.type(k.id()).getDescriptionId())) bad.add("nazev zvirete " + k);
            if (java.util.stream.StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(Content.itemTag(k.food)).spliterator(), false).count() == 0) bad.add("krmeni " + k);
        }
        for (String c : new String[]{"cabin", "cellar", "camp", "crystal", "zipline"}) if (tables.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Survival.id("chests/" + c))) == LootTable.EMPTY) bad.add("truhla " + c);
        int recipes = 0;
        for (var r : h.getLevel().getRecipeManager().getRecipes()) if (r.id().getNamespace().equals(Survival.ID)) {
            recipes++;
            if (r.value().getResultItem(h.getLevel().registryAccess()).isEmpty()) bad.add("recept " + r.id());
            for (Ingredient i : r.value().getIngredients()) if (!i.isEmpty() && (i.getItems().length == 0 || i.getItems()[0].is(Items.BARRIER))) bad.add("surovina " + r.id());
        }
        System.out.println("SURVIVAL-TEST receptu " + recipes + ", chyby " + bad);
        h.assertTrue(bad.isEmpty() && recipes > 100, "chyby: " + bad);
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 200, batch = "camp")
    public static void camping(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = field(h, 0, -60, 1);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> camping(h, level, g));
    }

    private static void camping(GameTestHelper h, ServerLevel level, BlockPos g) {
        ServerPlayer p = survivor(h, g);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.CAMPING_PACK.get()));
        p.gameMode.useItem(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND);
        for (ItemStack s : CampingPackItem.contents()) h.assertTrue(p.getInventory().countItem(s.getItem()) == s.getCount(), "v balicku chybi " + s);
        h.assertTrue(p.getInventory().countItem(Content.CAMPING_PACK.get()) == 0, "balicek nezmizel");
        p.getInventory().clearContent();
        // Stan: hráč kouká na jih, vchod má k sobě
        p.setYRot(0);
        h.assertTrue(use(p, new ItemStack(Content.TENT_ITEM.get()), g.offset(0, -1, 2), Direction.UP).consumesAction(), "stan nejde postavit");
        BlockPos center = g.offset(0, 0, 3);
        int parts = 0;
        for (BlockPos b : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 2, 2))) if (level.getBlockState(b).is(Content.TENT.get())) parts++;
        h.assertTrue(parts == 16, "casti stanu: " + parts);
        h.assertTrue(p.getMainHandItem().isEmpty(), "stan se nespotreboval");
        h.assertTrue(use(p, new ItemStack(Content.SLEEPING_BAG_ITEM.get()), center.above(), Direction.UP).consumesAction(), "pytel nejde do stanu");
        h.assertTrue(level.getBlockState(center).getBlock() instanceof SleepingBagBlock && level.getBlockState(center).getValue(BedBlock.PART) == BedPart.HEAD, "pytel neni ve stanu");
        // Spánek nezmění domov
        BlockPos home = g.offset(30, 0, 0);
        p.setRespawnPosition(level.dimension(), home, 0, true, false);
        level.setDayTime(18000);
        level.updateSkyBrightness();
        h.runAfterDelay(5, () -> {
            p.moveTo(Vec3.atBottomCenterOf(center.north()));
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var result = p.startSleepInBed(center);
            h.assertTrue(p.isSleeping(), "nejde spat: " + result);
            h.assertTrue(home.equals(p.getRespawnPosition()), "pytel zmenil domov na " + p.getRespawnPosition());
            p.stopSleepInBed(true, true);
            level.setDayTime(1000);
            // Rozebrání vrátí právě jeden stan
            p.gameMode.destroyBlock(center.above());
            h.runAfterDelay(3, () -> {
                int left = 0;
                for (BlockPos b : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 2, 2))) if (level.getBlockState(b).is(Content.TENT.get())) left++;
                int got = count(level, center, 5, Content.TENT_ITEM.get()) + p.getInventory().countItem(Content.TENT_ITEM.get());
                h.assertTrue(left == 0 && got == 1, "zbylo casti " + left + ", stanu " + got);
                leave(p);
                h.succeed();
            });
        });
    }

    @GameTest(template = T, timeoutTicks = 700, batch = "fire")
    public static void firePit(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = field(h, 0, -110, 1);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> firePit(h, level, g));
    }

    private static void firePit(GameTestHelper h, ServerLevel level, BlockPos g) {
        ServerPlayer p = survivor(h, g.north(2));
        level.setBlockAndUpdate(g, Content.FIRE_PIT.get().defaultBlockState());
        use(p, new ItemStack(Content.thing("venison")), g, Direction.UP);
        h.assertTrue(p.getMainHandItem().getCount() == 1, "peklo by se bez ohne");
        use(p, new ItemStack(Items.COAL, 5), g, Direction.UP);
        h.assertTrue(level.getBlockState(g).getValue(FirePitBlock.LIT) && p.getMainHandItem().getCount() == 4, "nehori");
        for (int i = 0; i < 5; i++) use(p, p.getMainHandItem(), g, Direction.UP);
        h.assertTrue(level.getBlockState(g).getValue(FirePitBlock.FUEL) == 4 && p.getMainHandItem().getCount() == 1, "uhli " + p.getMainHandItem());
        use(p, new ItemStack(Content.thing("venison")), g, Direction.UP);
        h.assertTrue(p.getMainHandItem().isEmpty(), "maso nejde polozit");
        h.succeedWhen(() -> {
            h.assertTrue(count(level, g, 3, Content.thing("cooked_venison")) + p.getInventory().countItem(Content.thing("cooked_venison")) == 1, "jeste neni upeceno");
            if (p.getServer().getPlayerList().getPlayers().contains(p)) leave(p);
        });
    }

    @GameTest(template = T, timeoutTicks = 400, batch = "rope")
    public static void zipline(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = field(h, 0, -170, 3).above(20);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> zipline(h, level, g));
    }

    private static void zipline(GameTestHelper h, ServerLevel level, BlockPos g) {
        BlockPos far = g.offset(30, -6, 0);
        ServerPlayer p = survivor(h, g.north());
        for (BlockPos b : new BlockPos[]{g, far}) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setBlockAndUpdate(b.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(b, Content.ZIPLINE_POST.get().defaultBlockState());
            level.setBlockAndUpdate(b.above(), Content.ZIPLINE_POST.get().defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
        }
        use(p, new ItemStack(Content.PULLEY.get()), g, Direction.NORTH);
        h.assertFalse(p.isPassenger(), "jede bez lana");
        use(p, new ItemStack(Content.ROPE.get()), g, Direction.NORTH);
        p.moveTo(Vec3.atBottomCenterOf(far.north()));
        use(p, p.getMainHandItem(), far.above(), Direction.NORTH);
        h.assertTrue(level.getBlockEntity(g.above()) instanceof ZiplinePostBlock.Post q && far.above().equals(q.other) && p.getMainHandItem().isEmpty(), "lano neni napnute");
        p.moveTo(Vec3.atBottomCenterOf(g.north()));
        use(p, new ItemStack(Content.PULLEY.get()), g, Direction.NORTH);
        h.assertTrue(p.isPassenger(), "nejede");
        h.assertTrue(p.getMainHandItem().getCount() == 1, "kladka se spotrebovala");
        h.runAfterDelay(20, () -> h.assertTrue(p.getX() > g.getX() + 2 && p.getX() < far.getX(), "poloha " + p.position()));
        h.succeedWhen(() -> {
            h.assertFalse(p.isPassenger(), "jeste jede");
            h.assertTrue(p.position().distanceTo(Vec3.atBottomCenterOf(far)) < 2.6 && p.getHealth() == 20, "vysadil na " + p.position() + " misto u " + far);
            level.destroyBlock(g.above(), false);
            h.assertTrue(level.getBlockEntity(far.above()) instanceof ZiplinePostBlock.Post q && q.other == null, "lano visi ve vzduchu");
            if (p.getServer().getPlayerList().getPlayers().contains(p)) leave(p);
        });
    }

    @GameTest(template = T, timeoutTicks = 300, batch = "wood")
    public static void treesAndTools(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = field(h, 0, -240, 3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> treesAndTools(h, level, g));
    }

    private static void treesAndTools(GameTestHelper h, ServerLevel level, BlockPos g) {
        ServerPlayer p = survivor(h, g.offset(0, 0, -3));
        String[] kinds = {"willow", "beech", "maple", "pine", "oak", "spruce", "birch"};
        for (int i = 0; i < kinds.length; i++) for (int size = 0; size < 4; size++) {
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, g.offset(0, 0, 0));
            for (BlockPos b : BlockPos.betweenClosed(g.offset(-14, 0, -14), g.offset(14, 45, 14))) if (!level.getBlockState(b).isAir()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(g.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            h.assertTrue(Trees.grow(level, RandomSource.create(i * 10L + size), g, kinds[i], size), "neroste " + kinds[i] + size);
            int logs = 0, leaves = 0, loose = 0;
            for (BlockPos b : BlockPos.betweenClosed(g.offset(-14, 0, -14), g.offset(14, 45, 14))) {
                BlockState s = level.getBlockState(b);
                if (s.is(net.minecraft.tags.BlockTags.LOGS)) logs++;
                if (s.getBlock() instanceof LeavesBlock) {
                    leaves++;
                    if (s.getValue(LeavesBlock.DISTANCE) == 7) loose++;
                }
            }
            h.assertTrue(logs > 4 && leaves > 15 && loose == 0, kinds[i] + size + ": kmenu " + logs + ", listi " + leaves + ", odpadlo by " + loose);
        }
        // Safírová sekera porazí celý strom a zůstane pařez
        for (BlockPos b : BlockPos.betweenClosed(g.offset(-14, 0, -14), g.offset(14, 45, 14))) if (!level.getBlockState(b).isAir()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
        Trees.grow(level, RandomSource.create(5), g, "beech", 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.SAPPHIRE_AXE.get()));
        p.gameMode.destroyBlock(g);
        // Rubínový krumpáč taví rovnou
        BlockPos ore = g.offset(4, 0, 0), dirt = g.offset(0, -1, 6);
        level.setBlockAndUpdate(ore, Content.get("silver_ore").defaultBlockState());
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.RUBY_PICKAXE.get()));
        p.gameMode.destroyBlock(ore);
        p.moveTo(Vec3.atBottomCenterOf(dirt.above()));
        p.setXRot(90);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Content.TOPAZ_SHOVEL.get()));
        p.gameMode.destroyBlock(dirt);
        h.runAfterDelay(5, () -> {
            int logs = 0, holes = 0;
            for (BlockPos b : BlockPos.betweenClosed(g.offset(-8, 0, -8), g.offset(8, 30, 8))) if (level.getBlockState(b).is(Content.get("beech_log"))) logs++;
            for (BlockPos b : BlockPos.betweenClosed(dirt.offset(-1, 0, -1), dirt.offset(1, 0, 1))) if (level.getBlockState(b).isAir()) holes++;
            h.assertTrue(logs == 0 && level.getBlockState(g).getBlock() instanceof StumpBlock, "zbylo kmenu " + logs + ", na zemi " + level.getBlockState(g));
            h.assertTrue(count(level, g, 12, Content.thing("beech_log")) + p.getInventory().countItem(Content.thing("beech_log")) > 4, "drevo nepadlo");
            h.assertTrue(count(level, g, 12, Content.thing("silver_ingot")) + p.getInventory().countItem(Content.thing("silver_ingot")) == 1, "stribro se nepretavilo");
            h.assertTrue(holes == 9, "lopata vykopala " + holes);
            leave(p);
            h.succeed();
        });
    }

    @GameTest(template = T, timeoutTicks = 100, batch = "plants")
    public static void plants(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = field(h, 0, -300, 1);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> plants(h, level, g));
    }

    private static void plants(GameTestHelper h, ServerLevel level, BlockPos g) {
        ServerPlayer p = survivor(h, g.north(2));
        BlockState bush = Content.get("raspberry_bush").defaultBlockState();
        level.setBlockAndUpdate(g, bush.setValue(FruitBushBlock.AGE, 3));
        use(p, ItemStack.EMPTY, g, Direction.UP);
        h.assertTrue(level.getBlockState(g).getValue(FruitBushBlock.AGE) == 1, "maliny nejdou sbirat");
        for (String c : new String[]{"strawberry", "flax", "cabbage", "pea", "pepper"}) {
            BlockPos f = g.offset(3, 0, 0);
            level.setBlockAndUpdate(f.below(), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(f, Blocks.AIR.defaultBlockState());
            use(p, new ItemStack(Content.thing(c + "_seeds")), f.below(), Direction.UP);
            h.assertTrue(level.getBlockState(f).is(Content.get(c + "_crop")), "nejde zasadit " + c);
            for (int i = 0; i < 8; i++) ((CropBlock) level.getBlockState(f).getBlock()).growCrops(level, f, level.getBlockState(f));
            var drops = Block.getDrops(level.getBlockState(f), level, f, null);
            h.assertTrue(drops.stream().anyMatch(s -> s.is(Content.thing(c))), "bez urody " + c + " " + drops);
        }
        for (String w : Content.WOODS) {
            BlockPos s = g.offset(0, 0, 8);
            for (BlockPos b : BlockPos.betweenClosed(s.offset(-9, 0, -9), s.offset(9, 25, 9))) if (!level.getBlockState(b).isAir()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(s, Content.get(w + "_sapling").defaultBlockState(), 2);
            var sapling = (SaplingBlock) Content.get(w + "_sapling");
            for (int i = 0; i < 6 && level.getBlockState(s).is(sapling); i++) sapling.advanceTree(level, s, level.getBlockState(s), RandomSource.create(i));
            h.assertTrue(level.getBlockState(s).is(Content.get(w + "_log")), "sazenice nevyrostla " + w);
        }
        leave(p);
        h.runAfterDelay(10, () -> {
            h.assertTrue(count(level, g, 4, Content.thing("raspberry")) > 1, "maliny nepadly");
            h.succeed();
        });
    }

    /** Všechny kousky krajiny se dají postavit i ručně příkazem a nic nespadne. */
    @GameTest(template = T, timeoutTicks = 200, batch = "world")
    public static void worldFeatures(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = field(h, 0, -400, 3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> worldFeatures(h, level, g));
    }

    private static void worldFeatures(GameTestHelper h, ServerLevel level, BlockPos g) {
        for (String f : new String[]{"water", "forest", "caves", "rooms"}) for (int i = 0; i < 12; i++) {
            var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(Survival.id(f));
            h.assertTrue(feature != null, "chybi " + f);
            feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(i), g);
        }
        var plains = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(net.minecraft.world.level.biome.Biomes.FOREST).value();
        var steps = plains.getGenerationSettings().features();
        long ours = steps.stream().flatMap(s -> s.stream()).filter(x -> x.unwrapKey().map(k -> k.location().getNamespace().equals(Survival.ID)).orElse(false)).count();
        long mobs = plains.getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.CREATURE).unwrap().stream().filter(s -> EntityType.getKey(s.type).getNamespace().equals(Survival.ID)).count();
        System.out.println("SURVIVAL-TEST les: tvarovacu " + ours + ", zvirat " + mobs);
        h.assertTrue(ours == 15 && mobs == 8, "les ma tvarovacu " + ours + ", zvirat " + mobs);
        h.succeed();
    }

    // --- zvířata ---

    private static Critter animal(ServerLevel level, Kind k, Vec3 at, boolean baby) {
        Critter c = Animals.type(k.id()).create(level);
        c.moveTo(at.x, at.y, at.z, 0, 0);
        c.setBaby(baby);
        c.setPersistenceRequired();
        level.addFreshEntity(c);
        return c;
    }

    @GameTest(template = T, timeoutTicks = 700, batch = "animals1")
    public static void animalHabits(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        level.setDayTime(1000);
        BlockPos g = field(h, 0, -500, 3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> animalHabits(h, level, g));
    }

    private static void animalHabits(GameTestHelper h, ServerLevel level, BlockPos g) {
        Vec3 o = Vec3.atBottomCenterOf(g);
        ServerPlayer p = survivor(h, g);
        for (int i = 0; i < 65; i++) p.tick();
        // Jelen: před plížícím se hráčem stojí, před dupajícím uteče i s celým stádem
        Critter deer = animal(level, Kind.DEER, o.add(9, 0, 0), false), herd = animal(level, Kind.DEER, o.add(17, 0, 3), false);
        p.setShiftKeyDown(true);
        for (int i = 5; i < 80; i++) h.runAfterDelay(i, () -> h.assertFalse(deer.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.isRunning() && w.getGoal() instanceof net.minecraft.world.entity.ai.goal.AvoidEntityGoal<?>), "jelen utika pred plizenim"));
        h.runAfterDelay(80, () -> {
            p.setShiftKeyDown(false);
        });
        h.runAfterDelay(180, () -> {
            h.assertTrue(deer.distanceTo(p) > 14, "jelen neutekl " + deer.distanceTo(p));
            Vec3 was = herd.position();
            deer.hurt(level.damageSources().playerAttack(p), 1);
            h.runAfterDelay(50, () -> h.assertTrue(herd.position().distanceTo(was) > 4, "stado stoji " + herd.position().distanceTo(was)));
        });
        // Ježek se stočí a píchá
        Critter hedgehog = animal(level, Kind.HEDGEHOG, o.add(0, 0, 2), false);
        h.runAfterDelay(240, () -> {
            hedgehog.moveTo(o.add(0, 0, 2));
            h.runAfterDelay(12, () -> {
                h.assertTrue(hedgehog.pose() == Critter.SLEEP, "jezek se nestocil, " + hedgehog.pose());
                float hp = p.getHealth();
                hedgehog.hurt(level.damageSources().playerAttack(p), 2);
                h.assertTrue(p.getHealth() < hp, "jezek nepicha");
                hedgehog.discard();
            });
        });
        // Medvědice brání mládě
        h.runAfterDelay(300, () -> {
            p.setHealth(20);
            animal(level, Kind.BEAR, o.add(-7, 0, 2), true);
            Critter bear = animal(level, Kind.BEAR, o.add(-6, 0, 0), false);
            h.runAfterDelay(200, () -> {
                h.assertTrue(p.getHealth() < 20, "medvedice nebrani, cil " + bear.getTarget() + " vzdalenost " + bear.distanceTo(p));
                bear.discard();
                leave(p);
                h.succeed();
            });
        });
    }

    @GameTest(template = T, timeoutTicks = 900, batch = "animals2")
    public static void moreHabits(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        level.setDayTime(1000);
        BlockPos g = field(h, 0, -640, 3);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(g) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(g)), "krajina se nacita")).thenExecute(() -> moreHabits(h, level, g));
    }

    private static void moreHabits(GameTestHelper h, ServerLevel level, BlockPos g) {
        Vec3 o = Vec3.atBottomCenterOf(g);
        ServerPlayer p = survivor(h, g.offset(0, 0, 30));
        p.setGameMode(GameType.CREATIVE);
        // Rybník pro kachnu, bobra, raka a vážku
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            level.setBlock(g.offset(x, -1, z), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(g.offset(x, -2, z), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(g.offset(x, -3, z), Blocks.STONE.defaultBlockState(), 2);
        }
        Critter duck = animal(level, Kind.DUCK, o, false), beaver = animal(level, Kind.BEAVER, o.add(2, 0, 0), false), crayfish = animal(level, Kind.CRAYFISH, o.add(-2, -1.5, 0), false), dragonfly = animal(level, Kind.DRAGONFLY, o.add(0, 1, 2), false);
        // Strom pro veverku a zralý keř pro medvěda
        BlockPos tree = g.offset(14, 0, 0), bush = g.offset(-14, 0, 0);
        Trees.grow(level, RandomSource.create(3), tree, "oak", 2);
        level.setBlockAndUpdate(bush, Content.get("blueberry_bush").defaultBlockState().setValue(FruitBushBlock.AGE, 3));
        Critter squirrel = animal(level, Kind.SQUIRREL, o.add(17, 0, 0), false), bear = animal(level, Kind.BEAR, o.add(-17, 0, 0), false), badger = animal(level, Kind.BADGER, o.add(0, 0, -14), false);
        double[] high = {0};
        boolean[] seen = new boolean[4];
        h.runAfterDelay(60, () -> {
            h.assertTrue(duck.getY() > g.getY() - 0.7, "kachna se topi " + (duck.getY() - g.getY()));
            h.assertTrue(crayfish.isInWater() && crayfish.isAlive(), "rak neni ve vode");
            squirrel.hurt(level.damageSources().generic(), 0.5f);
            duck.hurt(level.damageSources().generic(), 0.5f);
        });
        h.onEachTick(() -> {
            if (squirrel.isAlive()) high[0] = Math.max(high[0], squirrel.getY() - g.getY());
            seen[0] |= duck.pose() == Critter.FLY && duck.getY() > g.getY() + 2;
            seen[1] |= badger.pose() == Critter.SLEEP;
            seen[2] |= level.getBlockState(bush).getValue(FruitBushBlock.AGE) == 1;
        });
        h.runAfterDelay(880, () -> {
            System.out.println("SURVIVAL-TEST veverka vylezla " + high[0] + ", kachna letela " + seen[0] + ", jezevec spal " + seen[1] + ", medved obral ker " + seen[2]);
            h.assertTrue(high[0] > 2 && seen[0] && seen[1], "veverka " + high[0] + " kachna " + seen[0] + " jezevec " + seen[1]);
            h.assertTrue(beaver.isAlive() && crayfish.isAlive() && dragonfly.isAlive() && dragonfly.getY() < g.getY() + 8, "vazka je ve vysce " + (dragonfly.getY() - g.getY()));
            h.assertTrue(squirrel.isAlive() && duck.isAlive(), "nekdo nedopadl dobre: veverka " + squirrel.isAlive() + ", kachna " + duck.isAlive());
            leave(p);
            h.succeed();
        });
    }

    /** Každé zvíře se dá nakrmit, má mládě a přežije uložení. */
    @GameTest(template = T, timeoutTicks = 60, batch = "animals3")
    public static void babies(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (Kind k : Kind.values()) {
            Critter c = animal(level, k, h.absoluteVec(new Vec3(2.5, 2, 2.5)), false);
            h.assertTrue(c.getBreedOffspring(level, c) instanceof Critter b && b.kind() == k, "mlade " + k);
            var tag = new net.minecraft.nbt.CompoundTag();
            c.saveAsPassenger(tag);
            h.assertTrue(EntityType.create(tag, level).orElse(null) instanceof Critter again && again.kind() == k, "ulozeni " + k);
            c.discard();
        }
        h.succeed();
    }
}
