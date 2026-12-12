package com.moonpark.mesh;

/** Tile indices of textures/game/atlas.png (512x512, 8x8 tiles of 64 px). */
public final class Atlas {
    private Atlas() {}

    public static final int SIZE = 512, TILE = 64, PER_ROW = 8;

    public static final int GRASS = 0, PAVING = 1, ASPHALT = 2, SAND = 3, DIRT = 4, PLASTER = 5, BRICK = 6, WOOD = 7,
            BARK = 8, LEAVES = 9, HEDGE = 10, METAL = 11, RUST = 12, WINDOW = 13, DOOR = 14, ROOF = 15,
            POSTER = 16, STRIPE_RED = 17, STRIPE_BLUE = 18, FUR = 19, BEAR_FACE = 20, BEAR_BELLY = 21, SHIRT = 22, PANTS = 23,
            BACKPACK = 24, FACE_BUNNY = 25, FACE_FOX = 26, FACE_CAT = 27, FACE_FROG = 28, FUR_CREAM = 29, FUR_ORANGE = 30, FUR_GRAY = 31,
            SKIN_GREEN = 32, GOLD = 33, HORSE = 34, FERRIS = 35, CABIN = 36, FUSE = 37, BATTERY = 38, PANEL = 39,
            SIGN_PARK = 40, /* 41 = right half of the park sign */ LAMP_GLASS = 42, HALO = 43, TRASH = 44, WHITE = 45, CONCRETE = 46, FENCE = 47,
            GATE = 48, SIGN_KASSA = 49, SIGN_CAFE = 50, DARK_WOOD = 51, STONE = 52, STONE_FACE = 53, BEAM = 54, CAROUSEL_TOP = 55,
            SHOES = 56, BEAR_BACK = 57, DARK_WALL = 58, SIGN_EXIT = 59;

    private static final float HALF_TEXEL = 0.5f / SIZE;

    /** Atlas U for a tile-local coordinate t in [0,1]. */
    public static float u(int tile, float t) {
        float base = (tile % PER_ROW) * (float) TILE / SIZE;
        return base + HALF_TEXEL + t * ((float) TILE / SIZE - 2 * HALF_TEXEL);
    }

    public static float v(int tile, float t) {
        float base = (tile / PER_ROW) * (float) TILE / SIZE;
        return base + HALF_TEXEL + t * ((float) TILE / SIZE - 2 * HALF_TEXEL);
    }
}
