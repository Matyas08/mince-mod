package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Stroj voidu: do misky se hodí surovina a z voidu možná vyletí výhra podle tabulky kořisti. */
public final class VoidMachineBlock extends Block {
    public static final int DURATION = 50;
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    /** Značka na výhře, aby ji stroj znovu nespolkl. */
    private static final String PRIZE = "mince_vyhra";
    private static final TagKey<Item> RARE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "void_rare"));
    private static final VoxelShape SHAPE = Shapes.join(Shapes.block(), box(2, 5, 2, 14, 16, 14), BooleanOp.ONLY_FIRST);
    private static final Map<BlockPos, UUID> OWNERS = new HashMap<>();

    private final Supplier<Item> input;
    /** Kolik kusů stojí jeden pokus. */
    private final int count;
    private final ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot;

    public VoidMachineBlock(Properties properties, String tier, Supplier<Item> input, int count) {
        super(properties);
        this.input = input;
        this.count = count;
        this.loot = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "void/" + tier));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level instanceof ServerLevel server && entity instanceof ItemEntity item && item.isAlive() && !state.getValue(ACTIVE)
                && item.getItem().is(input.get()) && !item.getPersistentData().getBoolean(PRIZE)) {
            if (item.getItem().getCount() < count) {
                if (item.tickCount % 40 == 0 && item.getOwner() instanceof Player p) tellCost(p);
                return;
            }
            // Kopie, aby se změna počtu poslala i klientům
            ItemStack rest = item.getItem().copy();
            rest.shrink(count);
            if (rest.isEmpty()) item.discard();
            else item.setItem(rest);
            start(server, pos, state, item.getOwner() instanceof Player p ? p : null);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(input.get()) || stack.getCount() < count) {
            if (!level.isClientSide()) tellCost(player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (state.getValue(ACTIVE)) return ItemInteractionResult.CONSUME;
        if (level instanceof ServerLevel server) {
            stack.consume(count, player);
            start(server, pos, state, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    private void tellCost(Player player) {
        player.displayClientMessage(Component.translatable("mince.void.wants", count, input.get().getDescription()), true);
    }

    private void start(ServerLevel level, BlockPos pos, BlockState state, Player owner) {
        if (owner != null) OWNERS.put(pos.immutable(), owner.getUUID());
        level.setBlockAndUpdate(pos, state.setValue(ACTIVE, true));
        level.scheduleTick(pos, this, DURATION);
        level.playSound(null, pos, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.25f, 1.6f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 60, 0.2, 0.2, 0.2, 0.08);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) return;
        level.setBlockAndUpdate(pos, state.setValue(ACTIVE, false));
        UUID owner = OWNERS.remove(pos);
        List<ItemStack> prizes = roll(level);
        if (prizes.isEmpty()) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 0.6f);
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 20, 0.15, 0.1, 0.15, 0.02);
            if (owner != null && level.getPlayerByUUID(owner) instanceof Player p) p.displayClientMessage(Component.translatable("mince.void.nothing").withStyle(ChatFormatting.DARK_PURPLE), true);
            return;
        }
        Direction front = state.getValue(FACING);
        for (ItemStack prize : prizes) {
            ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, prize,
                    front.getStepX() * 0.12, 0.38, front.getStepZ() * 0.12);
            e.getPersistentData().putBoolean(PRIZE, true);
            e.setDefaultPickUpDelay();
            e.setGlowingTag(true);
            if (owner != null) e.setTarget(owner); // prvních pár vteřin ji může sebrat jen ten, kdo platil
            level.addFreshEntity(e);
            if (prize.is(RARE) && owner != null && level.getPlayerByUUID(owner) instanceof Player p) {
                level.getServer().getPlayerList().broadcastSystemMessage(
                        Component.translatable("mince.void.rare", p.getDisplayName(), prize.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            }
        }
        level.playSound(null, pos, SoundEvents.ENDER_EYE_DEATH, SoundSource.BLOCKS, 1, 0.8f);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.15, 0.3, 0.15, 0.08);
    }

    /** Šance jsou v data/mince/loot_table/void, takže jdou měnit i datapackem. */
    public List<ItemStack> roll(ServerLevel level) {
        return level.getServer().reloadableRegistries().getLootTable(loot)
                .getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int count = state.getValue(ACTIVE) ? 6 : 1;
        for (int i = 0; i < count; i++) {
            level.addParticle(ParticleTypes.PORTAL, pos.getX() + 0.2 + 0.6 * random.nextDouble(), pos.getY() + 0.5, pos.getZ() + 0.2 + 0.6 * random.nextDouble(),
                    0, 0.4 + random.nextDouble() * 0.6, 0);
        }
    }
}
