package cz.mince;

import cz.mince.furniture.FridgeBlock;
import cz.mince.furniture.Furniture;
import cz.mince.furniture.SofaBlock;
import cz.mince.furniture.SwitchBlock;
import cz.mince.furniture.TableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;

/** Postaví středověké městečko 65×65 s velkým kolem štěstí a chrámem voidu. Souřadnice jsou od středu, y = 0 je úroveň dlažby. */
final class SpawnBuilder {
    static final int RADIUS = 32;
    static final int BELOW = 8;
    static final int ABOVE = 34;
    static final int PLAZA = 14;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    // velké kolo: střed kotouče a 16 lamp po obvodu, po směru hodin odshora
    private static final int WHEEL_Y = 11;
    private static final int[][] LAMPS = {{0, 6}, {2, 6}, {4, 4}, {6, 2}, {6, 0}, {6, -2}, {4, -4}, {2, -6}, {0, -6}, {-2, -6}, {-4, -4}, {-6, -2}, {-6, 0}, {-6, 2}, {-4, 4}, {-2, 6}};
    // chrám voidu
    private static final int TEMPLE_Z = -20;

    private final ServerLevel level;
    private final BlockPos center;
    private final RandomSource random;

    SpawnBuilder(ServerLevel level, BlockPos center) {
        this.level = level;
        this.center = center;
        this.random = RandomSource.create(center.asLong());
    }

    static BlockPos wheelControl(BlockPos center) {
        return center.offset(0, 2, 4);
    }

    static BlockPos wheelLamp(BlockPos center, int index) {
        return center.offset(LAMPS[index][0], WHEEL_Y + LAMPS[index][1], 0);
    }

    /** Redstone obvod na podstavci: smyčka kolem ovládání a vedení ke strojovně za kolem. */
    static List<BlockPos> wheelWires(BlockPos center) {
        List<BlockPos> wires = new ArrayList<>();
        for (int s : new int[]{-1, 1}) {
            for (int x = 1; x <= 7; x++) wires.add(center.offset(s * x, 2, 3));
            for (int z = 2; z >= -4; z--) wires.add(center.offset(s * 7, 2, z));
            for (int x = 6; x >= 1; x--) if (x != 4) wires.add(center.offset(s * x, 2, -4));
        }
        wires.add(center.offset(0, 2, 3));
        return wires;
    }

    void build() {
        clearAndLevel();
        ground();
        wall();
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                tower(sx * 28, sz * 28);
                lamp(sx * 11, sz * 11);
                lamp(sx * 5, sz * 16);
                lamp(sx * 16, sz * 5);
                lamp(sx * 24, sz * 5);
            }
            tree(sx * 7, 21, false);
            tree(sx * 25, 10, true);
            tree(sx * 24, -9, true);
            tree(sx * 11, -26, false);
            fountain(sx * 10, 6);
            garden(sx * 20, 9);
            garden(sx * 18, -9);
        }
        house(-19, -18, Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, true);
        house(19, -18, Blocks.OAK_PLANKS, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, false);
        for (Merchants.Stall stall : Merchants.STALLS) stall(stall);
        wheel();
        temple();
        benches();
        connect();
    }

    // --- terén ---

    private void clearAndLevel() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = ABOVE; y >= 1; y--) set(x, y, z, Blocks.AIR);
                set(x, 0, z, Blocks.GRASS_BLOCK);
                for (int y = -1; y >= -BELOW; y--) {
                    BlockState old = level.getBlockState(at(x, y, z));
                    if (y < -2 && old.isSolidRender(level, at(x, y, z))) break;
                    set(x, y, z, y > -3 ? Blocks.DIRT : Blocks.STONE);
                }
            }
        }
    }

    private void ground() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double d = Math.sqrt(x * x + z * z);
                int ax = Math.abs(x), az = Math.abs(z), side = Math.min(ax, az);
                if (d <= PLAZA + 0.5) {
                    // soustředné kruhy a paprsky
                    Block b;
                    if (d > PLAZA - 0.5 || d > 8.5 && d <= 9.5) b = Blocks.POLISHED_DEEPSLATE;
                    else if (ax == az || side == 0) b = Blocks.POLISHED_ANDESITE;
                    else if (d > 9.5) b = pick(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS);
                    else b = pick(Blocks.ANDESITE, Blocks.STONE_BRICKS, Blocks.STONE, Blocks.STONE_BRICKS);
                    set(x, 0, z, b);
                } else if (side <= 3 && (ax > az || z > 0 || z > TEMPLE_Z)) {
                    set(x, 0, z, side == 3 ? Blocks.POLISHED_ANDESITE : pick(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE_BRICKS, Blocks.GRAVEL));
                } else if (z >= 13 && z <= 25 && ax >= 10 && ax <= 24) {
                    set(x, 0, z, pick(Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.GRAVEL, Blocks.PACKED_MUD));
                } else if (z == -12 && ax >= 8 && ax <= 20 || z == -13 && ax >= 18 && ax <= 20) {
                    set(x, 0, z, pick(Blocks.DIRT_PATH, Blocks.COBBLESTONE, Blocks.GRAVEL));
                } else if (ax < 26 && az < 26) {
                    if (random.nextInt(9) == 0) set(x, 0, z, Blocks.MOSS_BLOCK);
                    if (random.nextInt(5) == 0) set(x, 1, z, pick(Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.AZURE_BLUET));
                }
            }
        }
    }

    // --- hradby ---

    /** Kámen dole tmavší, nahoře světlejší. */
    private BlockState stone(int y) {
        if (y <= 1) return pick(Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.STONE_BRICKS).defaultBlockState();
        if (y <= 3) return pick(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS).defaultBlockState();
        return pick(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.ANDESITE).defaultBlockState();
    }

    private void wall() {
        for (Direction out : Direction.Plane.HORIZONTAL) {
            Direction along = out.getClockWise();
            boolean road = out != Direction.NORTH; // na severu stojí chrám
            for (int i = -26; i <= 26; i++) {
                int a = Math.abs(i);
                boolean gate = road && a <= 3;
                for (int depth = 29; depth <= 30; depth++) {
                    for (int y = gate ? 6 : 1; y <= 7; y++) wallSet(out, along, i, depth, y, stone(y));
                }
                if (gate) {
                    if (a == 3) for (int depth = 29; depth <= 30; depth++) wallSet(out, along, i, depth, 5, stairs(Blocks.STONE_BRICK_STAIRS, i > 0 ? along : along.getOpposite(), Half.TOP));
                    wallSet(out, along, i, 30, 5 - (a == 3 ? 5 : 0), a == 3 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState());
                    for (int y = 8; y <= 9; y++) wallSet(out, along, i, 30, y, stone(y));
                    if (a % 2 == 1) wallSet(out, along, i, 30, 10, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    if (i == 0) wallSet(out, along, i, 29, 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    continue;
                }
                // ochoz: zábradlí a cimbuří venku
                wallSet(out, along, i, 31, 7, stairs(Blocks.STONE_BRICK_STAIRS, out.getOpposite(), Half.TOP));
                wallSet(out, along, i, 31, 8, stone(8));
                if (a % 3 != 0) wallSet(out, along, i, 31, 9, Blocks.STONE_BRICKS.defaultBlockState());
                if (a % 6 == 4) {
                    // opěrný pilíř s korouhví a lucernou
                    for (int y = 1; y <= 5; y++) wallSet(out, along, i, 28, y, y == 1 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : stone(y));
                    wallSet(out, along, i, 28, 6, stairs(Blocks.STONE_BRICK_STAIRS, out, Half.BOTTOM));
                    wallSet(out, along, i, 29, 8, Blocks.LANTERN.defaultBlockState());
                } else if (a % 6 == 1 && a > 4) {
                    wallSet(out, along, i, 28, 5, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out.getOpposite()));
                }
            }
            if (road) {
                for (int s : new int[]{-1, 1}) {
                    for (int y = 1; y <= 11; y++) {
                        for (int depth = 28; depth <= 31; depth++) for (int w = 4; w <= 5; w++) wallSet(out, along, s * w, depth, y, y == 6 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : stone(y));
                    }
                    for (int depth = 28; depth <= 31; depth++) for (int w = 4; w <= 5; w++) wallSet(out, along, s * w, depth, 12, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    wallSet(out, along, s * 4, 28, 13, Blocks.LANTERN.defaultBlockState());
                    wallSet(out, along, s * 4, 27, 8, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out.getOpposite()));
                }
            }
        }
    }

    private void wallSet(Direction out, Direction along, int i, int depth, int y, BlockState state) {
        set(out.getStepX() * depth + along.getStepX() * i, y, out.getStepZ() * depth + along.getStepZ() * i, state);
    }

    /** Kulatá věž s kuželovou střechou. */
    private void tower(int cx, int cz) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= 3.6) for (int y = 0; y <= 13; y++) set(cx + x, y, cz + z, d > 2.6 || y == 13 || y == 0 ? stone(y) : Blocks.STONE.defaultBlockState());
                if (d <= 4.3) for (int y = 12; y <= 13; y++) set(cx + x, y, cz + z, y == 12 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : stone(y));
                for (int y = 14; y <= 22; y++) if (d <= 4.4 - (y - 14) * 0.52) set(cx + x, y, cz + z, pick(Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES));
            }
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int y : new int[]{5, 9}) {
                set(cx + 3 * d.getStepX(), y, cz + 3 * d.getStepZ(), Blocks.YELLOW_STAINED_GLASS);
                set(cx + 2 * d.getStepX(), y, cz + 2 * d.getStepZ(), Blocks.GLOWSTONE);
            }
        }
        set(cx, 23, cz, Blocks.DARK_OAK_FENCE);
        set(cx, 24, cz, Blocks.DARK_OAK_FENCE);
        set(cx, 25, cz, Blocks.LANTERN);
    }

    // --- velké kolo štěstí ---

    private void wheel() {
        // podstavec se schody dopředu
        for (int x = -9; x <= 9; x++) {
            for (int z = -5; z <= 4; z++) {
                boolean edge = Math.abs(x) == 9 || z == -5 || z == 4;
                set(x, 1, z, edge ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_DEEPSLATE);
            }
            set(x, 1, 5, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH, Half.BOTTOM));
        }
        // kotouč
        for (int x = -8; x <= 8; x++) {
            for (int y = -8; y <= 8; y++) {
                double d = Math.sqrt(x * x + y * y);
                if (d <= 6.7) {
                    int segment = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(x, y)) / 22.5), 16);
                    set(x, WHEEL_Y + y, 0, d < 1.5 ? Blocks.GOLD_BLOCK : Prize.SEGMENTS.get(segment).color);
                } else if (d <= 7.7) {
                    set(x, WHEEL_Y + y, 0, (x + y & 1) == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
                }
                if (d <= 7.7 && (d > 6.2 || x == 0 || y == 0)) set(x, WHEEL_Y + y, -1, Blocks.DARK_OAK_PLANKS);
            }
        }
        for (int[] l : LAMPS) set(l[0], WHEEL_Y + l[1], 0, Blocks.REDSTONE_LAMP);
        set(0, WHEEL_Y, 1, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        set(0, WHEEL_Y + 8, 0, Blocks.GOLD_BLOCK);
        set(0, WHEEL_Y + 9, 0, Blocks.LANTERN);
        // nosné sloupy a hřídel vzadu
        for (int s : new int[]{-1, 1}) {
            for (int y = 2; y <= WHEEL_Y + 3; y++) {
                set(s * 9, y, 0, y % 4 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
                set(s * 9, y, -1, Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
            set(s * 9, WHEEL_Y + 4, 0, Blocks.POLISHED_BLACKSTONE_WALL);
            set(s * 9, WHEEL_Y + 5, 0, Blocks.LANTERN);
            for (int x = 1; x <= 9; x++) set(s * x, WHEEL_Y, -2, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int y = 2; y < WHEEL_Y; y++) set(s * 9, y, -2, y % 3 == 0 ? Blocks.CHAIN : Blocks.POLISHED_BLACKSTONE_WALL);
            set(s * 8, 2, 4, Blocks.POLISHED_BLACKSTONE_WALL);
            set(s * 8, 3, 4, Blocks.SOUL_LANTERN);
        }
        set(0, WHEEL_Y, -2, Blocks.GOLD_BLOCK);
        // strojovna: písty, komparátory a opakovače okolo motoru
        for (int s : new int[]{-1, 1}) {
            for (int x : new int[]{2, 5}) {
                set(s * x, 2, -2, Blocks.REDSTONE_BLOCK);
                set(s * x, 3, -2, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            }
            set(s * 3, 2, -2, Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
            set(s * 4, 2, -2, Blocks.COPPER_BLOCK);
            set(s * 4, 3, -2, Blocks.LIGHTNING_ROD);
            set(s * 4, 2, -4, Blocks.REPEATER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, s > 0 ? Direction.EAST : Direction.WEST));
            set(s * 5, 2, -3, Blocks.COMPARATOR.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            set(s, 2, -2, Blocks.TARGET);
        }
        for (int y = 2; y < WHEEL_Y; y++) set(0, y, -2, y % 3 == 2 ? Blocks.REDSTONE_BLOCK : Blocks.CUT_COPPER);
        for (BlockPos wire : wheelWires(center)) level.setBlock(wire, wireState(wire), FLAGS);
        BlockPos control = wheelControl(center);
        level.setBlock(control, MinceMod.FORTUNE_WHEEL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), FLAGS);
    }

    /** Tvar drátu podle sousedů ve smyčce (hra by ho jinak přepočítala a zhasla). */
    private BlockState wireState(BlockPos pos) {
        List<BlockPos> wires = wheelWires(center);
        BlockState s = Blocks.REDSTONE_WIRE.defaultBlockState();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(d);
            if (wires.contains(next) || level.getBlockState(next).is(Blocks.REPEATER) || level.getBlockState(next).is(Blocks.COMPARATOR)) {
                s = s.setValue(RedStoneWireBlock.PROPERTY_BY_DIRECTION.get(d), RedstoneSide.SIDE);
            }
        }
        return s;
    }

    // --- chrám voidu ---

    private void temple() {
        int r = 8;
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > r + 0.5) continue;
                int wz = TEMPLE_Z + z;
                // podlaha a propast pod sklem
                Block floor = d > 7.5 ? Blocks.POLISHED_BLACKSTONE_BRICKS : d > 3.5 && d <= 4.5 ? pick(Blocks.CRYING_OBSIDIAN, Blocks.OBSIDIAN)
                        : pick(Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS);
                if (d <= 2.5) {
                    floor = d <= 1.5 ? Blocks.BLACK_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS;
                    for (int y = -1; y >= -6; y--) set(x, y, wz, Blocks.AIR);
                    set(x, -7, wz, Blocks.BLACK_CONCRETE);
                } else if (d <= 3.6) {
                    for (int y = -1; y >= -7; y--) set(x, y, wz, pick(Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.BLACKSTONE));
                }
                set(x, 0, wz, floor);
                for (int y = 1; y <= 16; y++) if (d <= 7.5) set(x, y, wz, Blocks.AIR);
                // stěna s vitrážemi
                if (d > 7.5) {
                    boolean door = z > 0 && Math.abs(x) <= 1;
                    double a = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(x, z))), 45);
                    boolean window = Math.abs(a - 22.5) < 6;
                    for (int y = 1; y <= 8; y++) {
                        if (door && y <= 4) set(x, y, wz, Blocks.AIR);
                        else if (window && y >= 2 && y <= 6) set(x, y, wz, y == 4 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS);
                        else set(x, y, wz, y == 1 || y == 8 ? Blocks.POLISHED_BLACKSTONE : pick(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.CRYING_OBSIDIAN));
                    }
                }
                // kopule s průzorem
                for (int y = 9; y <= 17; y++) {
                    double shell = Math.sqrt(x * x + z * z + (y - 8.0) * (y - 8.0));
                    if (shell > 7.4 && shell <= 8.5) set(x, y, wz, d <= 2.3 ? Blocks.PURPLE_STAINED_GLASS : pick(Blocks.OBSIDIAN, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES));
                }
            }
        }
        for (int[] p : new int[][]{{0, 0}, {1, 1}, {-1, -1}}) set(p[0], -6, TEMPLE_Z + p[1], Blocks.END_ROD);
        // vznášející se krystal nad propastí
        for (int y = 6; y <= 10; y++) set(0, y, TEMPLE_Z, Blocks.AMETHYST_BLOCK);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int y = 7; y <= 9; y++) set(d.getStepX(), y, TEMPLE_Z + d.getStepZ(), y == 8 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK);
            set(2 * d.getStepX(), 8, TEMPLE_Z + 2 * d.getStepZ(), Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, d));
        }
        set(0, 11, TEMPLE_Z, Blocks.AMETHYST_CLUSTER);
        set(0, 5, TEMPLE_Z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        // špička kopule
        for (int y = 17; y <= 20; y++) set(0, y, TEMPLE_Z, y < 19 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
        set(0, 21, TEMPLE_Z, Blocks.END_ROD);
        // vnější obelisky a brána
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int ox = sx * 7, oz = TEMPLE_Z + sz * 7;
                for (int y = 1; y <= 11; y++) set(ox, y, oz, y % 4 == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE_BRICKS);
                set(ox, 12, oz, Blocks.POLISHED_BLACKSTONE_WALL);
                set(ox, 13, oz, Blocks.SOUL_LANTERN);
                hang(sx * 4, sz * 4);
            }
            for (int y = 1; y <= 5; y++) set(sx * 2, y, TEMPLE_Z + 9, y == 3 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
            set(sx * 2, 6, TEMPLE_Z + 9, Blocks.SOUL_LANTERN);
            set(sx, 5, TEMPLE_Z + 9, stairs(Blocks.POLISHED_BLACKSTONE_STAIRS, sx > 0 ? Direction.EAST : Direction.WEST, Half.TOP));
        }
        set(0, 5, TEMPLE_Z + 9, Blocks.CRYING_OBSIDIAN);
        // stroje
        machine(-5, TEMPLE_Z, MinceMod.VOID_IRON.get(), Blocks.IRON_BLOCK, Direction.EAST);
        machine(5, TEMPLE_Z, MinceMod.VOID_GOLD.get(), Blocks.GOLD_BLOCK, Direction.WEST);
        machine(0, TEMPLE_Z - 5, MinceMod.VOID_DIAMOND.get(), Blocks.DIAMOND_BLOCK, Direction.SOUTH);
    }

    private void hang(int x, int z) {
        for (int y = 7; y <= 14 && level.isEmptyBlock(at(x, y, TEMPLE_Z + z)); y++) set(x, y, TEMPLE_Z + z, Blocks.CHAIN);
        set(x, 6, TEMPLE_Z + z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void machine(int x, int z, Block machine, Block metal, Direction front) {
        set(x, 1, z, machine.defaultBlockState().setValue(VoidMachineBlock.FACING, front));
        Direction side = front.getClockWise(), back = front.getOpposite();
        set(x + back.getStepX(), 1, z + back.getStepZ(), metal);
        set(x + back.getStepX(), 2, z + back.getStepZ(), Blocks.CRYING_OBSIDIAN);
        set(x + back.getStepX(), 3, z + back.getStepZ(), metal);
        for (int s : new int[]{-1, 1}) {
            int px = x + s * side.getStepX() + back.getStepX(), pz = z + s * side.getStepZ() + back.getStepZ();
            set(px, 1, pz, Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(px, 2, pz, Blocks.POLISHED_BLACKSTONE_WALL);
            set(px, 3, pz, Blocks.END_ROD);
            set(x + s * side.getStepX(), 1, z + s * side.getStepZ(), stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, back, Half.BOTTOM));
        }
    }

    /** Vznášející se popisky nad kolem a stroji. */
    static void labels(ServerLevel level, BlockPos center) {
        label(level, center.offset(0, 4, 4), 0.2, "mince.label.wheel", "gold", 1.4f);
        label(level, center.offset(-5, 3, TEMPLE_Z), 0, "mince.label.iron", "white", 1);
        label(level, center.offset(5, 3, TEMPLE_Z), 0, "mince.label.gold", "yellow", 1);
        label(level, center.offset(0, 3, TEMPLE_Z - 5), 0, "mince.label.diamond", "aqua", 1);
        label(level, center.offset(0, 6, TEMPLE_Z + 10), 0.5, "mince.label.temple", "light_purple", 1.6f);
    }

    private static void label(ServerLevel level, BlockPos pos, double up, String key, String color, float scale) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:text_display");
        tag.putString("text", "{\"translate\":\"" + key + "\",\"color\":\"" + color + "\"}");
        tag.putString("billboard", "center");
        tag.putString("alignment", "center");
        CompoundTag transform = new CompoundTag();
        transform.put("translation", floats(0, 0, 0));
        transform.put("scale", floats(scale, scale, scale));
        transform.put("left_rotation", floats(0, 0, 0, 1));
        transform.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", transform);
        Entity e = EntityType.loadEntityRecursive(tag, level, x -> x);
        if (e == null) return;
        e.moveTo(pos.getX() + 0.5, pos.getY() + up, pos.getZ() + 0.5, 0, 0);
        e.addTag(Merchants.TAG);
        level.addFreshEntity(e);
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }

    // --- náměstí a zeleň ---

    private void lamp(int x, int z) {
        set(x, 1, z, Blocks.POLISHED_ANDESITE);
        set(x, 2, z, Blocks.STONE_BRICK_WALL);
        for (int y = 3; y <= 5; y++) set(x, y, z, Blocks.DARK_OAK_FENCE);
        for (int s : new int[]{-1, 1}) {
            set(x + s, 5, z, Blocks.DARK_OAK_FENCE);
            set(x + s, 4, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        set(x, 6, z, Blocks.DARK_OAK_SLAB);
    }

    private void benches() {
        for (int s : new int[]{-1, 1}) {
            for (int i = 4; i <= 6; i++) set(s * i, 1, 12, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            set(s * 3, 1, 12, Blocks.POTTED_RED_TULIP);
            set(s * 7, 1, 12, Blocks.POTTED_FERN);
        }
    }

    private void fountain(int cx, int cz) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2, rim = Math.abs(x) == 2 || Math.abs(z) == 2;
                if (corner) continue;
                set(cx + x, 0, cz + z, Blocks.PRISMARINE_BRICKS);
                set(cx + x, 1, cz + z, rim ? Blocks.POLISHED_ANDESITE : Blocks.WATER);
            }
        }
        set(cx, 1, cz, Blocks.SEA_LANTERN);
        set(cx, 2, cz, Blocks.STONE_BRICK_WALL);
        set(cx, 3, cz, Blocks.CHISELED_STONE_BRICKS);
        set(cx, 4, cz, Blocks.LANTERN);
    }

    private void garden(int cx, int cz) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean rim = Math.abs(x) == 3 || z != 0;
                set(cx + x, 0, cz + z, Blocks.GRASS_BLOCK);
                if (rim && (x != 0)) set(cx + x, 1, cz + z, pick(Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                else set(cx + x, 1, cz + z, pick(Blocks.RED_TULIP, Blocks.PINK_TULIP, Blocks.WHITE_TULIP, Blocks.ORANGE_TULIP, Blocks.LILY_OF_THE_VALLEY));
            }
        }
    }

    private void tree(int x, int z, boolean cherry) {
        int h = 6 + random.nextInt(2);
        for (int y = 1; y <= h; y++) set(x, y, z, cherry ? Blocks.CHERRY_LOG : Blocks.OAK_LOG);
        BlockState leaves = (cherry ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double d = dx * dx + dy * dy * 2.2 + dz * dz;
                    if (d <= 8.5 + random.nextInt(3) && level.isEmptyBlock(at(x + dx, h + dy, z + dz))) set(x + dx, h + dy, z + dz, leaves);
                }
            }
        }
    }

    // --- domy: 11×9, dveře na jih k náměstí ---

    private void house(int cx, int cz, Block infill, Block roofStairs, Block roofFull, boolean tavern) {
        int hx = 5, hz = 4;
        for (int x = -hx; x <= hx; x++) {
            for (int z = -hz; z <= hz; z++) {
                set(cx + x, 0, cz + z, Blocks.SPRUCE_PLANKS);
                boolean ex = Math.abs(x) == hx, ez = Math.abs(z) == hz;
                for (int y = 1; y <= 5; y++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (ex && ez || ez && Math.abs(x) == 2 && y < 5) s = Blocks.SPRUCE_LOG.defaultBlockState();
                    else if ((ex || ez) && y == 5) s = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, ez ? Direction.Axis.X : Direction.Axis.Z);
                    else if (ex || ez) {
                        boolean window = (y == 2 || y == 3) && (ez ? Math.abs(x) == 3 || Math.abs(x) == 4 : Math.abs(z) <= 1);
                        s = window ? Blocks.GLASS_PANE.defaultBlockState() : y == 1 ? stone() : infill.defaultBlockState();
                    }
                    set(cx + x, y, cz + z, s);
                }
            }
        }
        // sedlová střecha s hřebenem ve směru X a štíty po stranách
        for (int layer = 0; layer <= hz + 1; layer++) {
            int z = hz + 1 - layer, y = 5 + layer;
            for (int x = -hx - 1; x <= hx + 1; x++) {
                if (z == 0) {
                    set(cx + x, y, cz, roofFull);
                } else {
                    set(cx + x, y, cz + z, stairs(roofStairs, Direction.NORTH, Half.BOTTOM));
                    set(cx + x, y, cz - z, stairs(roofStairs, Direction.SOUTH, Half.BOTTOM));
                }
            }
            if (layer > 0) {
                for (int gz = -z + 1; gz <= z - 1; gz++) {
                    for (int sx : new int[]{-hx, hx}) set(cx + sx, y, cz + gz, gz == 0 && y == 7 ? Blocks.GLASS_PANE : infill);
                }
            }
        }
        // dveře
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        set(cx, 1, cz + hz, door);
        set(cx, 2, cz + hz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int sx : new int[]{-1, 1}) for (int y = 1; y <= 2; y++) set(cx + sx, y, cz + hz, infill);
        // komín
        for (int y = 1; y <= 12; y++) set(cx + 4, y, cz - 3, Blocks.BRICKS);
        set(cx + 4, 13, cz - 3, Blocks.CAMPFIRE);
        // okenice a truhlíky s květinami
        for (int sx : new int[]{-1, 1}) {
            for (int x : new int[]{3, 4}) {
                set(cx + sx * x, 1, cz + hz + 1, pick(Blocks.FLOWERING_AZALEA_LEAVES, Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
            }
            for (int y = 2; y <= 3; y++) {
                for (int x : new int[]{2, 5}) {
                    set(cx + sx * x, y, cz + hz + 1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true));
                }
            }
            set(cx + sx, 3, cz + hz + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        }
        // vnitřek
        for (int x : new int[]{-3, 0, 3}) {
            set(cx + x, 5, cz, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            set(cx + x, 4, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        if (tavern) {
            // kuchyň podél zadní zdi
            String[] kitchen = {"kitchen_counter", "stove", "kitchen_sink", "kitchen_counter", "fridge"};
            for (int i = 0; i < kitchen.length; i++) furniture(cx - 4 + i, 1, cz - 3, kitchen[i], Direction.SOUTH);
            set(cx, 2, cz - 3, level.getBlockState(at(cx, 1, cz - 3)).setValue(FridgeBlock.HALF, DoubleBlockHalf.UPPER));
            furniture(cx - 4, 3, cz - 3, "kitchen_cabinet", Direction.SOUTH);
            furniture(cx - 1, 3, cz - 3, "kitchen_cabinet", Direction.SOUTH);
            // jídelní stůl
            set(cx - 3, 1, cz + 1, Furniture.get("spruce_table"));
            set(cx - 2, 1, cz + 1, Furniture.get("spruce_table"));
            furniture(cx - 4, 1, cz + 1, "spruce_chair", Direction.EAST);
            furniture(cx - 1, 1, cz + 1, "spruce_chair", Direction.WEST);
            // posezení
            for (int z = -1; z <= 1; z++) furniture(cx + 4, 1, cz + z, "red_sofa", Direction.WEST);
            set(cx + 2, 1, cz, Furniture.get("dark_oak_coffee_table"));
            furniture(cx + 4, 1, cz + 2, "nightstand", Direction.WEST);
            set(cx + 4, 2, cz + 2, Furniture.get("lamp").defaultBlockState().setValue(SwitchBlock.LIT, true));
        } else {
            for (int x = -4; x <= 2; x++) for (int y = 1; y <= 3; y++) set(cx + x, y, cz - 3, Blocks.BOOKSHELF);
            set(cx - 4, 1, cz + 2, Blocks.CRAFTING_TABLE);
            set(cx - 4, 1, cz + 1, Blocks.STONECUTTER);
            set(cx, 1, cz - 1, Blocks.ENCHANTING_TABLE);
        }
    }

    // --- tržiště: pult je na sever k náměstí ---

    private void stall(Merchants.Stall stall) {
        int cx = stall.x(), cz = stall.z();
        for (int x = -2; x <= 2; x++) {
            for (int z = -1; z <= 1; z++) {
                set(cx + x, 0, cz + z, Blocks.SPRUCE_PLANKS);
                if (Math.abs(x) == 2) {
                    for (int y = 1; y <= 3; y++) if (z != 0 || y == 1) set(cx + x, y, cz + z, Blocks.SPRUCE_FENCE);
                } else if (z == -1) {
                    set(cx + x, 1, cz + z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                } else if (z == 1) {
                    for (int y = 1; y <= 3; y++) set(cx + x, y, cz + z, Blocks.SPRUCE_PLANKS);
                }
            }
            for (int z = -2; z <= 1; z++) {
                Block wool = (x & 1) == 0 ? stall.color() : Blocks.WHITE_WOOL;
                set(cx + x, z == -2 ? 3 : 4, cz + z, wool);
            }
        }
        set(cx + 1, 1, cz, stall.workstation());
        set(cx - 1, 1, cz, Blocks.HAY_BLOCK);
        set(cx - 1, 3, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Ploty, zdi a okna se napojí na sousedy až nakonec, kdy už všechno stojí. */
    private void connect() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = 1; y <= ABOVE; y++) {
                    BlockPos pos = at(x, y, z);
                    BlockState s = level.getBlockState(pos);
                    if (s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof WallBlock || s.getBlock() instanceof StairBlock
                            || s.getBlock() instanceof TableBlock || s.getBlock() instanceof SofaBlock) {
                        level.setBlock(pos, Block.updateFromNeighbourShapes(s, level, pos), FLAGS);
                    }
                }
                // voda a láva u kraje ať se začnou chovat normálně
                BlockPos edge = at(x, 0, z);
                if (Math.max(Math.abs(x), Math.abs(z)) == RADIUS) level.updateNeighborsAt(edge, level.getBlockState(edge).getBlock());
            }
        }
    }

    // --- pomocné ---

    private void furniture(int x, int y, int z, String name, Direction facing) {
        set(x, y, z, Furniture.get(name).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
    }

    private static BlockState stairs(Block block, Direction facing, Half half) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    private BlockState stone() {
        return pick(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS).defaultBlockState();
    }

    private Block pick(Block... blocks) {
        return blocks[random.nextInt(blocks.length)];
    }

    private BlockPos at(int x, int y, int z) {
        return center.offset(x, y, z);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    private void set(int x, int y, int z, BlockState state) {
        if (Math.max(Math.abs(x), Math.abs(z)) <= RADIUS) level.setBlock(at(x, y, z), state, FLAGS);
    }
}
