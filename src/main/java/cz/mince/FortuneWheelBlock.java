package cz.mince;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Kolo štěstí: pravým klikem se zaplatí a roztočí. V přežití nejde rozbít. */
public final class FortuneWheelBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<FortuneWheelBlock> CODEC = simpleCodec(FortuneWheelBlock::new);
    public static final BooleanProperty SPINNING = BooleanProperty.create("spinning");

    public FortuneWheelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SPINNING, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SPINNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            WheelSpins.start(serverPlayer, pos, state);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    // Naplánovaný tik se ukládá se světem, takže se kolo zastaví i po restartu serveru
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SPINNING)) level.setBlock(pos, state.setValue(SPINNING, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
