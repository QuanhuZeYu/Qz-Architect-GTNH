package club.heiqi.qz_architect.building.littletiles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Pairing;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public final class LittleTilesSemantics implements ContentSemantics.Capability, Pairing {
    public static final String BLOCK = "littletiles:BlockLittleTiles";
    public static final String PROVIDER = "qz:littletiles";

    private LittleTilesSemantics() {}

    public static void install() {
        ContentSemantics.register(BLOCK, PROVIDER, null, new LittleTilesSemantics());
    }

    @Override
    public long maximumInterpretationBytes() {
        return 65536L + 4096L * LittleTilesState.MAX_BOXES;
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        SemanticValue items = SemanticFields.get(record.value, "boxes");
        int count = items != null && items.type == SemanticValue.Type.LIST ? items.list().size() : 0;
        return 65536L + 4096L * Math.min(count, LittleTilesState.MAX_BOXES);
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        LittleTilesState state = LittleTilesState.decode(record.value);
        List<Material> products = new ArrayList<>();
        String problem = "";
        if (state == null) {
            problem = SemanticFields.text(record.value, "semantic_gap");
            if (problem == null || problem.isEmpty()) {
                problem = "微方块材质或格内箱体无效";
            }
        } else {
            // 每个箱体是一件成品。宿主用变换后的箱体生成精确物品资料。
            for (LittleTilesState.Box box : state.boxes) {
                String key = BLOCK + "/" + box.block + "/" + box.color + "/" + (box.maxX - box.minX)
                    + "x" + (box.maxY - box.minY) + "x" + (box.maxZ - box.minZ);
                products.add(new Material(key, box.meta, 1));
            }
        }
        FixedLink link = state == null ? null : state.link;
        String role = link == null ? "" : link.main ? "fixed_main" : "fixed_member";
        int[] offset = link == null ? null : new int[] { link.offset(1), link.offset(2), link.offset(3) };
        return new Interpretation(record.contract, record.value, true, products, Collections.emptyList(), role,
            offset, false, problem, record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), state != null, link == null ? null : this);
    }

    @Override
    public boolean primary(String role) {
        return "fixed_main".equals(role);
    }

    @Override
    public boolean pointsTo(SemanticValue local, SemanticValue peer) {
        LittleTilesState source = LittleTilesState.decode(local);
        return source != null && source.link != null && source.link.pointsTo(LittleTilesState.decode(peer));
    }

    @Override
    public SemanticValue bind(SemanticValue target, SemanticValue peer) {
        FixedLink link = LittleTilesState.decode(target).link;
        // 镜像后最小角由对方箱体的新边界决定，单独变换来源角点会指向最大角。
        LittleTilesState.Box box = LittleTilesState.decode(peer).boxes.get(0);
        FixedLink bound = FixedLink.checked(link.main, link.axis, box.minX, box.minY, box.minZ);
        return SemanticFields.with(target, "fixed", bound.value());
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation()) {
            return value;
        }
        LittleTilesState state = LittleTilesState.decode(value);
        return state == null ? value : state.transform(transform.basis()).value();
    }
}
