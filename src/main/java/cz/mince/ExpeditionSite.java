package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Arrays;

/** Postaví místo výpravy: tábor banditů, zříceninu hradu, nebo jeskyni. y = 0 je úroveň země. */
final class ExpeditionSite extends Canvas {
    static final int RADIUS = 19;
    private static final int BLEND = 7;
    /** Kam až může stavba sáhnout, i s korunami pokácených stromů. */
    static final int OUTER = RADIUS + BLEND + 6;
    private static final int TOP = 17;
    static final BlockPos CHEST = new BlockPos(0, 2, -13), BOSS = new BlockPos(0, 1, -6);
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "expedition"));

    private final int kind;
    private int low, high;

    ExpeditionSite(ServerLevel level, BlockPos center, int kind) {
        super(level, center, OUTER, Rotation.NONE);
        this.kind = kind;
    }

    /** Hodí se okolí? Vrátí střed ve výšce země, nebo null. Sloupce už musí být načtené. */
    @Nullable
    static BlockPos suitable(ServerLevel level, BlockPos at) {
        if (SpawnData.isProtected(level, at, 150) || HomeData.get(level.getServer()).ownerAt(level, at, OUTER + 30) != null) return null;
        for (int x = at.getX() - OUTER >> 4; x <= at.getX() + OUTER >> 4; x++) {
            for (int z = at.getZ() - OUTER >> 4; z <= at.getZ() + OUTER >> 4; z++) {
                var chunk = level.getChunk(x, z);
                // Tady už někdo žije, nebo je tu vesnice či jiná stavba
                if (chunk.getInhabitedTime() > 6000 || chunk.getBlockEntitiesPos().stream().anyMatch(p -> p.getY() > level.getSeaLevel() - 6)) return null;
            }
        }
        int[] heights = new int[81];
        for (int i = 0; i < 81; i++) {
            int x = at.getX() + (i % 9 - 4) * 5, z = at.getZ() + (i / 9 - 4) * 5, y = Terrain.solid(level, x, z);
            if (!level.getFluidState(new BlockPos(x, y + 1, z)).isEmpty()) return null;
            heights[i] = y;
        }
        Arrays.sort(heights);
        if (heights[78] - heights[2] > 10 || heights[40] + TOP + 30 > level.getMaxBuildHeight()) return null;
        return at.atY(heights[40]);
    }

    Snapshot backup() {
        low = center.getY() - 6;
        high = center.getY() + TOP + 1;
        for (int x = -OUTER; x <= OUTER; x++) {
            for (int z = -OUTER; z <= OUTER; z++) {
                int px = center.getX() + x, pz = center.getZ() + z;
                low = Math.min(low, Terrain.solid(level, px, pz) - 4);
                high = Math.max(high, level.getHeight(Heightmap.Types.WORLD_SURFACE, px, pz) + 1);
            }
        }
        low = Math.max(low, level.getMinBuildHeight());
        high = Math.min(high, level.getMaxBuildHeight() - 1);
        return Snapshot.take(level, new BlockPos(center.getX() - OUTER, low, center.getZ() - OUTER), new Vec3i(2 * OUTER + 1, high - low + 1, 2 * OUTER + 1));
    }

    void build() {
        flatten();
        switch (kind) {
            case 0 -> camp();
            case 1 -> ruin();
            default -> cave();
        }
        connect(-OUTER, OUTER, -OUTER, OUTER, 1, TOP);
        set(CHEST.getX(), CHEST.getY(), CHEST.getZ(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        if (level.getBlockEntity(center.offset(CHEST)) instanceof RandomizableContainerBlockEntity c) c.setLootTable(LOOT, level.random.nextLong());
    }

    // --- terén ---

    private void flatten() {
        int size = 2 * OUTER + 1;
        int[] ground = new int[size * size], target = new int[size * size];
        ArrayDeque<BlockPos> logs = new ArrayDeque<>();
        for (int i = 0; i < ground.length; i++) {
            int x = i % size - OUTER, z = i / size - OUTER;
            ground[i] = Terrain.solid(level, center.getX() + x, center.getZ() + z) - center.getY();
            double k = Math.clamp(1 - (Math.hypot(x, z) - RADIUS) / BLEND, 0, 1);
            target[i] = (int) Math.round(ground[i] * (1 - k * k * (3 - 2 * k)));
            if (k > 0) {
                for (int y = high - center.getY(); y > Math.min(ground[i], target[i]); y--) if (get(x, y, z).is(BlockTags.LOGS)) logs.add(at(x, y, z));
            }
        }
        Terrain.fell(level, logs, p -> Math.abs(p.getX() - center.getX()) <= OUTER && Math.abs(p.getZ() - center.getZ()) <= OUTER && p.getY() >= low && p.getY() <= high);
        for (int i = 0; i < ground.length; i++) {
            int x = i % size - OUTER, z = i / size - OUTER, h = target[i];
            boolean core = Math.hypot(x, z) <= RADIUS;
            if (!core && h == ground[i]) continue;
            BlockState skin = get(x, ground[i], z);
            if (ground[i] - h > 2 && !skin.is(BlockTags.SAND) && !skin.is(BlockTags.BASE_STONE_OVERWORLD)) skin = Blocks.GRASS_BLOCK.defaultBlockState();
            // Na okraji nechat koruny stromů, které stojí dál
            for (int y = high - center.getY(); y > h; y--) if (!empty(x, y, z) && (core || !get(x, y, z).is(BlockTags.LEAVES))) set(x, y, z, Blocks.AIR);
            BlockState under = (skin.is(BlockTags.SAND) ? Blocks.SANDSTONE : skin.is(BlockTags.BASE_STONE_OVERWORLD) ? Blocks.STONE : Blocks.DIRT).defaultBlockState();
            for (int y = Math.min(ground[i], h - 2); y < h; y++) set(x, y, z, under);
            set(x, h, z, skin);
        }
    }

    private void path(Block... mix) {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double d = Math.hypot(x, z);
                boolean road = Math.abs(x) <= 2 && z > 0;
                if ((d < 10 && random.nextInt(10) > d - 3 || road && random.nextInt(5) > 0) && d <= RADIUS) set(x, 0, z, pick(mix));
            }
        }
    }

    // --- tábor banditů ---

    private void camp() {
        path(Blocks.COARSE_DIRT, Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.GRAVEL);
        // Palisáda ze zašpičatělých kůlů s bránou na jihu
        for (int x = -18; x <= 18; x++) {
            for (int z = -18; z <= 18; z++) {
                double d = Math.hypot(x, z);
                if (d < 17 || d >= 18 || z > 0 && Math.abs(x) <= 2) continue;
                int h = 3 + Math.floorMod(x * 7 + z * 13, 3) / 2 + (Math.floorMod(x + z, 2));
                for (int y = 1; y <= h; y++) set(x, y, z, pick(Blocks.SPRUCE_LOG, Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG));
                if (Math.floorMod(x + z, 2) == 0) set(x, h + 1, z, Blocks.SPRUCE_FENCE);
            }
        }
        for (int s : new int[]{-1, 1}) {
            for (int y = 1; y <= 6; y++) set(s * 3, y, 17, Blocks.DARK_OAK_LOG);
            set(s * 3, 7, 17, Blocks.SKELETON_SKULL);
            set(s * 2, 5, 17, hanging(Blocks.LANTERN));
        }
        for (int x = -4; x <= 4; x++) set(x, 6, 17, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        set(0, 5, 17, Blocks.RED_WOOL);
        set(0, 4, 17, Blocks.RED_WOOL);
        // Stany kolem ohně
        within(-11, 3, Direction.EAST, () -> tent(Blocks.RED_WOOL, Blocks.WHITE_WOOL));
        within(11, 3, Direction.WEST, () -> tent(Blocks.BROWN_WOOL, Blocks.WHITE_WOOL));
        within(-9, -8, Direction.EAST, () -> tent(Blocks.GRAY_WOOL, Blocks.LIGHT_GRAY_WOOL));
        within(-8, 11, Direction.EAST, () -> tent(Blocks.BLACK_WOOL, Blocks.RED_WOOL));
        // Ohniště s kládami na sezení
        for (int x = -1; x <= 1; x++) for (int z = 4; z <= 6; z++) set(x, 0, z, Blocks.COBBLESTONE);
        set(0, 1, 5, Blocks.CAMPFIRE);
        for (int s : new int[]{-1, 1}) {
            set(s * 3, 1, 5, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            set(s * 3, 1, 4, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            set(s * 2, 1, 7, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
        }
        throne();
        within(11, -8, Direction.WEST, this::tower);
        // Zásoby a cvičiště
        supplies(-4, 14);
        supplies(12, 10);
        supplies(-14, -3);
        for (int i = 0; i < 2; i++) {
            set(6 + i * 3, 1, 11, Blocks.SPRUCE_FENCE);
            set(6 + i * 3, 2, 11, Blocks.HAY_BLOCK);
            set(6 + i * 3, 3, 11, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }
    }

    /** Stan ve tvaru A otevřený k místnímu jihu. */
    private void tent(Block a, Block b) {
        for (int z = -2; z <= 2; z++) {
            Block wool = Math.floorMod(z, 2) == 0 ? a : b;
            for (int s : new int[]{-1, 1}) {
                set(s * 3, 1, z, wool);
                set(s * 2, 2, z, wool);
                set(s, 3, z, wool);
            }
            set(0, 4, z, wool);
            for (int x = -2; x <= 2; x++) set(x, 0, z, Blocks.SPRUCE_PLANKS);
        }
        for (int x = -2; x <= 2; x++) for (int y = 1; y <= 3 - Math.max(0, Math.abs(x) - 0); y++) set(x, y, -2, b);
        for (int y = 1; y <= 3; y++) set(0, y, 2, y == 3 ? hanging(Blocks.LANTERN) : Blocks.AIR.defaultBlockState());
        set(-2, 1, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(1, 1, -1, Blocks.RED_CARPET);
        set(1, 1, 0, Blocks.WHITE_CARPET);
        set(2, 1, 0, Blocks.CRAFTING_TABLE);
    }

    private void throne() {
        for (int x = -4; x <= 4; x++) for (int z = -15; z <= -11; z++) set(x, 1, z, Math.abs(x) == 4 || z == -11 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_PLANKS);
        for (int x = -2; x <= 2; x++) set(x, 1, -10, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.BOTTOM));
        for (int s : new int[]{-1, 1}) {
            for (int z : new int[]{-15, -11}) for (int y = 2; y <= 5; y++) set(s * 4, y, z, Blocks.DARK_OAK_FENCE);
            set(s * 2, 2, -15, Blocks.GOLD_BLOCK);
            set(s * 2, 3, -15, Blocks.LANTERN);
            set(s * 3, 2, -12, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        }
        for (int x = -4; x <= 4; x++) for (int z = -15; z <= -11; z++) set(x, 6, z, Math.floorMod(x, 2) == 0 ? Blocks.RED_WOOL : Blocks.BLACK_WOOL);
        for (int x = -4; x <= 4; x++) set(x, 5, -11, Math.floorMod(x, 2) == 0 ? Blocks.RED_WOOL : Blocks.AIR);
        for (int z = -14; z <= -11; z++) set(0, 2, z, Blocks.RED_CARPET);
        for (int y = 2; y <= 4; y++) for (int x = -1; x <= 1; x++) set(x, y, -15, y == 2 && x == 0 ? stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.BOTTOM) : Blocks.RED_WOOL.defaultBlockState());
        for (int s : new int[]{-1, 1}) set(s, 4, -15, Blocks.AIR);
    }

    private void tower() {
        for (int sx : new int[]{-2, 2}) for (int sz : new int[]{-2, 2}) for (int y = 1; y <= 9; y++) if (y < 7 || y > 6) set(sx, y, sz, Blocks.SPRUCE_LOG);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                set(x, 6, z, Blocks.SPRUCE_PLANKS);
                if (Math.max(Math.abs(x), Math.abs(z)) == 3) set(x, 7, z, Blocks.SPRUCE_FENCE);
                set(x, 10, z, Blocks.DARK_OAK_SLAB);
                if (Math.max(Math.abs(x), Math.abs(z)) <= 1) set(x, 11, z, Blocks.DARK_OAK_SLAB);
            }
        }
        for (int s : new int[]{-1, 1}) for (int y : new int[]{3}) for (int i = -1; i <= 1; i++) {
            set(i, y, s * 2, Blocks.SPRUCE_FENCE);
            set(s * 2, y, i, Blocks.SPRUCE_FENCE);
        }
        set(0, 9, 0, hanging(Blocks.LANTERN));
        set(1, 7, 1, Blocks.TARGET);
    }

    private void supplies(int x, int z) {
        set(x, 1, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(x + 1, 1, z, Blocks.HAY_BLOCK);
        set(x, 1, z + 1, Blocks.SPRUCE_PLANKS);
        set(x, 2, z, Blocks.LANTERN);
    }

    // --- zřícenina hradu ---

    private Block old() {
        return pick(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE);
    }

    /** Pobořená výška zdi: plynulé vlny s ostrými zuby. */
    private int broken(int t, int most) {
        double wave = Math.sin(t * 0.55 + center.getX()) + Math.sin(t * 0.23 + center.getZ()) * 1.3;
        return Math.clamp((int) Math.round(most * 0.55 + wave * most * 0.22) + random.nextInt(2), 1, most);
    }

    private void ruin() {
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                if (random.nextInt(18) < Math.hypot(x, z) - 6) continue;
                set(x, 0, z, pick(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.GRAVEL, Blocks.MOSS_BLOCK, Blocks.POLISHED_ANDESITE));
            }
        }
        for (int t = -13; t <= 13; t++) {
            for (int side = 0; side < 4; side++) {
                int h = broken(t + side * 31, 7);
                if (side == 0 && Math.abs(t) <= 2) continue;
                int x = side == 0 || side == 1 ? t : side == 2 ? -13 : 13, z = side == 0 ? 13 : side == 1 ? -16 + Math.abs(t) / 5 : t;
                for (int y = 1; y <= h; y++) {
                    boolean window = Math.floorMod(t, 5) == 0 && (y == 3 || y == 4);
                    if (!window) set(x, y, z, old());
                    else if (y == 3 && random.nextBoolean()) set(x, y, z, Blocks.IRON_BARS);
                }
                if (h < 6 && random.nextInt(3) == 0) set(x, h + 1, z, pick(Blocks.STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.COBBLESTONE_WALL));
            }
        }
        // Vstupní oblouk
        for (int s : new int[]{-1, 1}) {
            for (int y = 1; y <= 7; y++) for (int x = 3; x <= 4; x++) set(s * x, y, 13, old());
            set(s * 2, 6, 13, stairs(Blocks.STONE_BRICK_STAIRS, s < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
            set(s * 2, 7, 13, old());
            set(s, 7, 13, topSlab(Blocks.STONE_BRICK_SLAB));
            set(s * 4, 8, 13, Blocks.SOUL_LANTERN);
        }
        set(0, 7, 13, Blocks.CHISELED_STONE_BRICKS);
        for (int[] c : new int[][]{{-13, 12, 6}, {13, 12, 11}, {-13, -13, 13}, {13, -13, 8}}) roundTower(c[0], c[1], c[2]);
        // Sloupořadí
        for (int s : new int[]{-1, 1}) {
            for (int z = -8; z <= 8; z += 4) {
                int h = z == -8 ? 7 : 2 + random.nextInt(6);
                set(s * 7, 1, z, Blocks.CHISELED_STONE_BRICKS);
                for (int y = 2; y <= h; y++) set(s * 7, y, z, y == h && h > 5 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_ANDESITE);
                if (h > 5) set(s * 7, h + 1, z, Blocks.SOUL_LANTERN);
                else for (int i = 0; i < 2; i++) set(s * 7 - s * (1 + i), 1, z + random.nextInt(2), pick(Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICK_SLAB, Blocks.COBBLESTONE));
            }
            set(s * 4, 1, -4, Blocks.SOUL_CAMPFIRE);
            set(s * 10, 1, 5, Blocks.COBWEB);
            set(s * 12, 1, -10, Blocks.COBWEB);
            set(s * 12, 2, -11, Blocks.COBWEB);
            // Náhrobky
            for (int z = -3; z <= 5; z += 4) {
                set(s * 10, 1, z, Blocks.COARSE_DIRT);
                set(s * 11, 1, z, Blocks.MOSSY_COBBLESTONE_WALL);
                set(s * 11, 2, z, z == 1 ? Blocks.SKELETON_SKULL.defaultBlockState() : Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true));
            }
        }
        // Oltář s pokladem
        for (int x = -4; x <= 4; x++) for (int z = -14; z <= -11; z++) set(x, 1, z, Math.abs(x) == 4 || z == -11 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        for (int x = -2; x <= 2; x++) set(x, 1, -10, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH, Half.BOTTOM));
        for (int s : new int[]{-1, 1}) {
            for (int y = 2; y <= 4; y++) set(s * 4, y, -13, Blocks.POLISHED_BLACKSTONE);
            set(s * 4, 5, -13, Blocks.SOUL_LANTERN);
            set(s * 2, 2, -13, Blocks.POLISHED_BLACKSTONE_SLAB);
            set(s * 2, 2, -12, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
            set(s * 3, 2, -13, Blocks.WITHER_SKELETON_SKULL);
        }
        for (int x = -3; x <= 3; x++) for (int y = 2; y <= 6 - Math.abs(x) / 2; y++) set(x, y, -14, y == 4 && x == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE_BRICKS);
    }

    private void roundTower(int cx, int cz, int most) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.hypot(x, z);
                if (d > 3.3) continue;
                set(cx + x, 0, cz + z, old());
                if (d < 2.3) {
                    for (int y = 1; y <= 7; y++) set(cx + x, y, cz + z, Blocks.AIR);
                    continue;
                }
                int h = Math.clamp(most - (int) (1.6 * (x + z + 3) / 2.0) + random.nextInt(2), 2, most);
                for (int y = 1; y <= h; y++) if (!(x == 0 && (y == 4 || y == 5))) set(cx + x, y, cz + z, old());
            }
        }
        // Dveře ke středu
        int sx = cx > 0 ? -1 : 1;
        for (int y = 1; y <= 3; y++) for (int i = 2; i <= 3; i++) set(cx + sx * i, y, cz, Blocks.AIR);
        set(cx, 1, cz, Blocks.SOUL_CAMPFIRE);
    }

    // --- jeskyně ---

    private void cave() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double bumps = Math.sin(x * 0.7 + center.getX()) * 0.05 + Math.sin(z * 0.6 + center.getZ()) * 0.05 + Math.sin((x - z) * 0.45) * 0.04;
                int skin = -1;
                for (int y = TOP - 1; y >= 0; y--) {
                    double outer = Math.sqrt(x * x + z * z + y * y * 1.75) / 18.3 + bumps, inner = Math.sqrt(x * x + z * z + y * y * 2.1) / 14.6 + bumps * 1.2;
                    boolean gate = z > 8 && Math.abs(x) + Math.max(0, y - 3) <= 3 && y <= 6;
                    if (outer > 1 && y > 0) continue;
                    if (inner <= 1 || gate) {
                        if (y == 0 && outer <= 1.08) set(x, 0, z, pick(Blocks.GRAVEL, Blocks.STONE, Blocks.COARSE_DIRT, Blocks.ANDESITE, Blocks.TUFF));
                        continue;
                    }
                    if (y == 0) continue;
                    if (skin < 0) skin = y;
                    int depth = skin - y;
                    Block b = depth == 0 && y > 2 ? pick(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.STONE)
                            : depth < 2 && y > 6 ? Blocks.DIRT : pick(Blocks.STONE, Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE);
                    if (inner < 1.09 && random.nextInt(14) == 0) b = pick(Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.AMETHYST_BLOCK, Blocks.COPPER_ORE, Blocks.EMERALD_ORE);
                    set(x, y, z, b);
                }
            }
        }
        // Keře nahoře, krápníky a světla uvnitř
        for (int i = 0; i < 70; i++) {
            int x = random.nextInt(29) - 14, z = random.nextInt(29) - 14;
            int y = TOP - 1;
            while (y > 1 && empty(x, y, z)) y--;
            if (get(x, y, z).is(Blocks.GRASS_BLOCK)) set(x, y + 1, z, pick(Blocks.SHORT_GRASS, Blocks.FERN, Blocks.AZALEA, Blocks.FLOWERING_AZALEA, Blocks.SHORT_GRASS));
            if (Math.hypot(x, z) > 11) continue;
            int roof = 1;
            while (roof < TOP && empty(x, roof, z)) roof++;
            if (roof < 6 || roof >= TOP) continue;
            if (i % 5 == 0) {
                set(x, roof - 1, z, Blocks.CHAIN);
                set(x, roof - 2, z, hanging(Blocks.LANTERN));
            } else if (i % 2 == 0) {
                set(x, roof - 1, z, Blocks.DRIPSTONE_BLOCK);
                set(x, roof - 2, z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN));
            } else set(x, roof, z, Blocks.SHROOMLIGHT);
        }
        for (int s : new int[]{-1, 1}) {
            set(s * 4, 1, 17, Blocks.COBBLESTONE_WALL);
            set(s * 4, 2, 17, Blocks.LANTERN);
            // Žebra a kosti
            for (int z = 2; z <= 6; z += 2) {
                set(s * 9, 1, z, Blocks.BONE_BLOCK);
                set(s * 9, 2, z, Blocks.BONE_BLOCK);
                set(s * 8, 3, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            set(s * 6, 1, -9, Blocks.AMETHYST_BLOCK);
            set(s * 6, 2, -9, Blocks.AMETHYST_CLUSTER);
            set(s * 7, 1, -8, Blocks.AMETHYST_BLOCK);
        }
        // Obrův kotel
        set(-7, 1, -3, Blocks.CAMPFIRE);
        set(-7, 2, -3, Blocks.CAULDRON);
        set(-8, 1, -5, Blocks.SKELETON_SKULL);
        // Hromada zlata s truhlou
        for (int x = -4; x <= 4; x++) {
            for (int z = -14; z <= -10; z++) {
                double d = Math.hypot(x, (z + 13) * 1.2);
                if (d > 3.9) continue;
                set(x, 1, z, d > 2.6 ? pick(Blocks.RAW_GOLD_BLOCK, Blocks.COBBLESTONE, Blocks.GOLD_BLOCK) : pick(Blocks.RAW_GOLD_BLOCK, Blocks.GOLD_BLOCK, Blocks.RAW_GOLD_BLOCK));
                for (int y = 2; y <= 5; y++) set(x, y, z, Blocks.AIR);
                if (d > 1.4 && d < 2.4 && random.nextInt(3) == 0) set(x, 2, z, pick(Blocks.RAW_GOLD_BLOCK, Blocks.LANTERN));
            }
        }
        for (int s : new int[]{-1, 1}) set(s * 3, 2, -13, Blocks.LANTERN);
    }
}
