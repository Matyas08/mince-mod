package cz.mince.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Consumer;

/** Drobnosti, které po kliknutí něco udělají: glóbus, korouhvička, hodiny, nástěnka a schránka. */
public final class GadgetBlock extends FurnitureBlock {
    public enum Kind { GLOBE, WEATHERVANE, CLOCK, MENU }

    private final VoxelShape north;
    private final Kind kind;
    private final Consumer<ServerPlayer> menu;

    public GadgetBlock(Properties properties, VoxelShape north, Kind kind, Consumer<ServerPlayer> menu) {
        super(kind == Kind.WEATHERVANE ? properties.randomTicks() : properties, north, 0);
        this.north = north;
        this.kind = kind;
        this.menu = menu;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new GadgetBlock(p, north, kind, menu));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            switch (kind) {
                case GLOBE, WEATHERVANE -> {
                    level.scheduleTick(pos, this, 1);
                    level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 0.7f, 1.4f);
                }
                case CLOCK -> {
                    long time = (level.getDayTime() + 6000) % 24000;
                    p.displayClientMessage(Component.translatable("mince.clock", String.format("%02d:%02d", time / 1000, time % 1000 * 60 / 1000),
                            (level.getDayTime() + 6000) / 24000 + 1).withStyle(ChatFormatting.YELLOW), true);
                }
                case MENU -> menu.accept(p);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Točí se dál s klesající pravděpodobností, takže se pokaždé zastaví jinak. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), 2);
        if (random.nextInt(10) != 0) level.scheduleTick(pos, this, 2 + random.nextInt(2));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(level.isRaining() ? 1 : 3) == 0) level.setBlock(pos, state.setValue(FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)), 2);
    }
}
