package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 世界加速器仅表达原生工具可达的模式、速度及半径等级。 */
public final class GregTechWorldAcceleratorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:world_accelerator";
    public static final GregTechWorldAcceleratorProfile INSTANCE = new GregTechWorldAcceleratorProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mAccelMode", "mSpeed", "mRadius")));
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mode", "speed", "radius")));
    private GregTechWorldAcceleratorProfile() {}
    public String id() { return ID; }
    public static String machine(int tier) { return tier >= 1 && tier <= 8 ? "basicmachine.accelerator.tier.0" + tier : null; }
    public static int nativeId(int tier) { return tier >= 1 && tier <= 8 ? 11099 + tier : -1; }
    public static int tier(String machine) {
        for (int tier = 1; tier <= 8; tier++) if (machine(tier).equals(machine)) return tier;
        return -1;
    }
    public static SemanticValue values(int mode, int speed, int radius) {
        return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.byteValue((byte) mode)),
            SemanticValue.property("speed", SemanticValue.intValue(speed)), SemanticValue.property("radius", SemanticValue.intValue(radius)));
    }
    public static int mode(SemanticValue value) { return (int) SemanticFields.get(value, "mode").bits(); }
    public long maximumInterpretationBytes() { return 0; }
    public Set<String> sourceFields() { return SOURCE; }
    public String validate(SemanticValue value) { return validate(value, 8); }
    public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value, tier(SemanticFields.text(state, "machine")));
        if (!invalid.isEmpty()) return invalid;
        invalid = inventoryProblem(SemanticFields.get(state, "inventory"));
        if (!invalid.isEmpty()) return invalid;
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "世界加速器资源须为compound";
        SemanticValue steam = SemanticFields.get(resources, "stored_steam");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "世界加速器不承担蒸汽资源";
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty() ? "" : "世界加速器不承担流体身份";
    }
    public String validate(SemanticValue value, int tier) {
        if (tier < 1 || tier > 8) return "世界加速器不属于已核八等级身份";
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS)) return "世界加速器三项配置形状不完整";
        SemanticValue mode = SemanticFields.get(value, "mode");
        if (mode.type != SemanticValue.Type.BYTE || mode.bits() < 0 || mode.bits() > 1) return "世界加速器mode须为0/1 BYTE";
        for (String key : Arrays.asList("speed", "radius")) {
            SemanticValue level = SemanticFields.get(value, key);
            if (level.type != SemanticValue.Type.INT || level.bits() < 1 || level.bits() > tier) return "世界加速器速度与半径须为1..tier INT";
        }
        return "";
    }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        return inventory.type == SemanticValue.Type.PROPERTIES && SemanticFields.integer(inventory, "slots", -1) == 0
            && items != null && items.type == SemanticValue.Type.LIST && items.list().isEmpty() ? "" : "世界加速器须保持零槽空库存";
    }
    public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
