package cz.survival.plant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Kámen horkého pramene: nad vodou nad ním stoupá pára. */
public final class ThermalStoneBlock extends Block {
    public ThermalStoneBlock(Properties p) {
        super(p);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        BlockPos up = pos.above();
        if (!level.getFluidState(up).is(Fluids.WATER)) return;
        double x = pos.getX() + r.nextDouble(), z = pos.getZ() + r.nextDouble();
        level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, x, up.getY() + 0.1, z, 0, 0.04, 0);
        while (level.getFluidState(up).is(Fluids.WATER) && up.getY() < pos.getY() + 6) up = up.above();
        if (level.isEmptyBlock(up) && r.nextInt(2) == 0) level.addParticle(ParticleTypes.CLOUD, x, up.getY() + 0.05, z, 0, 0.03 + r.nextDouble() * 0.03, 0);
    }
}
