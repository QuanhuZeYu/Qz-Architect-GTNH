package club.heiqi.qz_architect.building.shape;

import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 形状和材料属于成品，安装面、转角、局部横移和世界断连面属于现场。发光由外层合同表达。 */
public final class ShapeState {
    public final int shape;
    public final String base;
    public final int baseMeta;
    public final String secondary;
    public final int secondaryMeta;
    public final int side;
    public final int turn;
    public final int offset;
    public final int disabledConnections;

    public ShapeState(int shape, String base, int baseMeta, String secondary, int secondaryMeta,
        int side, int turn, int offset, int disabledConnections) {
        this.shape = shape;
        this.base = base;
        this.baseMeta = baseMeta;
        this.secondary = secondary;
        this.secondaryMeta = secondaryMeta;
        this.side = side;
        this.turn = turn;
        this.offset = offset;
        this.disabledConnections = disabledConnections;
    }

    public double offsetX() {
        return offset / 16.0;
    }

    public int globalFace(int localFace) {
        return ShapeOrientation.globalFace(side, turn, localFace);
    }

    public int localFace(int globalFace) {
        for (int face = 0; face < 6; face++) {
            if (globalFace(face) == globalFace) {
                return face;
            }
        }
        throw new IllegalArgumentException("无效的世界面：" + globalFace);
    }

    public boolean window() {
        return shape >= 30 && shape <= 32;
    }

    // 屋面和含覆层表面的模型可用饰面板；玻璃窗采用独立的玻璃板需求。
    public boolean acceptsCladding() {
        return shape >= 0 && shape <= 9 || shape == 18 || shape == 19
            || shape >= 40 && shape <= 45 || shape >= 90 && shape <= 114 || shape == 116;
    }

    // 1.12.19 的持久化编号不连续；60 是锯台产出的饰面板物品。
    private boolean placeable() {
        return shape >= 0 && shape <= 28 || shape >= 30 && shape <= 38
            || shape >= 40 && shape <= 45 || shape >= 50 && shape <= 56
            || shape >= 61 && shape <= 68 || shape >= 70 && shape <= 88
            || shape >= 90 && shape <= 116;
    }

    public String problem() {
        if (!placeable()) {
            return "未支持的建筑形状编号：" + shape;
        }
        if (side < 0 || side >= 6 || turn < 0 || turn >= 4 || offset < Byte.MIN_VALUE || offset > Byte.MAX_VALUE) {
            return "建筑形状的安装面、转角或横移无效";
        }
        if ((disabledConnections & ~63) != 0) {
            return "建筑形状的断连掩码超出六面";
        }
        if (!material(base, baseMeta)) {
            return "建筑形状主材无效";
        }
        if (secondary == null) {
            return secondaryMeta == 0 ? "" : "建筑形状缺少副材名称";
        }
        if (!material(secondary, secondaryMeta)) {
            return "建筑形状副材无效";
        }
        if (window()) {
            boolean pane = "minecraft:glass_pane".equals(secondary) && secondaryMeta == 0
                || "minecraft:stained_glass_pane".equals(secondary);
            return pane ? "" : "建筑窗框需要玻璃板";
        }
        return acceptsCladding() ? "" : "此建筑形状没有饰面层";
    }

    private static boolean material(String name, int meta) {
        if (name == null || name.length() > 512 || meta < 0 || meta > 15 || "minecraft:air".equals(name)) {
            return false;
        }
        int separator = name.indexOf(':');
        return separator > 0 && separator < name.length() - 1 && name.indexOf('\0') < 0;
    }

    public SemanticValue value() {
        return SemanticValue.properties(
            property("semantic_complete", SemanticValue.bool(true)),
            property("shape", SemanticValue.intValue(shape)),
            property("base", SemanticValue.text(base)),
            property("base_meta", SemanticValue.intValue(baseMeta)),
            property("secondary", secondary == null ? SemanticValue.nullValue() : SemanticValue.text(secondary)),
            property("secondary_meta", SemanticValue.intValue(secondaryMeta)),
            property("side", SemanticValue.intValue(side)),
            property("turn", SemanticValue.intValue(turn)),
            property("offset", SemanticValue.intValue(offset)),
            property("disabled_connections", SemanticValue.intValue(disabledConnections)));
    }

    /** 结构不符时拒绝解码，尤其不能丢弃核心保留的 local_basis 后按原状安装。 */
    public static ShapeState decode(SemanticValue value) {
        int size = SemanticFields.flag(value, "semantic_complete") ? 10 : 9;
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != size) {
            return null;
        }
        String base = SemanticFields.text(value, "base");
        SemanticValue secondary = SemanticFields.get(value, "secondary");
        if (base == null || secondary == null
            || secondary.type != SemanticValue.Type.NULL && secondary.type != SemanticValue.Type.TEXT) {
            return null;
        }
        for (String field : INTEGER_FIELDS) {
            SemanticValue item = SemanticFields.get(value, field);
            if (item == null || item.type != SemanticValue.Type.INT) {
                return null;
            }
        }
        return new ShapeState(SemanticFields.integer(value, "shape", 0), base,
            SemanticFields.integer(value, "base_meta", 0), SemanticFields.text(value, "secondary"),
            SemanticFields.integer(value, "secondary_meta", 0), SemanticFields.integer(value, "side", 0),
            SemanticFields.integer(value, "turn", 0), SemanticFields.integer(value, "offset", 0),
            SemanticFields.integer(value, "disabled_connections", 0));
    }

    private static final String[] INTEGER_FIELDS = {
        "shape", "base_meta", "secondary_meta", "side", "turn", "offset", "disabled_connections"
    };
}
