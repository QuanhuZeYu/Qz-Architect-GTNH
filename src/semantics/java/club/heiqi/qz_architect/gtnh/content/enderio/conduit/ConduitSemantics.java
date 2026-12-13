package club.heiqi.qz_architect.gtnh.content.enderio.conduit;

import static club.heiqi.qz_architect.core.content.SemanticFields.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.content.SemanticValue.Type;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 一个管束是一次安装，材料按独立管位计算。邻接观察与配置分开，未放置的邻居不构成配置差异。 */
public final class ConduitSemantics implements ContentSemantics.Capability {
    public static final String IDENTITY = "EnderIO:blockConduitBundle";
    public static final String PROVIDER = "qz:enderio";
    public static final int MAX_FAMILIES = 7;
    public static final int FILTER_SLOTS = 5;
    private static final List<String> SIDES = Arrays.asList("down", "up", "north", "south", "west", "east");
    private static final List<String> LINKS = Arrays.asList("none", "conduit", "external");
    private static final List<String> SIGNAL_MODES = Arrays.asList("ignore", "on", "off", "never");
    private static final List<String> REDSTONE_MODES = Arrays.asList("in_out", "disabled", "not_set");

    private ConduitSemantics() {}

    public static void install() {
        ContentSemantics.register(IDENTITY, PROVIDER, null, new ConduitSemantics());
    }

    @Override
    public long maximumInterpretationBytes() {
        // 七个管位、每管六面，末影流体每面各两份五槽命名过滤；覆盖原态、变换态和中间表。
        return 512L * 1024;
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        SemanticValue state = record.value;
        String problem = problem(state);
        List<Material> materials = new ArrayList<>();
        if (problem.isEmpty()) {
            for (SemanticValue pipe : get(state, "conduits").propertyValues().values()) {
                materials.add(new Material(text(pipe, "item"), integer(pipe, "damage", -1), 1));
            }
        }
        // relations 只含本格命名面，随下方配置一起置换，不再交给核心按绝对坐标二次变换。
        return new Interpretation(IDENTITY, state, true, materials, Collections.emptyList(), "", null, false,
            problem, state, new int[] { 1, 2, 3 }, Collections.emptyList(), SemanticValue.properties(), problem.isEmpty());
    }

    public static String problem(SemanticValue state) {
        String gap = text(state, "semantic_gap");
        if (gap != null && !gap.isEmpty()) return gap;
        if (!shape(state, "block_entity", "semantic_complete", "conduits", "relations")
            || !flag(state, "block_entity") || !flag(state, "semantic_complete")) return "导管束缺少完整的主体配置";
        SemanticValue pipes = get(state, "conduits");
        SemanticValue relations = get(state, "relations");
        SemanticValue links = get(relations, "conduits");
        if (!properties(pipes) || pipes.propertyValues().isEmpty() || pipes.propertyValues().size() > MAX_FAMILIES
            || !shape(relations, "conduits") || !properties(links)
            || !pipes.propertyValues().keySet().equals(links.propertyValues().keySet())) return "导管束管位与连接观察不符";
        for (Map.Entry<String, SemanticValue> entry : pipes.propertyValues().entrySet()) {
            String family = entry.getKey();
            SemanticValue pipe = entry.getValue();
            ConduitKind kind = ConduitKind.of(pipe);
            if (kind == null || !kind.family.equals(family)) return "导管材料、档位或所属管位无效";
            int damage = integer(pipe, "damage", -1);
            if (kind == ConduitKind.REDSTONE && damage == 1) {
                if (!shape(pipe, "item", "damage", "faces", "switch_on") || !bool(pipe, "switch_on")) return "红石开关配置无效";
            } else if (kind == ConduitKind.FLUID && !kind.channels(damage)) {
                String fluid = text(pipe, "locked_fluid");
                if (!shape(pipe, "item", "damage", "faces", "locked_fluid") || fluid == null || fluid.length() > 256)
                    return "流体导管锁定种类无效";
            } else if (!shape(pipe, "item", "damage", "faces")) return "导管含未声明的配置";
            SemanticValue faces = get(pipe, "faces");
            SemanticValue observed = get(links, family);
            if (!sixSides(faces) || !sixSides(observed)) return "导管需要完整六面配置与连接观察";
            for (String side : SIDES) {
                if (!LINKS.contains(text(observed, side)) || !validFace(kind, damage, get(faces, side)))
                    return "导管面配置无效：" + family + "/" + side;
            }
        }
        return "";
    }

    private static boolean validFace(ConduitKind kind, int damage, SemanticValue face) {
        String mode = text(face, "mode");
        if (kind.insulated(damage)) {
            return shape(face, "mode", "signal_color", "strong", "forced") && REDSTONE_MODES.contains(mode)
                && REDSTONE_MODES.contains(text(face, "forced")) && color(face, "signal_color") && bool(face, "strong");
        }
        if (!"in_out".equals(mode) && !"disabled".equals(mode)
            && !(kind.extractor() && ("input".equals(mode) || "output".equals(mode)))) return false;
        if (kind == ConduitKind.OC) return shape(face, "mode", "signal_color") && color(face, "signal_color");
        if (!kind.extractor()) return shape(face, "mode");
        if (!SIGNAL_MODES.contains(text(face, "redstone_mode")) || !color(face, "redstone_color")) return false;
        if (!kind.channels(damage)) return shape(face, "mode", "redstone_mode", "redstone_color");
        if (!color(face, "input_color") || !color(face, "output_color") || !bool(face, "round_robin")) return false;
        if (kind == ConduitKind.ITEM) {
            // 原生优先级直接按 int 读写，负数与两个端点都是合法值。
            return shape(face, "mode", "redstone_mode", "redstone_color", "input_color", "output_color",
                "round_robin", "priority", "self_feed") && get(face, "priority").type == Type.INT && bool(face, "self_feed");
        }
        return shape(face, "mode", "redstone_mode", "redstone_color", "input_color", "output_color",
            "round_robin", "input_filter", "output_filter") && filter(get(face, "input_filter"))
            && filter(get(face, "output_filter"));
    }

    private static boolean filter(SemanticValue filter) {
        SemanticValue slots = get(filter, "slots");
        if (!shape(filter, "blacklist", "slots") || !bool(filter, "blacklist") || !properties(slots)
            || slots.propertyValues().size() > FILTER_SLOTS) return false;
        if (slots.propertyValues().isEmpty()) return !flag(filter, "blacklist");
        for (String key : slots.propertyValues().keySet()) {
            String fluid = text(slots, key);
            if (key.length() != 1 || key.charAt(0) < '0' || key.charAt(0) >= '0' + FILTER_SLOTS
                || fluid == null || fluid.isEmpty() || fluid.length() > 256) return false;
        }
        return true;
    }

    private static boolean properties(SemanticValue value) {
        return value != null && value.type == Type.PROPERTIES;
    }

    private static boolean shape(SemanticValue value, String... names) {
        if (!properties(value) || value.propertyValues().size() != names.length) return false;
        for (String name : names) {
            if (get(value, name) == null) return false;
        }
        return true;
    }

    private static boolean sixSides(SemanticValue value) {
        return properties(value) && value.propertyValues().size() == SIDES.size()
            && value.propertyValues().keySet().containsAll(SIDES);
    }

    private static boolean color(SemanticValue face, String key) {
        int color = integer(face, key, -1);
        return color >= 0 && color <= 15;
    }

    private static boolean bool(SemanticValue face, String key) {
        SemanticValue field = get(face, key);
        return field != null && field.type == Type.BOOLEAN;
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) {
        if (transform.isTranslation() || !problem(state).isEmpty()) return state;
        Map<String, SemanticValue> pipes = new TreeMap<>();
        Map<String, SemanticValue> links = new TreeMap<>();
        SemanticValue sourceLinks = get(get(state, "relations"), "conduits");
        for (Map.Entry<String, SemanticValue> entry : get(state, "conduits").propertyValues().entrySet()) {
            SemanticValue pipe = entry.getValue();
            pipes.put(entry.getKey(), with(pipe, "faces", rotate(get(pipe, "faces"), transform)));
            links.put(entry.getKey(), rotate(get(sourceLinks, entry.getKey()), transform));
        }
        SemanticValue relations = SemanticValue.properties(SemanticValue.property("conduits", value(links)));
        return with(with(state, "conduits", value(pipes)), "relations", relations);
    }

    private static SemanticValue rotate(SemanticValue source, SpatialTransform transform) {
        Map<String, SemanticValue> rotated = new TreeMap<>();
        for (String side : SIDES) {
            rotated.put(SpatialState.direction(side, transform), get(source, side));
        }
        return value(rotated);
    }
}
