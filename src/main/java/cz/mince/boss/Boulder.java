package cz.mince.boss;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;

/** Balvan, který hází Kamenný obr. Bloky neničí. */
public final class Boulder extends ThrowableItemProjectile {
    public Boulder(EntityType<? extends Boulder> type, Level level) {
        super(type, level);
    }

    Boulder(Level level, LivingEntity thrower) {
        super(Bosses.BOULDER.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.MOSSY_COBBLESTONE;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_COBBLESTONE.defaultBlockState()), getX(), getY() + 0.3, getZ(), 40, 0.7, 0.4, 0.7, 0.1);
        level.playSound(null, this, SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 2, 0.6f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.6), e -> !(e instanceof Raider))) {
            if (e.hurt(damageSources().thrown(this, getOwner()), 8)) e.knockback(0.8, getX() - e.getX(), getZ() - e.getZ());
        }
        discard();
    }
}
