package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.math.BigInteger;
import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Nano 私有能源的资源归属；派生容量、主机关系与运行缓存均不是玩家配置。 */
public final class GregTechNanoModuleProfile implements ResourceOnlyProfile {
    public static final String ID = "gregtech:nano_module_resources", ENERGY = "nano_module_energy";
    public static final GregTechNanoModuleProfile INSTANCE = new GregTechNanoModuleProfile();
    private GregTechNanoModuleProfile() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return Collections.singleton("currentEU"); }
    @Override public Set<String> resourceKeys() { return Collections.singleton(ENERGY); }
    @Override public long interpretationWorkspaceBytes(SemanticValue state) {
        SemanticValue energy = SemanticFields.get(SemanticFields.get(state, "resources"), ENERGY);
        // 校验的单份字节副本不逃逸；多次顺序校验按峰值计量，与输入持有量、宿主保存分别计费。
        // BYTES 的结构估算包含数组及对象开销，报价只读长度事实，不提前复制负载。
        return energy != null && energy.type == SemanticValue.Type.BYTES ? energy.memoryBytes() : 0;
    }
    @Override public String validate(SemanticValue value) { return "Nano 模块没有可写的资源配置 profile"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) {
        SemanticValue energy = SemanticFields.get(resources, ENERGY);
        return energy == null ? "" : energyProblem(energy);
    }
    public static String energyProblem(SemanticValue energy) {
        if (energy == null || energy.type != SemanticValue.Type.BYTES)
            return "Nano 私有能源需要完整的 BigInteger BYTE_ARRAY";
        byte[] bytes = energy.bytes();
        if (bytes.length == 0) return "Nano 私有能源需要完整的 BigInteger BYTE_ARRAY";
        // BigInteger 的非空二补码符号只由首字节决定，包括冗余的前导零或符号扩展。
        return bytes[0] < 0 ? "Nano 私有能源不能为负" : "";
    }
    public static SemanticValue resources(byte[] energy) {
        return SemanticValue.properties(SemanticValue.property(ENERGY, SemanticValue.bytes(new BigInteger(energy).toByteArray())));
    }
}
