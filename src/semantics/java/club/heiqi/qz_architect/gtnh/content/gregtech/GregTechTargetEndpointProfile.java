package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 目标相对主体格位表达，维度归安装现场。 */
public final class GregTechTargetEndpointProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:target_endpoint";
    public static final GregTechTargetEndpointProfile INSTANCE = new GregTechTargetEndpointProfile();
    public static final SemanticValue SELF = mode("self"), UNMAPPED = mode("unmapped");
    private static final String[] OFFSET = {"dx", "dy", "dz"};

    private GregTechTargetEndpointProfile() {}

    private static SemanticValue mode(String mode) {
        return SemanticValue.properties(SemanticValue.property("target", SemanticValue.text(mode)));
    }

    public static SemanticValue local(int dx, int dy, int dz, String block, int machine) {
        SemanticValue value = SemanticValue.properties(
            SemanticValue.property("target", SemanticValue.text("local")),
            SemanticValue.property("dx", SemanticValue.intValue(dx)),
            SemanticValue.property("dy", SemanticValue.intValue(dy)),
            SemanticValue.property("dz", SemanticValue.intValue(dz)),
            SemanticValue.property("block", SemanticValue.text(block)));
        return machine < 0 ? value : SemanticFields.with(value, "machine", SemanticValue.intValue(machine));
    }

    public static boolean linked(SemanticValue value) {
        return "local".equals(SemanticFields.text(value, "target"));
    }

    public static int[] offset(SemanticValue value) {
        return new int[] {SemanticFields.integer(value, OFFSET[0], 0), SemanticFields.integer(value, OFFSET[1], 0),
            SemanticFields.integer(value, OFFSET[2], 0)};
    }

    @Override public String validate(SemanticValue value) {
        if (SELF.equals(value) || UNMAPPED.equals(value)) return "";
        if (!linked(value)) return "GT目标端点缺少正式目标种类";
        SemanticValue machine = SemanticFields.get(value, "machine");
        if (value.propertyValues().size() != (machine == null ? 5 : 6)) return "GT目标端点字段不完整";
        String block = SemanticFields.text(value, "block");
        if (block == null || block.length() > 256 || block.indexOf(':') <= 0 || block.endsWith(":"))
            return "GT目标端点缺少目标方块身份";
        if (machine != null && (machine.type != SemanticValue.Type.INT || machine.bits() <= 0 || machine.bits() > Short.MAX_VALUE))
            return "GT目标端点机器编号无效";
        boolean nonzero = false;
        for (String key : OFFSET) {
            SemanticValue axis = SemanticFields.get(value, key);
            if (axis == null || axis.type != SemanticValue.Type.INT || axis.bits() <= Integer.MIN_VALUE || axis.bits() > Integer.MAX_VALUE)
                return "GT目标端点相对格位超出坐标域";
            nonzero |= axis.bits() != 0;
        }
        return nonzero ? "" : "GT自身目标需要self声明";
    }

    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        if (!validate(value).isEmpty()) return null;
        if (!linked(value)) return value;
        int[] axis = transform.basis(), local = offset(value), transformed = new int[3];
        for (int i = 0; i < transformed.length; i++) {
            int direction = axis[i];
            transformed[i] = (direction < 0 ? -1 : 1) * local[Math.abs(direction) - 1];
        }
        return local(transformed[0], transformed[1], transformed[2], SemanticFields.text(value, "block"),
            SemanticFields.integer(value, "machine", -1));
    }

    // 原生绝对地址只在来源附件保留，正式主体不投影任何原生地址或调试字段。
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public long maximumInterpretationBytes() { return 1024; }
}
