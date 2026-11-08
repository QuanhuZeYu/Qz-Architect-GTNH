package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.storage.binary.ValueCodec;

/** MIT；EU 保留既有规范键；steam 内部数量按二倍 mB 复用精确无 tag 流体材料。 */
public final class GregTechEnergyMaterials {
    public static final String ID = "gregtech:energy";
    private static final byte[] DATA = encode();
    private GregTechEnergyMaterials() {}

    private static byte[] encode() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ValueCodec.write(new DataOutputStream(bytes), SemanticValue.properties(
                SemanticValue.property("version", SemanticValue.intValue(1)),
                SemanticValue.property("energy", SemanticValue.text("EU"))));
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new ExceptionInInitializerError(impossible); }
    }
    public static long amount(SemanticValue state) throws IOException { return amount(state, false); }
    /** 旧卡缺字段按原生空余额解释；steam 数量保留原内部单位。 */
    public static long amount(SemanticValue state, boolean steam) throws IOException {
        return amountValue(GregTechMetaResources.resource(state, steam ? "stored_steam" : "stored_energy"));
    }
    /** 已取得的单项正式资源值；旧卡的正常化仍由调用入口负责。 */
    public static long amountValue(SemanticValue value) throws IOException {
        if (value == null) return 0;
        if (value.type != SemanticValue.Type.LONG || value.bits() < 0) throw new IOException("能源资源需要非负LONG数量");
        return value.bits();
    }
    public static Material material(long amount) { return new Material(ID, 0, amount, DATA); }
    public static Material material(long internalUnits, boolean steam) throws IOException {
        if (!steam) return material(internalUnits);
        final long millibuckets;
        try {
            if (internalUnits <= 0) throw new ArithmeticException("non-positive steam units");
            millibuckets = Math.multiplyExact(internalUnits, 2L);
        } catch (ArithmeticException invalid) { throw new IOException("steam 内部数量无法表示为正数完整二倍 mB 预扣", invalid); }
        // 流体材料完整规范没有 tag；数量由材料 count 单独持有。
        return GregTechFluidMaterials.material(SemanticValue.properties(
            SemanticValue.property("fluid", SemanticValue.text("steam")),
            SemanticValue.property("amount", SemanticValue.intValue(0))), millibuckets);
    }
    public static List<Material> materials(SemanticValue state) throws IOException {
        return materialsNormalized(GregTechMetaResources.normalize(state));
    }
    /** 单次解释直接消费所属能力已经归一的正式资源。 */
    static List<Material> materialsNormalized(SemanticValue state) throws IOException {
        SemanticValue resources = SemanticFields.get(state, "resources");
        long eu = amountValue(SemanticFields.get(resources, "stored_energy")),
            steam = amountValue(SemanticFields.get(resources, "stored_steam"));
        if (eu == 0 && steam == 0) return Collections.emptyList();
        List<Material> materials = new ArrayList<>();
        if (eu != 0) materials.add(material(eu));
        if (steam != 0) materials.add(material(steam, true));
        return Collections.unmodifiableList(materials);
    }
    public static void require(MaterialDemand.Row row) throws IOException {
        if (!ID.equals(row.identity) || row.damage != 0 || !Arrays.equals(DATA, row.data()))
            throw new IOException("EU材料需要唯一version1规范，不接受数量、机器或载体扩展字段");
    }
}
