package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 265 持久化来源词汇与正式字段逐一对应，完整来源本身不构成语义完整性证明。 */
public final class GregTechEffectState {
    private GregTechEffectState() {}
    public static final class Field {
        public final String name, source;
        public final SemanticValue.Type type;
        private Field(String name, String source, SemanticValue.Type type) {
            this.name = name; this.source = source; this.type = type;
        }
    }
    private static Field f(String name, String source, SemanticValue.Type type) { return new Field(name, source, type); }
    private static final List<Field> LASER = Collections.unmodifiableList(Arrays.asList(
        f("beam_red", "rgb_red", SemanticValue.Type.FLOAT), f("beam_green", "rgb_green", SemanticValue.Type.FLOAT),
        f("beam_blue", "rgb_blue", SemanticValue.Type.FLOAT), f("beam_active", "shouldRender", SemanticValue.Type.BOOLEAN),
        f("beam_parallel", "realism", SemanticValue.Type.BOOLEAN), f("rotation_axis_x", "rotAxisX", SemanticValue.Type.DOUBLE),
        f("rotation_axis_y", "rotAxisY", SemanticValue.Type.DOUBLE), f("rotation_axis_z", "rotAxisZ", SemanticValue.Type.DOUBLE),
        f("rotation_degrees", "rotationAngle", SemanticValue.Type.DOUBLE)));
    private static final List<Field> WORMHOLE = Collections.singletonList(f("radius", "targetRadius", SemanticValue.Type.DOUBLE));
    private static final List<Field> BLACKHOLE = Collections.unmodifiableList(Arrays.asList(
        f("stability", "BLACKHOLESTABILITY", SemanticValue.Type.FLOAT), f("growing", "BLACKHOLESCALING", SemanticValue.Type.BOOLEAN),
        f("scale_start_world_tick", "BLACKHOLESTART_TIME", SemanticValue.Type.LONG),
        f("beam_red", "BLACKHOLECOLOR_RED", SemanticValue.Type.FLOAT), f("beam_green", "BLACKHOLECOLOR_GREEN", SemanticValue.Type.FLOAT),
        f("beam_blue", "BLACKHOLECOLOR_BLUE", SemanticValue.Type.FLOAT), f("beam_active", "BLACKHOLELASER_RENDER", SemanticValue.Type.BOOLEAN)));
    private static final List<Field> NANOFORGE = Collections.unmodifiableList(Arrays.asList(
        f("running", "NANOFORGE_RUNNING", SemanticValue.Type.BOOLEAN), f("animation_seconds", "NANOFORGE_TIMER", SemanticValue.Type.FLOAT),
        f("core_red", "NANOFORGE_RED", SemanticValue.Type.FLOAT), f("core_green", "NANOFORGE_GREEN", SemanticValue.Type.FLOAT),
        f("core_blue", "NANOFORGE_BLUE", SemanticValue.Type.FLOAT)));
    public static List<Field> fields(String identity) {
        if (GregTechEffectSemantics.LASER.equals(identity)) return LASER;
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) return WORMHOLE;
        if (GregTechEffectSemantics.BLACKHOLE.equals(identity)) return BLACKHOLE;
        if (GregTechEffectSemantics.NANOFORGE.equals(identity)) return NANOFORGE;
        return Collections.emptyList();
    }
    public static String tileId(String identity) {
        if (GregTechEffectSemantics.LASER.equals(identity)) return "LaserRenderer";
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) return "WormholeRender";
        if (GregTechEffectSemantics.BLACKHOLE.equals(identity)) return "BlackholeRender";
        if (GregTechEffectSemantics.NANOFORGE.equals(identity)) return "NanoForgeRender";
        return "";
    }
    public static SemanticValue empty(String identity) {
        return SemanticValue.properties(
            SemanticValue.property("effect_basis", GregTechEffectSemantics.basis(new int[] {1, 2, 3})),
            SemanticValue.property("lifecycle", SemanticValue.text(GregTechEffectSemantics.lifecycle(identity))),
            // 265 TE未持久化所属控制器坐标，只声明可独立解释的生成职责。
            SemanticValue.property("controller_role", SemanticValue.text(GregTechEffectSemantics.controllerRole(identity))),
            SemanticValue.property("block_entity", SemanticValue.bool(true)));
    }
    public static SemanticValue project(String identity, SemanticValue source) {
        SemanticValue state = SemanticFields.with(empty(identity), "properties", source);
        for (Field field : fields(identity)) {
            SemanticValue value = SemanticFields.get(source, field.source);
            if (value == null) continue;
            if (field.type == SemanticValue.Type.BOOLEAN) {
                if (value.type != SemanticValue.Type.BYTE || (value.bits() != 0 && value.bits() != 1)) continue;
                value = SemanticValue.bool(value.bits() != 0);
            }
            state = SemanticFields.with(state, field.name, value);
        }
        String problem = sourceProblem(identity, source);
        if (!problem.isEmpty()) state = SemanticFields.with(state, "semantic_gap", SemanticValue.text(problem));
        return SemanticFields.with(state, "semantic_complete", SemanticValue.bool(true));
    }
    public static String sourceProblem(String identity, SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT特效来源不是compound";
        if (!tileId(identity).equals(SemanticFields.text(source, "id"))) return "GT特效来源块实体id不符合265定义";
        for (Field field : fields(identity)) {
            SemanticValue value = SemanticFields.get(source, field.source);
            SemanticValue.Type expected = field.type == SemanticValue.Type.BOOLEAN ? SemanticValue.Type.BYTE : field.type;
            if (value == null || value.type != expected) return "GT特效来源字段缺席或类型不符：" + field.source;
            if (field.type == SemanticValue.Type.BOOLEAN && value.bits() != 0 && value.bits() != 1)
                return "GT特效来源布尔编码不是0或1：" + field.source;
        }
        for (Map.Entry<String, SemanticValue> field : source.propertyValues().entrySet()) {
            String key = field.getKey();
            if (key.equals("id")) continue;
            if (key.equals("x") || key.equals("y") || key.equals("z")) {
                if (field.getValue().type != SemanticValue.Type.INT) return "GT特效来源坐标类型不符：" + key;
                continue;
            }
            if (GregTechEffectSemantics.WORMHOLE.equals(identity) && (key.equals("dimIndex") || key.equals("dimID"))) {
                if (field.getValue().type != SemanticValue.Type.INT) return "GT虫洞来源维度索引类型不符";
                continue;
            }
            boolean known = false;
            for (Field mapped : fields(identity)) if (mapped.source.equals(key)) { known = true; break; }
            if (!known) return "GT特效保留尚未解释的来源字段：" + key;
        }
        if (GregTechEffectSemantics.WORMHOLE.equals(identity)) {
            SemanticValue index = SemanticFields.get(source, "dimIndex"), legacy = SemanticFields.get(source, "dimID");
            if (index == null && legacy == null) return "GT虫洞来源缺少维度索引";
            if (index != null && legacy != null && !index.equals(legacy)) return "GT虫洞新旧维度索引相互冲突";
        }
        return "";
    }
}
