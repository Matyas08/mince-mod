package cz.mince;

import cz.mince.furniture.Furniture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.Half;

/** Tržní náměstí. Příchod od spawnu je vždy na místním severu (záporné z). */
final class MarketBuilder extends Canvas {
    static final int RADIUS = 25;

    MarketBuilder(ServerLevel level, BlockPos center, Direction awayFromSpawn) {
        super(level, center, RADIUS, towards(awayFromSpawn));
    }

    void build(int top) {
        clearAndLevel(top, SpawnBuilder.BELOW);
        ground();
        fence();
        fountain(0, 0, 4, Blocks.POLISHED_ANDESITE, 4);
        statue();
        Merchants.Role[] stalls = {Merchants.Role.FARMER, Merchants.Role.BUTCHER, Merchants.Role.LIBRARIAN, Merchants.Role.CLERIC,
                Merchants.Role.TOOLSMITH, Merchants.Role.WEAPONSMITH, Merchants.Role.ARMORER, Merchants.Role.FLETCHER};
        for (int i = 0; i < 6; i++) {
            Merchants.Role role = stalls[i];
            within(i < 3 ? -18 : 18, -10 + i % 3 * 9, i < 3 ? Direction.WEST : Direction.EAST, () -> stall(role));
        }
        within(-10, -19, Direction.NORTH, () -> stall(stalls[6]));
        within(10, -19, Direction.NORTH, () -> stall(stalls[7]));
        within(-9, 18, Direction.SOUTH, this::petShop);
        within(10, 17, Direction.SOUTH, this::goldPavilion);
        for (int s : new int[]{-1, 1}) {
            lamp(s * 6, -14);
            lamp(s * 12, -4);
            lamp(s * 12, 5);
            tree(s * 21, -21, true);
            tree(s * 21, 20, s < 0);
        }
        bench(0, 7, Direction.NORTH);
        bench(-7, 0, Direction.EAST);
        bench(7, 0, Direction.WEST);
        furniture(4, 1, -19, "notice_board", Direction.NORTH);
        set(4, 1, -18, Blocks.SPRUCE_PLANKS);
        set(4, 2, -18, Blocks.SPRUCE_SLAB);
        connect(-RADIUS, RADIUS, -RADIUS, RADIUS, 1, 22);
        label(0, 6.2, -23, "mince.label.market", "gold", 1.6f);
        label(-9, 6.6, 11, "mince.label.pets", "light_purple", 1.2f);
        label(10, 7.4, 13, "mince.label.gold_shop", "yellow", 1.2f);
    }

    private void ground() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double d = Math.sqrt(x * x + z * z);
                int ax = Math.abs(x), az = Math.abs(z);
                if (d > 23.5 && !(ax <= 3 && z < 0)) {
                    if (random.nextInt(4) == 0) set(x, 1, z, pick(Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.OXEYE_DAISY, Blocks.POPPY, Blocks.CORNFLOWER));
                    continue;
                }
                Block b;
                if (d > 22.5) b = Blocks.POLISHED_ANDESITE;
                else if (d > 5.5 && d <= 6.5 || d > 13.5 && d <= 14.5) b = Blocks.BRICKS;
                else if (ax == az || Math.min(ax, az) == 0) b = Blocks.POLISHED_GRANITE;
                else b = pick(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.POLISHED_ANDESITE);
                set(x, 0, z, b);
            }
        }
    }

    /** Nízká zídka s keři a brána ve směru od spawnu. */
    private void fence() {
        for (int i = -24; i <= 24; i++) {
            boolean post = i % 6 == 0;
            for (int side = 0; side < 4; side++) {
                int x = side < 2 ? i : side == 2 ? -24 : 24, z = side == 0 ? -24 : side == 1 ? 24 : i;
                if (z == -24 && Math.abs(x) <= 3) continue;
                set(x, 1, z, post ? Blocks.STONE_BRICKS.defaultBlockState() : bush());
                if (post) {
                    set(x, 2, z, Blocks.STONE_BRICK_WALL);
                    if (i % 12 == 0) set(x, 3, z, Blocks.LANTERN);
                }
            }
        }
        for (int s : new int[]{-1, 1}) {
            for (int y = 1; y <= 5; y++) for (int z = -24; z <= -23; z++) set(s * 4, y, z, y == 1 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
            set(s * 4, 6, -23, Blocks.LANTERN);
            set(s * 4, 6, -24, Blocks.STONE_BRICK_SLAB);
            for (int z = -24; z <= -23; z++) set(s * 3, 5, z, stairs(Blocks.STONE_BRICK_STAIRS, s > 0 ? Direction.EAST : Direction.WEST, Half.TOP));
            for (int x = 1; x <= 3; x++) for (int z = -24; z <= -23; z++) set(s * x, 6, z, x == 3 ? stairs(Blocks.BRICK_STAIRS, s > 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM) : Blocks.BRICKS.defaultBlockState());
            set(s * 2, 7, -23, Blocks.BRICK_SLAB);
            set(s * 2, 7, -24, Blocks.BRICK_SLAB);
        }
        for (int z = -24; z <= -23; z++) {
            set(0, 6, z, Blocks.BRICKS);
            for (int x = -1; x <= 1; x++) set(x, 7, z, Blocks.BRICKS);
        }
        set(0, 8, -23, Blocks.GOLD_BLOCK);
        set(0, 5, -23, hanging(Blocks.LANTERN));
    }

    /** Velká zlatá mince na sloupu uprostřed kašny. */
    private void statue() {
        for (int y = 2; y <= 5; y++) set(0, y, 0, y == 2 || y == 5 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                if (Math.abs(x) == 2 && Math.abs(y) == 2) continue;
                boolean rim = Math.abs(x) == 2 || Math.abs(y) == 2;
                set(x, 8 + y, 0, rim ? Blocks.GOLD_BLOCK : x == 0 ? Blocks.RAW_GOLD_BLOCK : Blocks.YELLOW_CONCRETE);
            }
        }
    }

    /** Stánek: pult míří na místní sever, k prostředku náměstí. */
    private void stall(Merchants.Role role) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -1; z <= 1; z++) {
                set(x, 0, z, Blocks.SPRUCE_PLANKS);
                if (Math.abs(x) == 2) {
                    for (int y = 1; y <= 4; y++) if (z != 0 || y == 1) set(x, y, z, Blocks.SPRUCE_FENCE);
                } else if (z == -1) {
                    set(x, 1, z, topSlab(Blocks.SPRUCE_SLAB));
                } else if (z == 1) {
                    for (int y = 1; y <= 4; y++) set(x, y, z, Blocks.SPRUCE_PLANKS);
                }
            }
            for (int z = -2; z <= 1; z++) set(x, z == -2 ? 4 : 5, z, (x & 1) == 0 ? role.color : Blocks.WHITE_WOOL);
        }
        set(1, 1, 0, role.workstation);
        set(-1, 1, 0, Blocks.HAY_BLOCK);
        set(-1, 4, 0, hanging(Blocks.LANTERN));
        set(3, 1, 0, Blocks.BARREL);
        set(-3, 1, 0, Furniture.get("sack"));
        person(0, 0, Direction.NORTH, role);
    }

    /** Zverimex: otevřený domek s vystavenými pelíšky, vchod na místním severu. */
    private void petShop() {
        for (int x = -5; x <= 5; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean ex = Math.abs(x) == 5, ez = Math.abs(z) == 4;
                set(x, 0, z, (x + z & 1) == 0 ? Blocks.PINK_TERRACOTTA : Blocks.WHITE_TERRACOTTA);
                for (int y = 1; y <= 4; y++) {
                    if (ex && ez) set(x, y, z, Blocks.STRIPPED_CHERRY_LOG);
                    else if (z == -4) {
                        if (y == 4) set(x, y, z, Blocks.CHERRY_PLANKS);
                        else if (Math.abs(x) >= 2) set(x, y, z, y == 1 ? Blocks.CHERRY_PLANKS : Blocks.GLASS);
                    } else if (ex || ez) {
                        set(x, y, z, y == 2 && (ex && Math.abs(z) <= 2 || ez && Math.abs(x) <= 3) || y == 3 && ex && Math.abs(z) <= 2 ? Blocks.GLASS : Blocks.CHERRY_PLANKS);
                    }
                }
            }
        }
        for (int i = 0; i <= 5; i++) {
            int z = 5 - i;
            for (int x = -6; x <= 6; x++) {
                if (z == 0) set(x, 5 + i, 0, Blocks.CHERRY_PLANKS);
                else {
                    set(x, 5 + i, z, stairs(Blocks.CHERRY_STAIRS, Direction.NORTH, Half.BOTTOM));
                    set(x, 5 + i, -z, stairs(Blocks.CHERRY_STAIRS, Direction.SOUTH, Half.BOTTOM));
                }
            }
            for (int gz = -z + 1; gz <= z - 1; gz++) for (int gx : new int[]{-5, 5}) set(gx, 5 + i, gz, Blocks.WHITE_TERRACOTTA);
        }
        // pult s prodavačkou
        for (int x = -2; x <= 2; x++) set(x, 1, 1, x == 0 ? topSlab(Blocks.CHERRY_SLAB) : Blocks.STRIPPED_CHERRY_LOG.defaultBlockState());
        set(-2, 2, 1, Furniture.get("jar"));
        person(0, 2, Direction.NORTH, Merchants.Role.PETKEEPER);
        // vystavené pelíšky a misky
        for (int i = 0; i < 3; i++) {
            furniture(-4, 1, -2 + i * 2, Furniture.COLORS.get(i) + "_pet_bed", Direction.EAST);
            furniture(4, 1, -2 + i * 2, Furniture.COLORS.get(i + 3) + "_pet_bed", Direction.WEST);
        }
        set(-3, 1, 3, Furniture.get("food_bowl"));
        set(3, 1, 3, Furniture.get("food_bowl"));
        set(-4, 1, 3, Furniture.get("sack"));
        set(4, 1, 3, Furniture.get("sack"));
        for (int x : new int[]{-3, 3}) set(x, 4, 0, hanging(Blocks.LANTERN));
        for (int s : new int[]{-1, 1}) {
            furniture(s * 3, 1, -5, "flower_box", Direction.NORTH);
            furniture(s * 4, 1, -5, "flower_box", Direction.NORTH);
        }
    }

    /** Zlatníkův pavilon na sloupech. */
    private void goldPavilion() {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                if (ax + az > 6) continue;
                boolean pillar = ax == 4 && az == 2 || ax == 2 && az == 4;
                set(x, 0, z, ax + az > 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : (x + z & 1) == 0 ? Blocks.QUARTZ_BLOCK : Blocks.POLISHED_BLACKSTONE);
                if (pillar) for (int y = 1; y <= 4; y++) set(x, y, z, y == 1 || y == 4 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR);
                set(x, 5, z, ax + az > 4 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
                if (ax + az <= 4) set(x, 6, z, ax + az == 4 ? Blocks.CUT_COPPER : Blocks.GOLD_BLOCK);
                if (ax + az <= 1) set(x, 7, z, Blocks.GOLD_BLOCK);
            }
        }
        set(0, 8, 0, Blocks.LIGHTNING_ROD);
        for (int x = -1; x <= 1; x++) set(x, 1, -1, x == 0 ? topSlab(Blocks.QUARTZ_SLAB) : Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        set(-1, 1, 2, Blocks.GOLD_BLOCK);
        set(1, 1, 2, Blocks.RAW_GOLD_BLOCK);
        set(0, 1, 2, Blocks.GILDED_BLACKSTONE);
        set(0, 2, 2, Blocks.BELL);
        set(-3, 1, -1, Furniture.get("pedestal"));
        set(3, 1, -1, Furniture.get("pedestal"));
        show(-3, 1, -1, net.minecraft.world.item.Items.ELYTRA);
        show(3, 1, -1, net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
        for (int s : new int[]{-1, 1}) set(s * 2, 4, 0, hanging(Blocks.LANTERN));
        person(0, 0, Direction.NORTH, Merchants.Role.GOLDSMITH);
    }

    private void show(int x, int y, int z, net.minecraft.world.item.Item item) {
        if (level.getBlockEntity(at(x, y, z)) instanceof cz.mince.furniture.DisplayBlockEntity be) be.setItem(new net.minecraft.world.item.ItemStack(item));
    }
}
