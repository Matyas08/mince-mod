package cz.mince.pets;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;
import java.util.function.Supplier;

/** Adopční list ze zverimexu: na zemi se z něj stane ochočené mládě. */
public final class AdoptionItem extends Item {
    private final Supplier<EntityType<? extends TamableAnimal>> type;

    public AdoptionItem(Supplier<EntityType<? extends TamableAnimal>> type) {
        super(new Properties().stacksTo(1));
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() == null) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel level) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            TamableAnimal pet = type.get().spawn(level, pos, MobSpawnType.SPAWN_EGG);
            if (pet == null) return InteractionResult.FAIL;
            pet.setBaby(true);
            pet.tame(context.getPlayer());
            pet.setHealth(pet.getMaxHealth());
            level.broadcastEntityEvent(pet, (byte) 7);
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("mince.pet.adopt").withStyle(ChatFormatting.GRAY));
    }
}
