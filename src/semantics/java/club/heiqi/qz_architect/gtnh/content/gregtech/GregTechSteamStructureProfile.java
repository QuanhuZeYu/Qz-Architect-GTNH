package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 蒸汽搅拌机的持久结构版本；扫描得到的壳体等级仍归现场。 */
public final class GregTechSteamStructureProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:steam_structure";
    public static final GregTechSteamStructureProfile INSTANCE = new GregTechSteamStructureProfile();
    private GregTechSteamStructureProfile() {}
    @Override public long maximumInterpretationBytes() { return 128; }
    @Override public Set<String> sourceFields() { return Collections.singleton("revision"); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("revision"))) return "蒸汽结构配置需要单一revision";
        SemanticValue revision = SemanticFields.get(value, "revision");
        return revision != null && revision.type == SemanticValue.Type.INT && (revision.bits() == 0 || revision.bits() == 1)
            ? "" : "蒸汽结构revision须为本仓可达域INT 0或1，其他原生版本尚无适配能力";
    }
    public static SemanticValue values(int revision) {
        return SemanticValue.properties(SemanticValue.property("revision", SemanticValue.intValue(revision)));
    }
    public static int revision(SemanticValue value) { return (int) SemanticFields.get(value, "revision").bits(); }
}
