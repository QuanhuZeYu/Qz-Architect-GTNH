package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** GT265 已核 GT++ Cable 身份标记；连接、颜色、工作许可与盖板沿共同管线合同。 */
public final class GregTechGtppCableProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:gtpp_cable";
    public static final GregTechGtppCableProfile INSTANCE = new GregTechGtppCableProfile();
    private static final SemanticValue VALUE = SemanticValue.properties();
    private static final String[] SIZES = {"01", "02", "04", "08", "12", "16"};
    private GregTechGtppCableProfile() {}
    /** 原265 GregtechConduits 与既有 live 注册表共同确认的18个成品，不产生名称别名。 */
    public static String canonical(int id) {
        if (id >= 30585 && id <= 30590) return "wire.hypogen." + SIZES[id - 30585];
        if (id >= 30645 && id <= 30650) return "wire.redstonealloy." + SIZES[id - 30645];
        if (id >= 30651 && id <= 30656) return "cable.redstonealloy." + SIZES[id - 30651];
        return null;
    }
    public static boolean knownMachine(String machine) {
        if (machine == null) return false;
        for (int start : new int[] {30585, 30645, 30651})
            for (int offset = 0; offset < SIZES.length; offset++) if (machine.equals(canonical(start + offset))) return true;
        return false;
    }
    public static boolean hypogen(int id) { return id >= 30585 && id <= 30590; }
    public static SemanticValue values() { return VALUE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String sourceProblem(SemanticValue source) { return ""; }
    @Override public String validate(SemanticValue value) { return VALUE.equals(value) ? "" : "GT++ Cable 宿主标记须为空配置"; }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value);
        return !invalid.isEmpty() ? invalid : knownMachine(SemanticFields.text(state, "machine")) && "cable".equals(SemanticFields.text(state, "family"))
            ? "" : "GT++ Cable 配置不属于已核电缆身份";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
