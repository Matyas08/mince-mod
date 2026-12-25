package cz.mince;

import cz.mince.furniture.Furniture;
import cz.mince.furniture.SofaBlock;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;

/** Společné nástroje stavitelů. Souřadnice jsou od středu a dají se posunout i natočit (viz within). */
abstract class Canvas {
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    final ServerLevel level;
    final BlockPos center;
    final RandomSource random;
    final int radius;
    final List<Merchants.Place> people = new ArrayList<>();
    private BlockPos origin;
    private Rotation rotation;

    Canvas(ServerLevel level, BlockPos center, int radius, Rotation rotation) {
        this.level = level;
        this.center = center;
        this.radius = radius;
        this.origin = center;
        this.rotation = rotation;
        this.random = RandomSource.create(center.asLong());
    }

    /** Natočení, při kterém kladné z míří daným směrem. */
    static Rotation towards(Direction south) {
        return switch (south) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Kreslí s počátkem v (x, z) a natočením tak, aby místní jih mířil daným směrem. */
    void within(int x, int z, Direction south, Runnable drawing) {
        BlockPos oldOrigin = origin;
        Rotation oldRotation = rotation;
        origin = at(x, 0, z);
        rotation = rotation.getRotated(towards(south));
        drawing.run();
        origin = oldOrigin;
        rotation = oldRotation;
    }

    BlockPos at(int x, int y, int z) {
        return origin.offset(new BlockPos(x, y, z).rotate(rotation));
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(at(x, y, z));
    }

    boolean empty(int x, int y, int z) {
        return level.isEmptyBlock(at(x, y, z));
    }

    /** Skutečná výška země poblízky odhadu y. */
    int surface(int x, int z, int y) {
        int h = y + 8;
        while (h > y - 12 && !get(x, h, z).isSolidRender(level, at(x, h, z))) h--;
        return h;
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    void set(int x, int y, int z, BlockState state) {
        BlockPos p = at(x, y, z);
        if (Math.max(Math.abs(p.getX() - center.getX()), Math.abs(p.getZ() - center.getZ())) <= radius) level.setBlock(p, state.rotate(rotation), FLAGS);
    }

    void furniture(int x, int y, int z, String name, Direction facing) {
        set(x, y, z, Furniture.get(name).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
    }

    /** Postava stojící na y=1 a dívající se místním směrem. */
    void person(int x, int z, Direction facing, Merchants.Role role) {
        people.add(new Merchants.Place(at(x, 1, z), rotation.rotate(facing).toYRot(), role));
    }

    static BlockState stairs(Block block, Direction facing, Half half) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    static BlockState facing(Block block, Direction facing) {
        return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
    }

    static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    static BlockState topSlab(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    BlockState bush() {
        return pick(Blocks.FLOWERING_AZALEA_LEAVES, Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    BlockState stone() {
        return pick(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS).defaultBlockState();
    }

    Block pick(Block... blocks) {
        return blocks[random.nextInt(blocks.length)];
    }

    /** Srovná celý čtverec: nad zemí prázdno až po strop, pod ní pevná půda. */
    void clearAndLevel(int top, int below) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = top - center.getY(); y >= 1; y--) if (!empty(x, y, z)) set(x, y, z, Blocks.AIR);
                set(x, 0, z, Blocks.GRASS_BLOCK);
                for (int y = -1; y >= -below; y--) {
                    if (y < -2 && get(x, y, z).isSolidRender(level, at(x, y, z))) break;
                    set(x, y, z, y > -3 ? Blocks.DIRT : Blocks.STONE);
                }
            }
        }
    }

    // --- drobné stavby ---

    void lamp(int x, int z) {
        set(x, 1, z, Blocks.POLISHED_ANDESITE);
        set(x, 2, z, Blocks.STONE_BRICK_WALL);
        for (int y = 3; y <= 5; y++) set(x, y, z, Blocks.DARK_OAK_FENCE);
        for (int s : new int[]{-1, 1}) {
            set(x + s, 5, z, Blocks.DARK_OAK_FENCE);
            set(x + s, 4, z, hanging(Blocks.LANTERN));
        }
        set(x, 6, z, Blocks.DARK_OAK_SLAB);
    }

    void garden(int cx, int cz) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -1; z <= 1; z++) {
                set(cx + x, 0, cz + z, Blocks.GRASS_BLOCK);
                if ((Math.abs(x) == 3 || z != 0) && x != 0) set(cx + x, 1, cz + z, bush());
                else set(cx + x, 1, cz + z, pick(Blocks.RED_TULIP, Blocks.PINK_TULIP, Blocks.WHITE_TULIP, Blocks.ORANGE_TULIP, Blocks.LILY_OF_THE_VALLEY));
            }
        }
    }

    void tree(int x, int z, boolean cherry) {
        int h = 6 + random.nextInt(2);
        for (int y = 1; y <= h; y++) set(x, y, z, cherry ? Blocks.CHERRY_LOG : Blocks.OAK_LOG);
        BlockState leaves = (cherry ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double d = dx * dx + dy * dy * 2.2 + dz * dz;
                    if (d <= 8.5 + random.nextInt(3) && empty(x + dx, h + dy, z + dz)) set(x + dx, h + dy, z + dz, leaves);
                }
            }
        }
    }

    /** Lavička čelem k danému směru, tři místa vedle sebe. */
    void bench(int x, int z, Direction facing) {
        Direction side = facing.getClockWise();
        for (int i = -1; i <= 1; i++) set(x + i * side.getStepX(), 1, z + i * side.getStepZ(), stairs(Blocks.SPRUCE_STAIRS, facing.getOpposite(), Half.BOTTOM));
        set(x + 2 * side.getStepX(), 1, z + 2 * side.getStepZ(), Blocks.POTTED_RED_TULIP);
        set(x - 2 * side.getStepX(), 1, z - 2 * side.getStepZ(), Blocks.POTTED_FERN);
    }

    void fountain(int cx, int cz, int r, Block rimBlock, int height) {
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > r + 0.3) continue;
                set(cx + x, 0, cz + z, Blocks.PRISMARINE_BRICKS);
                set(cx + x, 1, cz + z, d > r - 0.7 ? rimBlock : Blocks.WATER);
            }
        }
        set(cx, 1, cz, Blocks.SEA_LANTERN);
        for (int y = 2; y < height; y++) set(cx, y, cz, Blocks.STONE_BRICK_WALL);
        set(cx, height, cz, Blocks.CHISELED_STONE_BRICKS);
        set(cx, height + 1, cz, Blocks.LANTERN);
    }

    /** Vznášející se popisek. */
    void label(double x, double y, double z, String key, String color, float scale) {
        Entity e = text(level, key, color, scale);
        if (e == null) return;
        BlockPos p = at((int) Math.floor(x), 0, (int) Math.floor(z));
        e.moveTo(p.getX() + 0.5, p.getY() + y, p.getZ() + 0.5, 0, 0);
        level.addFreshEntity(e);
    }

    static Entity text(ServerLevel level, String key, String color, float scale) {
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
        Entity e = EntityType.loadEntityRecursive(tag, level, n -> n);
        if (e != null) e.addTag(Merchants.TAG);
        return e;
    }

    private static ListTag floats(float... values) {
        ListTag list = new ListTag();
        for (float v : values) list.add(FloatTag.valueOf(v));
        return list;
    }

    /** Ploty, zdi, schody a nábytek se napojí na sousedy až nakonec, kdy už všechno stojí. */
    void connect(int x1, int x2, int z1, int z2, int y1, int y2) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = y1; y <= y2; y++) {
                    BlockPos pos = at(x, y, z);
                    BlockState s = level.getBlockState(pos);
                    Block b = s.getBlock();
                    if (b instanceof CrossCollisionBlock || b instanceof WallBlock || b instanceof StairBlock || b instanceof TableBlock || b instanceof SofaBlock) {
                        level.setBlock(pos, Block.updateFromNeighbourShapes(s, level, pos), FLAGS);
                    }
                }
            }
        }
    }
}
