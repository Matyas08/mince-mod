package cz.mince.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Neviditelné sedátko. Zmizí, jakmile hráč vstane nebo někdo nábytek rozbije. */
public final class SeatEntity extends Entity {
    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static boolean sit(ServerLevel level, BlockPos pos, double height, Direction facing, Player player) {
        if (player.isPassenger() || !level.getEntitiesOfClass(SeatEntity.class, new AABB(pos)).isEmpty()) return false;
        SeatEntity seat = new SeatEntity(Furniture.SEAT.get(), level);
        seat.moveTo(pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5, facing.toYRot(), 0);
        level.addFreshEntity(seat);
        player.setYRot(facing.toYRot());
        if (player.startRiding(seat)) return true;
        seat.discard();
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (getPassengers().isEmpty() || !(level().getBlockState(blockPosition()).getBlock() instanceof FurnitureBlock))) discard();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // Nejdřív před sedadlo, pak do stran, nakonec nahoru na něj
        Direction front = Direction.fromYRot(getYRot());
        for (Direction d : new Direction[]{front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
            Vec3 target = Vec3.atBottomCenterOf(blockPosition().relative(d));
            if (level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(target))) return target;
        }
        return Vec3.atBottomCenterOf(blockPosition()).add(0, 1, 0);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
