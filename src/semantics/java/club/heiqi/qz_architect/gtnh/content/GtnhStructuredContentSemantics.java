package club.heiqi.qz_architect.gtnh.content;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts.Definition;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts.Family;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsState;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsStructure;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Malisis组合与历史GT机器回退共用的纯语义解释及组成变换。 */
final class GtnhStructuredContentSemantics implements ContentSemantics.Capability {

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        // 只有main关系及材质/移动内容会委托transformState；其余门状态与结构边界闭合在本地。
        SemanticValue state = record.value;
        if (state == null || !shapeProblem(state).isEmpty()) return maximumInterpretationBytes();
        if (SemanticFields.get(SemanticFields.get(state, "relations"), "main") != null)
            return context.maximumInterpretationBytes();
        for (String name : state.propertyValues().keySet())
            if (name.startsWith("material_") || name.startsWith("moving_")) return context.maximumInterpretationBytes();
        return maximumInterpretationBytes();
    }

    @Override
    public club.heiqi.qz_architect.core.construction.ConstructionData.Neighborhood neighborhood(
        Interpretation content) {
        return null;
    }

    @Override
    public Interpretation interpret(ContentRecord record) throws IOException {
        return resolve(record);
    }

    @Override
    public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
        SpatialTransform transform) throws IOException {
        // 内容字段损坏不等于来源损坏；保留原值，由解释反馈单项问题并继续后项。
        if (!shapeProblem(state).isEmpty()) return state;
        SemanticValue next = MalisisDoorsContracts.contract(identity) == null
            ? SpatialState.transform(state, transform)
            : MalisisDoorsState.transform(identity, state, transform);
        if (next != null) {
            next = transformAdditionalOrientation(state, next, transform);
            if (next == null) return null;
        }
        SemanticValue directions = SemanticFields.get(state, "directions");
        if (next != null && directions != null) next = transformDirections(directions, next, transform);
        SemanticValue sourceRelations = SemanticFields.get(state, "relations"),
            main = SemanticFields.get(sourceRelations, "main");
        if (next != null && main != null && SemanticFields.get(main, "state") != null) {
            next = transformMainRelation(context, sourceRelations, main, next, transform);
            if (next == null) return null;
        }
        if (next != null && SemanticFields.get(state, "structure") != null) next = SemanticFields.with(
            next,
            "structure",
            MalisisDoorsStructure.transform(SemanticFields.get(state, "structure"), transform));
        if (next != null) next = transformNestedContents(context, state, next, transform);
        return next;
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        Definition definition = MalisisDoorsContracts.contract(identity);
        if (exact != null || definition == null
            || (definition.family != Family.MIXER && definition.family != Family.FACTORY)
            || !singleMachine(source)) {
            return null;
        }
        return MalisisDoorsState.transform(identity, source, transform.uprightOrientation());
    }

    // 只接收单格机器的元数据姿态和来源附注，不能把组成关系或嵌套材质一起扶正。
    private static boolean singleMachine(SemanticValue state) {
        String facing = SemanticFields.text(state, "facing");
        SemanticValue unoriented = SemanticFields.get(state, "unoriented");
        if (!("north".equals(facing) || "south".equals(facing) || "west".equals(facing) || "east".equals(facing))
            || unoriented == null || unoriented.type != SemanticValue.Type.BOOLEAN
            || (SemanticFields.flag(state, "unoriented") && !"south".equals(facing))) {
            return false;
        }
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            if (key.equals("facing") || key.equals("unoriented")) continue;
            if (key.equals("block_entity") && field.getValue().type == SemanticValue.Type.BOOLEAN) continue;
            if (key.equals("properties") && field.getValue().type == SemanticValue.Type.PROPERTIES) continue;
            if (key.equals("semantic_complete") && SemanticFields.flag(state, key)) continue;
            return false;
        }
        return true;
    }

    private static SemanticValue transformAdditionalOrientation(SemanticValue state, SemanticValue next,
        SpatialTransform transform) {
        if (SemanticFields.get(state, "main_facing") != null) {
            String facing = SpatialState.direction(SemanticFields.text(state, "main_facing"), transform);
            if (facing != null) next = SemanticFields.with(next, "main_facing", SemanticValue.text(facing));
        }
        if (SemanticFields.get(state, "skull_rotation") != null) {
            SemanticValue heading = SpatialState.transform(
                SemanticValue.properties(
                    SemanticValue.property(
                        "heading_half_degrees",
                        SemanticValue.intValue(SemanticFields.integer(state, "skull_rotation", 0) * 45))),
                transform);
            if (heading == null) return null;
            next = SemanticFields.with(
                next,
                "skull_rotation",
                SemanticValue.intValue((int) (SemanticFields.get(heading, "heading_half_degrees").bits() / 45)));
        }
        return next;
    }

    private static SemanticValue transformDirections(SemanticValue directions, SemanticValue next,
        SpatialTransform transform) throws IOException {
        List<SemanticValue> values = new ArrayList<>();
        for (SemanticValue entry : directions.list()) {
            String face = SpatialState.direction(SemanticFields.text(entry, "facing"), transform);
            if (face == null) throw new IOException("正式方向集合含未知方向");
            values.add(SemanticFields.with(entry, "facing", SemanticValue.text(face)));
        }
        return SemanticFields.with(next, "directions", SemanticValue.list(values));
    }

    private static SemanticValue transformMainRelation(ContentSemantics context, SemanticValue sourceRelations,
        SemanticValue main, SemanticValue next, SpatialTransform transform) throws IOException {
        SemanticValue targetMain = context.transformState(
            SemanticFields.text(main, "identity"),
            SemanticFields.get(main, "state"),
            transform);
        if (targetMain == null) return null;
        // 主格状态沿来源关系覆盖，保持其余来源关系及坐标的既有含义。
        return SemanticFields.with(
            next,
            "relations",
            SemanticFields.with(sourceRelations, "main", SemanticFields.with(main, "state", targetMain)));
    }

    private static SemanticValue transformNestedContents(ContentSemantics context, SemanticValue state,
        SemanticValue next, SpatialTransform transform) throws IOException {
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet())
            if (field.getKey().startsWith("material_") || field.getKey().startsWith("moving_")) {
                String nestedIdentity = SemanticFields.text(field.getValue(), "identity");
                SemanticValue nestedState = SemanticFields.get(field.getValue(), "state");
                if (nestedIdentity == null || nestedState == null) continue;
                SemanticValue nested = context.transformState(nestedIdentity, nestedState, transform);
                if (nested == null) {
                    List<SemanticValue> basis = new ArrayList<>();
                    for (int axis : transform.basis()) basis.add(SemanticValue.intValue(axis));
                    nested = SemanticFields.with(nestedState, "local_basis", SemanticValue.list(basis));
                }
                next = SemanticFields.with(next, field.getKey(), SemanticFields.with(field.getValue(), "state", nested));
            }
        return next;
    }

    private static String shapeProblem(SemanticValue state) {
        if (state.type != SemanticValue.Type.PROPERTIES) return "GTNH结构状态不是属性容器：" + state.type;
        SemanticValue directions = SemanticFields.get(state, "directions");
        if (directions != null) {
            if (directions.type != SemanticValue.Type.LIST) return "正式方向集合需要LIST：" + directions.type;
            for (SemanticValue entry : directions.list()) {
                String facing = SemanticFields.text(entry, "facing");
                if (entry.type != SemanticValue.Type.PROPERTIES || !("down".equals(facing) || "up".equals(facing)
                    || "north".equals(facing) || "south".equals(facing) || "west".equals(facing) || "east".equals(facing)))
                    return "正式方向集合含未知方向";
            }
        }
        return MalisisDoorsStructure.problem(SemanticFields.get(state, "structure"));
    }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        SemanticValue state = record.value;
        String invalid = shapeProblem(state);
        if (!invalid.isEmpty()) return new Interpretation(record.contract, state, false, java.util.Collections.emptyList(),
            java.util.Collections.emptyList(), "", null, false, invalid, state, new int[] {1, 2, 3},
            java.util.Collections.emptyList(), SemanticValue.properties(), false);
        Definition definition = MalisisDoorsContracts.contract(record.contract);
        List<Material> materials = new ArrayList<>(), returned = new ArrayList<>();
        boolean dependent = false;
        String problem = "";
        int[] companion;
        if (definition != null) {
            companion = MalisisDoorsState.companionOffset(record.contract, state);
            if (!"upper".equals(SemanticFields.text(state, "role"))) {
                String identity = definition.family == Family.DOOR
                    ? (definition.identity.startsWith("minecraft:") ? definition.identity
                        : "malisisdoors:item." + definition.identity.substring("malisisdoors:".length()))
                    : definition.identity;
                materials.add(new Material(identity, 0, 1));
            }
            dependent = definition.family == Family.COLLISION;
            if (definition.family == Family.GARAGE) {
                problem = garageProblem(state);
            } else if (definition.family == Family.CUSTOM_DOOR || definition.family == Family.BIG_DOOR
                || definition.family == Family.MIXED
                || definition.family == Family.VANISHING
                || definition.family == Family.FORCEFIELD) problem = "该组成的生存安装需要专用能力";
        } else if (record.contract.equals(GregTechContracts.BASIC_MACHINE)) {
            companion = null;
            String machine = SemanticFields.text(state, "machine");
            if (machine != null) materials.add(new Material("gregtech:machine/" + machine, 0, 1));
            problem = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachines.problem(state);
        } else throw new IOException("GTNH语义提供者收到未知身份：" + record.contract);
        String gap = SemanticFields.text(state, "semantic_gap");
        boolean complete = gap == null;
        if (gap != null) problem = gap;
        SemanticValue relations = SemanticFields.get(state, "relations");
        if (relations == null) relations = SemanticValue.properties();
        boolean tile = SemanticFields.get(state, "block_entity") != null ? SemanticFields.flag(state, "block_entity")
            : GregTechContracts.BASIC_MACHINE.equals(record.contract);
        return new Interpretation(
            record.contract,
            state,
            tile,
            materials,
            returned,
            SemanticFields.text(state, "role"),
            companion,
            dependent,
            problem,
            state,
            new int[] { 1, 2, 3 },
            ContentSemantics.components(record),
            relations,
            complete);
    }

    // 原生每个门段消耗一个同名成品，顶部由竖向相邻段决定。动态或定制门继续保留来源。
    private static String garageProblem(SemanticValue state) {
        SemanticValue chain = SemanticFields.get(SemanticFields.get(state, "relations"), "garage");
        if (!SemanticFields.flag(chain, "complete")) return "该车库门段相邻关系不完整";
        for (String name : state.propertyValues().keySet()) {
            if (!name.equals("facing") && !name.equals("role") && !name.equals("open")
                && !name.equals("block_entity") && !name.equals("properties") && !name.equals("relations")
                && !name.equals("semantic_complete")) return "车库门含未声明的目标状态：" + name;
        }
        String face = SemanticFields.text(state, "facing");
        if (!"north".equals(face) && !"south".equals(face) && !"east".equals(face) && !"west".equals(face)) {
            return "车库门段需要水平朝向";
        }
        SemanticValue fields = SemanticFields.get(state, "properties");
        if (!SemanticFields.flag(state, "block_entity") || !"segment".equals(SemanticFields.text(state, "role"))
            || !SemanticValue.bool(false).equals(SemanticFields.get(state, "open"))
            || !"garageDoorTileEntity".equals(SemanticFields.text(fields, "id"))
            || !SemanticValue.intValue(0).equals(SemanticFields.get(fields, "state"))
            || !SemanticValue.byteValue((byte) 0).equals(SemanticFields.get(fields, "centered"))
            || !SemanticValue.byteValue((byte) 0).equals(SemanticFields.get(fields, "powered"))) {
            return "仅支持关闭、未供电的默认车库门段";
        }
        // 首次放置时没有 descriptor，1.19.13-GTNH 重载后会补入以下完整默认值。
        SemanticValue descriptor = SemanticFields.without(fields, "id", "x", "y", "z", "state", "centered", "powered");
        if (!descriptor.propertyValues().isEmpty() && !DEFAULT_GARAGE.equals(descriptor)) {
            return "车库门含非默认开合配置";
        }
        return "";
    }

    private static final SemanticValue DEFAULT_GARAGE = SemanticValue.properties(
        SemanticValue.property("autoCloseTime", SemanticValue.intValue(0)),
        SemanticValue.property("block", SemanticValue.intValue(-1)),
        SemanticValue.property("doubleDoor", SemanticValue.byteValue((byte) 1)),
        SemanticValue.property("item", SemanticValue.intValue(0)),
        SemanticValue.property("openingTime", SemanticValue.intValue(6)),
        SemanticValue.property("redstone", SemanticValue.byteValue((byte) 0)));
}
