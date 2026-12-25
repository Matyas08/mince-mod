package cz.mince.town;

import cz.mince.SpawnData;
import cz.mince.Voices;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Obyvatel města: prochází se po cestách, povídá si s ostatními a zdraví hráče. Neukládá se, město si ho vždy dosadí samo. */
public final class Townsperson extends PathfinderMob {
    /** Kolik je různých vzhledů; poslední dva jsou děti. */
    public static final int LOOKS = 10, KIDS_FROM = 8;
    public static final int NONE = 0, WAVE = 1, TALK = 2, LAUGH = 3;
    private static final String[] NAMES = {"Bohouš Rohlík", "Květa Povídalka", "Franta Kudykam", "Božka Drbna", "Pepa Pomalý", "Anežka Košíčková",
            "Děda Zapomněl", "Tonda Šikula", "Vašík Neposeda", "Anička Skákalka"};
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Townsperson.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GESTURE = SynchedEntityData.defineId(Townsperson.class, EntityDataSerializers.INT);

    private Entity attention;
    private int attentionTicks, gestureTicks, waveCooldown;
    boolean traveller;
    /** Jen pro kreslení: plynulý přechod do gesta. */
    public float gesture, gestureOld;
    public int shownGesture;

    public Townsperson(EntityType<? extends Townsperson> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation g) g.setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
        builder.define(GESTURE, NONE);
    }

    public int look() {
        return Math.floorMod(entityData.get(LOOK), LOOKS);
    }

    public int gestureNow() {
        return entityData.get(GESTURE);
    }

    public boolean isKid() {
        return look() >= KIDS_FROM;
    }

    public boolean isWoman() {
        return switch (look()) {
            case 1, 3, 5, 9 -> true;
            default -> false;
        };
    }

    public void setLook(int look) {
        entityData.set(LOOK, look);
        setCustomName(net.minecraft.network.chat.Component.literal(NAMES[look()]));
        if (isKid()) getAttribute(Attributes.SCALE).setBaseValue(0.62);
        Item prop = switch (look()) {
            case 0 -> Items.BREAD;
            case 1 -> Items.POPPY;
            case 5 -> Items.APPLE;
            case 6 -> Items.STICK;
            case 7 -> Items.IRON_AXE;
            default -> Items.AIR;
        };
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(prop));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true));
        goalSelector.addGoal(1, new AttentionGoal());
        goalSelector.addGoal(2, new MeetGoal());
        goalSelector.addGoal(3, new TravelGoal());
        goalSelector.addGoal(3, new VisitGoal());
        goalSelector.addGoal(4, new Wander());
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    /** Nejradši má dlažbu, trávě a květinám se spíš vyhýbá. */
    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return paved(level.getBlockState(pos.below())) || paved(level.getBlockState(pos)) ? 10 : -0.5f;
    }

    static boolean paved(BlockState s) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return !id.endsWith("_wall") && !id.endsWith("_stairs") && (id.contains("cobblestone") || id.contains("stone_brick") || id.contains("andesite")
                || id.equals("gravel") || id.equals("bricks") || id.equals("dirt_path"));
    }

    void act(int gesture, int ticks) {
        entityData.set(GESTURE, gesture);
        gestureTicks = ticks;
    }

    /** Předvede gesto. */
    public void show(int gesture) {
        act(gesture, 200);
    }

    void attend(Entity who, int ticks) {
        attention = who;
        attentionTicks = ticks;
    }

    boolean busy() {
        return attentionTicks > 0;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (attentionTicks > 0 && (--attentionTicks == 0 || !attention.isAlive())) {
            attentionTicks = 0;
            attention = null;
        }
        if (gestureTicks > 0 && --gestureTicks == 0) entityData.set(GESTURE, NONE);
        if (waveCooldown > 0) waveCooldown--;
        else if (tickCount % 20 == 0 && !busy()) {
            Player near = level().getNearestPlayer(this, 6);
            if (near != null && !near.isSpectator() && hasLineOfSight(near)) {
                waveCooldown = 1200 + random.nextInt(1200);
                attend(near, 45);
                act(WAVE, 40);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        int now = gestureNow();
        gestureOld = gesture;
        if (now != NONE && (gesture <= 0 || shownGesture == now)) {
            shownGesture = now;
            gesture = Math.min(1, gesture + 0.12f);
        } else gesture = Math.max(0, gesture - 0.12f);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide() && Voices.speak(this)) {
            attend(player, 80);
            act(random.nextInt(3) == 0 ? LAUGH : TALK, 75);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void dropAllDeathLoot(net.minecraft.server.level.ServerLevel level, DamageSource source) {}

    /** Stojí a dívá se na toho, s kým právě mluví. */
    private final class AttentionGoal extends Goal {
        AttentionGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return attentionTicks > 0;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (attention != null) getLookControl().setLookAt(attention, 20, 30);
        }
    }

    /** Občas dojde k sousedovi a chvíli si povídají. */
    private final class MeetGoal extends Goal {
        private Townsperson other;
        private int walking;

        MeetGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (random.nextInt(reducedTickDelay(300)) != 0) return false;
            List<Townsperson> near = level().getEntitiesOfClass(Townsperson.class, getBoundingBox().inflate(9, 2, 9), t -> t != Townsperson.this && !t.busy() && t.isKid() == isKid());
            other = near.isEmpty() ? null : near.get(random.nextInt(near.size()));
            return other != null;
        }

        @Override
        public void start() {
            walking = 0;
            other.attend(Townsperson.this, 160);
        }

        @Override
        public boolean canContinueToUse() {
            return !busy() && other.isAlive() && walking < 140;
        }

        @Override
        public void tick() {
            walking++;
            getLookControl().setLookAt(other, 20, 30);
            if (distanceToSqr(other) > 2.6) {
                if (walking % 10 == 1) getNavigation().moveTo(other, 1);
                return;
            }
            int time = 140 + random.nextInt(140);
            attend(other, time);
            other.attend(Townsperson.this, time);
            act(TALK, time / 2);
            other.act(random.nextInt(3) == 0 ? LAUGH : NONE, time / 2);
        }
    }

    /** Občas zajde do některého domu, chvíli tam pobude a zase vyjde. Vyrušení rozhovorem návštěvu jen přeruší. */
    private final class VisitGoal extends Goal {
        private static final int TO_DOOR = 1, ENTER = 2, INSIDE = 3, LEAVE = 4;
        private int phase, time, stay;
        private BlockPos outside, inside;

        VisitGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (traveller) return false;
            if (phase > 0) return true;
            if (random.nextInt(reducedTickDelay(700)) != 0) return false;
            SpawnData data = SpawnData.get((net.minecraft.server.level.ServerLevel) level());
            TownLife.House house = data.center() == null || !data.center().equals(getRestrictCenter()) ? null : TownLife.house(data, blockPosition(), random);
            if (house == null) return false;
            outside = house.outside();
            inside = house.inside();
            next(TO_DOOR);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return phase > 0;
        }

        private void next(int to) {
            phase = to;
            time = 0;
        }

        private boolean reached(BlockPos to) {
            Vec3 target = Vec3.atBottomCenterOf(to);
            if (position().distanceToSqr(target) < 1) return true;
            if (getNavigation().isDone() || time % 20 == 1) getNavigation().moveTo(getNavigation().createPath(to, 0), 1);
            return false;
        }

        @Override
        public void tick() {
            if (++time > 400 && phase != INSIDE) { // cesta se nepovedla
                phase = 0;
                return;
            }
            switch (phase) {
                case TO_DOOR -> {
                    if (reached(outside)) next(ENTER);
                }
                case ENTER -> {
                    if (reached(inside)) {
                        stay = 200 + random.nextInt(400);
                        getNavigation().stop();
                        next(INSIDE);
                    }
                }
                case INSIDE -> {
                    if (time > stay) next(LEAVE);
                }
                case LEAVE -> {
                    if (reached(outside)) phase = 0;
                }
                default -> phase = 0;
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    /** Pocestní chodí sem a tam mezi městem a náměstím. */
    private final class TravelGoal extends Goal {
        private boolean toMarket;
        private int pause, stuck;

        TravelGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!traveller || --pause > 0) return false;
            pause = 0;
            return true;
        }

        @Override
        public void start() {
            stuck = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return pause == 0;
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) return;
            SpawnData data = SpawnData.get((net.minecraft.server.level.ServerLevel) level());
            if (data.center() == null || data.market() == null) return;
            Vec3 a = Vec3.atBottomCenterOf(data.center().above()), b = Vec3.atBottomCenterOf(data.market().above());
            Vec3 way = b.subtract(a).multiply(1, 0, 1);
            double length = way.length(), done = position().subtract(a).dot(way) / length;
            double next = done + (toMarket ? 9 : -9);
            if (toMarket ? next > length - 9 : next < 16) {
                toMarket = !toMarket;
                pause = reducedTickDelay(200 + random.nextInt(400));
                return;
            }
            Vec3 side = new Vec3(-way.z, 0, way.x).normalize().scale(random.nextDouble() * 3 - 1.5);
            Vec3 to = a.add(way.scale(next / length)).add(side);
            int y = TownLife.floor(level(), (int) Math.floor(to.x), blockPosition().getY(), (int) Math.floor(to.z), 7);
            if (y == Integer.MIN_VALUE || !getNavigation().moveTo(to.x, y, to.z, 1)) {
                if (++stuck > 5) {
                    toMarket = !toMarket;
                    pause = reducedTickDelay(100);
                }
            } else stuck = 0;
        }
    }

    private final class Wander extends RandomStrollGoal {
        Wander() {
            super(Townsperson.this, 1, 90);
        }

        @Override
        public boolean canUse() {
            if (traveller) return false;
            setInterval(isKid() ? 25 : 90);
            return super.canUse();
        }

        @Override
        public void start() {
            mob.getNavigation().moveTo(wantedX, wantedY, wantedZ, isKid() ? 1.5 : 0.9 + (look() % 3) * 0.08);
        }
    }
}
