package cz.survival.tool;

import cz.survival.camp.TipItem;
import cz.survival.world.Places;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Stará mapa: při prvním použití najde nejbližší tajné místo, pak k němu v ruce ukazuje šipkou. */
public final class OldMapItem extends TipItem {
    private static final Map<UUID, Places.Search> SEARCHES = new HashMap<>();

    public OldMapItem(Properties p) {
        super(p, "survival.map.tip");
    }

    public static void forget(UUID player) {
        SEARCHES.remove(player);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.success(stack);
        if (level.dimension() != Level.OVERWORLD) {
            p.sendSystemMessage(Component.translatable("survival.map.world").withStyle(ChatFormatting.GRAY));
            return InteractionResultHolder.consume(stack);
        }
        CompoundTag tag = tag(stack);
        if (tag.contains("druh")) tell(p, tag);
        else if (!SEARCHES.containsKey(p.getUUID())) {
            boolean cabin = level.random.nextInt(3) == 0;
            SEARCHES.put(p.getUUID(), new Places.Search(p.serverLevel(), p.blockPosition(), cabin ? new int[]{Places.CABIN, Places.CRYSTAL} : new int[]{Places.CRYSTAL, Places.CABIN}));
        }
        return InteractionResultHolder.consume(stack);
    }

    private static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void tell(ServerPlayer p, CompoundTag tag) {
        BlockPos to = BlockPos.of(tag.getLong("kde"));
        int kind = tag.getInt("druh");
        Component depth = kind == Places.CRYSTAL ? Component.translatable("survival.map.depth", to.getY()) : Component.empty();
        p.sendSystemMessage(Component.translatable("survival.map.found", Component.translatable("survival.place." + kind), to.getX(), to.getZ(), depth).withStyle(ChatFormatting.GOLD));
    }

    /** Hledá se jen s mapou v ruce. */
    private static void search(ItemStack stack, ServerPlayer p, Places.Search search) {
        if (p.tickCount % 10 == 0) p.displayClientMessage(Component.translatable("survival.map.search").withStyle(ChatFormatting.GRAY), true);
        if (!search.tick()) return;
        SEARCHES.remove(p.getUUID());
        if (search.found == null) {
            p.sendSystemMessage(Component.translatable("survival.map.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        CompoundTag tag = tag(stack);
        tag.putInt("druh", search.kind);
        tag.putLong("kde", search.found.asLong());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 1, 1);
        tell(p, tag);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity who, int slot, boolean selected) {
        if (!selected || !(who instanceof ServerPlayer p) || level.dimension() != Level.OVERWORLD) return;
        Places.Search search = SEARCHES.get(p.getUUID());
        if (search != null && !tag(stack).contains("druh")) search(stack, p, search);
        if (p.tickCount % 10 != 0) return;
        CompoundTag tag = tag(stack);
        if (!tag.contains("druh")) return;
        Vec3 way = Vec3.atCenterOf(BlockPos.of(tag.getLong("kde"))).subtract(p.position());
        int far = (int) way.horizontalDistance();
        if (far < 12 && Math.abs(way.y) < 20) p.displayClientMessage(Component.translatable("survival.map.here").withStyle(ChatFormatting.GREEN), true);
        else p.displayClientMessage(Component.translatable("survival.map.arrow", far < 12 ? way.y < 0 ? "⬇⬇" : "⬆⬆" : arrow(way, p.getYRot()), far < 12 ? (int) Math.abs(way.y) : far).withStyle(ChatFormatting.GOLD), true);
    }

    public static String arrow(Vec3 way, float yaw) {
        double turn = Math.toDegrees(Math.atan2(-way.x, way.z)) - yaw;
        return String.valueOf("⬆⬈➡⬊⬇⬋⬅⬉".charAt(Math.floorMod(Math.round(turn / 45), 8)));
    }
}
