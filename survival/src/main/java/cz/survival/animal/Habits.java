package cz.survival.animal;

import cz.survival.Content;
import cz.survival.plant.FruitBushBlock;
import cz.survival.wood.HollowLogBlock;
import cz.survival.wood.StumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.function.Predicate;

/** Zvyky zvířat. */
final class Habits {
    private Habits() {}

    private static EnumSet<Goal.Flag> all() {
        return EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP);
    }

    @Nullable
    private static BlockPos find(Critter c, int r, int h, Predicate<BlockPos> ok) {
        BlockPos best = null;
        double near = 1e9;
        for (BlockPos p : BlockPos.betweenClosed(c.blockPosition().offset(-r, -h, -r), c.blockPosition().offset(r, h, r))) {
            double d = p.distSqr(c.blockPosition());
            if (d < near && ok.test(p)) {
                near = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** Uteče před hráčem, který se neplíží. */
    static final class Shy extends AvoidEntityGoal<Player> {
        Shy(Critter c, float range, double walk, double run) {
            super(c, Player.class, range, walk, run, e -> Critter.scary(e) && !(c.isInLove()));
        }
    }

    /** Vyplašené stádo prchá, i když samo nic nevidělo. */
    static final class Alarm extends Goal {
        private final Critter c;

        Alarm(Critter c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return c.alarm > 0;
        }

        @Override
        public void start() {
            c.pose(Critter.NORMAL);
        }

        @Override
        public void tick() {
            if (!c.getNavigation().isDone()) return;
            Player p = c.level().getNearestPlayer(c, 24);
            Vec3 to = p == null ? DefaultRandomPos.getPos(c, 14, 6) : DefaultRandomPos.getPosAway(c, 16, 6, p.position());
            if (to != null) c.getNavigation().moveTo(to.x, to.y, to.z, 2.1);
        }
    }

    /** Drží se u svých. */
    static final class Herd extends Goal {
        private final Critter c;
        @Nullable private Critter friend;

        Herd(Critter c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (c.isBaby() || c.busy() || c.getRandom().nextInt(80) != 0) return false;
            friend = c.level().getEntitiesOfClass(Critter.class, c.getBoundingBox().inflate(20, 8, 20), o -> o != c && o.kind() == c.kind() && !o.isBaby()).stream().min(java.util.Comparator.comparingDouble(c::distanceToSqr)).orElse(null);
            return friend != null && friend.distanceTo(c) > 7;
        }

        @Override
        public boolean canContinueToUse() {
            return friend != null && friend.isAlive() && friend.distanceTo(c) > 4 && !c.getNavigation().isDone();
        }

        @Override
        public void start() {
            c.getNavigation().moveTo(friend, 1);
        }
    }

    static final class Graze extends Goal {
        private final Critter c;
        private int left;

        Graze(Critter c) {
            this.c = c;
            setFlags(all());
        }

        @Override
        public boolean canUse() {
            return c.alarm == 0 && c.getRandom().nextInt(120) == 0 && c.level().getBlockState(c.blockPosition().below()).is(BlockTags.DIRT);
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && c.alarm == 0;
        }

        @Override
        public void start() {
            left = 60 + c.getRandom().nextInt(120);
            c.getNavigation().stop();
            c.pose(Critter.EAT);
        }

        @Override
        public void tick() {
            left--;
            // Občas zvedne hlavu a rozhlédne se
            c.pose(left % 70 < 18 ? Critter.NORMAL : Critter.EAT);
        }

        @Override
        public void stop() {
            c.pose(Critter.NORMAL);
        }
    }

    /** Medvědice a bachyně brání mladé; medvěd nesnese nikoho těsně u sebe. */
    static final class Defend extends TargetGoal {
        private final Critter c;
        @Nullable private Player who;

        Defend(Critter c) {
            super(c, true);
            this.c = c;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (c.isBaby() || c.isInLove() || c.tickCount % 5 != 0) return false;
            who = c.level().getNearestPlayer(TargetingConditions.forCombat().range(8), c);
            if (who == null || !Critter.scary(who) && who.distanceTo(c) > 1.8) return false;
            if (c.kind() == Kind.BEAR && who.distanceTo(c) < 3.2) return true;
            return !c.level().getEntitiesOfClass(Critter.class, c.getBoundingBox().inflate(9), o -> o.kind() == c.kind() && o.isBaby()).isEmpty();
        }

        @Override
        public void start() {
            c.setTarget(who);
            super.start();
        }
    }

    /** Medvěd se napřed postaví na zadní a zařve, pak teprve útočí. */
    static final class Attack extends MeleeAttackGoal {
        private final Critter c;
        private int warn;

        Attack(Critter c, double speed) {
            super(c, speed, true);
            this.c = c;
        }

        @Override
        public boolean canUse() {
            return !c.isBaby() && super.canUse();
        }

        @Override
        public void start() {
            super.start();
            c.pose(Critter.NORMAL);
            if (c.kind() == Kind.BEAR && c.getTarget() instanceof Player) {
                warn = 28;
                c.pose(Critter.STAND);
                c.playSound(SoundEvents.POLAR_BEAR_WARNING, 1.4f, 0.8f);
            } else if (c.kind() == Kind.BOAR) c.playSound(SoundEvents.HOGLIN_ANGRY, 0.8f, 1.2f);
        }

        @Override
        public void tick() {
            LivingEntity t = c.getTarget();
            if (warn > 0 && t != null) {
                c.getNavigation().stop();
                c.getLookControl().setLookAt(t, 30, 30);
                if (--warn == 0) c.pose(Critter.NORMAL);
                return;
            }
            super.tick();
        }

        @Override
        public void stop() {
            super.stop();
            warn = 0;
            if (c.pose() == Critter.STAND) c.pose(Critter.NORMAL);
        }
    }

    /** Ježek se před dupajícím hráčem nebo šelmou stočí do klubíčka. */
    static final class Curl extends Goal {
        private final Critter c;
        private int calm;

        Curl(Critter c) {
            this.c = c;
            setFlags(all());
        }

        private boolean danger() {
            return !c.level().getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(3), e -> Critter.scary(e) || e instanceof Critter o && (o.kind() == Kind.BADGER || o.kind() == Kind.LYNX || o.kind() == Kind.BEAR)).isEmpty();
        }

        @Override
        public boolean canUse() {
            return c.tickCount % 5 == 0 && (danger() || c.getLastHurtByMob() != null && c.tickCount - c.getLastHurtByMobTimestamp() < 60);
        }

        @Override
        public boolean canContinueToUse() {
            return calm > 0;
        }

        @Override
        public void start() {
            calm = 60;
            c.getNavigation().stop();
            c.pose(Critter.SLEEP);
            c.playSound(SoundEvents.ARMADILLO_ROLL, 0.5f, 1.6f);
        }

        @Override
        public void tick() {
            calm = danger() ? 60 : calm - 1;
        }

        @Override
        public void stop() {
            c.pose(Critter.NORMAL);
        }
    }

    /** Noční zvířata přes den spí, nejradši v dutém kmeni nebo ve stínu. */
    static final class DaySleep extends Goal {
        private final Critter c;

        DaySleep(Critter c) {
            this.c = c;
            setFlags(all());
        }

        private boolean calm() {
            return c.level().isDay() && c.getTarget() == null && c.alarm == 0 && !c.isInLove() && !c.isInWater()
                    && c.level().getNearestPlayer(c.getX(), c.getY(), c.getZ(), 4, e -> e instanceof LivingEntity l && Critter.scary(l)) == null;
        }

        @Override
        public boolean canUse() {
            return c.onGround() && c.getRandom().nextInt(60) == 0 && calm();
        }

        @Override
        public boolean canContinueToUse() {
            return calm();
        }

        @Override
        public void start() {
            c.getNavigation().stop();
            c.pose(Critter.SLEEP);
        }

        @Override
        public void stop() {
            if (c.pose() == Critter.SLEEP) c.pose(Critter.NORMAL);
        }
    }

    /** Veverka vyběhne na strom, hlavně když se bojí. */
    static final class ClimbTree extends Goal {
        private final Critter c;
        @Nullable private BlockPos trunk;
        private int left;

        ClimbTree(Critter c) {
            this.c = c;
            setFlags(all());
        }

        @Override
        public boolean canUse() {
            boolean afraid = c.alarm > 0 || c.tickCount % 5 == 0 && c.level().getNearestPlayer(c.getX(), c.getY(), c.getZ(), 7, e -> e instanceof LivingEntity l && Critter.scary(l)) != null;
            if (!c.onGround() || !afraid && c.getRandom().nextInt(500) != 0) return false;
            trunk = find(c, 8, 2, p -> c.level().getBlockState(p).is(BlockTags.LOGS) && c.level().getBlockState(p.above(2)).is(BlockTags.LOGS) && c.level().getBlockState(p.below()).is(BlockTags.DIRT));
            return trunk != null;
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && trunk != null;
        }

        @Override
        public void start() {
            left = 240;
            c.getNavigation().moveTo(trunk.getX() + 0.5, trunk.getY(), trunk.getZ() + 0.5, 1.8);
        }

        @Override
        public void tick() {
            left--;
            Vec3 way = Vec3.atCenterOf(trunk).subtract(c.position()).multiply(1, 0, 1);
            if (way.length() > 1.6) {
                if (c.getNavigation().isDone()) c.getNavigation().moveTo(trunk.getX() + 0.5, trunk.getY(), trunk.getZ() + 0.5, 1.8);
                return;
            }
            c.getNavigation().stop();
            BlockPos beside = BlockPos.containing(trunk.getX() + 0.5, c.getY() + 0.3, trunk.getZ() + 0.5);
            boolean climbing = c.level().getBlockState(beside).is(BlockTags.LOGS) && left > 30 && !c.verticalCollision | c.onGround();
            Vec3 push = way.normalize().scale(0.12);
            c.setYRot((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90);
            c.yBodyRot = c.getYRot();
            // Nahoře se drží kmene, dokud strach nepomine
            c.setDeltaMovement(push.x, climbing ? 0.22 : left > 30 ? 0 : -0.15, push.z);
            c.pose(Critter.CLIMB);
            c.fallDistance = 0;
        }

        @Override
        public void stop() {
            c.pose(Critter.NORMAL);
        }
    }

    /** Každý druh má svou práci: bobr hlodá, prase ryje, medvěd češe keře, veverka zahrabává oříšky. */
    static final class Work extends Goal {
        private final Critter c;
        @Nullable private BlockPos at;
        private int left, wait;

        Work(Critter c) {
            this.c = c;
            setFlags(all());
        }

        private boolean suits(BlockPos p) {
            Level level = c.level();
            BlockState s = level.getBlockState(p);
            return switch (c.kind()) {
                case BEAR -> s.getBlock() instanceof FruitBushBlock && s.getValue(FruitBushBlock.AGE) >= 2;
                case BEAVER -> s.getBlock() instanceof StumpBlock || s.is(BlockTags.LOGS) && level.getBlockState(p.below()).is(BlockTags.DIRT);
                case BOAR, SQUIRREL -> s.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir();
                case HERON -> level.getFluidState(p).is(FluidTags.WATER) && level.isEmptyBlock(p.above()) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
                case CRAYFISH -> s.isFaceSturdy(level, p, Direction.UP) && level.getFluidState(p.above()).is(FluidTags.WATER);
                default -> false;
            };
        }

        @Override
        public boolean canUse() {
            if (--wait > 0 || c.isBaby() || c.busy() || c.alarm > 0 || c.getTarget() != null || c.getRandom().nextInt(90) != 0) return false;
            at = c.kind() == Kind.BOAR || c.kind() == Kind.SQUIRREL || c.kind() == Kind.CRAYFISH ? c.blockPosition().offset(c.getRandom().nextInt(9) - 4, -1, c.getRandom().nextInt(9) - 4) : find(c, 9, 2, this::suits);
            return at != null && suits(at);
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && c.alarm == 0 && c.getTarget() == null && at != null && suits(at);
        }

        @Override
        public void start() {
            left = 260;
            c.getNavigation().moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 1);
        }

        @Override
        public void tick() {
            left--;
            boolean here = c.position().distanceToSqr(Vec3.atCenterOf(at)) < Math.pow(1.4 + c.getBbWidth() / 2, 2);
            if (!here) {
                if (c.getNavigation().isDone()) left = Math.min(left, 20);
                return;
            }
            c.getNavigation().stop();
            c.getLookControl().setLookAt(Vec3.atCenterOf(at));
            // Volavka dlouho stojí bez hnutí a pak klovne
            boolean heron = c.kind() == Kind.HERON;
            if (left > 60) {
                if (!heron && c.pose() == Critter.NORMAL) left = 60;
                else if (heron) c.pose(left < 75 ? Critter.EAT : Critter.STAND);
            }
            if (!heron) c.pose(Critter.EAT);
            if (left == 61 && heron || left == 1 && !heron) done();
        }

        private void done() {
            Level level = c.level();
            RandomSource r = c.getRandom();
            wait = 600 + r.nextInt(1200);
            boolean change = net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(level, c);
            switch (c.kind()) {
                case BEAR -> {
                    BlockState s = level.getBlockState(at);
                    if (change) ((FruitBushBlock) s.getBlock()).pick(level, at, s, c);
                    c.heal(4);
                }
                case BEAVER -> {
                    // Kácet živé stromy by hráče zlobilo, nahlodaný kmen jen pustí třísky
                    c.playSound(SoundEvents.AXE_STRIP, 0.6f, 1.4f);
                    c.spawnAtLocation(new ItemStack(Items.STICK, 1 + r.nextInt(2)));
                }
                case BOAR -> {
                    c.playSound(SoundEvents.ROOTED_DIRT_BREAK, 0.8f, 0.8f);
                    if (r.nextInt(3) == 0) c.spawnAtLocation(new ItemStack(r.nextInt(3) == 0 ? Items.POTATO : Content.thing("boletus")));
                }
                case SQUIRREL -> {
                    BlockState nut = Content.get("hazelnut_bush").defaultBlockState();
                    boolean many = find(c, 9, 3, p -> level.getBlockState(p).is(nut.getBlock())) != null;
                    if (change && !many && r.nextInt(8) == 0 && nut.canSurvive(level, at.above())) level.setBlock(at.above(), nut, 3);
                    c.playSound(SoundEvents.ROOTED_DIRT_PLACE, 0.4f, 1.6f);
                }
                case HERON -> {
                    c.playSound(SoundEvents.GENERIC_SPLASH, 0.3f, 1.6f);
                    if (r.nextInt(5) == 0) c.spawnAtLocation(new ItemStack(Items.COD));
                    left = 0;
                }
                default -> {}
            }
        }

        @Override
        public void stop() {
            if (c.pose() == Critter.EAT || c.pose() == Critter.STAND) c.pose(Critter.NORMAL);
        }
    }

    /** Vodní zvířata se vracejí k vodě. */
    static final class NearWater extends Goal {
        private final Critter c;

        NearWater(Critter c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !c.isInWater() && !c.busy() && c.getRandom().nextInt(100) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return !c.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos w = find(c, 12, 4, p -> c.level().getFluidState(p).is(FluidTags.WATER) && c.level().isEmptyBlock(p.above()));
            if (w != null) c.getNavigation().moveTo(w.getX() + 0.5, w.getY() + 0.5, w.getZ() + 0.5, 1.1);
        }
    }

    /** Let v oblouku na jiné místo: ptáci tak prchají i přelétají mezi stromy. */
    static final class Flight extends Goal {
        private final Critter c;
        @Nullable private Vec3 from, to;
        private int age, length;

        Flight(Critter c) {
            this.c = c;
            setFlags(all());
        }

        @Override
        public boolean canUse() {
            if (c.isBaby() || !c.onGround() && !c.isInWater()) return false;
            LivingEntity prey = c.getTarget();
            if (c.kind() == Kind.OWL && prey != null && prey.distanceTo(c) > 3) {
                aim(prey.position());
                return true;
            }
            float range = c.kind() == Kind.HERON ? 10 : c.kind() == Kind.DUCK ? 6 : 4;
            Player p = c.tickCount % 5 == 0 && !c.isInLove() ? c.level().getNearestPlayer(c.getX(), c.getY(), c.getZ(), range, e -> e instanceof LivingEntity l && Critter.scary(l) && !c.isFood(l.getMainHandItem())) : null;
            boolean roam = c.getRandom().nextInt(c.kind() == Kind.OWL && !c.level().isDay() ? 300 : 1500) == 0 && c.pose() == Critter.NORMAL;
            if (p == null && c.alarm == 0 && !roam) return false;
            if (p != null) Critter.startle(c, c.kind() == Kind.DUCK ? 9 : 0);
            Vec3 spot = landing(p);
            if (spot == null) return false;
            aim(spot);
            return true;
        }

        private void aim(Vec3 spot) {
            from = c.position();
            to = spot;
            length = Math.max(16, (int) (from.distanceTo(to) * 2.6));
            age = 0;
        }

        /** Vodní pták hledá hladinu, sova korunu stromu. */
        @Nullable
        private Vec3 landing(@Nullable Player scare) {
            RandomSource r = c.getRandom();
            Vec3 fallback = null;
            for (int i = 0; i < 24; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = 12 + r.nextDouble() * 16;
                int x = (int) (c.getX() + Math.cos(a) * d), z = (int) (c.getZ() + Math.sin(a) * d);
                if (!c.level().hasChunk(x >> 4, z >> 4) || scare != null && scare.distanceToSqr(x, scare.getY(), z) < 144) continue;
                BlockPos p = c.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
                if (Math.abs(p.getY() - c.getY()) > 24) continue;
                boolean water = c.level().getFluidState(p.below()).is(FluidTags.WATER), leaves = c.level().getBlockState(p.below()).getBlock() instanceof LeavesBlock;
                Vec3 v = Vec3.atBottomCenterOf(p);
                if (c.kind() == Kind.OWL ? leaves : water) return v;
                if (!water && c.kind() == Kind.OWL || !leaves && c.kind() != Kind.OWL) fallback = v;
            }
            return fallback;
        }

        @Override
        public boolean canContinueToUse() {
            return to != null && age < length + 60 && !(age > 10 && (c.onGround() || c.isInWater()));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            c.pose(Critter.FLY);
            c.getNavigation().stop();
            c.setNoGravity(true);
            if (c.kind() != Kind.OWL) c.playSound(SoundEvents.PARROT_FLY, 1, 0.7f);
        }

        @Override
        public void tick() {
            age++;
            double t = Math.min(1, (double) age / length), height = 4 + from.distanceTo(to) * 0.12;
            Vec3 want = from.lerp(to, t).add(0, Math.sin(t * Math.PI) * height, 0);
            Vec3 v = want.subtract(c.position());
            if (v.length() > 0.75) v = v.normalize().scale(0.75);
            if (c.horizontalCollision) v = v.add(0, 0.35, 0);
            if (age > length) v = new Vec3(v.x * 0.5, -0.18, v.z * 0.5);
            c.setDeltaMovement(v);
            if (v.horizontalDistance() > 0.03) {
                c.setYRot((float) Math.toDegrees(Math.atan2(v.z, v.x)) - 90);
                c.yBodyRot = c.yHeadRot = c.getYRot();
            }
        }

        @Override
        public void stop() {
            c.setNoGravity(false);
            c.pose(Critter.NORMAL);
            c.setDeltaMovement(c.getDeltaMovement().scale(0.2));
            to = null;
        }
    }

    /** Vážka visí na místě a cuká sebou nad vodou. */
    static final class Hover extends Goal {
        private final Critter c;
        @Nullable private Vec3 to;
        private int wait;

        Hover(Critter c) {
            this.c = c;
            setFlags(all());
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            c.pose(Critter.FLY);
            RandomSource r = c.getRandom();
            if (--wait <= 0) {
                wait = 12 + r.nextInt(50);
                BlockPos water = r.nextInt(3) == 0 ? find(c, 8, 4, p -> r.nextInt(4) == 0 && c.level().getFluidState(p).is(FluidTags.WATER) && c.level().isEmptyBlock(p.above())) : null;
                to = water != null ? Vec3.atCenterOf(water).add(0, 0.8 + r.nextDouble() * 1.4, 0) : c.position().add(r.nextGaussian() * 3, r.nextGaussian() * 0.6, r.nextGaussian() * 3);
                int ground = c.level().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(to.x), (int) Math.floor(to.z));
                to = new Vec3(to.x, Math.min(to.y, ground + 3.5), to.z);
            }
            Vec3 v = to.subtract(c.position());
            double fast = Math.min(0.42, v.length() * 0.3);
            c.setDeltaMovement(v.length() < 0.15 ? new Vec3(0, Math.sin(c.tickCount * 0.3) * 0.01, 0) : v.normalize().scale(fast));
            if (v.horizontalDistance() > 0.3) {
                c.setYRot((float) Math.toDegrees(Math.atan2(v.z, v.x)) - 90);
                c.yBodyRot = c.yHeadRot = c.getYRot();
            }
        }
    }
}
