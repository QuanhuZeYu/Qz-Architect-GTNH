package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 虚空仓不持有实物；总线四个有序ghost仅表达玩家过滤配置。 */
public final class GregTechVoidProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:void_hatch";
    public static final GregTechVoidProfile INSTANCE = new GregTechVoidProfile();
    private GregTechVoidProfile() {}
    public long maximumInterpretationBytes() { return 0; }
    public Set<String> sourceFields() { return Collections.singleton("lockedItems"); }
    public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 2) return "虚空仓需要型号与过滤配置";
        String kind = SemanticFields.text(value, "kind"); SemanticValue filters = SemanticFields.get(value, "filters");
        if ((!"fluid".equals(kind) && !"item".equals(kind)) || filters == null || filters.type != SemanticValue.Type.LIST || filters.list().size() != ("item".equals(kind) ? 4 : 0)) return "虚空仓过滤槽数与型号不符";
        for (SemanticValue item : filters.list()) {
            String problem = GregTechChiselBusProfile.itemProblem(item); if (!problem.isEmpty()) return problem;
            if (!item.propertyValues().isEmpty() && SemanticFields.integer(item, "count", -1) != 1) return "虚空总线ghost数量必须为一";
        }
        return "";
    }
    public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
