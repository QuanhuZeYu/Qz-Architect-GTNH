package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.ContentSemanticsProvider;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/**
 * 特效状态在缺少 GT 时仍可解释；控制器生成关系与施工能力分属不同职责。
 * Laser光束在板中心模型空间沿+Y延伸，axis-angle按实际renderer的度数绕块中心旋转；
 * effect_basis随后映射到世界。反射由完整基底保留，不等同于把旋转轴当普通向量镜像。
 */
public final class GregTechEffectSemantics implements ContentSemanticsProvider {
    public static final String PROVIDER = "qz:gregtech-effect";
    public static final String LASER = "gregtech:gt.laserplate";
    public static final String WORMHOLE = "gregtech:gt.wormholerenderer";
    public static final String BLACKHOLE = "gregtech:gt.blackholerenderer";
    public static final String NANOFORGE = "gregtech:gt.nanoforgerenderer";
    private static final Set<String> IDENTITIES = Collections.unmodifiableSet(new LinkedHashSet<>(
        Arrays.asList(LASER, WORMHOLE, BLACKHOLE, NANOFORGE)));
    public GregTechEffectSemantics() {}
    public static Set<String> identities() { return IDENTITIES; }
    public static boolean plate(String identity) { return LASER.equals(identity); }

    public void install() {
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {
            // 特效解释与基底变换闭合，线性资料由 Core 的8倍包络承担。
            @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                return maximumInterpretationBytes();
            }
            public Interpretation interpret(ContentRecord record) throws IOException { return resolve(record); }
            public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
                SpatialTransform transform) { return GregTechEffectSemantics.transform(state, transform); }
        };
        for (String identity : IDENTITIES) ContentSemantics.register(identity, PROVIDER, null, capability);
    }

    public static String lifecycle(String identity) {
        return plate(identity) ? "material_plate_with_controller_beam" : "controller_generated";
    }

    public static String controllerRole(String identity) {
        if (LASER.equals(identity)) return "industrial_laser_engraver";
        if (WORMHOLE.equals(identity)) return "wormhole_generator";
        if (BLACKHOLE.equals(identity)) return "black_hole_compressor";
        return "nano_forge";
    }

    /** 每个世界轴保存 signed(模型轴序号+1)，轴角旋转之后才应用此基底。 */
    public static SemanticValue basis(int[] values) {
        return SemanticValue.list(Arrays.asList(SemanticValue.intValue(values[0]),
            SemanticValue.intValue(values[1]), SemanticValue.intValue(values[2])));
    }
    public static int[] basis(SemanticValue state) {
        SemanticValue value = SemanticFields.get(state, "effect_basis");
        if (value == null || value.type != SemanticValue.Type.LIST || value.list().size() != 3) return null;
        int[] result = new int[3];
        boolean[] seen = new boolean[3];
        for (int i = 0; i < 3; i++) {
            SemanticValue axis = value.list().get(i);
            if (axis.type != SemanticValue.Type.INT || axis.bits() == 0 || axis.bits() < -3 || axis.bits() > 3) return null;
            int n = (int) axis.bits();
            if (seen[Math.abs(n) - 1]) return null;
            seen[Math.abs(n) - 1] = true;
            result[i] = n;
        }
        return result;
    }

    /** Q 左乘已有基底；axis-angle 仍定义在原模型基底，不把旋转轴误作镜像下的极向量。 */
    public static SemanticValue transform(SemanticValue state, SpatialTransform transform) {
        int[] old = basis(state);
        if (old == null) return null;
        int[] q = transform.basis(), next = new int[3];
        for (int i = 0; i < 3; i++) next[i] = (q[i] < 0 ? -1 : 1) * old[Math.abs(q[i]) - 1];
        return SemanticFields.with(state, "effect_basis", basis(next));
    }

    public static Map<String, SemanticValue.Type> fields(String identity) {
        Map<String, SemanticValue.Type> fields = new LinkedHashMap<>();
        fields.put("effect_basis", SemanticValue.Type.LIST);
        fields.put("lifecycle", SemanticValue.Type.TEXT);
        fields.put("controller_role", SemanticValue.Type.TEXT);
        fields.put("block_entity", SemanticValue.Type.BOOLEAN);
        if (LASER.equals(identity)) {
            rgb(fields, "beam_");
            fields.put("beam_active", SemanticValue.Type.BOOLEAN);
            fields.put("beam_parallel", SemanticValue.Type.BOOLEAN);
            for (String axis : Arrays.asList("x", "y", "z")) fields.put("rotation_axis_" + axis, SemanticValue.Type.DOUBLE);
            fields.put("rotation_degrees", SemanticValue.Type.DOUBLE);
        } else if (WORMHOLE.equals(identity)) {
            fields.put("destination_dimension", SemanticValue.Type.TEXT);
            fields.put("destination_abbreviation", SemanticValue.Type.TEXT);
            fields.put("radius", SemanticValue.Type.DOUBLE);
        } else if (BLACKHOLE.equals(identity)) {
            fields.put("stability", SemanticValue.Type.FLOAT);
            fields.put("growing", SemanticValue.Type.BOOLEAN);
            fields.put("scale_start_world_tick", SemanticValue.Type.LONG);
            rgb(fields, "beam_");
            fields.put("beam_active", SemanticValue.Type.BOOLEAN);
        } else if (NANOFORGE.equals(identity)) {
            fields.put("running", SemanticValue.Type.BOOLEAN);
            fields.put("animation_seconds", SemanticValue.Type.FLOAT);
            rgb(fields, "core_");
        }
        return Collections.unmodifiableMap(fields);
    }
    private static void rgb(Map<String, SemanticValue.Type> fields, String prefix) {
        for (String color : Arrays.asList("red", "green", "blue")) fields.put(prefix + color, SemanticValue.Type.FLOAT);
    }

    public static double number(SemanticValue state, String key) {
        SemanticValue value = SemanticFields.get(state, key);
        if (value == null) return Double.NaN;
        if (value.type == SemanticValue.Type.FLOAT) return Float.intBitsToFloat((int) value.bits());
        if (value.type == SemanticValue.Type.DOUBLE) return Double.longBitsToDouble(value.bits());
        return Double.NaN;
    }

    public static String problem(String identity, SemanticValue state) {
        if (!IDENTITIES.contains(identity)) return "未声明的GT特效合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT特效缺少正式状态";
        String sourceProblem = GregTechEffectState.sourceProblem(identity, SemanticFields.get(state, "properties"));
        if (!sourceProblem.isEmpty()) return sourceProblem;
        Map<String, SemanticValue.Type> fields = fields(identity);
        for (Map.Entry<String, SemanticValue.Type> field : fields.entrySet()) {
            SemanticValue value = SemanticFields.get(state, field.getKey());
            if (value == null || value.type != field.getValue()) return "GT特效正式字段缺席或类型不符：" + field.getKey();
            if (value.type == SemanticValue.Type.FLOAT || value.type == SemanticValue.Type.DOUBLE) {
                double number = number(state, field.getKey());
                if (!Double.isFinite(number)) return "GT特效浮点字段不是有限数：" + field.getKey();
                if ((field.getKey().startsWith("beam_") || field.getKey().startsWith("core_")
                    || field.getKey().equals("stability")) && (number < 0 || number > 1))
                    return "GT特效颜色或稳定性超出0..1：" + field.getKey();
                if ((field.getKey().equals("radius") || field.getKey().equals("animation_seconds")) && number < 0)
                    return "GT特效半径或动画时间为负：" + field.getKey();
            }
            if (value.type == SemanticValue.Type.TEXT && value.text().isEmpty()) return "GT特效命名字段为空：" + field.getKey();
        }
        if (basis(state) == null) return "GT特效基底不是带符号轴置换";
        if (!lifecycle(identity).equals(SemanticFields.text(state, "lifecycle"))
            || !controllerRole(identity).equals(SemanticFields.text(state, "controller_role"))) return "GT特效生命周期或所属控制器职责不符";
        if (!SemanticFields.flag(state, "block_entity")) return "GT特效缺少实际块实体承载";
        if (LASER.equals(identity) && number(state, "rotation_degrees") != 0
            && number(state, "rotation_axis_x") == 0 && number(state, "rotation_axis_y") == 0
            && number(state, "rotation_axis_z") == 0) return "GT光束非零旋转缺少旋转轴";
        if (BLACKHOLE.equals(identity) && SemanticFields.get(state, "scale_start_world_tick").bits() < 0)
            return "GT黑洞缩放起始世界tick为负";
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            if (fields.containsKey(field.getKey())) continue;
            SemanticValue.Type type = field.getValue().type;
            if ((field.getKey().equals("properties") || field.getKey().equals("relations")) && type == SemanticValue.Type.PROPERTIES) continue;
            if (field.getKey().equals("semantic_complete") && type == SemanticValue.Type.BOOLEAN) {
                if (field.getValue().bits() == 0) return "GT特效正式状态明确不完整";
                continue;
            }
            if (field.getKey().equals("semantic_gap") && type == SemanticValue.Type.TEXT) {
                if (!field.getValue().text().isEmpty()) return field.getValue().text();
                continue;
            }
            return "GT特效尚未声明字段或类型：" + field.getKey();
        }
        return "";
    }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        String problem = problem(record.contract, record.value);
        return new Interpretation(record.contract, record.value, true,
            plate(record.contract) ? Collections.singletonList(new Material("gregtech:Laser_Plate", 0, 1)) : Collections.emptyList(),
            Collections.emptyList(), null, null, false, problem, record.value, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }
}
