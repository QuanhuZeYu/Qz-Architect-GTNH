package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 合成输入仓只声明本机玩家配置；Slave关系以相对LONG格位表达，AE任务与网络资料只留原来源。 */
public final class GregTechCraftingInputProfile implements GregTechMetaProfiles.Profile, RecordWorkspaceProfile {
    public static final String MASTER_ID = "gregtech:crafting_input", SLAVE_ID = "gregtech:crafting_input_slave", RESOURCE = "crafting_patterns";
    public static final GregTechCraftingInputProfile MASTER = new GregTechCraftingInputProfile(false), SLAVE = new GregTechCraftingInputProfile(true);
    public static final int MASTER_SLOTS = 46, PATTERNS = 36, CIRCUIT = 36, MANUAL_FIRST = 37, MANUAL_LAST = 45;
    private static final Set<String> MASTER_FLAGS = set("all_sides", "optimization_disabled", "show_pattern", "sort_disabled", "filter_disabled", "one_stack_disabled", "named");
    private static final Set<String> MASTER_KEYS = set("all_sides", "optimization_disabled", "show_pattern", "sort_disabled", "filter_disabled", "one_stack_disabled", "named", "name");
    private static final Set<String> SLAVE_KEYS = set("reverse_recipes", "linked", "master_offset");
    private static final Set<String> MASTER_SOURCE = set("additionalConnection", "disablePatternOptimization", "showPattern", "customName", "disableSort", "disableFilter", "disableLimited",
        "internalInventory", "proxy", "recipeMap", "migrationCircuitSlot");
    private static final Set<String> SLAVE_SOURCE = set("reverseRecipes", "recipeOrder", "master", "disableSort",
        "disableFilter", "disableLimited", "recipeMap", "migrationCircuitSlot");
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
        return GregTechItemResources.entries(value, 0, PATTERNS - 1, 1, 1, PATTERNS,
            "ME合成样板资源须只有items", "ME合成样板至多36个真实槽", "ME合成样板槽、数量或字段无效");
    }
    public static java.util.Map<SemanticValue, Long> delta(SemanticValue desired, SemanticValue before) {
        return GregTechItemResources.slotDelta(entries(desired), entries(before), "ME目标样板槽含其它完整物品，保留现场");
    }
    public static java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> materials(java.util.Map<SemanticValue, Long> amounts) {
        return GregTechItemResources.materials(amounts);
    }

    @Override public long maximumInterpretationBytes() { return slave ? 0 : -1; }
    @Override public long interpretationWorkspaceBytes(SemanticValue state) {
        if (slave) return 0;
        SemanticValue value = SemanticFields.get(SemanticFields.get(state, "resources"), RESOURCE);
        if (value == null) return 0;
        SemanticValue items = SemanticFields.get(value, "items");
        // 槽图、差分图、Material及列表引用按每槽1024、共享16384保守包络；不是JVM精确堆大小。
        long nodes = 16384;
        if (items == null || items.type != SemanticValue.Type.LIST || items.list().size() > PATTERNS) return nodes;
        nodes = Math.addExact(nodes, Math.multiplyExact(1024L, items.list().size()));
        long total = 0, largest = 0;
        for (SemanticValue entry : items.list()) {
            SemanticValue data = SemanticFields.get(SemanticFields.get(entry, "item"), "data");
            if (data != null && data.type == SemanticValue.Type.BYTES) {
                long bytes = data.memoryBytes();
                total = Math.addExact(total, bytes); largest = Math.max(largest, bytes);
            }
        }
        // 输出保留全部Material副本，当前物品还同时有bytes()临时副本；校验也可能先复制超长data再拒绝。
        // 只读实际memoryBytes，不截断到合法长度，不先执行entries/validate/bytes。
        return Math.addExact(nodes, Math.addExact(total, largest));
    }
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
