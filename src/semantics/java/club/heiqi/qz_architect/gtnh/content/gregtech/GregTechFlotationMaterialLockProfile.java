package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 浮选首配方确定的持久材料身份；不是可免费复制的资源或玩家配方锁开关。 */
public final class GregTechFlotationMaterialLockProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:flotation_material_lock", ROOT = "lockedMaterialName";
    public static final GregTechFlotationMaterialLockProfile INSTANCE = new GregTechFlotationMaterialLockProfile();
    private GregTechFlotationMaterialLockProfile() {}
    @Override public Set<String> sourceFields() { return Collections.singleton(ROOT); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("material"))) return "浮选材料身份须仅含material";
        SemanticValue material = SemanticFields.get(value, "material");
        return material != null && material.type == SemanticValue.Type.TEXT ? "" : "浮选材料身份须为完整STRING";
    }
    // null与空串均未锁定，下一次有效milled配方可以取得身份；原raw保留二者存档差异。
    public static SemanticValue values(String material) {
        return SemanticValue.properties(SemanticValue.property("material", SemanticValue.text(material == null ? "" : material)));
    }
    public static String material(SemanticValue value) { return SemanticFields.text(value, "material"); }
}
