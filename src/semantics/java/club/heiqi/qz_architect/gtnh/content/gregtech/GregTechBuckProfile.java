package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Buck四项GUI配置独立保存，未启用的raw/tier也属于完整意图。 */
public final class GregTechBuckProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "tectech:buck_converter";
    public static final GregTechBuckProfile INSTANCE = new GregTechBuckProfile();
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("raw_voltage", "voltage_tier", "using_tiers", "amperage")));
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("eVoltage", "eVoltageTier", "eUsingTiers", "eAmperage", "eEUT", "eAMP")));
    private GregTechBuckProfile() {}
    public static int tier(int id) { return id >= 15485 && id <= 15493 ? id - 15480 : -1; }
    public static String machine(int id) { int tier = tier(id); return tier < 0 ? null : "machine.tt.buck." + (tier < 10 ? "0" : "") + tier; }
    public static int nativeId(String machine) { for (int id = 15485; id <= 15493; id++) if (machine(id).equals(machine)) return id; return -1; }
    public static long voltage(int tier) { return tier >= 0 && tier <= 13 ? 8L << (tier * 2) : -1; }
    public static int metadata(int tier) { return tier >= 5 && tier <= 8 ? 2 : tier >= 9 && tier <= 13 ? 3 : -1; }
    public static SemanticValue values(int raw, byte tier, boolean using, int amps) {
        return SemanticValue.properties(SemanticValue.property("raw_voltage", SemanticValue.intValue(raw)), SemanticValue.property("voltage_tier", SemanticValue.byteValue(tier)),
            SemanticValue.property("using_tiers", SemanticValue.bool(using)), SemanticValue.property("amperage", SemanticValue.intValue(amps)));
    }
    public static SemanticValue defaults() { return values(8, (byte) 0, false, 1); }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) { return validateTier(value, 13); }
    public static String validateTier(SemanticValue value, int tier) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS)) return "Buck须完整声明四项配置";
        SemanticValue raw = SemanticFields.get(value, "raw_voltage"), level = SemanticFields.get(value, "voltage_tier"), using = SemanticFields.get(value, "using_tiers"), amps = SemanticFields.get(value, "amperage");
        if (raw.type != SemanticValue.Type.INT || raw.bits() < 1 || raw.bits() > voltage(tier)) return "Buck raw_voltage须为1..V[mTier] INT";
        if (level.type != SemanticValue.Type.BYTE || level.bits() < 0 || level.bits() > tier) return "Buck voltage_tier须为0..mTier BYTE";
        if (using.type != SemanticValue.Type.BOOLEAN) return "Buck using_tiers须为BOOLEAN";
        // GUI按钮会按电压裁amp，但电压文本框直接setter能保留此前64A；合法域不能裁成当前按钮上限。
        return amps.type == SemanticValue.Type.INT && amps.bits() >= 1 && amps.bits() <= 64 ? "" : "Buck amperage须为1..64 INT";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        int tier = tier(nativeId(SemanticFields.text(state, "machine"))); if (tier < 0) return "Buck只属于九个固定注册成品";
        String invalid = validateTier(value, tier); if (!invalid.isEmpty()) return invalid;
        SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
        if (inventory != null && (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != 0 || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty())) return "Buck须保持零槽空库存";
        SemanticValue resources = SemanticFields.get(state, "resources"); if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "Buck资源须为compound";
        SemanticValue steam = SemanticFields.get(resources, "stored_steam"), fluids = SemanticFields.get(resources, "fluids");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "Buck不承担蒸汽";
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty() ? "" : "Buck不承担流体身份";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
