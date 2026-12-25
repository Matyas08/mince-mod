package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

/** Začátečnická truhla u kouzelníka: základní výbava a k ní jedna náhodná speciální věc, každému hráči jednou. */
public final class StarterKit {
    private static final String TAKEN = "starter";

    static final List<Supplier<List<ItemStack>>> CHOICES = List.of(
            () -> List.of(new ItemStack(Items.DIAMOND_SWORD)),
            () -> List.of(new ItemStack(Items.FLINT_AND_STEEL)),
            () -> List.of(new ItemStack(Items.SADDLE)),
            () -> List.of(new ItemStack(Items.BOW), new ItemStack(Items.ARROW, 5)),
            () -> List.of(new ItemStack(Items.SPYGLASS)));

    private StarterKit() {}

    private static List<ItemStack> basics() {
        return List.of(stack(Items.STONE_SWORD, 1), stack(Items.STONE_PICKAXE, 1), stack(Items.STONE_AXE, 1), stack(Items.STONE_SHOVEL, 1),
                stack(Items.BREAD, 16), stack(Items.TORCH, 16), stack(Items.WHITE_BED, 1), stack(MinceMod.SILVER_COIN.get(), 2));
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    public static boolean taken(ServerPlayer player) {
        return PlayerStore.forever(player).getBoolean(TAKEN);
    }

    public static void open(ServerPlayer player) {
        if (taken(player)) {
            player.displayClientMessage(Component.translatable("mince.starter.taken").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            player.playNotifySound(SoundEvents.WITCH_AMBIENT, SoundSource.NEUTRAL, 0.8f, 0.8f);
            return;
        }
        give(player, player.getRandom().nextInt(CHOICES.size()));
    }

    public static boolean give(ServerPlayer player, int choice) {
        if (taken(player)) return false;
        PlayerStore.forever(player).putBoolean(TAKEN, true);
        for (ItemStack s : basics()) hand(player, s);
        List<ItemStack> special = CHOICES.get(choice).get();
        Component name = special.getFirst().getHoverName();
        for (ItemStack s : special) hand(player, s);
        player.sendSystemMessage(Component.translatable("mince.starter.done", name).withStyle(ChatFormatting.LIGHT_PURPLE));
        player.serverLevel().sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1, player.getZ(), 60, 0.5, 0.8, 0.5, 0.1);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8f, 1.2f);
        return true;
    }

    static void hand(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
