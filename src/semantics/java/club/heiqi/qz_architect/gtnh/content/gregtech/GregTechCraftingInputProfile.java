package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 合成输入仓只声明本机玩家配置；Slave关系以相对LONG格位表达，AE任务与网络资料只留原来源。 */
public final class GregTechCraftingInputProfile implements GregTechMetaProfiles.Profile {
    public static final String MASTER_ID = "gregtech:crafting_input", SLAVE_ID = "gregtech:crafting_input_slave", RESOURCE = "crafting_patterns";
    public static final GregTechCraftingInputProfile MASTER = new GregTechCraftingInputProfile(false), SLAVE = new GregTechCraftingInputProfile(true);
    public static final int MASTER_SLOTS = 46, PATTERNS = 36, CIRCUIT = 36, MANUAL_FIRST = 37, MANUAL_LAST = 45;
    private static final Set<String> MASTER_FLAGS = set("all_sides", "optimization_disabled", "show_pattern", "sort_disabled", "filter_disabled", "one_stack_disabled", "named");
    private static final Set<String> MASTER_KEYS = set("all_sides", "optimization_disabled", "show_pattern", "sort_disabled", "filter_disabled", "one_stack_disabled", "named", "name");
    private static final Set<String> SLAVE_KEYS = set("reverse_recipes", "linked", "master_offset");
    private static final Set<String> MASTER_SOURCE = set("additionalConnection", "disablePatternOptimization", "showPattern", "customName", "disableSort", "disableFilter", "disableLimited",
        "internalInventory", "proxy", "recipeMap", "migrationCircuitSlot");
    private static final Set<String> SLAVE_SOURCE = set("reverseRecipes", "master", "disableSort", "disableFilter", "disableLimited", "recipeMap", "migrationCircuitSlot");
    private final boolean slave;
    private GregTechCraftingInputProfile(boolean slave) { this.slave = slave; }
    public static String machine(int id) { return id == 2714 ? "hatch.crafting_input.me" : id == 2715 ? "hatch.crafting_input.me.item_only" : id == 2716 ? "hatch.crafting_input.proxy" : null; }
    public static int nativeId(String machine) { for (int id : new int[] {2714, 2715, 2716}) if (machine(id).equals(machine)) return id; return -1; }
    public static int tier(int id) { return id == 2714 ? 10 : id == 2715 ? 6 : id == 2716 ? 11 : -1; }
    public String id() { return slave ? SLAVE_ID : MASTER_ID; }
    public static boolean patternSlot(int slot) { return slot >= 0 && slot < PATTERNS; }
    @Override public Set<String> resourceKeys() { return slave ? Collections.emptySet() : Collections.singleton(RESOURCE); }
    @Override public boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) { return contents.inventory; }
    @Override public String resourceProblem(SemanticValue resources) { try { entries(SemanticFields.get(resources, RESOURCE)); return ""; } catch (IllegalArgumentException invalid) { return invalid.getMessage(); } }
    @Override public java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> resourceMaterials(SemanticValue resources) { return materials(delta(SemanticFields.get(resources, RESOURCE), null)); }
    public static SemanticValue resource(SemanticValue state) { return GregTechMetaResources.resource(state, RESOURCE); }
    public static java.util.Map<Integer, SemanticValue> entries(SemanticValue value) {
        java.util.Map<Integer, SemanticValue> result = new java.util.TreeMap<>(); if (value == null) return result;
        if (value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(Collections.singleton("items"))) throw new IllegalArgumentException("ME合成样板资源须只有items");
        SemanticValue items = SemanticFields.get(value, "items");
        if (items == null || items.type != SemanticValue.Type.LIST || items.list().size() > PATTERNS) throw new IllegalArgumentException("ME合成样板至多36个真实槽");
        int previous = -1;
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1), count = SemanticFields.integer(entry, "count", -1);
            if (entry.type != SemanticValue.Type.PROPERTIES || !entry.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList("slot", "item", "count")))
                || !patternSlot(slot) || slot <= previous || count < 1 || count != 1 || result.put(slot, entry) != null) throw new IllegalArgumentException("ME合成样板槽、数量或字段无效");
            GregTechDigitalChestProfile.validateItem(SemanticFields.get(entry, "item")); previous = slot;
        }
        return result;
    }
    public static java.util.Map<SemanticValue, Long> delta(SemanticValue desired, SemanticValue before) {
        java.util.Map<Integer, SemanticValue> wanted = entries(desired), held = entries(before);
        java.util.Map<SemanticValue, Long> result = new java.util.LinkedHashMap<>();
        for (java.util.Map.Entry<Integer, SemanticValue> old : held.entrySet()) {
            SemanticValue target = wanted.get(old.getKey());
            if (target != null && !SemanticFields.get(target, "item").equals(SemanticFields.get(old.getValue(), "item"))) throw new IllegalArgumentException("ME目标样板槽含其它完整物品，保留现场");
        }
        for (java.util.Map.Entry<Integer, SemanticValue> entry : wanted.entrySet()) {
            SemanticValue item = SemanticFields.get(entry.getValue(), "item");
            long missing = (long) SemanticFields.integer(entry.getValue(), "count", 0) - SemanticFields.integer(held.get(entry.getKey()), "count", 0);
            if (missing > 0) result.put(item, Math.addExact(result.getOrDefault(item, 0L), missing));
        }
        return result;
    }
    public static java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> materials(java.util.Map<SemanticValue, Long> amounts) {
        java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> result = new java.util.ArrayList<>();
        for (java.util.Map.Entry<SemanticValue, Long> entry : amounts.entrySet()) {
            SemanticValue data = SemanticFields.get(entry.getKey(), "data");
            result.add(new club.heiqi.qz_architect.core.construction.ConstructionData.Material(SemanticFields.text(entry.getKey(), "identity"),
                SemanticFields.integer(entry.getKey(), "damage", -1), entry.getValue(), data == null ? null : data.bytes()));
        }
        return result;
    }

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return slave ? SLAVE_SOURCE : MASTER_SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (!only(value, slave ? SLAVE_KEYS : MASTER_KEYS)) return "ME合成输入配置字段不完整";
        for (String key : slave ? set("reverse_recipes", "linked") : MASTER_FLAGS) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "ME合成输入开关须为BOOLEAN：" + key;
        }
        if (!slave) {
            SemanticValue name = SemanticFields.get(value, "name");
            return name == null || name.type != SemanticValue.Type.TEXT || !SemanticFields.flag(value, "named") && !name.text().isEmpty() ? "ME合成输入名称须为明确TEXT，无名称时使用空文本" : "";
        }
        SemanticValue offset = SemanticFields.get(value, "master_offset");
        if (offset == null || offset.type != SemanticValue.Type.LIST || offset.list().size() != (SemanticFields.flag(value, "linked") ? 3 : 0)) return "Slave关系须为明确未链接或三个相对LONG";
        for (SemanticValue axis : offset.list()) if (axis.type != SemanticValue.Type.LONG) return "Slave相对坐标须为LONG";
        return "";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine"));
        return slave ? id == 2716 ? "" : "Slave配置不属2716" : id == 2714 || id == 2715 ? "" : "Master配置不属2714/2715";
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "ME合成输入来源须为compound";
        for (String key : slave ? set("reverseRecipes") : set("additionalConnection", "disablePatternOptimization", "showPattern", "disableSort", "disableFilter", "disableLimited")) {
            SemanticValue flag = SemanticFields.get(source, key);
            if (flag != null && (flag.type != SemanticValue.Type.BYTE || flag.bits() < 0 || flag.bits() > 1)) return "ME合成输入来源开关须为0/1 BYTE：" + key;
        }
        if (slave && SemanticFields.get(source, "master") != null) {
            SemanticValue master = SemanticFields.get(source, "master");
            if (master == null || master.type != SemanticValue.Type.PROPERTIES) return "Slave明确链接缺少master坐标";
            for (String key : set("x", "y", "z")) { SemanticValue axis = SemanticFields.get(master, key); if (axis == null || axis.type != SemanticValue.Type.INT) return "Slave原生master坐标须为INT"; }
        }
        SemanticValue name = SemanticFields.get(source, "customName");
        return !slave && name != null && name.type != SemanticValue.Type.TEXT ? "Master原生名称须为TEXT" : "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        if (!validate(value).isEmpty()) return null;
        if (!slave || !SemanticFields.flag(value, "linked")) return value;
        java.util.List<SemanticValue> axes = SemanticFields.get(value, "master_offset").list();
        long[] next;
        try { next = offset(transform.basis(), axes.get(0).bits(), axes.get(1).bits(), axes.get(2).bits()); }
        catch (ArithmeticException overflow) { return null; }
        return SemanticFields.with(value, "master_offset", SemanticValue.list(Arrays.asList(SemanticValue.longValue(next[0]), SemanticValue.longValue(next[1]), SemanticValue.longValue(next[2]))));
    }
    /** 相对格位不含锚点平移，镜像cell的减一项在两格相减时抵消；全部运算保持LONG精确。 */
    public static long[] offset(int[] basis, long x, long y, long z) {
        long[] source = {x, y, z}, result = new long[3];
        for (int axis = 0; axis < 3; axis++) { int value = basis[axis]; long coordinate = source[Math.abs(value) - 1]; result[axis] = value < 0 ? Math.negateExact(coordinate) : coordinate; }
        return result;
    }
    private static Set<String> set(String... keys) { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(keys))); }
    private static boolean only(SemanticValue value, Set<String> keys) { return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(keys); }
}
