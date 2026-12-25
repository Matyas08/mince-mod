package cz.mince.pets;

import cz.mince.MinceMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.EnumSet;
import java.util.function.Predicate;

/** Chování ochočených psů a koček: hlazení, tulení, spaní v pelíšku a jídlo z misky. */
public final class PetEvents {
    private PetEvents() {}

    private static boolean isPet(Object entity) {
        return entity instanceof Wolf || entity instanceof Cat;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && isPet(event.getEntity())) {
            TamableAnimal pet = (TamableAnimal) event.getEntity();
            pet.goalSelector.addGoal(4, new EatGoal(pet));
            pet.goalSelector.addGoal(5, new SleepGoal(pet));
            pet.goalSelector.addGoal(5, new CuddleGoal(pet));
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!isPet(event.getTarget())) return;
        TamableAnimal pet = (TamableAnimal) event.getTarget();
        Player player = event.getEntity();
        if (!pet.isTame()) return;
        ItemStack stack = event.getItemStack();
        boolean feed = stack.is(MinceMod.PET_FOOD.get());
        boolean stroke = stack.isEmpty() && player.isSecondaryUseActive() && event.getHand() == InteractionHand.MAIN_HAND;
        if (!feed && !stroke) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide()) return;
        if (feed) {
            stack.consume(1, player);
            eat(pet);
        } else {
            happy(pet, 3);
            pet.heal(1);
        }
    }

    static void eat(TamableAnimal pet) {
        pet.heal(6);
        pet.level().playSound(null, pet.blockPosition(), pet instanceof Cat ? SoundEvents.CAT_EAT : SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.6f, 1.3f);
        if (pet.isBaby()) pet.ageUp(600);
        hearts(pet, 5);
    }

    static void happy(TamableAnimal pet, int hearts) {
        pet.playSound(pet instanceof Cat ? SoundEvents.CAT_PURR : SoundEvents.WOLF_PANT, 0.7f, pet.isBaby() ? 1.5f : 1);
        hearts(pet, hearts);
    }

    private static void hearts(TamableAnimal pet, int count) {
        ((ServerLevel) pet.level()).sendParticles(ParticleTypes.HEART, pet.getX(), pet.getY() + pet.getBbHeight() + 0.2, pet.getZ(), count, 0.3, 0.2, 0.3, 0);
    }

    static boolean free(TamableAnimal pet) {
        return pet.isTame() && !pet.isOrderedToSit() && !pet.isPassenger() && !pet.isLeashed() && !pet.isInWater()
                && pet.getTarget() == null && pet.hurtTime == 0 && !pet.isInLove();
    }

    /** Společné: dojít na místo a něco tam chvíli dělat. */
    private abstract static class GoTo extends Goal {
        final TamableAnimal pet;
        int cooldown, age, there;

        GoTo(TamableAnimal pet) {
            this.pet = pet;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        /** Hledání bloku je drahé, proto jen občas. */
        boolean due(int every) {
            if (!free(pet) || --cooldown > 0) return false;
            cooldown = reducedTickDelay(every + pet.getRandom().nextInt(every));
            return true;
        }

        BlockPos find(Predicate<BlockState> what) {
            return BlockPos.findClosestMatch(pet.blockPosition(), 10, 3, p -> what.test(pet.level().getBlockState(p))).orElse(null);
        }

        boolean walk(Vec3 target, double reach) {
            age++;
            double dx = target.x - pet.getX(), dz = target.z - pet.getZ();
            if (dx * dx + dz * dz <= reach * reach && Math.abs(target.y - pet.getY()) < 1.3) {
                pet.getNavigation().stop();
                there++;
                return true;
            }
            if (age % 10 == 1) pet.getNavigation().moveTo(target.x, target.y, target.z, 1);
            return false;
        }

        @Override public void start() { age = there = 0; }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void stop() {
            if (!pet.isOrderedToSit()) pet.setInSittingPose(false);
            pet.getNavigation().stop();
        }
    }

    private static final class SleepGoal extends GoTo {
        private BlockPos bed;

        SleepGoal(TamableAnimal pet) {
            super(pet);
        }

        private boolean isBed(BlockPos p) {
            return pet.level().getBlockState(p).getBlock() instanceof PetBedBlock;
        }

        private boolean ownerNear() {
            LivingEntity owner = pet.getOwner();
            return owner == null || owner.distanceToSqr(pet) < 24 * 24;
        }

        @Override
        public boolean canUse() {
            if (!due(60) || !ownerNear() || pet.level().isDay() && pet.getRandom().nextInt(6) != 0) return false;
            bed = BlockPos.findClosestMatch(pet.blockPosition(), 10, 3, p -> isBed(p)
                    && pet.level().getEntitiesOfClass(TamableAnimal.class, new net.minecraft.world.phys.AABB(p), o -> o != pet).isEmpty()).orElse(null);
            return bed != null;
        }

        @Override
        public boolean canContinueToUse() {
            return free(pet) && isBed(bed) && ownerNear() && (there > 0 || age < 200) && (!pet.level().isDay() || there < 1200);
        }

        @Override
        public void tick() {
            if (there > 0) {
                there++;
                if (there % 200 == 0) hearts(pet, 1);
                if (there % 160 == 0 && pet instanceof Cat) pet.playSound(SoundEvents.CAT_PURR, 0.4f, 1);
                return;
            }
            Vec3 middle = Vec3.atBottomCenterOf(bed).add(0, 0.1875, 0);
            if (walk(middle, 1.1)) {
                var facing = pet.level().getBlockState(bed).getValue(PetBedBlock.FACING);
                pet.moveTo(middle.x, middle.y, middle.z, facing.toYRot(), 0);
                pet.setYBodyRot(facing.toYRot());
                pet.setYHeadRot(facing.toYRot());
                pet.setInSittingPose(true);
            }
        }
    }

    private static final class CuddleGoal extends GoTo {
        private LivingEntity friend;

        CuddleGoal(TamableAnimal pet) {
            super(pet);
        }

        private static boolean still(LivingEntity e) {
            return e.isPassenger() || e.isSleeping() || e.getDeltaMovement().horizontalDistanceSqr() < 0.001 && e.onGround();
        }

        @Override
        public boolean canUse() {
            if (!due(200)) return false;
            LivingEntity owner = pet.getOwner();
            if (owner != null && !owner.isSpectator() && owner.distanceToSqr(pet) < 64 && still(owner)) {
                friend = owner;
                return true;
            }
            friend = pet.level().getEntitiesOfClass(TamableAnimal.class, pet.getBoundingBox().inflate(8, 2, 8),
                    o -> o != pet && isPet(o) && o.isTame() && pet.getOwnerUUID() != null && pet.getOwnerUUID().equals(o.getOwnerUUID()) && still(o)).stream().findFirst().orElse(null);
            return friend != null;
        }

        @Override
        public boolean canContinueToUse() {
            return free(pet) && friend.isAlive() && friend.distanceToSqr(pet) < 100 && there < 300 && (there > 0 || age < 160);
        }

        @Override
        public void tick() {
            pet.getLookControl().setLookAt(friend, 30, 30);
            boolean close = walk(friend.position(), 0.55 + friend.getBbWidth() / 2 + pet.getBbWidth() / 2);
            pet.setInSittingPose(close);
            if (pet instanceof Wolf wolf) wolf.setIsInterested(close && there % 100 < 60);
            if (close && there % 80 == 5) happy(pet, 2);
        }

        @Override
        public void stop() {
            super.stop();
            if (pet instanceof Wolf wolf) wolf.setIsInterested(false);
        }
    }

    private static final class EatGoal extends GoTo {
        private BlockPos bowl;
        private long nextMeal;

        EatGoal(TamableAnimal pet) {
            super(pet);
        }

        private static boolean full(BlockState s) {
            return s.getBlock() instanceof FoodBowlBlock && s.getValue(FoodBowlBlock.FOOD) > 0;
        }

        @Override
        public boolean canUse() {
            if (!due(40) || pet.getHealth() >= pet.getMaxHealth() && pet.level().getGameTime() < nextMeal) return false;
            bowl = find(EatGoal::full);
            return bowl != null;
        }

        @Override
        public boolean canContinueToUse() {
            return free(pet) && age < 200 && there <= 30 && full(pet.level().getBlockState(bowl));
        }

        @Override
        public void tick() {
            Vec3 middle = Vec3.atBottomCenterOf(bowl);
            pet.getLookControl().setLookAt(middle);
            if (walk(middle, 1.3) && there == 30) {
                BlockState s = pet.level().getBlockState(bowl);
                pet.level().setBlock(bowl, s.setValue(FoodBowlBlock.FOOD, s.getValue(FoodBowlBlock.FOOD) - 1), Block.UPDATE_ALL);
                eat(pet);
                nextMeal = pet.level().getGameTime() + 6000;
            }
        }
    }
}
