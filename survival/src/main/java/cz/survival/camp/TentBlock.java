package cz.survival.camp;

import cz.survival.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Stan 3×3×2. Celý ho kreslí prostřední horní kostka (část 13), ostatní jen drží tvar.
 * Část = x + 3z + 9y, z = 2 je vchod. Uvnitř zůstávají dvě volné kostky, kam patří spací pytel.
 */
public final class TentBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 17);

    public TentBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, 13));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PART);
    }

    private static boolean inside(int part) {
        return part == 4 || part == 7;
    }

    /** Poloha části; center je prostřední kostka na zemi. */
    private static BlockPos at(BlockPos center, Direction facing, int part) {
        return center.relative(facing.getCounterClockWise(), part % 3 - 1).relative(facing, part / 3 % 3 - 1).above(part / 9);
    }

    private static BlockPos center(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        Direction f = state.getValue(FACING);
        return pos.relative(f.getCounterClockWise(), 1 - part % 3).relative(f, 1 - part / 3 % 3).below(part / 9);
    }

    public static boolean fits(LevelReader level, BlockPos center, Direction facing) {
        for (int i = 0; i < 18; i++) {
            BlockPos p = at(center, facing, i);
            if (!level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()) return false;
            if (i < 9 && !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) return false;
        }
        return true;
    }

    public static void build(LevelAccessor level, BlockPos center, Direction facing) {
        BlockState tent = Content.TENT.get().defaultBlockState().setValue(FACING, facing);
        for (int i = 0; i < 18; i++) level.setBlock(at(center, facing, i), inside(i) ? Blocks.AIR.defaultBlockState() : tent.setValue(PART, i), 3);
    }

    /** Položí dovnitř spací pytel, hlavou dozadu. */
    public static boolean putBag(LevelAccessor level, BlockPos center, Direction facing) {
        BlockPos head = at(center, facing, 4), foot = at(center, facing, 7);
        if (!level.getBlockState(head).canBeReplaced() || !level.getBlockState(foot).canBeReplaced()) return false;
        BlockState bag = Content.SLEEPING_BAG.get().defaultBlockState().setValue(BedBlock.FACING, facing.getOpposite());
        level.setBlock(foot, bag, 2);
        level.setBlock(head, bag.setValue(BedBlock.PART, BedPart.HEAD), 3);
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Content.SLEEPING_BAG_ITEM.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!player.mayBuild()) return ItemInteractionResult.FAIL;
        if (!level.isClientSide && putBag(level, center(pos, state), state.getValue(FACING))) stack.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos head = at(center(pos, state), state.getValue(FACING), 4);
        BlockState bag = level.getBlockState(head);
        return bag.getBlock() instanceof SleepingBagBlock ? bag.useWithoutItem(level, player, hit.withPosition(head)) : InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        if (now.is(this) || level.isClientSide) return;
        BlockPos center = center(pos, state);
        for (int i = 0; i < 18; i++) {
            BlockPos p = at(center, state.getValue(FACING), i);
            BlockState s = level.getBlockState(p);
            if (s.is(this) && s.getValue(PART) == i && s.getValue(FACING) == state.getValue(FACING)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 35);
        }
    }

    // --- tvar: osm předloh pro vchod na jih, ostatní směry se otočí ---

    private static final VoxelShape[][] SHAPES = new VoxelShape[4][18];

    static {
        for (int d = 0; d < 4; d++) for (int i = 0; i < 18; i++) SHAPES[d][i] = shape(Direction.from2DDataValue(d), i);
    }

    private static VoxelShape shape(Direction facing, int part) {
        int x = part % 3, z = part / 3 % 3, y = part / 9;
        VoxelShape s = Shapes.empty();
        if (x == 1) s = y == 1 ? box(facing, 0, 13, 0, 16, 16, 16) : z == 0 ? box(facing, 0, 0, 0, 16, 16, 1.5) : Shapes.empty();
        else {
            boolean left = x == 0;
            s = y == 0 ? Shapes.or(side(facing, left, 0, 0, 2, 11), side(facing, left, 2, 9, 5, 14), side(facing, left, 5, 12, 9, 16)) : Shapes.or(side(facing, left, 7, 0, 12, 4), side(facing, left, 11, 3, 16, 8));
            if (z == 0) s = Shapes.or(s, y == 0 ? box(facing, 0, 0, 0, 16, 14, 1.5) : side(facing, left, 9, 0, 16, 5, 0, 1.5));
        }
        return s;
    }

    private static VoxelShape side(Direction f, boolean left, double a, double y0, double b, double y1) {
        return side(f, left, a, y0, b, y1, 0, 16);
    }

    private static VoxelShape side(Direction f, boolean left, double a, double y0, double b, double y1, double z0, double z1) {
        return left ? box(f, a, y0, z0, b, y1, z1) : box(f, 16 - b, y0, z0, 16 - a, y1, z1);
    }

    private static VoxelShape box(Direction f, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (f) {
            case NORTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            case WEST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES[s.getValue(FACING).get2DDataValue()][s.getValue(PART)];
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState s, BlockGetter l, BlockPos p) {
        return Shapes.empty();
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState s, Mirror m) {
        return s;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Content.TENT_ITEM.get());
    }
}
