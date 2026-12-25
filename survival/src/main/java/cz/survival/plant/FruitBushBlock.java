package cz.survival.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/** Keř s plody, zraje a sbírá se jako sladké bobule. Maliny a ostružiny píchají. */
public final class FruitBushBlock extends SweetBerryBushBlock {
    private final Supplier<Item> fruit;
    private final boolean thorns;

    public FruitBushBlock(Properties p, Supplier<Item> fruit, boolean thorns) {
        super(p);
        this.fruit = fruit;
        this.thorns = thorns;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int age = state.getValue(AGE);
        if (age < 2) return InteractionResult.PASS;
        if (!level.isClientSide) pick(level, pos, state, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Otrhá plody na zem, umí to i medvěd. */
    public void pick(Level level, BlockPos pos, BlockState state, Entity who) {
        popResource(level, pos, new ItemStack(fruit.get(), 1 + level.random.nextInt(2) + (state.getValue(AGE) == 3 ? 1 : 0)));
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8f + level.random.nextFloat() * 0.4f);
        BlockState now = state.setValue(AGE, 1);
        level.setBlock(pos, now, 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(who, now));
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof cz.survival.animal.Critter) return;
        entity.makeStuckInBlock(state, new Vec3(0.85, 0.8, 0.85));
        if (thorns && !level.isClientSide && state.getValue(AGE) > 0 && (Math.abs(entity.getX() - entity.xOld) > 0.003 || Math.abs(entity.getZ() - entity.zOld) > 0.003))
            entity.hurt(level.damageSources().sweetBerryBush(), 1);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader l, BlockPos p, BlockState s) {
        return new ItemStack(fruit.get());
    }
}
