package club.heiqi.qz_architect.building.carpenter;

import club.heiqi.qz_architect.building.carpenter.CarpenterState.Part;

/** 覆盖槽保存放置后的方块值，取料时才去掉方向。宿主负责核对动态注册的物品和方块类型。 */
final class CarpenterCover {
    // 以轴的一端表示无向轴，原木与石英柱的轴序均为 Y、X、Z。
    private static final int[] AXES = { 1, 5, 3 };
    private static final int[] HORIZONTAL = { 3, 4, 2, 5 };

    private CarpenterCover() {}

    static boolean valid(Part part) {
        switch (part.item) {
            case "minecraft:log2":
                return (part.meta & 3) < 2;
            case "minecraft:hay_block":
                return (part.meta & 3) == 0 && part.meta != 12;
            case "minecraft:quartz_block":
                return part.meta <= 4;
            case "minecraft:pumpkin":
            case "minecraft:lit_pumpkin":
                return part.meta < 4;
            default:
                return true;
        }
    }

    static boolean transparent(Part body) {
        if (body == null || body.item == null) {
            return false;
        }
        switch (body.item) {
            case "minecraft:glass":
            case "minecraft:stained_glass":
            case "minecraft:glass_pane":
            case "minecraft:stained_glass_pane":
            case "minecraft:iron_bars":
            case "minecraft:ice":
            case "minecraft:stone_slab":
            case "minecraft:wooden_slab":
                return true;
            default:
                return false;
        }
    }

    static int itemMeta(Part part) {
        switch (part.item) {
            case "minecraft:log":
            case "minecraft:log2":
                return part.meta & 3;
            case "minecraft:hay_block":
            case "minecraft:pumpkin":
            case "minecraft:lit_pumpkin":
                return 0;
            case "minecraft:quartz_block":
                return Math.min(part.meta, 2);
            default:
                return part.meta;
        }
    }

    static Part transform(Part part, int[] faces, int[] upright) {
        int meta = part.meta;
        switch (part.item) {
            case "minecraft:log":
            case "minecraft:log2":
            case "minecraft:hay_block":
                // 四面树皮没有主轴。
                if ((meta & 12) != 12) {
                    meta = itemMeta(part) | (axis(meta >> 2, faces) << 2);
                }
                break;
            case "minecraft:quartz_block":
                if (meta >= 2) {
                    meta = 2 + axis(meta - 2, faces);
                }
                break;
            case "minecraft:pumpkin":
            case "minecraft:lit_pumpkin":
                // 南瓜贴面只能直立，限制的是纹理朝向而非所在槽位。
                if (faces[1] != 1 && upright == null) {
                    return null;
                }
                int front = (faces[1] == 1 ? faces : upright)[HORIZONTAL[meta]];
                for (int index = 0; index < HORIZONTAL.length; index++) {
                    if (front == HORIZONTAL[index]) {
                        meta = index;
                        break;
                    }
                }
                break;
            default:
                return part;
        }
        return meta == part.meta ? part : new Part(part.item, meta);
    }

    private static int axis(int source, int[] faces) {
        int target = faces[AXES[source]];
        for (int index = 0; index < AXES.length; index++) {
            if ((target >> 1) == (AXES[index] >> 1)) {
                return index;
            }
        }
        throw new IllegalArgumentException("无效的木匠覆盖物轴向：" + target);
    }
}
