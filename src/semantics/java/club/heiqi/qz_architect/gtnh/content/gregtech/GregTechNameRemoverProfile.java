package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 已核非电NameRemover资格；九槽保持普通库存下标，raw6电路是真实材料，不声明ghost。 */
public final class GregTechNameRemoverProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:name_remover", MACHINE = "fix.name.remover";
    public static final int NATIVE_ID = 12070, SLOTS = 9;
    public static final GregTechNameRemoverProfile INSTANCE = new GregTechNameRemoverProfile();
    private GregTechNameRemoverProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    /** 保留槽仍在九槽backing内，不能隐藏其已有真物；原生正差只接受有效槽。 */
    public static boolean physicalSlot(int slot) { return slot == 1 || slot == 3 || slot == 5 || slot == 6 || slot == 7; }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty() ? "" : "NameRemover非电资格marker须为空compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String problem = validate(values); if (!problem.isEmpty()) return problem;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "NameRemover marker仅属于12070固定成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != SLOTS) return "NameRemover须保留九槽普通库存原下标";
            SemanticValue items = SemanticFields.get(inventory, "items");
            if (items == null || items.type != SemanticValue.Type.LIST) return "NameRemover库存缺少items列表";
            for (SemanticValue item : items.list()) {
                SemanticValue slot = SemanticFields.get(item, "slot");
                if (slot == null || slot.type != SemanticValue.Type.INT || !physicalSlot((int) slot.bits())) return "NameRemover保留位不能声明普通库存正差目标";
            }
        }
        return resourcesProblem(SemanticFields.get(state, "resources"));
    }
    public static String resourcesProblem(SemanticValue resources) {
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "NameRemover资源不是compound";
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = SemanticFields.get(resources, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "NameRemover非电资格不承担能源资源：" + key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        String problem = GregTechMetaResources.fluidsProblem(fluids); if (!problem.isEmpty()) return problem;
        // 原机容量为零；即使零量也不能把持液身份伪装为本机可承担资源。
        return fluids == null || fluids.propertyValues().isEmpty() ? "" : "NameRemover不承担持液身份或流体资源";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
