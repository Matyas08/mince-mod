package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Unit;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Služby kouzelníka: záchrana věcí po smrti, riskantní očarování a lektvary.
 * Věci po smrti normálně leží na zemi. Co shoří, zmizí nebo spadne do voidu, schová si kouzelník; zbytek si při placení ze světa přitáhne.
 * Každý kus je tak vždy jen na jednom místě a nic se nedá zdvojit.
 */
public final class Wizard {
    private static final String OWNER = "mince_smrt", DEATHS = "smrti";
    private static final TicketType<Unit> TICKET = TicketType.create("mince_zachrana", (a, b) -> 0);
    /** Kolik chunků kolem místa smrti se prohledá. */
    private static final int REACH = 2, TIMEOUT = 300, REMEMBER = 5;
    private static final List<Holder<Potion>> POTIONS = List.of(Potions.STRONG_HEALING, Potions.LONG_REGENERATION, Potions.STRONG_STRENGTH, Potions.STRONG_SWIFTNESS,
            Potions.LONG_FIRE_RESISTANCE, Potions.LONG_NIGHT_VISION, Potions.LONG_WATER_BREATHING, Potions.LONG_INVISIBILITY, Potions.LONG_SLOW_FALLING);

    private record Place(ServerLevel level, BlockPos pos) {}

    private static final class Search {
        final List<Place> places = new ArrayList<>();
        int age;
    }

    private static final Map<UUID, Search> SEARCHES = new HashMap<>();

    private Wizard() {}

    /** Kdo ještě nemá výbavu do začátku, dostane nejdřív ji. */
    static void talk(ServerPlayer player) {
        if (StarterKit.taken(player)) open(player);
        else StarterKit.open(player);
    }

    static void open(ServerPlayer player) {
        Gui.open(player, Component.translatable("mince.wizard.title"), 3, gui -> {
            gui.button(11, Gui.icon(new ItemStack(Items.TOTEM_OF_UNDYING), text("rescue", ChatFormatting.GOLD),
                    price(Config.RESCUE_PRICE.get()), text("rescue.lore"), text(waiting(player) ? "rescue.waiting" : "rescue.none")), Wizard::rescue);
            ItemStack held = player.getMainHandItem();
            boolean can = enchantable(held);
            gui.button(13, Gui.icon(can ? held.copy() : new ItemStack(Items.ENCHANTING_TABLE), text("enchant", ChatFormatting.LIGHT_PURPLE),
                    price(Config.ENCHANT_PRICE.get()), can ? Component.translatable("mince.wizard.enchant.item", held.getHoverName()) : text("enchant.hold"),
                    Component.translatable("mince.wizard.enchant.risk", Math.round(Config.ENCHANT_RISK.get() * 100)).withStyle(ChatFormatting.RED)), Wizard::enchant);
            gui.button(15, Gui.icon(new ItemStack(Items.BREWING_STAND), text("potions", ChatFormatting.AQUA),
                    price(Config.POTION_PRICE.get()), text("potions.lore")), p -> Gui.later(p, () -> potions(p)));
        });
    }

    private static net.minecraft.network.chat.MutableComponent text(String key, ChatFormatting... style) {
        return Component.translatable("mince.wizard." + key).withStyle(style);
    }

    private static Component price(int bronze) {
        return Component.translatable("mince.wizard.price", coins(bronze)).withStyle(ChatFormatting.YELLOW);
    }

    /** Cena slovy: celé zlaté jen když vyjdou beze zbytku, jinak stříbrné nebo bronzové. */
    static Component coins(int bronze) {
        if (bronze > 0 && bronze % Wallet.GOLD == 0) return Component.translatable("mince.coins.gold", bronze / Wallet.GOLD);
        if (bronze > 0 && bronze % Wallet.SILVER == 0) return Component.translatable("mince.coins.silver", bronze / Wallet.SILVER);
        return Component.translatable("mince.coins.bronze", bronze);
    }

    private static void say(ServerPlayer player, Component text, SoundEvent sound) {
        player.sendSystemMessage(Component.translatable("mince.wizard.says", text).withStyle(ChatFormatting.LIGHT_PURPLE));
        player.playNotifySound(sound, SoundSource.NEUTRAL, 0.8f, 1);
    }

    static boolean charge(ServerPlayer player, int price) {
        if (Wallet.pay(player, price)) return true;
        player.sendSystemMessage(Component.translatable("mince.coins.poor", coins(price)).withStyle(ChatFormatting.RED));
        player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.6f, 1);
        return false;
    }

    // --- očarování ---

    private static boolean enchantable(ItemStack stack) {
        return stack.getCount() == 1 && stack.isEnchantable();
    }

    static void enchant(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        player.closeContainer();
        if (!enchantable(held)) {
            say(player, text("enchant.hold"), SoundEvents.VILLAGER_NO);
            return;
        }
        if (!charge(player, Config.ENCHANT_PRICE.get())) return;
        ServerLevel level = player.serverLevel();
        Component name = held.getHoverName();
        if (player.getRandom().nextDouble() < Config.ENCHANT_RISK.get()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.4, 0.4, 0.05);
            say(player, Component.translatable("mince.wizard.enchant.failed", name), SoundEvents.ITEM_BREAK);
            return;
        }
        var allowed = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.IN_ENCHANTING_TABLE);
        ItemStack done = EnchantmentHelper.enchantItem(player.getRandom(), held.copy(), 24 + player.getRandom().nextInt(7), level.registryAccess(), allowed);
        player.setItemInHand(InteractionHand.MAIN_HAND, done);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.5, player.getZ(), 80, 0.5, 0.6, 0.5, 0.5);
        say(player, Component.translatable("mince.wizard.enchant.done", done.getDisplayName()), SoundEvents.ENCHANTMENT_TABLE_USE);
    }

    // --- lektvary ---

    private static void potions(ServerPlayer player) {
        Gui.open(player, text("potions"), 2, gui -> {
            for (int i = 0; i < POTIONS.size(); i++) {
                Holder<Potion> potion = POTIONS.get(i);
                ItemStack icon = PotionContents.createItemStack(Items.POTION, potion);
                gui.button(i, Gui.icon(icon, icon.getHoverName(), price(Config.POTION_PRICE.get())), p -> {
                    if (!charge(p, Config.POTION_PRICE.get())) return;
                    StarterKit.hand(p, PotionContents.createItemStack(Items.POTION, potion));
                    p.playNotifySound(SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 1, 1);
                });
            }
            gui.button(13, Gui.icon(new ItemStack(Items.ARROW), text("back")), p -> Gui.later(p, () -> open(p)));
        });
    }

    // --- záchrana věcí po smrti ---

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getDrops().isEmpty()) return;
        ServerLevel level = player.serverLevel();
        if (player.getY() < level.getMinBuildHeight()) { // ve voidu by se ztratily hned
            Vault.get(player.server).add(player.getUUID(), event.getDrops().stream().map(e -> e.getItem().copy()).toList());
            event.getDrops().clear();
            return;
        }
        for (ItemEntity e : event.getDrops()) {
            e.getPersistentData().putUUID(OWNER, player.getUUID());
            // Obsah hořícího shulkeru nebo vaku by se rozsypal mimo dosah kouzelníka
            if (e.getItem().has(DataComponents.CONTAINER) || e.getItem().has(DataComponents.BUNDLE_CONTENTS)) e.setInvulnerable(true);
        }
        CompoundTag data = PlayerStore.forever(player);
        ListTag deaths = data.getList(DEATHS, Tag.TAG_COMPOUND);
        CompoundTag death = new CompoundTag();
        death.putString("svet", level.dimension().location().toString());
        death.putLong("misto", player.blockPosition().asLong());
        deaths.add(death);
        while (deaths.size() > REMEMBER) deaths.remove(0);
        data.put(DEATHS, deaths);
    }

    /** Věc, kterou nikdo nesebral, ale zmizela (shořela, vypršela, spadla do voidu), si schová kouzelník. */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!item.getPersistentData().hasUUID(OWNER) || item.getItem().isEmpty()) return;
        if (item.getRemovalReason() == null || !item.getRemovalReason().shouldDestroy()) return;
        CompoundTag state = new CompoundTag();
        item.addAdditionalSaveData(state);
        boolean lost = state.getShort("Health") <= 0 || item.getAge() >= item.lifespan || item.getY() < level.getMinBuildHeight();
        if (lost) Vault.get(level.getServer()).add(item.getPersistentData().getUUID(OWNER), List.of(item.getItem().copy()));
    }

    private static boolean waiting(ServerPlayer player) {
        return !PlayerStore.forever(player).getList(DEATHS, Tag.TAG_COMPOUND).isEmpty() || Vault.get(player.server).has(player.getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player && waiting(player)) {
            player.sendSystemMessage(Component.translatable("mince.wizard.rescue.hint", coins(Config.RESCUE_PRICE.get())).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    static void rescue(ServerPlayer player) {
        player.closeContainer();
        if (SEARCHES.containsKey(player.getUUID())) {
            say(player, text("rescue.busy"), SoundEvents.VILLAGER_NO);
            return;
        }
        if (!waiting(player)) {
            say(player, text("rescue.none"), SoundEvents.VILLAGER_NO);
            return;
        }
        Search search = new Search();
        ListTag deaths = PlayerStore.forever(player).getList(DEATHS, Tag.TAG_COMPOUND);
        for (int i = 0; i < deaths.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(deaths.getCompound(i).getString("svet"));
            ServerLevel level = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            if (level == null) continue;
            Place place = new Place(level, BlockPos.of(deaths.getCompound(i).getLong("misto")));
            search.places.add(place);
            level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(place.pos), REACH, Unit.INSTANCE);
        }
        SEARCHES.put(player.getUUID(), search);
        say(player, text("rescue.searching"), SoundEvents.EVOKER_PREPARE_SUMMON);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Search>> it = SEARCHES.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Search search = entry.getValue();
            if (++search.age % 10 != 0 || search.age < 40) continue;
            boolean ready = search.places.stream().allMatch(Wizard::loaded);
            if (!ready && search.age < TIMEOUT) continue;
            it.remove();
            finish(event.getServer(), entry.getKey(), search, ready);
        }
    }

    private static boolean loaded(Place place) {
        ChunkPos c = new ChunkPos(place.pos);
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) {
            if (place.level.getChunkSource().getChunkNow(c.x + x, c.z + z) == null || !place.level.areEntitiesLoaded(ChunkPos.asLong(c.x + x, c.z + z))) return false;
        }
        return true;
    }

    private static void finish(MinecraftServer server, UUID who, Search search, boolean ready) {
        List<ItemStack> found = new ArrayList<>();
        for (Place place : search.places) {
            AABB area = new AABB(place.pos).inflate(REACH * 16 + 8, 0, REACH * 16 + 8).setMinY(place.level.getMinBuildHeight() - 64).setMaxY(place.level.getMaxBuildHeight() + 64);
            for (ItemEntity e : place.level.getEntitiesOfClass(ItemEntity.class, area)) {
                if (!e.getPersistentData().hasUUID(OWNER) || !e.getPersistentData().getUUID(OWNER).equals(who)) continue;
                found.add(e.getItem().copy());
                e.getPersistentData().remove(OWNER);
                e.discard();
            }
            place.level.getChunkSource().removeRegionTicket(TICKET, new ChunkPos(place.pos), REACH, Unit.INSTANCE);
        }
        Vault vault = Vault.get(server);
        vault.add(who, found);
        ServerPlayer player = server.getPlayerList().getPlayer(who);
        if (player == null || !player.isAlive()) return; // věci počkají u kouzelníka
        if (ready) PlayerStore.forever(player).remove(DEATHS);
        List<ItemStack> all = vault.items.getOrDefault(who, List.of());
        if (all.isEmpty()) {
            say(player, text(ready ? "rescue.nothing" : "rescue.later"), SoundEvents.VILLAGER_NO);
            return;
        }
        // Zaplatit jde i mincemi, které byly mezi zachráněnými věcmi
        int coins = all.stream().mapToInt(s -> value(s.getItem()) * s.getCount()).sum(), price = Config.RESCUE_PRICE.get();
        if (coins < price && !Wallet.pay(player, price - coins)) {
            say(player, Component.translatable("mince.wizard.rescue.poor", coins(price)), SoundEvents.VILLAGER_NO);
            return;
        }
        vault.items.remove(who);
        vault.setDirty();
        if (coins > price) Wallet.give(player, coins - price);
        for (ItemStack s : all) if (value(s.getItem()) == 0) StarterKit.hand(player, s);
        player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH, player.getX(), player.getY() + 1, player.getZ(), 60, 0.5, 0.8, 0.5, 0.1);
        say(player, text("rescue.done"), SoundEvents.EVOKER_CAST_SPELL);
    }

    private static int value(Item item) {
        return item == MinceMod.GOLD_COIN.get() ? Wallet.GOLD : item == MinceMod.SILVER_COIN.get() ? Wallet.SILVER : item == MinceMod.BRONZE_COIN.get() ? 1 : 0;
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        SEARCHES.clear();
    }

    /** Co má kouzelník zrovna schované. */
    public static final class Vault extends SavedData {
        private static final Factory<Vault> FACTORY = new Factory<>(Vault::new, Vault::load, DataFixTypes.LEVEL);
        private final Map<UUID, List<ItemStack>> items = new HashMap<>();

        public static Vault get(MinecraftServer server) {
            return server.getLevel(Level.OVERWORLD).getDataStorage().computeIfAbsent(FACTORY, "mince_kouzelnik");
        }

        void add(UUID who, List<ItemStack> stacks) {
            if (stacks.isEmpty()) return;
            List<ItemStack> list = items.computeIfAbsent(who, k -> new ArrayList<>());
            for (ItemStack s : stacks) if (!s.isEmpty()) list.add(s);
            setDirty();
        }

        boolean has(UUID who) {
            return items.containsKey(who) && !items.get(who).isEmpty();
        }

        private static Vault load(CompoundTag tag, HolderLookup.Provider registries) {
            Vault vault = new Vault();
            for (String key : tag.getAllKeys()) {
                UUID who;
                try {
                    who = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                List<ItemStack> list = new ArrayList<>();
                for (Tag t : tag.getList(key, Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(list::add);
                if (!list.isEmpty()) vault.items.put(who, list);
            }
            return vault;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            items.forEach((who, list) -> {
                ListTag out = new ListTag();
                for (ItemStack s : list) if (!s.isEmpty()) out.add(s.save(registries));
                tag.put(who.toString(), out);
            });
            return tag;
        }
    }
}
