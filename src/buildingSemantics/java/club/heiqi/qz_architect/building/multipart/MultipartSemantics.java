package club.heiqi.qz_architect.building.multipart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.building.multipart.MultipartState.Part;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 中心柱由边条放置，扩厚的部件按原生可供给的厚度拆分。 */
public final class MultipartSemantics implements ContentSemantics.Capability {
    public static final String CONTRACT = "ForgeMultipart:block";
    public static final String PROVIDER = "qz:forge-microblock";

    public static void install() {
        ContentSemantics.register(CONTRACT, PROVIDER, null, new MultipartSemantics());
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    static int itemClass(Part part) {
        switch (part.kind) {
            case "face": return 0;
            case "hollow": return 1;
            case "corner": return 2;
            default: return 3;
        }
    }

    static void products(Part part, java.util.function.IntConsumer sink) {
        for (int unit = 4; unit > 0; unit >>= 1) {
            if ((part.size & unit) != 0) sink.accept((itemClass(part) << 8) | unit);
        }
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        MultipartState state = MultipartState.decode(record.value);
        List<Material> materials = new ArrayList<>();
        String problem = "";
        if (state == null) {
            problem = SemanticFields.text(record.value, "semantic_gap");
            if (problem == null || problem.isEmpty()) problem = "同格微方块部件或槽位不完整";
        } else {
            for (Part part : state.parts) {
                products(part, damage -> materials.add(new Material("ForgeMicroblock:microblock/" + part.material,
                    damage, 1)));
            }
        }
        return new Interpretation(record.contract, record.value, true, materials, Collections.emptyList(), "",
            null, false, problem, record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), state != null);
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation()) return value;
        MultipartState state = MultipartState.decode(value);
        if (state == null) return value;
        List<Part> mapped = new ArrayList<>(state.parts.size());
        for (Part part : state.parts) mapped.add(part.transform(transform));
        return new MultipartState(mapped).value();
    }
}
