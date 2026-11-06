package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 来源LONG完整保留；正常GUI的可达集合由宿主操作边界核对，不把已知来源改判未知。 */
public final class GregTechDataEndpointProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:data_endpoint";
    public static final GregTechDataEndpointProfile INSTANCE = new GregTechDataEndpointProfile();
    public static final String REQUIRED = "required_computation", REQUESTED = "requested_computation";
    private static final String[] NAMES = {"hatch.datain.tier.07", "hatch.dataout.tier.07", "hatch.datainass.tier.07", "hatch.dataoutass.tier.07", "hatch.dataout.wireless.tier.12", "hatch.datain.wireless.tier.12"};
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("eID", "eDATA", "data_stacks", "comp", "requiredComputation")));
    private GregTechDataEndpointProfile() {}
    public static String canonical(int id) { return id >= 15440 && id <= 15445 ? NAMES[id - 15440] : null; }
    public static int id(String name) { for (int index = 0; index < NAMES.length; index++) if (NAMES[index].equals(name)) return 15440 + index; return -1; }
    public static int tier(int id) { return id >= 15440 && id <= 15443 ? 7 : id == 15444 || id == 15445 ? 12 : -1; }
    public static String key(int id) { return id == 15445 ? REQUIRED : id == 15441 || id == 15444 ? REQUESTED : null; }
    public static SemanticValue values(int id, long amount) {
        String key = key(id); return key == null ? SemanticValue.properties() : SemanticValue.properties(SemanticValue.property(key, SemanticValue.longValue(amount)));
    }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        return inventory.type == SemanticValue.Type.PROPERTIES && SemanticFields.integer(inventory, "slots", -1) == 0 && items != null && items.type == SemanticValue.Type.LIST && items.list().isEmpty() ? "" : "数据端点没有可初装的真实物品槽";
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String sourceProblem(SemanticValue source) {
        for (String key : Arrays.asList("comp", "requiredComputation")) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && value.type != SemanticValue.Type.LONG) return "数据端点来源请求须为完整LONG：" + key;
        }
        // eID是控制器编号，eDATA/data_stacks是网络运行数据；仅认领根，不解释内容或回放。
        return "";
    }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() > 1) return "数据端点配置形状不符";
        for (String key : value.propertyValues().keySet()) {
            if (!REQUIRED.equals(key) && !REQUESTED.equals(key) || SemanticFields.get(value, key).type != SemanticValue.Type.LONG) return "数据端点请求须为具名LONG";
        }
        return "";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = id(SemanticFields.text(state, "machine")); if (id < 0) return "数据端点配置不属于已核六个成品";
        String key = key(id);
        if (key == null ? !value.propertyValues().isEmpty() : value.propertyValues().size() != 1 || SemanticFields.get(value, key) == null) return "数据端点请求不属于此成品型号";
        return inventoryProblem(SemanticFields.get(state, "inventory"));
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
