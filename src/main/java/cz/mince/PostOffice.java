package cz.mince;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pošta: balík až s devíti stohy dojde i hráči, který zrovna není na serveru. */
public final class PostOffice extends SavedData {
    private static final Factory<PostOffice> FACTORY = new Factory<>(PostOffice::new, PostOffice::load, null);
    private static final int PAGE = 45;

    public record Parcel(String from, NonNullList<ItemStack> items) {}

    private final Map<UUID, List<Parcel>> parcels = new HashMap<>();
    /** Každý, kdo se kdy připojil, aby šlo psát i nepřítomným. */
    private final Map<UUID, String> players = new LinkedHashMap<>();

    public static PostOffice get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "mince_posta");
    }

    /** Najde podle jména hráče, který už na serveru byl. */
    @javax.annotation.Nullable
    Map.Entry<UUID, String> find(String name) {
        return players.entrySet().stream().filter(e -> e.getValue().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    private static PostOffice load(CompoundTag tag, HolderLookup.Provider registries) {
        PostOffice post = new PostOffice();
        CompoundTag names = tag.getCompound("players");
        for (String id : names.getAllKeys()) post.players.put(UUID.fromString(id), names.getString(id));
        CompoundTag all = tag.getCompound("parcels");
        for (String id : all.getAllKeys()) {
            List<Parcel> list = new ArrayList<>();
            for (Tag t : all.getList(id, Tag.TAG_COMPOUND)) {
                NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
                ContainerHelper.loadAllItems((CompoundTag) t, items, registries);
                list.add(new Parcel(((CompoundTag) t).getString("from"), items));
            }
            post.parcels.put(UUID.fromString(id), list);
        }
        return post;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag names = new CompoundTag(), all = new CompoundTag();
        players.forEach((id, name) -> names.putString(id.toString(), name));
        parcels.forEach((id, list) -> {
            ListTag out = new ListTag();
            for (Parcel p : list) {
                CompoundTag t = ContainerHelper.saveAllItems(new CompoundTag(), p.items, registries);
                t.putString("from", p.from);
                out.add(t);
            }
            all.put(id.toString(), out);
        });
        tag.put("players", names);
        tag.put("parcels", all);
        return tag;
    }

    public int count(UUID player) {
        return parcels.getOrDefault(player, List.of()).size();
    }

    // --- nabídky ---

    public static void open(ServerPlayer player) {
        int waiting = get(player.server).count(player.getUUID());
        Gui.open(player, Component.translatable("mince.post.title"), 3, gui -> {
            gui.button(11, Gui.icon(new ItemStack(waiting > 0 ? Items.CHEST_MINECART : Items.MINECART),
                    Component.translatable("mince.post.collect", waiting).withStyle(ChatFormatting.GREEN)), p -> Gui.later(p, () -> collect(p)));
            gui.button(15, Gui.icon(new ItemStack(Items.WRITABLE_BOOK), Component.translatable("mince.post.send").withStyle(ChatFormatting.YELLOW),
                    Component.translatable("mince.post.price", Config.POSTAGE.get())), p -> Gui.later(p, () -> address(p, 0)));
        });
    }

    public static void collect(ServerPlayer player) {
        PostOffice post = get(player.server);
        List<Parcel> mine = post.parcels.getOrDefault(player.getUUID(), List.of());
        if (mine.isEmpty()) {
            player.closeContainer();
            player.displayClientMessage(Component.translatable("mince.post.empty").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        Gui.open(player, Component.translatable("mince.post.waiting"), 6, gui -> {
            for (int i = 0; i < Math.min(54, mine.size()); i++) {
                Parcel parcel = mine.get(i);
                Component[] lore = parcel.items.stream().filter(s -> !s.isEmpty())
                        .map(s -> (Component) Component.literal(s.getCount() + "x ").append(s.getHoverName())).toArray(Component[]::new);
                gui.button(i, Gui.icon(new ItemStack(Items.BUNDLE), Component.translatable("mince.post.from", parcel.from).withStyle(ChatFormatting.GOLD), lore), p -> {
                    // Balík se nejdřív odebere, takže dvojklik ho nevydá dvakrát
                    List<Parcel> list = post.parcels.get(p.getUUID());
                    if (list == null || !list.remove(parcel)) return;
                    if (list.isEmpty()) post.parcels.remove(p.getUUID());
                    post.setDirty();
                    for (ItemStack s : parcel.items) if (!s.isEmpty()) StarterKit.hand(p, s);
                    p.playNotifySound(SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.MASTER, 1, 1);
                    Gui.later(p, () -> {
                        if (post.count(p.getUUID()) > 0) collect(p);
                        else p.closeContainer();
                    });
                });
            }
        });
    }

    private static void address(ServerPlayer player, int page) {
        List<Map.Entry<UUID, String>> others = get(player.server).players.entrySet().stream()
                .filter(e -> !e.getKey().equals(player.getUUID()))
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER)).toList();
        if (others.isEmpty()) {
            player.closeContainer();
            player.displayClientMessage(Component.translatable("mince.post.nobody").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        Gui.open(player, Component.translatable("mince.post.choose"), 6, gui -> {
            for (int i = 0; i < PAGE && page * PAGE + i < others.size(); i++) {
                Map.Entry<UUID, String> to = others.get(page * PAGE + i);
                ItemStack head = new ItemStack(Items.PLAYER_HEAD);
                head.set(DataComponents.PROFILE, new ResolvableProfile(new GameProfile(to.getKey(), to.getValue())));
                gui.button(i, Gui.icon(head, Component.literal(to.getValue())), p -> Gui.later(p, () -> pack(p, to.getKey(), to.getValue())));
            }
            if (page > 0) gui.button(45, Gui.icon(new ItemStack(Items.ARROW), Component.translatable("mince.post.previous")), p -> Gui.later(p, () -> address(p, page - 1)));
            if ((page + 1) * PAGE < others.size()) gui.button(53, Gui.icon(new ItemStack(Items.ARROW), Component.translatable("mince.post.next")), p -> Gui.later(p, () -> address(p, page + 1)));
        });
    }

    /** Skutečné okno na věci; balík se odešle zavřením. */
    private static void pack(ServerPlayer player, UUID to, String name) {
        SimpleContainer box = new SimpleContainer(9);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(Gui.type(1), id, inventory, box, 1) {
            @Override
            public void removed(Player closing) {
                super.removed(closing);
                if (closing instanceof ServerPlayer sender) {
                    List<ItemStack> items = box.removeAllItems();
                    if (!items.isEmpty() && !send(sender, to, name, items)) items.forEach(s -> StarterKit.hand(sender, s));
                }
            }
        }, Component.translatable("mince.post.pack", name)));
    }

    public static boolean send(ServerPlayer from, UUID to, String name, List<ItemStack> items) {
        if (!Wallet.pay(from, Config.POSTAGE.get())) {
            from.sendSystemMessage(Component.translatable("mince.post.poor", Config.POSTAGE.get()).withStyle(ChatFormatting.RED));
            return false;
        }
        PostOffice post = get(from.server);
        NonNullList<ItemStack> content = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) content.set(i, items.get(i).copy());
        post.parcels.computeIfAbsent(to, k -> new ArrayList<>()).add(new Parcel(from.getGameProfile().getName(), content));
        post.setDirty();
        from.sendSystemMessage(Component.translatable("mince.post.sent", name).withStyle(ChatFormatting.GREEN));
        ServerPlayer target = from.server.getPlayerList().getPlayer(to);
        if (target != null) notify(target);
        return true;
    }

    private static void notify(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("mince.post.new", get(player.server).count(player.getUUID())).withStyle(ChatFormatting.AQUA));
        player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.MASTER, 0.8f, 1.2f);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PostOffice post = get(player.server);
        String name = player.getGameProfile().getName();
        if (!name.equals(post.players.put(player.getUUID(), name))) post.setDirty();
        if (post.count(player.getUUID()) > 0) notify(player);
    }
}
