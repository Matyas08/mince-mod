package cz.mince.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lampa a sporák: pravý klik zapne a vypne. */
public final class SwitchBlock extends FurnitureBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final VoxelShape north;
    private final boolean smoke;
    private final SoundEvent sound;

    public SwitchBlock(Properties properties, VoxelShape north, boolean smoke, SoundEvent sound) {
        super(properties, north, 0);
        this.north = north;
        this.smoke = smoke;
        this.sound = sound;
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new SwitchBlock(p, north, smoke, sound));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.cycle(LIT));
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.5f, state.getValue(LIT) ? 0.8f : 1.1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (smoke && state.getValue(LIT) && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + 0.4 * random.nextDouble(), pos.getY() + 1.05, pos.getZ() + 0.3 + 0.4 * random.nextDouble(), 0, 0.02, 0);
        }
    }
}
