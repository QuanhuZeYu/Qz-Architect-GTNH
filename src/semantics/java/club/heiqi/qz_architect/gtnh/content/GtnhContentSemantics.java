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
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 内容规则随 Qz 核心加载，原模组的存在性只约束宿主输出能力。 */
public final class GtnhContentSemantics implements club.heiqi.qz_architect.core.content.ContentSemanticsProvider {

    public GtnhContentSemantics() {}

    public void install() {
        club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumBoats.install();
        club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumDecorativeBlocks.install();
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {

            @Override
            public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                // 只有main关系及材质/移动内容会委托transformState；其余门状态与结构边界闭合在本地。
                SemanticValue state = record.value;
                if (state == null || state.type != SemanticValue.Type.PROPERTIES
                    || SemanticFields.get(SemanticFields.get(state, "relations"), "main") != null)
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
                state = defaults(identity, state);
                SemanticValue next = MalisisDoorsContracts.contract(identity) == null
                    ? club.heiqi.qz_architect.core.space.SpatialState.transform(state, transform)
                    : MalisisDoorsState.transform(identity, state, transform);
                if (next != null && SemanticFields.get(state, "main_facing") != null) {
                    String facing = club.heiqi.qz_architect.core.space.SpatialState.direction(SemanticFields.text(state, "main_facing"), transform);
                    if (facing != null) next = SemanticFields.with(next, "main_facing", SemanticValue.text(facing));
                }
                if (next != null && SemanticFields.get(state, "skull_rotation") != null) {
                    SemanticValue heading = club.heiqi.qz_architect.core.space.SpatialState.transform(
                        SemanticValue.properties(
                            SemanticValue.property(
                                "heading_half_degrees",
                                SemanticValue.intValue(SemanticFields.integer(state, "skull_rotation", 0) * 45))),
                        transform);
                    if (heading == null) return null;
                    next = SemanticFields.with(
                        next,
                        "skull_rotation",
                        SemanticValue.intValue(
                            (int) (SemanticFields.get(heading, "heading_half_degrees")
                                .bits() / 45)));
                }
                SemanticValue directions = SemanticFields.get(state, "directions");
                if (next != null && directions != null) {
                    List<SemanticValue> values = new ArrayList<>();
                    for (SemanticValue entry : directions.list()) {
                        String face = club.heiqi.qz_architect.core.space.SpatialState.direction(SemanticFields.text(entry, "facing"), transform);
                        if (face == null) throw new IOException("正式方向集合含未知方向");
                        values.add(SemanticFields.with(entry, "facing", SemanticValue.text(face)));
                    }
                    next = SemanticFields.with(next, "directions", SemanticValue.list(values));
                }
                SemanticValue sourceRelations = SemanticFields.get(state, "relations"),
                    main = SemanticFields.get(sourceRelations, "main");
                if (next != null && main != null && SemanticFields.get(main, "state") != null) {
                    SemanticValue targetMain = context.transformState(
                        SemanticFields.text(main, "identity"),
                        SemanticFields.get(main, "state"),
                        transform);
                    if (targetMain == null) return null;
                    next = SemanticFields.with(
                        next,
                        "relations",
                        SemanticFields.with(sourceRelations, "main", SemanticFields.with(main, "state", targetMain)));
                }
                if (next != null && SemanticFields.get(state, "structure") != null) next = SemanticFields.with(
                    next,
                    "structure",
                    club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsStructure
                        .transform(SemanticFields.get(state, "structure"), transform));
                if (next != null) for (Map.Entry<String, SemanticValue> field : state.propertyValues()
                    .entrySet())
                    if (field.getKey()
                        .startsWith("material_")
                        || field.getKey()
                            .startsWith("moving_")) {
                                String nestedIdentity = SemanticFields.text(field.getValue(), "identity");
                                SemanticValue nestedState = SemanticFields.get(field.getValue(), "state");
                                if (nestedIdentity == null || nestedState == null) continue;
                                SemanticValue nested = context.transformState(nestedIdentity, nestedState, transform);
                                if (nested == null) {
                                    List<SemanticValue> basis = new ArrayList<>();
                                    for (int axis : transform.basis()) basis.add(SemanticValue.intValue(axis));
                                    nested = SemanticFields.with(nestedState, "local_basis", SemanticValue.list(basis));
                                }
                                next = SemanticFields
                                    .with(next, field.getKey(), SemanticFields.with(field.getValue(), "state", nested));
                            }
                return next;
            }
        };
        for (Definition definition : MalisisDoorsContracts.definitions())
            if (!definition.contract.startsWith("minecraft:"))
                ContentSemantics.register(definition.contract, "qz:malisisdoors", null, capability);
        ContentSemantics.register(GregTechContracts.BASIC_MACHINE, "qz:gregtech", null, capability);
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.install();
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEntitySemantics.install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPadSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaterialBlockSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics().install();
        installFrames();
    }

    /** 各盖板依赖先准备并核对所有者，全部通过后才发布下一份纯能力。 */
    private static void installFrames() {
        String identity = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.CONTRACT;
        String provider = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.PROVIDER;
        ContentSemantics.register(identity, provider, null,
            club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.prepare(
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.snapshot()));
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.registerDependent(
            identity, provider, null, next -> {
                if (!provider.equals(ContentSemantics.provider(identity)))
                    throw new IllegalStateException("GT框架盖板更新不能覆盖已接管的纯能力：" + identity);
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics prepared =
                    club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.prepare(next);
                return () -> ContentSemantics.register(identity, provider, provider, prepared);
            });
    }

    /** 旧正式记录允许省略缺省字段；解释时显式化，保证目标与宿主观察共享比较语义。 */
    private static SemanticValue defaults(String identity, SemanticValue state) { return state; }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        SemanticValue state = defaults(record.contract, record.value);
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
            if (definition.family == Family.CUSTOM_DOOR || definition.family == Family.BIG_DOOR
                || definition.family == Family.GARAGE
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
}
