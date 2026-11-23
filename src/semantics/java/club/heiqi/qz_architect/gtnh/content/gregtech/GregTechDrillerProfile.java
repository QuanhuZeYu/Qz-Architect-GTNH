package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 钻井玩家配置；地下管柱、钻管库存及外仓仍由世界和既有资源合同持有。 */
public final class GregTechDrillerProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:driller";
    public static final GregTechDrillerProfile INSTANCE = new GregTechDrillerProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "chunkLoadingEnabled", "chunkRangeConfig", "chunkRadiusConfig", "showWorkArea", "replaceWithCobblestone", "liquidenabled")));
    private GregTechDrillerProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 2
            || !bool(value, "chunk_loading")) return "GT钻井配置需要chunk_loading与单一族配置";
        String family = family(value);
        SemanticValue local = SemanticFields.get(value, family);
        if (local == null || local.type != SemanticValue.Type.PROPERTIES) return "GT钻井配置缺少oil、ore或backfill族";
        if ("backfill".equals(family)) return local.propertyValues().size() == 1 && bool(local, "liquid") ? "" : "GT回填配置需要liquid开关";
        if (!bool(local, "show") || "ore".equals(family) && !bool(local, "replace")) return "GT钻井显示与替换配置需要BOOLEAN";
        SemanticValue range = SemanticFields.get(local, "oil".equals(family) ? "range" : "radius");
        int size = "oil".equals(family) ? 2 : 3;
        return local.propertyValues().size() == size && range != null && range.type == SemanticValue.Type.INT
            && range.bits() >= 1 && range.bits() <= 9 ? "" : "GT钻井范围须为正常UI域的INT；精确上限由固定型号核对";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value);
        if (!problem.isEmpty()) return problem;
        String machine = SemanticFields.text(state, "machine"), family = family(value);
        int maximum = maximum(machine, family);
        if (maximum < 0) return "GT钻井配置与固定十二型身份不符";
        if ("backfill".equals(family)) return "";
        long range = SemanticFields.get(SemanticFields.get(value, family), "oil".equals(family) ? "range" : "radius").bits();
        return range <= maximum ? "" : "GT钻井范围超出本型号正常UI上限";
    }
    private static int maximum(String machine, String family) {
        if (machine == null) return -1;
        if ("oil".equals(family)) switch (machine) {
            case "multimachine.oildrill1": return 1;
            case "multimachine.oildrill2": return 2;
            case "multimachine.oildrill3": return 4;
            case "multimachine.oildrill4":
            case "multimachine.oildrillinfinite":
            case "multimachine.oildrillinfinite@infinitefluiddrillingrig":
            case "multimachine.oildrillinfinite@multiblock_pump_infinite_controller": return 8;
            default: return -1;
        }
        if ("ore".equals(family)) switch (machine) {
            case "multimachine.oredrill1": return 3;
            case "multimachine.oredrill2": return 4;
            case "multimachine.oredrill3": return 6;
            case "multimachine.oredrill4": return 9;
            default: return -1;
        }
        return "backfill".equals(family) && ("multimachine.concretebackfiller1".equals(machine)
            || "multimachine.concretebackfiller3".equals(machine)) ? 0 : -1;
    }
    public static String family(SemanticValue value) {
        for (String family : new String[] {"oil", "ore", "backfill"}) if (SemanticFields.get(value, family) != null) return family;
        return "";
    }
    private static boolean bool(SemanticValue value, String name) {
        SemanticValue field = SemanticFields.get(value, name);
        return field != null && field.type == SemanticValue.Type.BOOLEAN;
    }
    public static SemanticValue values(String family, boolean loading, int range, boolean show, boolean extra) {
        SemanticValue local = "oil".equals(family) ? SemanticValue.properties(
            SemanticValue.property("range", SemanticValue.intValue(range)), SemanticValue.property("show", SemanticValue.bool(show)))
            : "ore".equals(family) ? SemanticValue.properties(SemanticValue.property("radius", SemanticValue.intValue(range)),
                SemanticValue.property("show", SemanticValue.bool(show)), SemanticValue.property("replace", SemanticValue.bool(extra)))
            : SemanticValue.properties(SemanticValue.property("liquid", SemanticValue.bool(extra)));
        return SemanticValue.properties(SemanticValue.property("chunk_loading", SemanticValue.bool(loading)), SemanticValue.property(family, local));
    }
}
