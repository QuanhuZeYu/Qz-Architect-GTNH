package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.storage.binary.ValueCodec;

/** MIT；EU规范只表示资源种类与版本，数量、机器、电压和载体不进入材料精确键。 */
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
    public static long amount(SemanticValue state) throws IOException {
        SemanticValue value = GregTechMetaResources.resource(state, "stored_energy");
        if (value == null) return 0;
        if (value.type != SemanticValue.Type.LONG || value.bits() < 0) throw new IOException("EU资源需要非负LONG数量");
        return value.bits();
    }
    public static Material material(long amount) { return new Material(ID, 0, amount, DATA); }
    public static List<Material> materials(SemanticValue state) throws IOException {
        long amount = amount(state);
        return amount == 0 ? Collections.emptyList() : Collections.singletonList(material(amount));
    }
    public static void require(MaterialDemand.Row row) throws IOException {
        if (!ID.equals(row.identity) || row.damage != 0 || !Arrays.equals(DATA, row.data()))
            throw new IOException("EU材料需要唯一version1规范，不接受数量、机器或载体扩展字段");
    }
}
