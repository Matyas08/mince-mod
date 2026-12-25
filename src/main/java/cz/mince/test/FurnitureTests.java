package cz.mince.test;

import cz.mince.MinceMod;
import cz.mince.furniture.FridgeBlock;
import cz.mince.furniture.Furniture;
import cz.mince.furniture.FurnitureBlock;
import cz.mince.furniture.SeatEntity;
import cz.mince.furniture.SofaBlock;
import cz.mince.furniture.SwitchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestDontPrefix;
import net.minecraftforge.gametest.GameTestHolder;

@GameTestHolder(namespace = MinceMod.MODID)
@GameTestDontPrefix
public final class FurnitureTests {
    private static final BlockPos P = new BlockPos(2, 1, 2);

    private static void sofa(GameTestHelper h, BlockPos pos) {
        // stejně jako když ho položí hráč
        var abs = h.absolutePos(pos);
        var ctx = new BlockPlaceContext(h.getLevel(), null, InteractionHand.MAIN_HAND, new ItemStack(Furniture.get("red_sofa")), new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        h.setBlock(pos, Furniture.get("red_sofa").getStateForPlacement(ctx));
    }

    @GameTest(template = "mince:empty")
    public static void furnitureRecipesAndDrops(GameTestHelper h) {
        for (var e : Furniture.ALL.entrySet()) {
            Block block = e.getValue().get();
            // Truhla kouzelníka a poštovní pult patří jen ke spawnu, vyrobit nejdou
            if (e.getKey().equals("starter_chest") || e.getKey().equals("post_counter")) continue;
            h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("mince", e.getKey())).isPresent(), "chybi recept " + e.getKey());
            var drops = Block.getDrops(block.defaultBlockState(), h.getLevel(), h.absolutePos(P), null);
            h.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()), "spatny drop " + e.getKey());
        }
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void sofasAndTablesConnect(GameTestHelper h) {
        for (int x = 1; x <= 3; x++) sofa(h, new BlockPos(x, 1, 2));
        var s = h.getBlockState(P);
        h.assertTrue(s.getValue(SofaBlock.LEFT) && s.getValue(SofaBlock.RIGHT), "gauc se nespojil");
        int arms = 0;
        for (int x : new int[]{1, 3}) {
            var end = h.getBlockState(new BlockPos(x, 1, 2));
            if (!end.getValue(SofaBlock.LEFT)) arms++;
            if (!end.getValue(SofaBlock.RIGHT)) arms++;
        }
        h.assertTrue(arms == 2, "operky: " + arms);
        h.setBlock(new BlockPos(1, 1, 4), Furniture.get("oak_table"));
        h.setBlock(new BlockPos(2, 1, 4), Furniture.get("oak_table"));
        h.assertBlockProperty(new BlockPos(1, 1, 4), PipeBlock.EAST, true);
        h.setBlock(new BlockPos(2, 1, 4), Blocks.AIR);
        h.assertBlockProperty(new BlockPos(1, 1, 4), PipeBlock.EAST, false);
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void sittingWorks(GameTestHelper h) {
        h.setBlock(P, Furniture.get("oak_chair").defaultBlockState().setValue(FurnitureBlock.FACING, Direction.EAST));
        var a = h.makeMockPlayer(GameType.SURVIVAL);
        var b = h.makeMockPlayer(GameType.SURVIVAL);
        h.useBlock(P, a);
        h.useBlock(P, b);
        h.assertTrue(a.getVehicle() instanceof SeatEntity && !b.isPassenger(), "sezeni nefunguje");
        h.assertTrue(Math.abs(a.getYRot() - Direction.EAST.toYRot()) < 0.01, "hrac sedi zady");
        a.stopRiding();
        h.runAfterDelay(5, () -> {
            h.assertTrue(h.getLevel().getEntitiesOfClass(SeatEntity.class, h.getBounds()).isEmpty(), "sedatko zustalo");
            h.useBlock(P, b);
            h.assertTrue(b.isPassenger(), "zidle zustala obsazena");
            h.setBlock(P, Blocks.AIR);
        });
        h.runAfterDelay(10, () -> {
            h.assertFalse(b.isPassenger(), "sedi na vzduchu");
            h.succeed();
        });
    }

    @GameTest(template = "mince:empty")
    public static void fridgeStoresAndBreaksWhole(GameTestHelper h) {
        var fridge = Furniture.get("fridge").defaultBlockState();
        h.getLevel().setBlock(h.absolutePos(P), fridge, 2 | 16);
        fridge.getBlock().setPlacedBy(h.getLevel(), h.absolutePos(P), fridge, null, ItemStack.EMPTY);
        h.assertBlockProperty(P.above(), FridgeBlock.HALF, DoubleBlockHalf.UPPER);
        ((Container) h.getLevel().getBlockEntity(h.absolutePos(P))).setItem(0, new ItemStack(Items.APPLE, 5));
        var p = h.makeMockServerPlayerInLevel();
        p.moveTo(h.absoluteVec(new Vec3(2, 1, 1)));
        h.useBlock(P.above(), p);
        h.assertTrue(p.containerMenu instanceof ChestMenu && p.containerMenu.getSlot(0).getItem().is(Items.APPLE), "horni pulka neotevre lednici");
        p.closeContainer();
        p.getServer().getPlayerList().remove(p);
        h.getLevel().destroyBlock(h.absolutePos(P.above()), true);
        h.assertBlockPresent(Blocks.AIR, P);
        int apples = 0, fridges = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, h.getBounds().inflate(1))) {
            if (e.getItem().is(Items.APPLE)) apples += e.getItem().getCount();
            if (e.getItem().is(fridge.getBlock().asItem())) fridges += e.getItem().getCount();
        }
        h.assertTrue(apples == 5 && fridges == 1, "vypadlo: jablka " + apples + ", lednice " + fridges);
        h.succeed();
    }

    @GameTest(template = "mince:empty")
    public static void sinkAndLamp(GameTestHelper h) {
        h.setBlock(P, Furniture.get("kitchen_sink"));
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        h.useBlock(P, p);
        h.assertTrue(p.getMainHandItem().is(Items.WATER_BUCKET), "drez nenaplnil kbelik");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.setBlock(P, Furniture.get("lamp"));
        h.useBlock(P, p);
        h.assertBlockProperty(P, SwitchBlock.LIT, true);
        h.useBlock(P, p);
        h.assertBlockProperty(P, SwitchBlock.LIT, false);
        h.succeed();
    }
}
