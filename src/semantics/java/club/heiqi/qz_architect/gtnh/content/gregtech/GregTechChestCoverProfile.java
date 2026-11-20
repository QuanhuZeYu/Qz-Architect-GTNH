package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.List;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 箱盖档位由成品决定，货物沿 Core 的正式库存槽格式独立表达。 */
public final class GregTechChestCoverProfile {
    public static final String ID = "gregtech:chest";
    public static final long MAX_CONFIGURATION_BYTES = 64L * 1024L;

    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return MAX_CONFIGURATION_BYTES; }
        @Override public String problem(SemanticValue configuration) {
            if (!properties(configuration)) return "箱盖配置需要properties";
            if (configuration.propertyValues().isEmpty()) return "";
            if (configuration.memoryBytes() > MAX_CONFIGURATION_BYTES) return "箱盖正式库存超过64KiB";
            SemanticValue inventory = inventory(configuration);
            SemanticValue size = SemanticFields.get(inventory, "slots"), items = SemanticFields.get(inventory, "items");
            if (configuration.propertyValues().size() != 1 || !properties(inventory) || inventory.propertyValues().size() != 2
                || size == null || size.type != SemanticValue.Type.INT || !capacity((int) size.bits())
                || items == null || items.type != SemanticValue.Type.LIST || items.list().isEmpty())
                return "有货箱盖需要确切容量和非空正式槽清单，空箱盖沿用空properties";
            int previous = -1;
            for (SemanticValue entry : items.list()) {
                SemanticValue slot = SemanticFields.get(entry, "slot"), item = SemanticFields.get(entry, "item");
                if (!properties(entry) || entry.propertyValues().size() != 2 || slot == null || slot.type != SemanticValue.Type.INT
                    || slot.bits() <= previous || slot.bits() >= size.bits()) return "箱盖槽号必须合法、唯一且按槽号递增";
                previous = (int) slot.bits();
                String problem = GregTechCoverState.itemProblem(item);
                if (!problem.isEmpty()) return problem;
                if (SemanticFields.text(item, "identity").length() > MaterialDemand.MAX_IDENTITY_LENGTH
                    || SemanticFields.integer(item, "damage", -1) > Short.MAX_VALUE
                    || item.propertyValues().size() != 5 || !properties(SemanticFields.get(item, "properties"))
                    || SemanticFields.get(item, "has_nbt") == null
                    || SemanticFields.get(item, "plain") != null || SemanticFields.get(item, "source") != null)
                    return "箱盖槽物品需要固定 1.7.10 单件身份与完整正式属性";
            }
            return "";
        }
        @Override public SemanticValue transform(SemanticValue configuration, SpatialTransform transform) { return configuration; }
    };

    private GregTechChestCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
    public static SemanticValue inventory(SemanticValue configuration) { return SemanticFields.get(configuration, "inventory"); }
    public static boolean capacity(int slots) { return slots == 9 || slots == 12 || slots == 15; }

    public static SemanticValue configuration(SemanticValue[] slots) {
        List<SemanticValue> contents = new ArrayList<>();
        for (int slot = 0; slot < slots.length; slot++) {
            if (slots[slot] != null) contents.add(SemanticValue.properties(
                SemanticValue.property("slot", SemanticValue.intValue(slot)), SemanticValue.property("item", slots[slot])));
        }
        if (contents.isEmpty()) return SemanticValue.properties();
        return SemanticValue.properties(SemanticValue.property("inventory", SemanticValue.properties(
            SemanticValue.property("slots", SemanticValue.intValue(slots.length)), SemanticValue.property("items", SemanticValue.list(contents)))));
    }

    private static boolean properties(SemanticValue value) { return value != null && value.type == SemanticValue.Type.PROPERTIES; }
}
