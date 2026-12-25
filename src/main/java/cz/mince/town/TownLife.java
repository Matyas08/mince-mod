package cz.mince.town;

import cz.mince.Config;
import cz.mince.MinceMod;
import cz.mince.SpawnData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/** Zabydluje hotové město a náměstí. Lidé se objeví, když je hráč poblízku, a zmizí, když odejde, takže není co ukládat ani vracet. */
public final class TownLife {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MinceMod.MODID);
    public static final RegistryObject<EntityType<Townsperson>> TOWNSPERSON = TYPES.register("townsperson", () -> EntityType.Builder.of(Townsperson::new, MobCategory.MISC)
            .sized(0.6f, 1.9f).eyeHeight(1.65f).clientTrackingRange(6).noSave().build("townsperson"));

    private static final int NEAR = 80, FAR = 120;
    private static final List<Townsperson> TOWN = new ArrayList<>(), MARKET = new ArrayList<>();

    /** Domy ve městě od středu: x, z a kam vedou dveře (1 = na jih, -1 = na sever). */
    private static final int[][] HOUSES = {{-20, -25, 1}, {20, -25, 1}, {-34, -25, 1}, {34, -25, 1}, {-20, 26, -1}, {-34, 27, -1}, {20, 27, -1}, {34, 26, -1}};
    /** Volná místa hned za dveřmi, která jsou prázdná v každém domě. */
    private static final int[][] SPOTS = {{0, 1}, {1, 2}, {-1, 2}, {1, 1}};

    record House(BlockPos outside, BlockPos inside) {}

    private TownLife() {}

    /** Náhodný dům poblízku. Města z verzí před 1.9 mají domy jinde. */
    static House house(SpawnData data, BlockPos from, RandomSource random) {
        if (data.radius() != 47) return null;
        List<House> near = new ArrayList<>();
        for (int[] h : HOUSES) {
            int[] spot = SPOTS[random.nextInt(SPOTS.length)];
            BlockPos middle = data.center().offset(h[0], 1, h[1]);
            House house = new House(middle.offset(0, 0, 7 * h[2]), middle.offset(spot[0] * h[2], 0, spot[1] * h[2]));
            if (house.outside.closerThan(from, 30)) near.add(house);
        }
        return near.isEmpty() ? null : near.get(random.nextInt(near.size()));
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(TOWNSPERSON.get(), Townsperson.attributes().build()));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        ServerLevel level = event.getServer().overworld();
        SpawnData data = SpawnData.get(level);
        int all = data.center() == null || data.market() == null ? 0 : Config.TOWNSFOLK.get();
        // Zhruba tři pětiny ve městě, zbytek na náměstí
        settle(level, TOWN, data.center(), data.radius() - 5, all * 3 / 5, 2);
        settle(level, MARKET, data.market(), 20, all - all * 3 / 5, 0);
    }

    @SubscribeEvent
    public static void onStop(net.minecraftforge.event.server.ServerStoppedEvent event) {
        TOWN.clear();
        MARKET.clear();
    }

    private static void settle(ServerLevel level, List<Townsperson> people, BlockPos center, int radius, int count, int travellers) {
        people.removeIf(Entity::isRemoved);
        if (center == null || count == 0 || !anyone(level, center, people.isEmpty() ? NEAR : FAR)) {
            people.forEach(Entity::discard);
            people.clear();
            return;
        }
        while (people.size() > count) people.removeLast().discard();
        if (people.size() == count) return;
        Townsperson who = TOWNSPERSON.get().create(level);
        BlockPos at = spot(level, center, radius);
        if (who == null || at == null) return;
        RandomSource random = level.random;
        who.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360, 0);
        // Vybrat vzhled, který tu ještě není
        List<Integer> looks = new ArrayList<>();
        for (int i = 0; i < Townsperson.LOOKS; i++) looks.add(i);
        people.forEach(p -> looks.remove((Integer) p.look()));
        who.traveller = people.stream().filter(p -> p.traveller).count() < travellers;
        if (who.traveller) looks.removeIf(l -> l >= Townsperson.KIDS_FROM);
        who.setLook(looks.isEmpty() ? random.nextInt(Townsperson.KIDS_FROM) : looks.get(random.nextInt(looks.size())));
        if (!who.traveller) who.restrictTo(center, radius);
        level.addFreshEntity(who);
        people.add(who);
    }

    private static boolean anyone(ServerLevel level, BlockPos center, int distance) {
        return level.players().stream().anyMatch(p -> p.blockPosition().atY(0).closerThan(center.atY(0), distance));
    }

    /** Volné místo na dlažbě pod širým nebem. */
    private static BlockPos spot(ServerLevel level, BlockPos center, int radius) {
        for (int i = 0; i < 40; i++) {
            BlockPos p = center.offset(level.random.nextInt(2 * radius + 1) - radius, 0, level.random.nextInt(2 * radius + 1) - radius);
            if (level.isPositionEntityTicking(p) && Townsperson.paved(level.getBlockState(p)) && free(level, p.above()) && level.canSeeSky(p.above())) return p.above();
        }
        return null;
    }

    private static boolean free(Level level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
    }

    /** Výška, ve které se dá na sloupci stát; hledá se od dané výšky nahoru i dolů. */
    static int floor(Level level, int x, int y, int z, int range) {
        for (int d = 0; d <= range; d++) for (int s : d == 0 ? new int[]{0} : new int[]{d, -d}) {
            BlockPos p = new BlockPos(x, y + s, z);
            if (free(level, p) && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) return p.getY();
        }
        return Integer.MIN_VALUE;
    }
}
