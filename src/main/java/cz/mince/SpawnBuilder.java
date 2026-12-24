package cz.mince;

import cz.mince.furniture.FridgeBlock;
import cz.mince.furniture.Furniture;
import cz.mince.furniture.SofaBlock;
import cz.mince.furniture.SwitchBlock;
import cz.mince.furniture.TableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Postaví středověké náměstí 51×51. Souřadnice jsou od středu, y = 0 je úroveň dlažby. */
final class SpawnBuilder {
    static final int RADIUS = 25;
    static final int BELOW = 8;
    static final int ABOVE = 24;
    static final int PLAZA = 11;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ServerLevel level;
    private final BlockPos center;
    private final RandomSource random;

    SpawnBuilder(ServerLevel level, BlockPos center) {
        this.level = level;
        this.center = center;
        this.random = RandomSource.create(center.asLong());
    }

    void build() {
        clearAndLevel();
        ground();
        wall();
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                tower(sx * 23, sz * 23);
                tree(sx * 6, sz * 17);
                lamp(sx * 8, sz * 8);
                lamp(sx * 4, sz * 12);
                lamp(sx * 12, sz * 4);
            }
        }
        house(-15, -15, Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, true);
        house(15, -15, Blocks.OAK_PLANKS, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, false);
        for (Merchants.Stall stall : Merchants.STALLS) stall(stall);
        wheel();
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
                int side = Math.min(Math.abs(x), Math.abs(z));
                if (d > PLAZA - 0.5 && d <= PLAZA + 0.5) set(x, 0, z, Blocks.POLISHED_ANDESITE);
                else if (d <= PLAZA) set(x, 0, z, d > 6.5 && d <= 7.5 ? Blocks.POLISHED_ANDESITE : pick(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.ANDESITE));
                else if (side <= 2) set(x, 0, z, side == 2 ? Blocks.STONE_BRICKS : pick(Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.COBBLESTONE));
                else if (z >= 9 && z <= 21 && Math.abs(x) >= 7 && Math.abs(x) <= 20) set(x, 0, z, pick(Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.GRAVEL));
                else if (z == -10 && Math.abs(x) >= 3 && Math.abs(x) <= 15) set(x, 0, z, Blocks.DIRT_PATH);
                else if (d > PLAZA + 1 && Math.abs(x) < 21 && Math.abs(z) < 21 && random.nextInt(7) == 0) {
                    set(x, 1, z, pick(Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.DANDELION));
                }
            }
        }
    }

    // --- hradby ---

    private void wall() {
        for (int i = -RADIUS; i <= RADIUS; i++) {
            for (int s : new int[]{-23, 23}) {
                wallColumn(i, s, i, true);
                wallColumn(s, i, i, false);
            }
        }
    }

    private void wallColumn(int x, int z, int along, boolean alongX) {
        int a = Math.abs(along);
        boolean gate = a <= 2;
        for (int y = gate ? 5 : 1; y <= 5; y++) set(x, y, z, stone());
        if (a == 3) for (int y = 1; y <= 7; y++) set(x, y, z, Blocks.POLISHED_ANDESITE);
        else if (gate) set(x, 6, z, stone());
        if (a == 2) {
            // zkosené rohy oblouku brány
            Direction out = alongX ? (along > 0 ? Direction.EAST : Direction.WEST) : (along > 0 ? Direction.SOUTH : Direction.NORTH);
            set(x, 4, z, stairs(Blocks.STONE_BRICK_STAIRS, out, Half.TOP));
        }
        if (a == 0) set(x, 4, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        int top = gate ? 7 : 6;
        if (a != 3 && a % 2 == 0) set(x, top, z, Blocks.STONE_BRICK_WALL);
        if (a == 3) set(x, 8, z, Blocks.LANTERN);
        if (a > 3 && a % 6 == 0 && a < 21) set(x, 7, z, Blocks.LANTERN);
    }

    private void tower(int cx, int cz) {
        for (int y = 0; y <= 9; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                    set(cx + x, y, cz + z, corner ? Blocks.POLISHED_ANDESITE.defaultBlockState() : stone());
                }
            }
        }
        for (int y = 4; y <= 7; y += 3) {
            for (Direction d : Direction.Plane.HORIZONTAL) set(cx + 2 * d.getStepX(), y, cz + 2 * d.getStepZ(), Blocks.CHISELED_STONE_BRICKS);
        }
        // jehlancová střecha
        for (int layer = 0; layer <= 2; layer++) {
            int r = 2 - layer;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    BlockState s = Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    if (r > 0 && Math.abs(z) == r) s = stairs(Blocks.DARK_OAK_STAIRS, z > 0 ? Direction.NORTH : Direction.SOUTH, Half.BOTTOM);
                    else if (r > 0 && Math.abs(x) == r) s = stairs(Blocks.DARK_OAK_STAIRS, x > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM);
                    set(cx + x, 10 + layer, cz + z, s);
                }
            }
        }
        set(cx, 13, cz, Blocks.DARK_OAK_FENCE);
        set(cx, 14, cz, Blocks.LANTERN);
    }

    // --- náměstí ---

    private void wheel() {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean inner = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                boolean corner = Math.abs(x) == 1 && Math.abs(z) == 1;
                if (!inner) continue;
                set(x, 1, z, Blocks.CHISELED_STONE_BRICKS);
                set(x, 2, z, corner ? Blocks.DARK_OAK_LOG : Blocks.GOLD_BLOCK);
                set(x, 3, z, Blocks.DARK_OAK_PLANKS);
            }
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            set(d.getStepX(), 2, d.getStepZ(), MinceMod.FORTUNE_WHEEL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d));
            for (int i = -1; i <= 1; i++) {
                int x = 2 * d.getStepX() + i * Math.abs(d.getStepZ()), z = 2 * d.getStepZ() + i * Math.abs(d.getStepX());
                set(x, 3, z, stairs(Blocks.DARK_OAK_STAIRS, d.getOpposite(), Half.BOTTOM));
            }
            set(d.getStepX(), 4, d.getStepZ(), stairs(Blocks.DARK_OAK_STAIRS, d.getOpposite(), Half.BOTTOM));
        }
        set(0, 4, 0, Blocks.GOLD_BLOCK);
        set(0, 5, 0, Blocks.LANTERN);
    }

    private void lamp(int x, int z) {
        set(x, 1, z, Blocks.STONE_BRICK_WALL);
        set(x, 2, z, Blocks.DARK_OAK_FENCE);
        set(x, 3, z, Blocks.DARK_OAK_FENCE);
        set(x, 4, z, Blocks.LANTERN);
    }

    private void benches() {
        for (int s : new int[]{-1, 1}) {
            for (int i = 5; i <= 6; i++) {
                // opěradlo je na vnější straně, sedí se čelem ke kolu
                set(s * i, 1, 8, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                set(s * i, 1, -8, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.BOTTOM));
            }
        }
    }

    private void tree(int x, int z) {
        for (int y = 1; y <= 5; y++) set(x, y, z, Blocks.OAK_LOG);
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = 4; y <= 7; y++) {
            int r = y <= 5 ? 2 : 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if ((!corner || y == 5 && random.nextBoolean()) && level.isEmptyBlock(at(x + dx, y, z + dz))) set(x + dx, y, z + dz, leaves);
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
        level.setBlock(at(x, y, z), state, FLAGS);
    }
}
