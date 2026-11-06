package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 三个自产进气仓的固定本地布局；过滤由父Input唯一持有，液体仍由既有singleTank计料。 */
public final class GregTechAirIntakeProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:air_intake";
    public static final GregTechAirIntakeProfile INSTANCE = new GregTechAirIntakeProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mProgresstime", "mMaxProgresstime")));
    private GregTechAirIntakeProfile() {}
    public static int tier(int id) { return id == 861 ? 5 : id == 31070 ? 7 : id == 32765 ? 9 : -1; }
    public static int capacity(int id) { return id == 861 ? 128000 : id == 31070 ? 256000 : id == 32765 ? 2000000000 : -1; }
    public static String machine(int id) { return id == 861 ? "hatch.air.intake.tier.00" : id == 31070 ? "hatch.air.intake.tier.01" : id == 32765 ? "hatch.air.intake.tier.02" : null; }
    public static int nativeId(String machine) { for (int id : new int[] {861, 31070, 32765}) if (machine(id).equals(machine)) return id; return -1; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    // 两个进度根是运行资料，既不解释为玩家配置，也不成为来源/正常安装门槛。
    @Override public String sourceProblem(SemanticValue source) { return source == null || source.type == SemanticValue.Type.PROPERTIES ? "" : "进气仓来源须为compound"; }
    @Override public String validate(SemanticValue values) { return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty() ? "" : "进气仓marker须为空配置"; }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine")); if (id < 0) return "进气仓marker只属于三个固定成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        if (SemanticFields.integer(inventory, "slots", -1) != 3) return "进气仓现场须保留三个原生backing槽号";
        SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "进气仓库存缺少items";
        for (SemanticValue item : items.list()) { int slot = SemanticFields.integer(item, "slot", -1); if (slot < 0 || slot > 1) return "进气仓显示2不是物理材料槽"; }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
