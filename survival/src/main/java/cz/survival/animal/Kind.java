package cz.survival.animal;

import net.minecraft.world.entity.MobCategory;

/** Druhy zvířat a jejich čísla. Vzhled je v assets/survival/critters, vyrábí ho tools/zvirata.py. */
public enum Kind {
    DEER(0.9f, 1.5f, 14, 0.24, 0, MobCategory.CREATURE, 0x9A6A3E, 0xD8C0A0, "deer_food"),
    BEAR(1.4f, 1.4f, 34, 0.25, 7, MobCategory.CREATURE, 0x5A3D28, 0xA5815A, "bear_food"),
    SQUIRREL(0.35f, 0.4f, 4, 0.33, 0, MobCategory.CREATURE, 0xB5562A, 0xF0E4D0, "squirrel_food"),
    BOAR(0.9f, 1, 20, 0.25, 4, MobCategory.CREATURE, 0x4A3A30, 0xB08A7C, "boar_food"),
    BEAVER(0.7f, 0.65f, 12, 0.2, 2, MobCategory.CREATURE, 0x6A4528, 0x3A2F2A, "beaver_food"),
    HEDGEHOG(0.4f, 0.4f, 6, 0.16, 0, MobCategory.CREATURE, 0x3A2C20, 0xC8A888, "small_food"),
    BADGER(0.7f, 0.7f, 16, 0.24, 4, MobCategory.CREATURE, 0x77756F, 0xF0ECE2, "small_food"),
    OWL(0.5f, 0.9f, 8, 0.2, 2, MobCategory.CREATURE, 0x8A6A48, 0xF7B52C, "small_food"),
    DUCK(0.45f, 0.65f, 6, 0.2, 0, MobCategory.CREATURE, 0x1F7A4C, 0xE8A838, "duck_food"),
    HERON(0.5f, 1.4f, 10, 0.2, 2, MobCategory.CREATURE, 0x8F9DAB, 0xF0F2F2, "small_food"),
    SALAMANDER(0.45f, 0.25f, 6, 0.14, 0, MobCategory.AMBIENT, 0x1C1A1C, 0xF2C21C, "small_food"),
    CRAYFISH(0.4f, 0.25f, 4, 0.14, 1, MobCategory.WATER_AMBIENT, 0x7A4A30, 0x9A6A48, "small_food"),
    DRAGONFLY(0.35f, 0.3f, 2, 0.2, 0, MobCategory.AMBIENT, 0x2F9AB8, 0xD8F4FA, "small_food"),
    LYNX(0.7f, 1, 18, 0.29, 4, MobCategory.CREATURE, 0xC09A6A, 0x17110D, "small_food");

    public final float width, height;
    public final double health, speed, damage;
    public final MobCategory category;
    public final int color, spots;
    public final String food;

    Kind(float width, float height, double health, double speed, double damage, MobCategory category, int color, int spots, String food) {
        this.width = width;
        this.height = height;
        this.health = health;
        this.speed = speed;
        this.damage = damage;
        this.category = category;
        this.color = color;
        this.spots = spots;
        this.food = food;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean flies() {
        return this == OWL || this == DUCK || this == HERON || this == DRAGONFLY;
    }

    public boolean swims() {
        return this == BEAVER || this == DUCK || this == SALAMANDER || this == CRAYFISH;
    }

    /** Přes den spí, v noci vyráží. */
    public boolean nocturnal() {
        return this == HEDGEHOG || this == BADGER || this == OWL;
    }
}
