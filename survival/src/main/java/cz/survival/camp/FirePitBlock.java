package cz.survival.camp;

import cz.survival.Content;
import cz.survival.Survival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ohniště na uhlí: každý kus vydrží pár minut, peče se na něm jako na táboráku. */
public final class FirePitBlock extends Block implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final IntegerProperty FUEL = IntegerProperty.create("fuel", 0, 4);
    /** Podle ní kreslič táboráku rozmístí jídlo. */
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);

    public FirePitBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(LIT, false).setValue(FUEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT, FUEL, FACING);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(net.minecraft.tags.ItemTags.COALS)) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            int fuel = state.getValue(FUEL);
            if (fuel == 4) {
                player.displayClientMessage(Component.translatable("survival.fire.full"), true);
                return ItemInteractionResult.CONSUME;
            }
            level.setBlock(pos, state.setValue(FUEL, fuel + 1).setValue(LIT, true), 3);
            if (!state.getValue(LIT)) level.scheduleTick(pos, this, burnTime());
            level.playSound(null, pos, fuel == 0 ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1, 1);
            stack.consume(1, player);
            return ItemInteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof Pit pit) {
            var recipe = pit.getCookableRecipe(stack);
            if (recipe.isPresent()) {
                if (!state.getValue(LIT)) {
                    player.displayClientMessage(Component.translatable("survival.fire.empty"), true);
                    return ItemInteractionResult.CONSUME;
                }
                // Na uhlí se peče dvakrát rychleji než na dřevě
                if (!level.isClientSide && pit.placeFood(player, stack, recipe.get().value().getCookingTime() / 2)) return ItemInteractionResult.SUCCESS;
                return ItemInteractionResult.CONSUME;
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static int burnTime() {
        return Survival.FIRE_MINUTES.get() * 1200;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        int left = Math.max(0, state.getValue(FUEL) - 1);
        level.setBlock(pos, state.setValue(FUEL, left).setValue(LIT, left > 0), 3);
        if (left > 0) level.scheduleTick(pos, this, burnTime());
        else level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.2f);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        // Kdo vleze do ohně, chytne a chvíli hoří; ve vodě a dešti uhasne
        if (!level.isClientSide && state.getValue(LIT) && entity instanceof LivingEntity && !entity.fireImmune()) {
            entity.igniteForSeconds(5);
            entity.hurt(level.damageSources().campfire(), 1);
        }
        super.entityInside(state, level, pos, entity);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Pit pit) Containers.dropContents(level, pos, pit.getItems());
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (!state.getValue(LIT)) return;
        if (r.nextInt(10) == 0) level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5f + r.nextFloat(), r.nextFloat() * 0.7f + 0.6f, false);
        if (r.nextInt(3) == 0) net.minecraft.world.level.block.CampfireBlock.makeParticles(level, pos, false, false);
        if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, r.nextFloat() / 2, 0.00005, r.nextFloat() / 2);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Pit(pos, state);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != Content.FIRE_PIT_ENTITY.get()) return null;
        BlockEntityTicker<CampfireBlockEntity> tick = level.isClientSide ? null : state.getValue(LIT) ? CampfireBlockEntity::cookTick : CampfireBlockEntity::cooldownTick;
        return (BlockEntityTicker<T>) tick;
    }

    /** Pečení přebírá z táboráku, jen patří k jinému bloku. */
    public static final class Pit extends CampfireBlockEntity {
        public Pit(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public BlockEntityType<?> getType() {
            return Content.FIRE_PIT_ENTITY.get();
        }

        @Override
        public boolean isValidBlockState(BlockState state) {
            return state.getBlock() instanceof FirePitBlock;
        }
    }
}
