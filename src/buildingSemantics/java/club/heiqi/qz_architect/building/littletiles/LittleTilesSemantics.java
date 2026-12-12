package club.heiqi.qz_architect.building.littletiles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public final class LittleTilesSemantics implements ContentSemantics.Capability {
    public static final String BLOCK = "littletiles:BlockLittleTiles";
    public static final String PROVIDER = "qz:littletiles";
    public static final String FIXED_PREVIEW = "固定微缩结构仅供预览，需要整组安装，不能拆成独立分件";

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
        } else if (state.link != null) {
            problem = FIXED_PREVIEW;
        } else {
            // 每个箱体是一件成品。宿主用变换后的箱体生成精确物品资料。
            for (LittleTilesState.Box box : state.boxes) {
                String key = BLOCK + "/" + box.block + "/" + box.color + "/" + (box.maxX - box.minX)
                    + "x" + (box.maxY - box.minY) + "x" + (box.maxZ - box.minZ);
                products.add(new Material(key, box.meta, 1));
            }
        }
        String role = state == null || state.link == null ? "" : state.link.main ? "fixed_main" : "fixed_member";
        return new Interpretation(record.contract, record.value, true, products, Collections.emptyList(), role,
            null, false, problem, record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), state != null);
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
