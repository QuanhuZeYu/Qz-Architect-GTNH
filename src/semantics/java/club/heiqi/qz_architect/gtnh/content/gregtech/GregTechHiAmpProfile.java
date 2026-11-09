package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 高安培Transformer只拥有半倍率；升降压工作许可与EU仍归共同owner。 */
public final class GregTechHiAmpProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gtplusplus:hi_amp_transformer";
    public static final GregTechHiAmpProfile INSTANCE = new GregTechHiAmpProfile();
    private GregTechHiAmpProfile() {}
    public static int tier(int id) { return id >= 877 && id <= 885 ? id - 877 : -1; }
    public static String machine(int id) { int tier = tier(id); return tier < 0 ? null : "transformer.ha.tier.0" + tier; }
    public static int nativeId(String machine) { for (int id = 877; id <= 885; id++) if (machine(id).equals(machine)) return id; return -1; }
    public static SemanticValue values(boolean half) { return SemanticValue.properties(SemanticValue.property("half_mode", SemanticValue.bool(half))); }
    @Override public Set<String> sourceFields() { return Collections.singleton("mHalfMode"); }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(Collections.singleton("half_mode"))) return "高安培Transformer须完整声明half_mode";
        SemanticValue half = SemanticFields.get(value, "half_mode");
        return half != null && half.type == SemanticValue.Type.BOOLEAN ? "" : "高安培Transformer半倍率须为BOOLEAN";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "高安培Transformer只属于九个固定成品";
        invalid = GregTechInventoryLayout.emptyProblem(SemanticFields.get(state, "inventory"), "高安培Transformer须保持零槽空库存");
        if (!invalid.isEmpty()) return invalid;
        return GregTechMetaResources.pureElectricProblem(SemanticFields.get(state, "resources"),
            "高安培Transformer资源须为compound", "高安培Transformer不承担蒸汽", "高安培Transformer不承担流体身份");
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
