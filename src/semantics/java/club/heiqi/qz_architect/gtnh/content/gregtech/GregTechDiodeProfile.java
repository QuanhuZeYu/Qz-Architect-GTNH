package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 二极管表达玩家允许的安培；额定上限由固定成品身份决定，EU归共同资源。 */
public final class GregTechDiodeProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:diode";
    public static final GregTechDiodeProfile INSTANCE = new GregTechDiodeProfile();
    private static final int[] STARTS = {12617, 12633, 12649, 12665, 12681}, AMPS = {2, 4, 8, 12, 16};
    private static final String[] TIERS = {"ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm", "uv", "uhv", "uev", "uiv", "umv", "uxv", "max"};
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("maxAmp", "Amps")));
    private GregTechDiodeProfile() {}
    private static int group(int id) {
        for (int i = 0; i < STARTS.length; i++) if (id >= STARTS[i] && id < STARTS[i] + TIERS.length) return i;
        return -1;
    }
    public static int tier(int id) { int group = group(id); return group < 0 ? -1 : id - STARTS[group]; }
    public static int maximum(int id) { int group = group(id); return group < 0 ? -1 : AMPS[group]; }
    public static String machine(int id) { int group = group(id); return group < 0 ? null : "diode" + AMPS[group] + "a" + TIERS[tier(id)]; }
    public static int nativeId(String machine) {
        for (int start : STARTS) for (int tier = 0; tier < TIERS.length; tier++) if (machine(start + tier).equals(machine)) return start + tier;
        return -1;
    }
    public static SemanticValue values(long amperage) { return SemanticValue.properties(SemanticValue.property("amperage", SemanticValue.longValue(amperage))); }
    public static long amperage(SemanticValue value) { return SemanticFields.get(value, "amperage").bits(); }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) { return validate(value, 16); }
    public String validate(SemanticValue value, int maximum) {
        if (maximum < 0) return "二极管不属于已核成品";
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 1) return "二极管须完整声明amperage";
        SemanticValue amps = SemanticFields.get(value, "amperage");
        return amps != null && amps.type == SemanticValue.Type.LONG && amps.bits() >= 0 && amps.bits() <= maximum ? "" : "二极管amperage须为0..额定上限LONG";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value, maximum(nativeId(SemanticFields.text(state, "machine")))); if (!invalid.isEmpty()) return invalid;
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            SemanticValue slots = SemanticFields.get(inventory, "slots"), items = SemanticFields.get(inventory, "items");
            if (inventory.type != SemanticValue.Type.PROPERTIES || slots == null || slots.type != SemanticValue.Type.INT || slots.bits() != 0
                || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()) return "二极管须保持零槽空库存";
        }
        SemanticValue resources = SemanticFields.get(state, "resources"); if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "二极管资源须为compound";
        SemanticValue steam = SemanticFields.get(resources, "stored_steam"), fluids = SemanticFields.get(resources, "fluids");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "二极管不承担蒸汽资源";
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty() ? "" : "二极管不承担流体身份";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
