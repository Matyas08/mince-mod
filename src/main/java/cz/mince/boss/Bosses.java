package cz.mince.boss;

import cz.mince.MinceMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Bossové výprav a zbraně, které padají jen z nich. */
public final class Bosses {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MinceMod.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MinceMod.MODID);

    public static final RegistryObject<EntityType<Raider>> RAIDER = TYPES.register("raider", () -> EntityType.Builder.<Raider>of(Raider::new, MobCategory.MONSTER)
            .sized(0.7f, 1.95f).eyeHeight(1.7f).clientTrackingRange(6).noSave().build("raider"));
    public static final RegistryObject<EntityType<Boulder>> BOULDER = TYPES.register("boulder", () -> EntityType.Builder.<Boulder>of(Boulder::new, MobCategory.MISC)
            .sized(0.9f, 0.9f).clientTrackingRange(6).updateInterval(5).noSave().build("boulder"));

    public static final RegistryObject<Item> SABER = ITEMS.register("bandit_saber", () -> new BossWeapon("bandit_saber", 4, -2.1f));
    public static final RegistryObject<Item> BLADE = ITEMS.register("cursed_blade", () -> new BossWeapon("cursed_blade", 5, -2.4f));
    public static final RegistryObject<Item> CLUB = ITEMS.register("giant_club", () -> new BossWeapon("giant_club", 7, -3));

    private Bosses() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(RAIDER.get(), Raider.attributes().build()));
    }

    public static List<RegistryObject<Item>> weapons() {
        return List.of(SABER, BLADE, CLUB);
    }

    /** Čepel prokletého rytíře vrací za zabitého nepřítele dvě srdce. */
    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead instanceof Enemy && event.getSource().getDirectEntity() instanceof Player player && player.getMainHandItem().is(BLADE.get())) player.heal(4);
    }
}
