package cz.mince;

import cz.mince.furniture.Furniture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Obyvatelé spawnu a náměstí. Stojí na místě, jsou nezranitelní, zboží doplňují podle času a umí se smát. */
public final class Merchants {
    public static final String TAG = "mince_spawn";
    private static final String RESTOCKED = "mince_doplneno";
    private static final String ROLE = "mince_role";
    private static final long RESTOCK_TICKS = 12000; // půl herního dne

    public enum Role {
        FARMER("Mrkvoslav Brambora", () -> VillagerProfession.FARMER, Blocks.COMPOSTER, Blocks.YELLOW_WOOL),
        BUTCHER("Vepřoslav Jitrnička", () -> VillagerProfession.BUTCHER, Blocks.SMOKER, Blocks.RED_WOOL),
        LIBRARIAN("Listoslav Stránka", () -> VillagerProfession.LIBRARIAN, Blocks.LECTERN, Blocks.BLUE_WOOL),
        CLERIC("Bublimír Lektvar", () -> VillagerProfession.CLERIC, Blocks.BREWING_STAND, Blocks.PURPLE_WOOL),
        TOOLSMITH("Kladivoj Hřebík", () -> VillagerProfession.TOOLSMITH, Blocks.SMITHING_TABLE, Blocks.ORANGE_WOOL),
        WEAPONSMITH("Břitoslav Šavlička", () -> VillagerProfession.WEAPONSMITH, Blocks.GRINDSTONE, Blocks.BLACK_WOOL),
        ARMORER("Rytíř Cinkoslav", () -> VillagerProfession.ARMORER, Blocks.BLAST_FURNACE, Blocks.LIGHT_BLUE_WOOL),
        FLETCHER("Šíposlav Tětiva", () -> VillagerProfession.FLETCHER, Blocks.FLETCHING_TABLE, Blocks.LIME_WOOL),
        GOLDSMITH("Zlatomil Nugetka", MinceMod.GOLDSMITH, Blocks.GOLD_BLOCK, Blocks.YELLOW_WOOL),
        PETKEEPER("Tlapka Mňoukalová", MinceMod.PETKEEPER, Blocks.AIR, Blocks.PINK_WOOL),
        WIZARD("Kouzelník Skorokouzlil", MinceMod.WIZARD, MinceMod.WIZARD_HAT, StarterKit::open),
        POSTMASTER("Pan Balíček", MinceMod.POSTMASTER, MinceMod.POSTMAN_CAP, PostOffice::open),
        CAPTAIN("Kapitán Zasebloudil", MinceMod.CAPTAIN, MinceMod.CAPTAIN_HAT, Quests::claim);

        public final String title;
        final Supplier<VillagerProfession> profession;
        final Block workstation, color;
        final Supplier<Item> hat;
        final Consumer<ServerPlayer> action;

        Role(String title, Supplier<VillagerProfession> profession, Block workstation, Block color) {
            this(title, profession, workstation, color, null, null);
        }

        Role(String title, Supplier<VillagerProfession> profession, Supplier<Item> hat, Consumer<ServerPlayer> action) {
            this(title, profession, null, null, hat, action);
        }

        Role(String title, Supplier<VillagerProfession> profession, Block workstation, Block color, Supplier<Item> hat, Consumer<ServerPlayer> action) {
            this.title = title;
            this.profession = profession;
            this.workstation = workstation;
            this.color = color;
            this.hat = hat;
            this.action = action;
        }
    }

    /** Kde má kdo stát; vyplní to stavitel. */
    record Place(BlockPos pos, float yaw, Role role) {}

    private Merchants() {}

    static void spawnAll(ServerLevel level, List<Place> places) {
        for (Place place : places) {
            Role role = place.role;
            Villager v = EntityType.VILLAGER.create(level);
            if (v == null) continue;
            v.moveTo(place.pos.getX() + 0.5, place.pos.getY(), place.pos.getZ() + 0.5, place.yaw, 0);
            v.setYHeadRot(place.yaw);
            v.setYBodyRot(place.yaw);
            v.setVillagerData(new VillagerData(VillagerType.PLAINS, role.profession.get(), VillagerData.MAX_VILLAGER_LEVEL));
            v.setVillagerXp(VillagerData.getMinXpPerLevel(VillagerData.MAX_VILLAGER_LEVEL));
            v.setOffers(switch (role) {
                case GOLDSMITH -> goldOffers(level);
                case PETKEEPER -> petOffers();
                case WIZARD, POSTMASTER, CAPTAIN -> new MerchantOffers();
                default -> offers(v, role.profession.get());
            });
            if (role.hat != null) v.setItemSlot(EquipmentSlot.HEAD, new ItemStack(role.hat.get()));
            v.setCustomName(Component.literal(role.title));
            v.setCustomNameVisible(true);
            v.setNoAi(true);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistenceRequired();
            v.addTag(TAG);
            v.getPersistentData().putString(ROLE, role.name());
            v.getPersistentData().putLong(RESTOCKED, level.getGameTime());
            level.addFreshEntity(v);
        }
    }

    /** Postavy z verze 1.5.0 měly anglická jména; po načtení dostanou česká. */
    @SubscribeEvent
    public static void onJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !isMerchant(event.getEntity())) return;
        String saved = event.getEntity().getPersistentData().getString(ROLE);
        for (Role role : Role.values()) {
            if (role.name().equals(saved)) event.getEntity().setCustomName(Component.literal(role.title));
        }
    }

    /** Bez umělé inteligence vesničan nezíská úrovně, proto dostane nabídky všech pěti rovnou. */
    private static MerchantOffers offers(Villager villager, VillagerProfession profession) {
        MerchantOffers offers = new MerchantOffers();
        var levels = VillagerTrades.TRADES.get(profession);
        for (int lvl = VillagerData.MIN_VILLAGER_LEVEL; lvl <= VillagerData.MAX_VILLAGER_LEVEL; lvl++) {
            List<VillagerTrades.ItemListing> pool = new ArrayList<>(List.of(levels.get(lvl)));
            for (int added = 0; added < 2 && !pool.isEmpty(); ) {
                MerchantOffer offer = pool.remove(villager.getRandom().nextInt(pool.size())).getOffer(villager, villager.getRandom());
                if (offer != null) {
                    offers.add(CoinTrades.convert(offer));
                    added++;
                }
            }
        }
        return offers;
    }

    private static void sell(MerchantOffers offers, Item coin, int price, ItemStack item, int uses) {
        offers.add(new MerchantOffer(new ItemCost(coin, price), java.util.Optional.empty(), item, uses, 0, 0));
    }

    private static ItemStack book(ServerLevel level, ResourceKey<Enchantment> enchantment, int lvl) {
        Holder<Enchantment> holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, lvl));
    }

    /** Vzácnosti jen za zlaté mince. */
    private static MerchantOffers goldOffers(ServerLevel level) {
        MerchantOffers o = new MerchantOffers();
        Item gold = MinceMod.GOLD_COIN.get();
        sell(o, gold, 1, new ItemStack(MinceMod.SEALED_MAP.get()), 3);
        sell(o, gold, 1, new ItemStack(Items.EXPERIENCE_BOTTLE, 16), 6);
        sell(o, gold, 2, new ItemStack(MinceMod.WIZARD_HAT.get()), 2);
        sell(o, gold, 2, new ItemStack(MinceMod.CAPTAIN_HAT.get()), 2);
        sell(o, gold, 2, new ItemStack(MinceMod.POSTMAN_CAP.get()), 2);
        sell(o, gold, 4, book(level, Enchantments.SILK_TOUCH, 1), 1);
        sell(o, gold, 5, book(level, Enchantments.MENDING, 1), 1);
        sell(o, gold, 5, new ItemStack(Items.TOTEM_OF_UNDYING), 1);
        sell(o, gold, 6, new ItemStack(Items.SHULKER_SHELL, 2), 1);
        sell(o, gold, 8, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), 1);
        sell(o, gold, 10, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), 1);
        sell(o, gold, 12, new ItemStack(Items.TRIDENT), 1);
        sell(o, gold, 25, new ItemStack(Items.ELYTRA), 1);
        return o;
    }

    private static MerchantOffers petOffers() {
        MerchantOffers o = new MerchantOffers();
        Item silver = MinceMod.SILVER_COIN.get(), bronze = MinceMod.BRONZE_COIN.get();
        sell(o, bronze, 3, new ItemStack(MinceMod.PET_FOOD.get(), 4), 16);
        sell(o, silver, 1, new ItemStack(Furniture.get("food_bowl")), 8);
        for (String c : Furniture.COLORS) sell(o, silver, 2, new ItemStack(Furniture.get(c + "_pet_bed")), 8);
        sell(o, silver, 1, new ItemStack(Items.LEAD), 8);
        sell(o, silver, 4, new ItemStack(Items.NAME_TAG), 4);
        sell(o, silver, 12, new ItemStack(Items.WOLF_ARMOR), 2);
        sell(o, MinceMod.GOLD_COIN.get(), 1, new ItemStack(MinceMod.PUPPY.get()), 2);
        sell(o, MinceMod.GOLD_COIN.get(), 1, new ItemStack(MinceMod.KITTEN.get()), 2);
        return o;
    }

    static boolean isMerchant(Entity entity) {
        return entity instanceof AbstractVillager && entity.getTags().contains(TAG);
    }

    static void restockIfDue(AbstractVillager villager) {
        long now = villager.level().getGameTime();
        if (villager instanceof Villager v && isMerchant(v) && now - v.getPersistentData().getLong(RESTOCKED) >= RESTOCK_TICKS) {
            v.restock();
            v.getPersistentData().putLong(RESTOCKED, now);
        }
    }

    /** Kouzelník, poštmistr a kapitán neobchodují, otevřou svou vlastní nabídku. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTalk(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player) || !isMerchant(event.getTarget())) return;
        String role = event.getTarget().getPersistentData().getString(ROLE);
        for (Role r : Role.values()) {
            if (r.action != null && r.name().equals(role)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                r.action.accept(player);
            }
        }
    }

    // --- chechtání ---

    /** Každý vzhůru jsoucí vesničan poblízku hráče se občas rozesměje. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        LAUGHS.removeIf(l -> !l.tick(tick));
        if (tick % 40 != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.getRandom().nextInt(4) != 0) continue;
            List<Villager> near = player.serverLevel().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(9),
                    v -> !v.isSleeping() && !v.isTrading() && LAUGHS.stream().noneMatch(l -> l.who == v));
            if (!near.isEmpty()) laugh(near.get(player.getRandom().nextInt(near.size())));
        }
    }

    private static final List<Laugh> LAUGHS = new ArrayList<>();

    private record Laugh(Villager who, int start, float pitch) {
        /** Pár „cha“ za sebou, přitom vesničan kýve hlavou. */
        boolean tick(int now) {
            int age = now - start;
            if (!who.isAlive() || age > 24) {
                who.setXRot(0);
                return false;
            }
            who.setXRot(age % 4 < 2 ? -18 : 8);
            if (age % 8 == 0) {
                float down = pitch * (1 - age * 0.008f);
                who.level().playSound(null, who.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.35f, down);
            }
            return true;
        }
    }

    public static void laugh(Villager v) {
        int now = v.getServer().getTickCount();
        boolean witchy = v.getRandom().nextBoolean();
        float pitch = (v.isBaby() ? 1.6f : 1.15f) + v.getRandom().nextFloat() * 0.35f;
        // Základ je opravdové zachechtání ze hry, posunuté do vesničanské výšky
        SoundEvent giggle = witchy ? SoundEvents.WITCH_AMBIENT : SoundEvents.VILLAGER_CELEBRATE;
        v.level().playSound(null, v.blockPosition(), giggle, SoundSource.NEUTRAL, 0.5f, witchy ? pitch * 0.72f : pitch);
        LAUGHS.add(new Laugh(v, now, pitch + 0.2f));
    }
}
