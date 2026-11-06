package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 对外正面、实际上方与镜像构成唯一物理姿态，不保留原生重复枚举。 */
public final class GregTechAlignmentProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:alignment";
    // 只重建三个标量姿态字段及三轴数组，归父固定项与 Core 线性包络。
    @Override public long maximumInterpretationBytes() { return 0; }
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mFacing", "eRotation", "eFlip")));
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 3) return "GT姿态需要forward/up/mirrored三项";
        String forward = SemanticFields.text(value, "forward"), up = SemanticFields.text(value, "up");
        if (!GregTechMetaState.SIDES.contains(forward) || !GregTechMetaState.SIDES.contains(up)) return "GT姿态方向不是命名六侧";
        if (axis(forward) == axis(up)) return "GT姿态forward与up必须正交";
        SemanticValue mirrored = SemanticFields.get(value, "mirrored");
        return mirrored != null && mirrored.type == SemanticValue.Type.BOOLEAN ? "" : "GT姿态mirrored不是BOOLEAN";
    }
    private static int axis(String side) { return GregTechMetaState.SIDES.indexOf(side) / 2; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        if (!validate(value).isEmpty()) return null;
        String forward = SpatialState.direction(SemanticFields.text(value, "forward"), transform), up = SpatialState.direction(SemanticFields.text(value, "up"), transform);
        int[] basis = transform.basis();
        int inversions = 0;
        for (int i = 0; i < 3; i++) for (int j = i + 1; j < 3; j++) if (Math.abs(basis[i]) > Math.abs(basis[j])) inversions++;
        boolean reflected = (inversions & 1) != 0;
        for (int axis : basis) if (axis < 0) reflected = !reflected;
        return pose(forward, up, SemanticFields.flag(value, "mirrored") ^ reflected);
    }
    public static SemanticValue pose(String forward, String up, boolean mirrored) {
        return SemanticValue.properties(SemanticValue.property("forward", SemanticValue.text(forward)),
            SemanticValue.property("up", SemanticValue.text(up)), SemanticValue.property("mirrored", SemanticValue.bool(mirrored)));
    }
    /** 仅在显式alignment出现时迁移旧别名；同存不一致不能猜测。 */
    public static SemanticValue normalize(SemanticValue state) {
        SemanticValue declared = SemanticFields.get(state, "profiles");
        if (declared != null && declared.type != SemanticValue.Type.PROPERTIES) return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT配置profiles不是compound"));
        // normalize本身由MetaProfiles调用，直接读取当前profile，避免values再次进入normalize。
        SemanticValue value = SemanticFields.get(declared, ID), legacy = SemanticFields.get(state, "facing"), raw = SemanticFields.get(state, "properties");
        if (value == null) {
            SemanticValue rotation = SemanticFields.get(raw, "eRotation"), flip = SemanticFields.get(raw, "eFlip");
            if (rotation == null && flip == null && SemanticFields.get(declared, GregTechMultiblockProfile.ID) == null) return state;
            String forward = legacy != null && legacy.type == SemanticValue.Type.TEXT ? legacy.text() : null;
            if (forward == null) {
                SemanticValue facing = SemanticFields.get(raw, "mFacing");
                if (facing != null && facing.type == SemanticValue.Type.SHORT && facing.bits() >= 0 && facing.bits() < 6) forward = GregTechMetaState.SIDES.get((int) facing.bits());
            }
            if (!GregTechMetaState.SIDES.contains(forward) || rotation == null || rotation.type != SemanticValue.Type.BYTE || rotation.bits() < 0 || rotation.bits() > 3
                || flip == null || flip.type != SemanticValue.Type.BYTE || flip.bits() < 0 || flip.bits() > 3)
                return SemanticFields.with(state, "semantic_gap", SemanticValue.text("旧GT控制器缺少可唯一解释的完整姿态"));
            value = rotationPose(forward, (int) rotation.bits(), (int) flip.bits());
            state = SemanticFields.with(state, "profiles", SemanticFields.with(SemanticFields.get(state, "profiles"), ID, value));
        }
        if (legacy == null) return state;
        String forward = SemanticFields.text(value, "forward");
        if (legacy.type != SemanticValue.Type.TEXT || forward == null || !forward.equals(legacy.text()))
            state = SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT姿态forward与旧facing冲突"));
        return SemanticFields.without(state, "facing");
    }
    /** 精确265/StructureLib四种原生Flip映到同一物理姿态；别名只留输入边界，limits由所属操作裁决。 */
    public static SemanticValue rotationPose(String forward, int rotation, int flip) {
        int side = GregTechMetaState.SIDES.indexOf(forward);
        String left = new String[] {"west", "east", "west", "east", "south", "north"}[side];
        String down = side < 2 ? "south" : "down";
        boolean horizontal = (flip & 1) != 0, vertical = (flip & 2) != 0;
        if (horizontal) left = opposite(left);
        if (vertical) down = opposite(down);
        String up = rotation == 0 ? opposite(down) : rotation == 1 ? left : rotation == 2 ? down : opposite(left);
        return pose(forward, up, horizontal ^ vertical);
    }
    private static String opposite(String side) { return GregTechMetaState.SIDES.get(GregTechMetaState.SIDES.indexOf(side) ^ 1); }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT姿态来源不是compound";
        SemanticValue facing = SemanticFields.get(source, "mFacing"), rotation = SemanticFields.get(source, "eRotation"), flip = SemanticFields.get(source, "eFlip");
        if (facing == null || facing.type != SemanticValue.Type.SHORT || facing.bits() < 0 || facing.bits() > 5) return "GT姿态来源缺少合法SHORT正面";
        SemanticValue maintenanceRotation = SemanticFields.get(source, "mRotation");
        if (maintenanceRotation != null) {
            // 维护仓以同一物理姿态表达独立原生编码；mRotation仍由维护profile唯一认领。
            if (rotation != null || flip != null) return "GT姿态来源混合两种原生旋转编码";
            return maintenanceRotation.type == SemanticValue.Type.BYTE && maintenanceRotation.bits() >= 0 && maintenanceRotation.bits() <= 3
                ? "" : "GT维护姿态来源缺少合法BYTE旋转";
        }
        if (rotation == null || rotation.type != SemanticValue.Type.BYTE || rotation.bits() < 0 || rotation.bits() > 3) return "GT姿态来源缺少合法BYTE旋转";
        return flip != null && flip.type == SemanticValue.Type.BYTE && flip.bits() >= 0 && flip.bits() <= 3 ? "" : "GT姿态来源缺少合法BYTE翻转";
    }
}
