package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 监视侧与罐序号是选择意图；当前流体、刻度和禁用缓存归原生现场。 */
public final class GregTechFluidMonitorCoverProfile {
    public static final String ID = "gregtech:fluid_storage_monitor";
    public static final List<String> SIDES = Collections.unmodifiableList(Arrays.asList("down", "up", "north", "south", "west", "east", "unknown"));
    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (!GregTechCoverState.only(values, "lookup_side", "tank_index") || values.propertyValues().size() != 2)
                return "流体监视盖板需要lookup_side和tank_index";
            SemanticValue side = SemanticFields.get(values, "lookup_side"), index = SemanticFields.get(values, "tank_index");
            if (side == null || side.type != SemanticValue.Type.TEXT || !SIDES.contains(side.text())) return "流体监视查询侧无效";
            if (index == null || index.type != SemanticValue.Type.INT || index.bits() < 0) return "流体监视罐序号需要非负INT";
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) {
            String side = SemanticFields.text(values, "lookup_side");
            if ("unknown".equals(side)) return values;
            String target = SpatialState.direction(side, transform);
            return target == null ? null : SemanticFields.with(values, "lookup_side", SemanticValue.text(target));
        }
    };
    private GregTechFluidMonitorCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
