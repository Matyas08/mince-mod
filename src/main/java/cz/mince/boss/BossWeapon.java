package cz.mince.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Zbraň z bosse; co umí navíc, má napsané v popisku. */
public final class BossWeapon extends SwordItem {
    private final String name;

    BossWeapon(String name, int damage, float speed) {
        super(Tiers.DIAMOND, new Item.Properties().rarity(Rarity.EPIC).fireResistant().attributes(createAttributes(Tiers.DIAMOND, damage, speed)));
        this.name = name;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("mince.weapon." + name).withStyle(ChatFormatting.GOLD));
    }

    /** Obrova palice pravým klikem odhodí nepřátele kolem. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this != Bosses.CLUB.get()) return super.use(level, player, hand);
        player.getCooldowns().addCooldown(this, 160);
        if (level instanceof ServerLevel server) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5, 2, 5), e -> e instanceof Enemy && e.isAlive())) {
                e.hurt(level.damageSources().playerAttack(player), 5);
                e.knockback(1.6, player.getX() - e.getX(), player.getZ() - e.getZ());
            }
            for (int i = 0; i < 30; i++) {
                double a = Math.PI * 2 * i / 30;
                server.sendParticles(ParticleTypes.CLOUD, player.getX() + Math.cos(a) * 2, player.getY() + 0.2, player.getZ() + Math.sin(a) * 2, 0, Math.cos(a), 0.05, Math.sin(a), 0.35);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7f, 0.8f);
            stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
