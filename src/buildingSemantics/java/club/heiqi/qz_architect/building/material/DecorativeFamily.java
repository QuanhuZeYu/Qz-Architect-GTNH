package club.heiqi.qz_architect.building.material;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 一族可安装的成品。花色区分成品，贴面方向仅改变放置姿态；两者都不保存宿主编号。 */
public final class DecorativeFamily implements ContentSemantics.Capability {
    public final String identity;
    public final String provider;
    public final List<String> variants;
    public final boolean mounted;
    private final Map<String, SemanticValue> states = new LinkedHashMap<>();

    public DecorativeFamily(String identity, String provider, List<String> variants) {
        this(identity, provider, variants, false);
    }

    public static DecorativeFamily panel(String identity, String provider) {
        return new DecorativeFamily(identity, provider,
            Arrays.asList("west", "east", "north", "south", "down", "up"), true);
    }

    private DecorativeFamily(String identity, String provider, List<String> variants, boolean mounted) {
        this.identity = identity;
        this.provider = provider;
        this.mounted = mounted;
        this.variants = Collections.unmodifiableList(new ArrayList<>(variants));
        if (variants.isEmpty()) throw new IllegalArgumentException("缺少装饰种类：" + identity);
        for (String name : this.variants) {
            if (name == null || name.isEmpty() || states.containsKey(name)) {
                throw new IllegalArgumentException("装饰种类为空或重复：" + identity + " / " + name);
            }
            states.put(name, SemanticValue.properties(
                SemanticValue.property(mounted ? "attachment" : "variant", SemanticValue.text(name)),
                SemanticValue.property("block_entity", SemanticValue.bool(false)),
                SemanticValue.property("semantic_complete", SemanticValue.bool(true))));
        }
    }

    public void install() {
        ContentSemantics.register(identity, provider, null, this);
    }

    public SemanticValue state(String name) {
        return states.get(name);
    }

    public String name(SemanticValue value) {
        return SemanticFields.text(value, mounted ? "attachment" : "variant");
    }

    public String problem(SemanticValue value) {
        SemanticValue expected = state(name(value));
        if (expected == null) return "未声明的装饰种类或附着面：" + identity;
        return expected.equals(value) ? "" : "装饰方块带有未声明的状态：" + identity;
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) throws IOException {
        String problem = problem(record.value);
        List<Material> materials = problem.isEmpty()
            ? Collections.singletonList(new Material(mounted ? identity : name(record.value), 0, 1))
            : Collections.emptyList();
        return new Interpretation(identity, record.value, false, materials, Collections.emptyList(), null,
            null, false, problem, record.value, new int[] { 1, 2, 3 }, ContentSemantics.components(record),
            SemanticValue.properties(), problem.isEmpty());
    }
}
