package cz.survival.camp;

import cz.survival.Content;
import cz.survival.Survival;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Dvoublokový sloup. Mezi dvěma sloupy jde napnout lano a přejet po něm s kladkou. */
public final class ZiplinePostBlock extends DoublePlantBlock implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);
    /** Kdo má lano uvázané u prvního sloupu. */
    private static final Map<UUID, BlockPos> TYING = new HashMap<>();

    public ZiplinePostBlock(Properties p) {
        super(p);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) return super.canSurvive(state, level, pos);
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Nullable
    private static Post post(Level level, BlockState state, BlockPos pos) {
        return level.getBlockEntity(state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos : pos.above()) instanceof Post p ? p : null;
    }

    /** Kde je lano k sloupu uvázané. */
    public static Vec3 knot(BlockPos upper) {
        return Vec3.atCenterOf(upper).add(0, 0.3, 0);
    }

    /** Bod na prověšeném laně, t od 0 do 1. */
    public static Vec3 point(Vec3 a, Vec3 b, double t) {
        return a.lerp(b, t).subtract(0, a.distanceTo(b) * 0.05 * 4 * t * (1 - t), 0);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        boolean rope = stack.is(Content.ROPE.get());
        if (!rope && !stack.is(Content.PULLEY.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        Post here = post(level, state, pos);
        if (here == null) return ItemInteractionResult.FAIL;
        if (rope) tie(stack, level, here, player);
        else ride(level, here, player);
        return ItemInteractionResult.CONSUME;
    }

    private static void say(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    private static void tie(ItemStack stack, Level level, Post here, Player player) {
        BlockPos first = TYING.get(player.getUUID()), pos = here.getBlockPos();
        if (here.other != null) {
            say(player, "survival.rope.used");
            return;
        }
        if (first == null || !(level.getBlockEntity(first) instanceof Post start) || start.other != null) {
            TYING.put(player.getUUID(), pos);
            say(player, "survival.rope.first");
            return;
        }
        TYING.remove(player.getUUID());
        String problem = first.equals(pos) ? "survival.rope.same" : link(level, start, here);
        if (problem != null) {
            say(player, problem);
            return;
        }
        stack.consume(1, player);
        level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1, 0.8f);
        say(player, "survival.rope.done");
    }

    /** Napne lano; když to nejde, vrátí proč. */
    @Nullable
    public static String link(Level level, Post a, Post b) {
        Vec3 from = knot(a.getBlockPos()), to = knot(b.getBlockPos());
        double far = from.distanceTo(to);
        if (far > Survival.ROPE_LENGTH.get()) return "survival.rope.far";
        int steps = Math.max(2, (int) (far / 4));
        for (int i = 0; i < steps; i++) {
            Vec3 p = point(from, to, i == 0 ? 0.7 / far : (double) i / steps), q = point(from, to, i == steps - 1 ? 1 - 0.7 / far : (i + 1.0) / steps);
            if (far > 2 && level.clip(new ClipContext(p, q, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() != HitResult.Type.MISS) return "survival.rope.block";
        }
        a.connect(b.getBlockPos());
        b.connect(a.getBlockPos());
        return null;
    }

    private static void ride(Level level, Post here, Player player) {
        if (here.other == null || !(level.getBlockEntity(here.other) instanceof Post)) {
            say(player, "survival.pulley.none");
            return;
        }
        if (player.isPassenger()) return;
        ZiplineSeat seat = new ZiplineSeat(level, here.getBlockPos(), here.other);
        level.addFreshEntity(seat);
        player.startRiding(seat, true);
        level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1, 1.3f);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof Post here && here.other != null) {
            popResource(level, pos, new ItemStack(Content.ROPE.get()));
            if (level.getBlockEntity(here.other) instanceof Post there) there.connect(null);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? new Post(pos, state) : null;
    }

    public static final class Post extends BlockEntity {
        @Nullable public BlockPos other;

        public Post(BlockPos pos, BlockState state) {
            super(Content.ZIPLINE_ENTITY.get(), pos, state);
        }

        void connect(@Nullable BlockPos to) {
            other = to;
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            if (other != null) tag.put("lano", NbtUtils.writeBlockPos(other));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            other = NbtUtils.readBlockPos(tag, "lano").orElse(null);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
            return saveCustomOnly(lookup);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public AABB getRenderBoundingBox() {
            return other == null ? new AABB(worldPosition) : AABB.encapsulatingFullBlocks(worldPosition, other).inflate(6);
        }
    }
}
