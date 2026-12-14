package club.heiqi.qz_architect.building.binnie;

import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import java.util.Arrays;
import java.util.List;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 只保存可逆名称。单色块没有副材及纹样，陶瓷砖的横竖版是不同成品。 */
public final class BinnieState {
    private static final List<String> FACES = Arrays.asList("down", "up", "north", "south", "west", "east");
    // 各安装面上从零转开始的局部东向；下一列即当前局部南向。
    private static final int[][] EAST = {
        { 5, 2, 4, 3 },
        { 5, 3, 4, 2 },
        { 4, 0, 5, 1 },
        { 5, 0, 4, 1 },
        { 3, 0, 2, 1 },
        { 2, 0, 3, 1 },
    };

    public final String primary;
    public final String secondary;
    public final String pattern;
    public final int face;
    public final int turn;

    BinnieState(String primary, String secondary, String pattern, int face, int turn) {
        this.primary = primary;
        this.secondary = secondary;
        this.pattern = pattern;
        this.face = face;
        this.turn = turn;
    }

    SemanticValue value() {
        return SemanticValue.properties(
            property("semantic_complete", SemanticValue.bool(true)),
            property("primary", SemanticValue.text(primary)),
            property("secondary", SemanticValue.text(secondary)),
            property("pattern", SemanticValue.text(pattern)),
            property("facing", SemanticValue.text(FACES.get(face))),
            property("turn", SemanticValue.intValue(turn)));
    }

    private static boolean name(String text) {
        if (text == null || text.isEmpty() || text.length() > 96) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_' && c != '.') return false;
        }
        return true;
    }

    public static BinnieState decode(String identity, SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 6
            || !SemanticFields.flag(value, "semantic_complete")) return null;
        String primary = SemanticFields.text(value, "primary");
        String secondary = SemanticFields.text(value, "secondary");
        String pattern = SemanticFields.text(value, "pattern");
        int face = FACES.indexOf(SemanticFields.text(value, "facing"));
        int turn = SemanticFields.integer(value, "turn", -1);
        if (face < 0 || turn < 0 || turn > 3 || !name(primary)
            || SemanticFields.get(value, "turn").type != SemanticValue.Type.INT) return null;
        boolean design = BinnieSemantics.designed(identity);
        if (!design && (face != 1 || turn != 0)) return null;
        if (design || BinnieSemantics.BRICK.equals(identity)) {
            if (!name(secondary) || !name(pattern)) return null;
        } else if (!"".equals(secondary) || !"".equals(pattern)) {
            return null;
        }
        return new BinnieState(primary, secondary, pattern, face, turn);
    }

    private static int map(int side, SpatialTransform transform) {
        return FACES.indexOf(SpatialState.direction(FACES.get(side), transform));
    }

    SemanticValue transform(SpatialTransform transform) {
        return orient(transform, false);
    }

    SemanticValue fit(SpatialTransform transform) {
        return orient(transform, true);
    }

    private SemanticValue orient(SpatialTransform transform, boolean allowReflectionLoss) {
        int normal = map(face, transform);
        int east = map(EAST[face][turn], transform);
        int south = map(EAST[face][(turn + 1) & 3], transform);
        for (int i = 0; i < 4; i++) {
            // 部分适配保留安装法线与纹样横向，不改纹样成品。
            if (EAST[normal][i] == east && (allowReflectionLoss || EAST[normal][(i + 1) & 3] == south)) {
                return new BinnieState(primary, secondary, pattern, normal, i).value();
            }
        }
        // 原生没有镜像位，保留核心的未解析局部基，不能把反射误当旋转。
        return null;
    }
}
