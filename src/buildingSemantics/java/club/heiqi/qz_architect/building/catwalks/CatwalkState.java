package club.heiqi.qz_architect.building.catwalks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;

/** 语义记录世界坐标下的开口；只有边界编码区分走道绝对位与笼梯相对位。 */
public final class CatwalkState {
    static final String COLUMN = "catwalks:support_column";
    static final String WALK = "catwalks:catwalk_unlit";
    static final String LADDER = "catwalks:cagedLadder_north_unlit";
    static final String LIGHT = "catwalks:ropeLight";
    static final String TAPE = "catwalks:cautionTape";

    private static final String[] SIDES = { "north", "south", "west", "east" };
    // 原生相对面换算中，_east 的梯面在西侧，_west 在东侧。按真实梯面索引注册名。
    private static final String[] LADDER_NAMES = { "north", "south", "east", "west" };
    private static final String[] AXES = { "y", "z", "x" };
    // 行、列都按北、南、西、东排列，行选梯面，列选世界面。走道与朝北笼梯同序。
    private static final int[][] OPEN = {
        { 8, 4, 2, 1 },
        { 4, 8, 1, 2 },
        { 1, 2, 8, 4 },
        { 2, 1, 4, 8 }
    };
    private static final Map<String, CatwalkState[]> NATIVE = new LinkedHashMap<>();
    private static final Map<SemanticValue, CatwalkState> STATES = new HashMap<>();

    static {
        bind(COLUMN, -1, false, false, false);
        for (int options = 0; options < 8; options++) {
            boolean lights = (options & 1) != 0;
            boolean bottom = (options & 2) == 0;
            boolean tape = (options & 4) != 0;
            String suffix = (lights ? "_lit" : "_unlit") + (bottom ? "" : "_nobottom") + (tape ? "_tape" : "");
            bind("catwalks:catwalk" + suffix, -1, lights, bottom, tape);
            for (int i = 0; i < SIDES.length; i++) {
                bind("catwalks:cagedLadder_" + LADDER_NAMES[i] + suffix, i + 2, lights, bottom, tape);
            }
        }
    }

    public final String identity;
    public final int metadata;
    public final int direction;
    public final boolean column, ladder, lights, bottom, tape;
    final SemanticValue value;
    final List<Material> products;

    private static void bind(String identity, int direction, boolean lights, boolean bottom, boolean tape) {
        CatwalkState[] states = new CatwalkState[COLUMN.equals(identity) ? AXES.length : 16];
        for (int meta = 0; meta < states.length; meta++) {
            CatwalkState state = new CatwalkState(identity, meta, direction, lights, bottom, tape);
            states[meta] = state;
            if (STATES.put(state.value, state) != null) {
                throw new IllegalStateException("走道构件状态重复：" + identity + "/" + meta);
            }
        }
        NATIVE.put(identity, states);
    }

    private CatwalkState(String identity, int metadata, int direction, boolean lights, boolean bottom, boolean tape) {
        this.identity = identity;
        this.metadata = metadata;
        this.direction = direction;
        this.column = COLUMN.equals(identity);
        this.ladder = direction >= 2;
        this.lights = lights;
        this.bottom = bottom;
        this.tape = tape;
        this.value = describe();
        List<Material> items = new ArrayList<>(3);
        items.add(new Material(column ? COLUMN : ladder ? LADDER : WALK, 0, 1));
        if (lights) items.add(new Material(LIGHT, 0, 1));
        // 走道拆除不一定返还胶带；原生安装仍消耗一份。
        if (tape) items.add(new Material(TAPE, 0, 1));
        this.products = Collections.unmodifiableList(items);
    }

    public boolean open(int face) {
        if (column || face < 2 || face > 5) return false;
        int row = ladder ? direction - 2 : 0;
        return (metadata & OPEN[row][face - 2]) != 0;
    }

    private SemanticValue describe() {
        if (column) {
            return SemanticValue.properties(
                SemanticValue.property("axis", SemanticValue.text(AXES[metadata])),
                SemanticValue.property("block_entity", SemanticValue.bool(false)),
                SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
        }
        List<String> openings = new ArrayList<>(4);
        for (int i = 0; i < SIDES.length; i++) {
            if (open(i + 2)) openings.add(SIDES[i]);
        }
        String connections = SpatialState.faces(openings.toArray(new String[0]));
        SemanticValue state = SemanticValue.properties(
            SemanticValue.property("up", SemanticValue.text("up")),
            SemanticValue.property("connections", SemanticValue.text(connections)),
            SemanticValue.property("bottom", SemanticValue.bool(bottom)),
            SemanticValue.property("lights", SemanticValue.bool(lights)),
            SemanticValue.property("tape", SemanticValue.bool(tape)),
            SemanticValue.property("block_entity", SemanticValue.bool(false)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
        return ladder ? SemanticFields.with(state, "facing", SemanticValue.text(SIDES[direction - 2])) : state;
    }

    static Set<String> identities() {
        return Collections.unmodifiableSet(NATIVE.keySet());
    }

    static CatwalkState nativeState(String identity, int metadata) {
        CatwalkState[] states = NATIVE.get(identity);
        return states == null || metadata < 0 || metadata >= states.length ? null : states[metadata];
    }

    public static CatwalkState decode(String identity, SemanticValue value) {
        CatwalkState state = STATES.get(value);
        if (state == null || state.identity.equals(identity)) return state;
        // 旋转改变梯面的原生注册名，但不会改变底板及附件。
        CatwalkState source = nativeState(identity, 0);
        return source != null && source.ladder && state.ladder && source.bottom == state.bottom
            && source.lights == state.lights && source.tape == state.tape ? state : null;
    }
}
