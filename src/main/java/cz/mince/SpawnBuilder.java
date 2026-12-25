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
import cz.mince.pets.FoodBowlBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BedPart;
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

/** Postaví středověké městečko 95×95 s velkým kolem štěstí a chrámem voidu. Souřadnice jsou od středu, y = 0 je úroveň dlažby. */
final class SpawnBuilder extends Canvas {
    static final int RADIUS = 47;
    static final int BELOW = 8;
    static final int ABOVE = 34;
    static final int PLAZA = 18;
    /** Vnější líc hradeb od středu. */
    private static final int WALL = 45;

    // velké kolo: střed kotouče a 16 lamp po obvodu, po směru hodin odshora
    private static final int WHEEL_Y = 10;
    static final int WHEEL_VERSION = 2;
    private static final int[][] LAMPS = {{0, 5}, {2, 5}, {4, 4}, {5, 2}, {5, 0}, {5, -2}, {4, -4}, {2, -5}, {0, -5}, {-2, -5}, {-4, -4}, {-5, -2}, {-5, 0}, {-5, 2}, {-4, 4}, {-2, 5}};
    // chrám voidu
    static final int TEMPLE_Z = -26;

    /** Kudy se jde na náměstí; na té straně je u brány cedule. */
    private final Direction exit;

    SpawnBuilder(ServerLevel level, BlockPos center, Direction exit) {
        super(level, center, RADIUS, Rotation.NONE);
        this.exit = exit;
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
            for (int x = 1; x <= 6; x++) wires.add(center.offset(s * x, 2, 3));
            for (int z = 2; z >= -4; z--) wires.add(center.offset(s * 6, 2, z));
            for (int x = 5; x >= 1; x--) if (x != 4) wires.add(center.offset(s * x, 2, -4));
        }
        wires.add(center.offset(0, 2, 3));
        return wires;
    }

    void build(int top) {
        clearAndLevel(top, BELOW);
        ground();
        wall();
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                tower(sx * 43, sz * 43);
                lamp(sx * 11, sz * 13);
                if (sz > 0) lamp(sx * 5, 22);
                lamp(sx * 20, sz * 5);
                lamp(sx * 30, sz * 5);
                lamp(sx * 5, sz * 34);
                lamp(sx * 26, sz * 13);
                garden(sx * 23, sz * 9);
                garden(sx * 34, sz * 9);
                tree(sx * 15, sz * 38, sz > 0);
                tree(sx * 39, sz * 35, sz < 0);
            }
            tree(sx * 27, -37, false);
            fountain(sx * 13, 8, 2, Blocks.POLISHED_ANDESITE, 3);
            bench(sx * 6, 14, Direction.NORTH);
        }
        within(-20, -25, Direction.SOUTH, () -> house(Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, this::tavern));
        within(20, -25, Direction.SOUTH, () -> house(Blocks.OAK_PLANKS, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, this::library));
        within(-34, -25, Direction.SOUTH, () -> house(Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, () -> home("green")));
        within(34, -25, Direction.SOUTH, () -> house(Blocks.WHITE_TERRACOTTA, Blocks.BRICK_STAIRS, Blocks.BRICKS, () -> home("blue")));
        within(-20, 26, Direction.NORTH, this::postOffice);
        within(-34, 27, Direction.NORTH, this::treasureHut);
        within(20, 27, Direction.NORTH, this::wizardTower);
        within(34, 26, Direction.NORTH, () -> house(Blocks.YELLOW_TERRACOTTA, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, () -> home("red")));
        pond(-28, 38);
        gazebo(28, 38);
        within(8, 20, Direction.NORTH, this::noticeBoard);
        wheel();
        temple();
        signpost();
        connect(-RADIUS, RADIUS, -RADIUS, RADIUS, 1, ABOVE);
        labels();
    }

    // --- terén ---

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
                } else if (az >= 18 && az <= 19 && ax <= 38 || az == 20 && (ax >= 19 && ax <= 21 || ax >= 33 && ax <= 35) || ax >= 27 && ax <= 28 && az <= 18) {
                    // příčné ulice k domům
                    set(x, 0, z, pick(Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.ANDESITE));
                } else if (z >= 32 && ax >= 4 && ax <= 33 && z <= 33) {
                    set(x, 0, z, pick(Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.GRAVEL));
                } else if (ax < 41 && az < 41) {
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
            for (int i = -41; i <= 41; i++) {
                int a = Math.abs(i);
                boolean gate = road && a <= 3;
                for (int depth = WALL - 1; depth <= WALL; depth++) {
                    for (int y = gate ? 6 : 1; y <= 7; y++) wallSet(out, along, i, depth, y, stone(y));
                }
                if (gate) {
                    if (a == 3) for (int depth = WALL - 1; depth <= WALL; depth++) wallSet(out, along, i, depth, 5, stairs(Blocks.STONE_BRICK_STAIRS, i > 0 ? along : along.getOpposite(), Half.TOP));
                    wallSet(out, along, i, WALL, 5 - (a == 3 ? 5 : 0), a == 3 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState());
                    for (int y = 8; y <= 9; y++) wallSet(out, along, i, WALL, y, stone(y));
                    if (a % 2 == 1) wallSet(out, along, i, WALL, 10, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    if (i == 0) wallSet(out, along, i, WALL - 1, 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    continue;
                }
                // ochoz: zábradlí a cimbuří venku
                wallSet(out, along, i, WALL + 1, 7, stairs(Blocks.STONE_BRICK_STAIRS, out.getOpposite(), Half.TOP));
                wallSet(out, along, i, WALL + 1, 8, stone(8));
                if (a % 3 != 0) wallSet(out, along, i, WALL + 1, 9, Blocks.STONE_BRICKS.defaultBlockState());
                if (a % 6 == 4) {
                    // opěrný pilíř s korouhví a lucernou
                    for (int y = 1; y <= 5; y++) wallSet(out, along, i, WALL - 2, y, y == 1 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : stone(y));
                    wallSet(out, along, i, WALL - 2, 6, stairs(Blocks.STONE_BRICK_STAIRS, out, Half.BOTTOM));
                    wallSet(out, along, i, WALL - 1, 8, Blocks.LANTERN.defaultBlockState());
                } else if (a % 6 == 1 && a > 4) {
                    wallSet(out, along, i, WALL - 2, 5, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out.getOpposite()));
                }
            }
            if (road) {
                for (int s : new int[]{-1, 1}) {
                    for (int y = 1; y <= 11; y++) {
                        for (int depth = WALL - 2; depth <= WALL + 1; depth++) for (int w = 4; w <= 5; w++) wallSet(out, along, s * w, depth, y, y == 6 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : stone(y));
                    }
                    for (int depth = WALL - 2; depth <= WALL + 1; depth++) for (int w = 4; w <= 5; w++) wallSet(out, along, s * w, depth, 12, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    wallSet(out, along, s * 4, WALL - 2, 13, Blocks.LANTERN.defaultBlockState());
                    wallSet(out, along, s * 4, WALL - 3, 8, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out.getOpposite()));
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

    /** Stojí tu ještě původní větší kolo? */
    static boolean oldWheel(ServerLevel level, BlockPos center) {
        return level.getBlockState(center.offset(0, 11, 0)).is(Blocks.GOLD_BLOCK) && level.getBlockState(center.offset(0, 17, 0)).is(Blocks.REDSTONE_LAMP)
                && level.getBlockState(center.offset(6, 11, 0)).is(Blocks.REDSTONE_LAMP);
    }

    /** Nahradí v hotovém městě původní velké kolo menším. */
    void replaceWheel() {
        for (int x = -9; x <= 9; x++) for (int z = -5; z <= 5; z++) for (int y = 20; y >= 1; y--) set(x, y, z, Blocks.AIR);
        wheel();
        connect(-10, 10, -6, 6, 1, 20);
    }

    private void wheel() {
        // podstavec se schody dopředu
        for (int x = -8; x <= 8; x++) {
            for (int z = -5; z <= 4; z++) {
                boolean edge = Math.abs(x) == 8 || z == -5 || z == 4;
                set(x, 1, z, edge ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_DEEPSLATE);
            }
            set(x, 1, 5, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH, Half.BOTTOM));
        }
        // kotouč
        for (int x = -7; x <= 7; x++) {
            for (int y = -7; y <= 7; y++) {
                double d = Math.sqrt(x * x + y * y);
                if (d <= 5.7) {
                    int segment = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(x, y)) / 22.5), 16);
                    set(x, WHEEL_Y + y, 0, d < 1.5 ? Blocks.GOLD_BLOCK : Prize.SEGMENTS.get(segment).color);
                } else if (d <= 6.7) {
                    set(x, WHEEL_Y + y, 0, (x + y & 1) == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
                }
                if (d <= 6.7 && (d > 5.2 || x == 0 || y == 0)) set(x, WHEEL_Y + y, -1, Blocks.DARK_OAK_PLANKS);
            }
        }
        for (int[] l : LAMPS) set(l[0], WHEEL_Y + l[1], 0, Blocks.REDSTONE_LAMP);
        set(0, WHEEL_Y, 1, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        set(0, WHEEL_Y + 7, 0, Blocks.GOLD_BLOCK);
        set(0, WHEEL_Y + 8, 0, Blocks.LANTERN);
        // nosné sloupy a hřídel vzadu
        for (int s : new int[]{-1, 1}) {
            for (int y = 2; y <= WHEEL_Y + 3; y++) {
                set(s * 8, y, 0, y % 4 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
                set(s * 8, y, -1, Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
            set(s * 8, WHEEL_Y + 4, 0, Blocks.POLISHED_BLACKSTONE_WALL);
            set(s * 8, WHEEL_Y + 5, 0, Blocks.LANTERN);
            for (int x = 1; x <= 8; x++) set(s * x, WHEEL_Y, -2, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int y = 2; y < WHEEL_Y; y++) set(s * 8, y, -2, y % 3 == 0 ? Blocks.CHAIN : Blocks.POLISHED_BLACKSTONE_WALL);
            set(s * 7, 2, 4, Blocks.POLISHED_BLACKSTONE_WALL);
            set(s * 7, 3, 4, Blocks.SOUL_LANTERN);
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
        for (int y = 7; y <= 14 && empty(x, y, TEMPLE_Z + z); y++) set(x, y, TEMPLE_Z + z, Blocks.CHAIN);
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

    private void labels() {
        label(0, 4.2, 4, "mince.label.wheel", "gold", 1.4f);
        label(-5, 4.3, TEMPLE_Z, "mince.label.iron", "white", 1);
        label(5, 4.3, TEMPLE_Z, "mince.label.gold", "yellow", 1);
        label(0, 4.3, TEMPLE_Z - 5, "mince.label.diamond", "aqua", 1);
        label(0, 6.5, TEMPLE_Z + 10, "mince.label.temple", "light_purple", 1.6f);
        label(-20, 6.2, 20, "mince.label.post", "aqua", 1.4f);
        label(-34, 6.2, 20, "mince.label.hut", "yellow", 1.4f);
        label(20, 6.2, 20, "mince.label.wizard", "light_purple", 1.4f);
    }

    // --- domy: 11×9, dveře na místní jih; souřadnice jsou od středu domu ---

    private void house(Block infill, Block roofStairs, Block roofFull, Runnable inside) {
        int hx = 5, hz = 4;
        for (int x = -hx; x <= hx; x++) {
            for (int z = -hz; z <= hz; z++) {
                set(x, 0, z, Blocks.SPRUCE_PLANKS);
                boolean ex = Math.abs(x) == hx, ez = Math.abs(z) == hz;
                for (int y = 1; y <= 5; y++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (ex && ez || ez && Math.abs(x) == 2 && y < 5) s = Blocks.SPRUCE_LOG.defaultBlockState();
                    else if ((ex || ez) && y == 5) s = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, ez ? Direction.Axis.X : Direction.Axis.Z);
                    else if (ex || ez) {
                        boolean window = (y == 2 || y == 3) && (ez ? Math.abs(x) == 3 || Math.abs(x) == 4 : Math.abs(z) <= 1);
                        s = window ? Blocks.GLASS_PANE.defaultBlockState() : y == 1 ? stone() : infill.defaultBlockState();
                    }
                    set(x, y, z, s);
                }
            }
        }
        // sedlová střecha s hřebenem ve směru X a štíty po stranách
        for (int layer = 0; layer <= hz + 1; layer++) {
            int z = hz + 1 - layer, y = 5 + layer;
            for (int x = -hx - 1; x <= hx + 1; x++) {
                if (z == 0) {
                    set(x, y, 0, roofFull);
                } else {
                    set(x, y, z, stairs(roofStairs, Direction.NORTH, Half.BOTTOM));
                    set(x, y, -z, stairs(roofStairs, Direction.SOUTH, Half.BOTTOM));
                }
            }
            if (layer > 0) {
                for (int gz = -z + 1; gz <= z - 1; gz++) {
                    for (int sx : new int[]{-hx, hx}) set(sx, y, gz, gz == 0 && y == 7 ? Blocks.GLASS_PANE : infill);
                }
            }
        }
        // dveře
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        set(0, 1, hz, door);
        set(0, 2, hz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int sx : new int[]{-1, 1}) for (int y = 1; y <= 2; y++) set(sx, y, hz, infill);
        // komín
        for (int y = 1; y <= 12; y++) set(4, y, -3, Blocks.BRICKS);
        set(4, 13, -3, Blocks.CAMPFIRE);
        // okenice a truhlíky s květinami
        for (int sx : new int[]{-1, 1}) {
            for (int x : new int[]{3, 4}) {
                set(sx * x, 1, hz + 1, pick(Blocks.FLOWERING_AZALEA_LEAVES, Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
            }
            for (int y = 2; y <= 3; y++) {
                for (int x : new int[]{2, 5}) {
                    set(sx * x, y, hz + 1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true));
                }
            }
            set(sx, 3, hz + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        }
        // vnitřek
        for (int x : new int[]{-3, 0, 3}) {
            set(x, 5, 0, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            set(x, 4, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        inside.run();
    }

    private void tavern() {
        // kuchyň podél zadní zdi
        String[] kitchen = {"kitchen_counter", "stove", "kitchen_sink", "kitchen_counter", "fridge"};
        for (int i = 0; i < kitchen.length; i++) furniture(-4 + i, 1, -3, kitchen[i], Direction.SOUTH);
        set(0, 2, -3, facing(Furniture.get("fridge"), Direction.SOUTH).setValue(FridgeBlock.HALF, DoubleBlockHalf.UPPER));
        furniture(-4, 3, -3, "kitchen_cabinet", Direction.SOUTH);
        furniture(-1, 3, -3, "kitchen_cabinet", Direction.SOUTH);
        set(-3, 1, 1, Furniture.get("spruce_table"));
        set(-2, 1, 1, Furniture.get("spruce_table"));
        furniture(-4, 1, 1, "spruce_chair", Direction.EAST);
        furniture(-1, 1, 1, "spruce_chair", Direction.WEST);
        lounge("red");
    }

    private void lounge(String color) {
        for (int z = -1; z <= 1; z++) furniture(4, 1, z, color + "_sofa", Direction.WEST);
        set(2, 1, 0, Furniture.get("dark_oak_coffee_table"));
        furniture(4, 1, 2, "nightstand", Direction.WEST);
        set(4, 2, 2, Furniture.get("lamp").defaultBlockState().setValue(SwitchBlock.LIT, true));
    }

    private void library() {
        for (int x = -4; x <= 2; x++) for (int y = 1; y <= 3; y++) set(x, y, -3, Blocks.BOOKSHELF);
        set(-4, 1, 2, Blocks.CRAFTING_TABLE);
        set(-4, 1, 1, Blocks.STONECUTTER);
        set(0, 1, -1, Blocks.ENCHANTING_TABLE);
        furniture(3, 1, 0, "globe", Direction.WEST);
        furniture(3, 2, -2, "wall_clock", Direction.SOUTH);
    }

    private void home(String color) {
        lounge(color);
        for (int z = -3; z <= -2; z++) set(-4, 1, z, Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, z == -3 ? BedPart.HEAD : BedPart.FOOT));
        furniture(-3, 1, -3, "nightstand", Direction.SOUTH);
        furniture(-1, 1, -3, color + "_pet_bed", Direction.SOUTH);
        set(0, 1, -3, Furniture.get("food_bowl").defaultBlockState().setValue(FoodBowlBlock.FOOD, 3));
        set(-4, 1, 2, Furniture.get("oak_table"));
        furniture(-3, 1, 2, "oak_chair", Direction.WEST);
        set(-4, 2, 2, Furniture.get("jar"));
    }

    // --- zvláštní domy ---

    private void postOffice() {
        house(Blocks.WHITE_TERRACOTTA, Blocks.WARPED_STAIRS, Blocks.WARPED_PLANKS, () -> {
            // přepážka přes celou místnost, za ní pošťák a regály
            for (int x = -4; x <= 4; x++) {
                if (Math.abs(x) > 1) set(x, 1, -1, Blocks.DARK_OAK_PLANKS);
                else furniture(x, 1, -1, "post_counter", Direction.SOUTH);
                if (Math.abs(x) > 1) set(x, 2, -1, Blocks.IRON_BARS);
            }
            person(0, -2, Direction.SOUTH, Merchants.Role.POSTMASTER);
            for (int x = -4; x <= 3; x++) for (int y = 1; y <= 3; y++) if (x < -1 || x > 1 || y > 2) set(x, y, -3, x % 2 == 0 ? Blocks.BARREL : Blocks.CHISELED_BOOKSHELF);
            for (int z = 0; z <= 2; z++) furniture(-4, 1, z, "mailbox", Direction.EAST);
            furniture(4, 1, 1, "white_sofa", Direction.WEST);
            furniture(4, 1, 2, "white_sofa", Direction.WEST);
        });
        for (int s : new int[]{-1, 1}) set(s * 2, 4, 5, facing(Blocks.BLUE_WALL_BANNER, Direction.SOUTH));
        furniture(2, 1, 6, "mailbox", Direction.SOUTH);
        set(0, 11, 0, Blocks.DARK_OAK_FENCE);
        furniture(0, 12, 0, "weathervane", Direction.EAST);
    }

    /** Domek s poklady: převrácený vrak lodi s vlajkou. */
    private void treasureHut() {
        for (int z = -6; z <= 5; z++) {
            int half = z == -6 ? 1 : 4;
            for (int x = -half; x <= half; x++) {
                set(x, 0, z, (x & 1) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.STRIPPED_SPRUCE_WOOD);
                boolean end = z == -6 || z == 5 || z == -5;
                for (int y = 1; y <= 7; y++) {
                    int w = y <= 3 ? half : half - (y - 3);
                    if (w < 0 || Math.abs(x) > w) continue;
                    boolean shell = Math.abs(x) == w || y == 7 || w == 0;
                    boolean rib = Math.floorMod(z, 3) == 0;
                    if (shell || end) {
                        Block b = rib ? Blocks.DARK_OAK_WOOD : pick(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.STRIPPED_SPRUCE_WOOD);
                        if (y == 2 && Math.abs(x) == half && Math.floorMod(z, 3) == 1 && !end) b = Blocks.LIGHT_BLUE_STAINED_GLASS;
                        set(x, y, z, b);
                    } else set(x, y, z, Blocks.AIR);
                }
            }
        }
        // kýl po hřebeni
        for (int z = -7; z <= 6; z++) set(0, 8, z, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        // vchod s lucernami a lebkou
        for (int x = -1; x <= 1; x++) for (int y = 1; y <= 3; y++) set(x, y, 5, y == 3 && x != 0 ? stairs(Blocks.DARK_OAK_STAIRS, x > 0 ? Direction.EAST : Direction.WEST, Half.TOP) : Blocks.AIR.defaultBlockState());
        for (int s : new int[]{-1, 1}) {
            set(s * 2, 1, 6, Blocks.BARREL);
            set(s * 2, 2, 6, Blocks.LANTERN);
            set(s * 3, 1, 6, Furniture.get("sack"));
        }
        set(0, 5, 6, facing(Blocks.SKELETON_WALL_SKULL, Direction.SOUTH));
        for (int y = 9; y <= 13; y++) set(0, y, -1, Blocks.DARK_OAK_FENCE);
        for (int x = 1; x <= 3; x++) for (int y = 11; y <= 13; y++) set(x, y, -1, x == 2 && y == 12 ? Blocks.WHITE_WOOL : Blocks.BLACK_WOOL);
        // vnitřek: stůl s mapami, truhly a zlato
        set(-1, 1, -1, Blocks.CARTOGRAPHY_TABLE);
        set(1, 1, -1, topSlab(Blocks.DARK_OAK_SLAB));
        set(0, 1, -1, topSlab(Blocks.DARK_OAK_SLAB));
        person(0, -2, Direction.SOUTH, Merchants.Role.CAPTAIN);
        set(-2, 1, -4, facing(Blocks.CHEST, Direction.SOUTH));
        set(0, 1, -4, Blocks.GOLD_BLOCK);
        set(1, 1, -4, Blocks.RAW_GOLD_BLOCK);
        set(0, 2, -4, Blocks.GOLD_BLOCK);
        set(2, 1, -4, facing(Blocks.CHEST, Direction.SOUTH));
        furniture(3, 1, 0, "globe", Direction.WEST);
        for (int s : new int[]{-1, 1}) set(s * 3, 1, 2, Blocks.BARREL);
        for (int z : new int[]{-3, 1}) {
            set(0, 6, z, Blocks.CHAIN);
            set(0, 5, z, hanging(Blocks.LANTERN));
        }
    }

    /** Kouzelnická věž se začátečnickou truhlou. */
    private void wizardTower() {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= 5.5) {
                    boolean shell = d > 4.5;
                    set(x, 0, z, shell ? Blocks.DEEPSLATE_BRICKS : d < 1.5 ? Blocks.AMETHYST_BLOCK : (x + z & 1) == 0 ? Blocks.PURPLE_TERRACOTTA : Blocks.POLISHED_DEEPSLATE);
                    for (int y = 1; y <= 11; y++) {
                        if (shell) {
                            boolean window = (x == 0 || z == 0) && (y == 7 || y == 8 || y == 3 && z <= 0);
                            set(x, y, z, window ? Blocks.MAGENTA_STAINED_GLASS : y <= 1 ? Blocks.DEEPSLATE_BRICKS : y % 5 == 0 ? Blocks.PURPUR_BLOCK : pick(Blocks.CALCITE, Blocks.DIORITE, Blocks.CALCITE, Blocks.POLISHED_DIORITE));
                        } else set(x, y, z, y == 5 ? Blocks.DARK_OAK_PLANKS : Blocks.AIR);
                    }
                }
                for (int y = 12; y <= 23; y++) {
                    // klobouk: široká krempa a zahnutá špička
                    double r = y == 12 ? 6.4 : 5.4 - (y - 13) * 0.55;
                    int bend = y >= 21 ? y - 20 : 0;
                    double e = Math.sqrt((x - bend) * (x - bend) + z * z);
                    if (r > 0 && e <= r) set(x, y, z, y == 13 && e > r - 1.2 ? Blocks.GOLD_BLOCK : random.nextInt(14) == 0 && e > r - 1.2 ? Blocks.SEA_LANTERN : y == 12 ? Blocks.PURPLE_WOOL : pick(Blocks.PURPLE_WOOL, Blocks.PURPLE_WOOL, Blocks.PURPLE_CONCRETE));
                }
            }
        }
        // vchod
        for (int z = 4; z <= 6; z++) for (int x = -1; x <= 1; x++) for (int y = 1; y <= 3; y++) if (z < 6 && (y < 3 || x == 0)) set(x, y, z, Blocks.AIR);
        for (int s : new int[]{-1, 1}) {
            set(s * 2, 1, 6, Blocks.AMETHYST_BLOCK);
            set(s * 2, 2, 6, Blocks.SOUL_LANTERN);
        }
        // truhla, kouzelník a jeho nádobíčko
        furniture(0, 1, -1, "starter_chest", Direction.SOUTH);
        person(0, -3, Direction.SOUTH, Merchants.Role.WIZARD);
        set(-2, 1, -3, Blocks.ENCHANTING_TABLE);
        set(2, 1, -3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        for (int z = -1; z <= 1; z++) for (int y = 1; y <= 3; y++) for (int s : new int[]{-1, 1}) if (y < 3 || z == 0) set(s * 4, y, z, Blocks.BOOKSHELF);
        set(-3, 1, 2, Blocks.BREWING_STAND);
        furniture(3, 1, 2, "globe", Direction.WEST);
        set(-3, 1, -1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
        for (int s : new int[]{-1, 1}) set(s * 2, 4, 0, hanging(Blocks.SOUL_LANTERN));
        set(0, 6, 0, Blocks.AMETHYST_CLUSTER);
        set(0, 11, 0, Blocks.SEA_LANTERN);
    }

    // --- park ---

    private void pond(int cx, int cz) {
        for (int x = -6; x <= 6; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = x * x / 36.0 + z * z / 9.0;
                if (d > 1.05) continue;
                set(cx + x, 1, cz + z, Blocks.AIR);
                set(cx + x, 0, cz + z, d > 0.7 ? pick(Blocks.SAND, Blocks.GRAVEL, Blocks.MOSS_BLOCK) : Blocks.WATER);
                if (d <= 0.7) {
                    set(cx + x, -1, cz + z, d < 0.3 ? Blocks.WATER : Blocks.CLAY);
                    set(cx + x, -2, cz + z, Blocks.CLAY);
                    if (random.nextInt(7) == 0) set(cx + x, 1, cz + z, Blocks.LILY_PAD);
                }
            }
        }
        bench(cx + 9, cz, Direction.WEST);
    }

    private void gazebo(int cx, int cz) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                if (ax + az > 5) continue;
                set(cx + x, 0, cz + z, Blocks.SPRUCE_PLANKS);
                boolean edge = ax == 3 || az == 3 || ax + az == 5;
                set(cx + x, 1, cz + z, edge && !(ax <= 1) ? Blocks.SPRUCE_FENCE : Blocks.AIR);
                if (ax + az == 5) for (int y = 1; y <= 3; y++) set(cx + x, y, cz + z, Blocks.STRIPPED_SPRUCE_LOG);
                if (ax + az >= 4) set(cx + x, 4, cz + z, Blocks.DARK_OAK_SLAB);
                if (ax + az <= 4) set(cx + x, 4, cz + z, topSlab(Blocks.DARK_OAK_SLAB));
                if (ax + az <= 2) set(cx + x, 5, cz + z, Blocks.DARK_OAK_SLAB);
            }
        }
        set(cx, 3, cz, hanging(Blocks.LANTERN));
        set(cx, 1, cz, Furniture.get("oak_table"));
        furniture(cx - 1, 1, cz, "oak_chair", Direction.EAST);
        furniture(cx + 1, 1, cz, "oak_chair", Direction.WEST);
    }

    private void noticeBoard() {
        for (int s : new int[]{-1, 1}) for (int y = 1; y <= 3; y++) set(s, y, 0, Blocks.STRIPPED_SPRUCE_LOG);
        set(0, 1, 0, Blocks.SPRUCE_FENCE);
        set(0, 2, 0, Blocks.SPRUCE_PLANKS);
        set(0, 3, 0, Blocks.SPRUCE_PLANKS);
        for (int x = -1; x <= 1; x++) set(x, 4, 0, Blocks.DARK_OAK_SLAB);
        furniture(0, 2, 1, "notice_board", Direction.SOUTH);
    }

    /** Ukazatel na náměstí u správné brány. */
    private void signpost() {
        BlockPos p = BlockPos.ZERO.relative(exit, 25).relative(exit.getClockWise(), 5);
        int x = p.getX(), z = p.getZ();
        for (int y = 1; y <= 3; y++) set(x, y, z, Blocks.STRIPPED_DARK_OAK_LOG);
        set(x, 4, z, Blocks.LANTERN);
        label(x, 5.4, z, "mince.label.to_market", "gold", 1.2f);
    }
}
