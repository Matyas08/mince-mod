package cz.survival.world;

import cz.survival.Content;
import cz.survival.Survival;
import cz.survival.camp.FirePitBlock;
import cz.survival.camp.TentBlock;
import cz.survival.camp.ZiplinePostBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;

/** Opuštěné chaty, připravená tábořiště a lanovky přes údolí. */
public final class Rooms extends Feature<NoneFeatureConfiguration> {
    public Rooms() {
        super(NoneFeatureConfiguration.CODEC);
    }

    static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Survival.id("chests/" + name));
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        Land l = new Land(c);
        int cx = l.x0 >> 4, cz = l.z0 >> 4;
        if (Places.here(l.seed, Places.CABIN, cx, cz)) return cabin(l);
        if (Places.here(l.seed, Places.CAMP, cx, cz)) return camp(l);
        var b = l.biome(l.mx, l.raw(l.mx, l.mz), l.mz);
        if ((b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL) || b.is(BiomeTags.IS_FOREST)) && l.chance(6)) return zipline(l);
        return false;
    }

    /** Vyrovná plochu; vrátí výšku podlahy, nebo -999, když se místo nehodí. */
    private static int level(Land l, int r, int steep) {
        int low = 999, high = -999, sum = 0, n = 0;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            int y = l.raw(l.mx + x, l.mz + z);
            if (!l.level.getFluidState(new BlockPos(l.mx + x, y, l.mz + z)).isEmpty()) return -999;
            low = Math.min(low, y);
            high = Math.max(high, y);
            sum += y;
            n++;
        }
        if (high - low > steep || low < l.level.getSeaLevel()) return -999;
        int g = Math.round((float) sum / n);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (Math.abs(x) == r && Math.abs(z) == r) continue;
            for (int y = g + 1; y <= Math.max(high + 1, g + 5); y++) l.put(l.mx + x, y, l.mz + z, Land.AIR);
            for (int y = low; y < g; y++) if (!l.get(l.mx + x, y, l.mz + z).isSolid()) l.put(l.mx + x, y, l.mz + z, Blocks.DIRT);
            l.put(l.mx + x, g, l.mz + z, CLEARING);
        }
        return g;
    }

    /** Na tomhle bloku nic neroste, takže stavbou neprojde žádný strom. Až les vyroste, vymění ho Finish za trávu. */
    static final BlockState CLEARING = Blocks.GREEN_TERRACOTTA.defaultBlockState();

    /** Poslední úprava: z mýtiny udělá trávník a ošlapanou hlínu. */
    static final class Finish extends Feature<NoneFeatureConfiguration> {
        Finish() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
            Land l = new Land(c);
            boolean camp = Places.here(l.seed, Places.CAMP, l.x0 >> 4, l.z0 >> 4);
            if (!camp && !Places.here(l.seed, Places.CABIN, l.x0 >> 4, l.z0 >> 4)) return false;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                int wx = l.mx + x, wz = l.mz + z, raw = l.raw(wx, wz);
                for (int y = raw + 8; y >= raw - 8; y--) {
                    if (l.get(wx, y, wz) != CLEARING) continue;
                    boolean worn = camp && x * x + z * z < 8 + l.random.nextInt(8);
                    l.put(wx, y, wz, worn ? l.pick(Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.COARSE_DIRT).defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                    if (!worn && l.chance(4)) l.plant(new BlockPos(wx, y + 1, wz), l.pick("undergrowth", "shrub", "twigs", "wood_fern", "pebbles"));
                    break;
                }
            }
            return true;
        }
    }

    // --- chata ---

    private static boolean cabin(Land l) {
        var b = l.biome(l.mx, l.raw(l.mx, l.mz), l.mz);
        if (!Land.wooded(b)) return false;
        int g = level(l, 6, 6);
        if (g < -900) return false;
        boolean taiga = b.is(BiomeTags.IS_TAIGA);
        Block log = taiga ? Content.get("pine_log") : l.pick(Blocks.OAK_LOG, Content.get("beech_log")), plank = taiga ? Content.get("pine_planks") : l.pick(Blocks.OAK_PLANKS, Content.get("beech_planks")), stair = taiga ? Content.get("pine_stairs") : Blocks.DARK_OAK_STAIRS;
        BlockState lx = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), lz = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        int X = l.mx, Z = l.mz;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 3; z++) {
            boolean wx = Math.abs(x) == 4, wz = z == -4 || z == 3;
            l.put(X + x, g, Z + z, wx || wz ? Blocks.MOSSY_COBBLESTONE : l.chance(9) ? Blocks.COARSE_DIRT : plank);
            for (int y = 1; y <= 4; y++) {
                BlockState s = wx && wz ? log.defaultBlockState() : wx ? lz : wz ? lx : Land.AIR;
                // Sem tam vypadlá kláda
                if ((wx ^ wz) && y > 2 && l.chance(16)) s = Blocks.COBWEB.defaultBlockState();
                l.put(X + x, g + y, Z + z, s);
            }
        }
        // Sedlová střecha s dírami
        for (int z = -5; z <= 4; z++) for (int i = 0; i <= 5; i++) {
            for (int side : new int[]{-1, 1}) {
                int x = side * (5 - i);
                boolean gable = z == -4 || z == 3;
                if (i > 0 && gable) for (int y = 1; y < i; y++) l.put(X + x, g + 4 + y, Z + z, plank.defaultBlockState());
                if (l.chance(11) && !gable) continue;
                l.put(X + x, g + 4 + i, Z + z, i == 5 ? plank.defaultBlockState() : stair.defaultBlockState().setValue(StairBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST));
                if (l.chance(5) && i < 5) l.put(X + x, g + 5 + i, Z + z, i == 0 ? Blocks.MOSS_CARPET.defaultBlockState() : Land.AIR);
            }
        }
        // Dveře, okna, komín a krb
        BlockState door = (taiga ? Content.get("pine_door") : Blocks.OAK_DOOR).defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.OPEN, l.chance(2));
        l.put(X, g + 1, Z + 3, door);
        l.put(X, g + 2, Z + 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int side : new int[]{-1, 1}) {
            l.put(X + side * 4, g + 2, Z, side < 0 && l.chance(2) ? Land.AIR : pane(true));
            l.put(X + side * 4, g + 2, Z - 1, l.chance(3) ? Blocks.COBWEB.defaultBlockState() : pane(true));
            l.put(X + side * 2, g + 2, Z + 3, pane(false));
        }
        for (int y = 0; y <= 10; y++) for (int x = 2; x <= 3; x++) l.put(X + x, g + y, Z - 4, l.pick(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE));
        l.put(X + 2, g + 1, Z - 3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        l.put(X + 3, g + 1, Z - 3, Blocks.COBBLESTONE);
        l.put(X + 3, g + 2, Z - 3, Blocks.FLOWER_POT);
        // Nábytek
        BlockPos bed = new BlockPos(X - 3, g + 1, Z - 2);
        BlockState blanket = Blocks.BROWN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        l.put(bed, blanket);
        l.put(bed.north(), blanket.setValue(BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        l.put(X + 3, g + 1, Z + 1, Blocks.CRAFTING_TABLE);
        l.put(X + 3, g + 1, Z + 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        RandomizableContainer.setBlockEntityLootTable(l.level, l.random, new BlockPos(X + 3, g + 1, Z + 2), loot("cabin"));
        BlockPos chest = new BlockPos(X - 3, g + 1, Z + 2);
        l.put(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
        RandomizableContainer.setBlockEntityLootTable(l.level, l.random, chest, loot("cabin"));
        l.put(X - 1, g + 4, Z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int x = -3; x <= 3; x++) l.put(X + x, g + 5, Z, lx);
        // Deník na pultu je zároveň značka pro starou mapu
        BlockPos desk = new BlockPos(X, g + 1, Z);
        l.put(desk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH).setValue(LecternBlock.HAS_BOOK, true));
        if (l.level.getBlockEntity(desk) instanceof LecternBlockEntity e) e.setBook(diary(l.random));
        l.put(X - 1, g + 1, Z + 1, Blocks.COBWEB);
        if (l.random.nextInt(3) > 0) cellar(l, X, g, Z);
        return true;
    }

    private static BlockState pane(boolean alongZ) {
        BlockState s = Blocks.GLASS_PANE.defaultBlockState();
        return alongZ ? s.setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true) : s.setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
    }

    /** Pod kobercem je poklop, žebřík, sklep a za zdí štola. */
    private static void cellar(Land l, int X, int g, int Z) {
        int f = g - 6, hx = X - 2, hz = Z;
        for (int x = -4; x <= 3; x++) for (int z = -4; z <= 3; z++) for (int y = -1; y <= 4; y++) {
            boolean wall = x == -4 || x == 3 || z == -4 || z == 3 || y == -1 || y == 4;
            l.put(X + x, f + y, Z + z, wall ? l.pick(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS).defaultBlockState() : Land.AIR);
        }
        for (int y = f; y <= g - 1; y++) {
            l.put(hx - 1, y, hz, Blocks.COBBLESTONE);
            l.put(hx, y, hz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        }
        l.put(hx, g, hz, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, Direction.EAST));
        for (int x = 0; x <= 1; x++) for (int z = -1; z <= 1; z++) if (l.level.getBlockState(new BlockPos(hx + x, g + 1, hz + z)).isAir()) l.put(hx + x, g + 1, hz + z, Blocks.RED_CARPET);
        l.put(X + 2, f, Z - 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        RandomizableContainer.setBlockEntityLootTable(l.level, l.random, new BlockPos(X + 2, f, Z - 3), loot("cellar"));
        l.put(X + 1, f, Z - 3, Blocks.BREWING_STAND);
        l.put(X - 3, f, Z - 3, Blocks.BOOKSHELF);
        l.put(X - 3, f + 1, Z - 3, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        l.put(X - 2, f, Z - 3, Blocks.BOOKSHELF);
        l.put(X, f + 3, Z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        l.put(X + 2, f, Z + 2, Blocks.COBWEB);
        for (int i = 0; i < 6; i++) l.plant(new BlockPos(X + l.random.nextInt(6) - 3, f, Z + l.random.nextInt(6) - 3), l.pick("glowcap", "bluecap", "shadecap"));
        // Probouraná zeď do staré štoly
        int length = 10 + l.random.nextInt(5);
        for (int i = 0; i <= length; i++) {
            int x = X + 3 + i;
            for (int z = -1; z <= 1; z++) for (int y = 0; y <= 2; y++) {
                if (i == 0 && l.chance(4)) continue;
                l.put(x, f + y, Z + z, Land.AIR);
                if (l.level.getBlockState(new BlockPos(x, f - 1, Z + z)).isAir()) l.put(x, f - 1, Z + z, Blocks.OAK_PLANKS);
                if (!l.level.getFluidState(new BlockPos(x, f + 3, Z + z)).isEmpty()) l.put(x, f + 3, Z + z, Blocks.STONE);
            }
            if (i % 4 == 2) {
                for (int z : new int[]{-1, 1}) for (int y = 0; y < 2; y++) l.put(x, f + y, Z + z, Blocks.OAK_FENCE);
                for (int z = -1; z <= 1; z++) l.put(x, f + 2, Z + z, Blocks.OAK_PLANKS);
                if (l.chance(2)) l.put(x + 1, f + 2, Z, Blocks.LANTERN.defaultBlockState());
            } else l.put(x, f, Z, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST));
        }
        int end = X + 4 + length;
        for (int y = 0; y <= 2; y++) for (int z = -1; z <= 1; z++) l.put(end, f + y, Z + z, l.chance(3) ? Land.s(l.pick("tin_ore", "silver_ore")) : l.chance(5) ? Blocks.EMERALD_ORE.defaultBlockState() : Blocks.STONE.defaultBlockState());
    }

    /** Deníky zálesáků; texty jsou v tools/texty.py. */
    public static ItemStack diary(RandomSource random) {
        int which = random.nextInt(4);
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) pages.add(Filterable.passThrough(Component.translatable("survival.diary." + which + "." + i)));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Starý deník"), new String[]{"Zálesák Vojta", "Bylinkářka Božena", "Hajný Matouš", "Neznámý"}[which], 2, pages, true));
        return book;
    }

    // --- tábořiště ---

    private static boolean camp(Land l) {
        var b = l.biome(l.mx, l.raw(l.mx, l.mz), l.mz);
        if (!Land.watery(b) || b.is(BiomeTags.IS_RIVER)) return false;
        int g = level(l, 6, 4);
        if (g < -900) return false;
        int X = l.mx, Z = l.mz;
        l.put(X, g, Z, Blocks.COBBLESTONE);
        l.put(X, g + 1, Z, Content.FIRE_PIT.get());
        for (Direction d : new Direction[]{Direction.EAST, Direction.WEST}) {
            BlockPos p = new BlockPos(X, g + 1, Z).relative(d, 2);
            for (int i = -1; i <= 1; i++) l.put(p.south(i), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        }
        BlockPos tent = new BlockPos(X, g + 1, Z - 4);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 1; y++) l.put(tent.offset(x, y, z), Land.AIR);
        if (TentBlock.fits(l.level, tent, Direction.SOUTH)) {
            TentBlock.build(l.level, tent, Direction.SOUTH);
            TentBlock.putBag(l.level, tent, Direction.SOUTH);
        }
        BlockPos barrel = new BlockPos(X + 3, g + 1, Z - 3);
        l.put(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        RandomizableContainer.setBlockEntityLootTable(l.level, l.random, barrel, loot("camp"));
        l.put(barrel.east(), Blocks.HAY_BLOCK.defaultBlockState());
        // Lucerna na kůlu je vidět z dálky
        for (int y = 1; y <= 3; y++) l.put(X - 4, g + y, Z + 3, Blocks.SPRUCE_FENCE);
        l.put(X - 4, g + 4, Z + 3, Blocks.LANTERN);
        return true;
    }

    // --- lanovka ---

    /** Dva sloupy na protějších stranách údolí s napnutým lanem. */
    private static boolean zipline(Land l) {
        for (int i = 0; i < 12; i++) {
            double a = l.random.nextDouble() * Math.PI;
            int r = 9 + l.random.nextInt(9), dx = (int) Math.round(Math.cos(a) * r), dz = (int) Math.round(Math.sin(a) * r);
            BlockPos p = new BlockPos(l.mx + dx, l.raw(l.mx + dx, l.mz + dz) + 1, l.mz + dz), q = new BlockPos(l.mx - dx, l.raw(l.mx - dx, l.mz - dz) + 1, l.mz - dz);
            int mid = l.raw(l.mx, l.mz), low = Math.min(p.getY(), q.getY());
            if (Math.abs(p.getY() - q.getY()) > 7 || low - mid < 8 || l.raw(l.mx + dx / 2, l.mz + dz / 2) > low - 2 || l.raw(l.mx - dx / 2, l.mz - dz / 2) > low - 2) continue;
            for (BlockPos o : new BlockPos[]{p, q}) {
                l.put(o.below(), Blocks.STONE.defaultBlockState());
                l.put(o, Content.ZIPLINE_POST.get().defaultBlockState());
                l.put(o.above(), Content.ZIPLINE_POST.get().defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
            }
            if (l.level.getBlockEntity(p.above()) instanceof ZiplinePostBlock.Post x && l.level.getBlockEntity(q.above()) instanceof ZiplinePostBlock.Post y) {
                x.other = q.above();
                y.other = p.above();
            }
            for (BlockPos o : new BlockPos[]{p, q}) {
                BlockPos box = o.offset(Integer.signum(o.getX() - l.mx), 0, Integer.signum(o.getZ() - l.mz));
                box = new BlockPos(box.getX(), l.raw(box.getX(), box.getZ()) + 1, box.getZ());
                l.put(box, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                RandomizableContainer.setBlockEntityLootTable(l.level, l.random, box, loot("zipline"));
            }
            return true;
        }
        return false;
    }
}
