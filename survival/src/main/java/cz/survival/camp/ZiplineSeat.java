package cz.survival.camp;

import cz.survival.Survival;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Kladka na laně. Dráhu si server i hráč počítají stejně, takže jízda neškube. */
public final class ZiplineSeat extends Entity {
    private static final EntityDataAccessor<BlockPos> FROM = SynchedEntityData.defineId(ZiplineSeat.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> TO = SynchedEntityData.defineId(ZiplineSeat.class, EntityDataSerializers.BLOCK_POS);
    /** O kolik níž visí jezdec pod lanem. */
    public static final double HANG = 2.1;
    private double way, speed = 0.12;

    public ZiplineSeat(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    ZiplineSeat(Level level, BlockPos from, BlockPos to) {
        this(Survival.SEAT.get(), level);
        entityData.set(FROM, from);
        entityData.set(TO, to);
        place(0);
        xo = getX();
        yo = getY();
        zo = getZ();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(FROM, BlockPos.ZERO).define(TO, BlockPos.ZERO);
    }

    private Vec3 from() {
        return ZiplinePostBlock.knot(entityData.get(FROM));
    }

    private Vec3 to() {
        return ZiplinePostBlock.knot(entityData.get(TO));
    }

    private void place(double t) {
        Vec3 p = ZiplinePostBlock.point(from(), to(), t);
        setPos(p.x, p.y - HANG, p.z);
    }

    @Override
    public void tick() {
        super.tick();
        double length = Math.max(1, from().distanceTo(to()));
        // Z kopce se rozjede, do kopce zpomalí, ale vždycky dojede
        double slope = (ZiplinePostBlock.point(from(), to(), Math.min(1, way + 0.02)).y - ZiplinePostBlock.point(from(), to(), way).y) / (0.02 * length);
        speed = Math.clamp(speed + 0.012 - slope * 0.05, 0.22, 1.1);
        way = Math.min(1, way + speed / length);
        place(way);
        Entity rider = getFirstPassenger();
        if (rider != null) rider.fallDistance = 0;
        if (level().isClientSide) return;
        if (tickCount % 6 == 0) playSound(SoundEvents.CHAIN_STEP, 0.6f, 0.7f + (float) speed);
        if (rider == null && tickCount > 2 || way >= 1 || !(level().getBlockEntity(entityData.get(TO)) instanceof ZiplinePostBlock.Post)) {
            ejectPassengers();
            discard();
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        if (way < 1) return position();
        // Vysadí hned za sloupem, kde je pevná zem
        BlockPos foot = entityData.get(TO).below();
        Vec3 ahead = to().subtract(from()).multiply(1, 0, 1).normalize();
        for (double d : new double[]{1.1, -1.1, 0}) {
            for (int up = 0; up <= 2; up++) {
                Vec3 p = Vec3.atBottomCenterOf(foot).add(ahead.x * d, up, ahead.z * d);
                if (level().noCollision(rider, rider.getDimensions(rider.getPose()).makeBoundingBox(p)) && !level().noCollision(rider, rider.getDimensions(rider.getPose()).makeBoundingBox(p.subtract(0, 1.2, 0)))) return p;
            }
        }
        return Vec3.atBottomCenterOf(foot.above(2));
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity rider, net.minecraft.world.entity.EntityDimensions size, float scale) {
        return Vec3.ZERO;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {}

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 96 * 96;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
