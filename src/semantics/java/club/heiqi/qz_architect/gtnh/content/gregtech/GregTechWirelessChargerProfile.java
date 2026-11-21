package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 无线充电器的本地模式与锁定。能源归共同 EU Store，充电对象与范围归运行实例。 */
public final class GregTechWirelessChargerProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:wireless_charger";
    public static final GregTechWirelessChargerProfile INSTANCE = new GregTechWirelessChargerProfile();
    private static final Set<String> SOURCE = fields("mMode", "mLocked");
    private static final Set<String> FIELDS = fields("mode", "locked");
    private static final String[] MODES = {"long_range", "local", "mixed"};
    private GregTechWirelessChargerProfile() {}

    public static int tier(int id) { return id >= 890 && id <= 898 ? id - 889 : -1; }
    public static String machine(int id) {
        int tier = tier(id);
        return tier < 0 ? null : "wificharger.0" + tier + ".tier.single";
    }
    public static int nativeId(String machine) {
        for (int id = 890; id <= 898; id++) if (machine(id).equals(machine)) return id;
        return -1;
    }
    public static int mode(SemanticValue values) {
        String mode = SemanticFields.text(values, "mode");
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equals(mode)) return i;
        return -1;
    }
    public static SemanticValue values(int mode, boolean locked) {
        return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(MODES[mode])),
            SemanticValue.property("locked", SemanticValue.bool(locked)));
    }
    public static SemanticValue defaults() { return values(0, true); }

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue values) {
        if (values == null || values.type != SemanticValue.Type.PROPERTIES || !FIELDS.equals(values.propertyValues().keySet()))
            return "无线充电器配置需要 mode 和 locked";
        if (mode(values) < 0) return "无线充电器模式须为 long_range、local 或 mixed";
        return SemanticFields.get(values, "locked").type == SemanticValue.Type.BOOLEAN ? "" : "无线充电器 locked 须为 BOOLEAN";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String problem = validate(values);
        if (!problem.isEmpty()) return problem;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "无线充电配置需要九档中的精确成品";
        problem = GregTechInventoryLayout.emptyProblem(SemanticFields.get(state, "inventory"), "无线充电器只具有空的零槽布局");
        if (!problem.isEmpty()) return problem;
        return GregTechMetaResources.pureElectricProblem(SemanticFields.get(state, "resources"),
            "无线充电器资源须为 compound", "无线充电器不存蒸汽", "无线充电器不存流体");
    }
    private static Set<String> fields(String... names) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(names)));
    }
}
