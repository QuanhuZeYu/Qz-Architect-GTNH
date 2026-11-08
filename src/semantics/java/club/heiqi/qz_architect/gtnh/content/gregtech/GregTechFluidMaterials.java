package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.storage.binary.ValueCodec;

/** MIT；流体身份与完整类型化tag构成材料规范，数量、槽位和原生数字ID不进入精确键。 */
public final class GregTechFluidMaterials {
    public static final String ID = "gregtech:fluid";
    private GregTechFluidMaterials() {}

    public static List<Material> materials(SemanticValue state) throws IOException {
        return materialsNormalized(GregTechMetaResources.normalize(state));
    }

    /** 单次解释直接消费所属能力已经归一的正式资源。 */
    static List<Material> materialsNormalized(SemanticValue state) throws IOException {
        List<Material> result = new ArrayList<>();
        SemanticValue fluids = SemanticFields.get(SemanticFields.get(state, "resources"), "fluids");
        String problem = GregTechMetaResources.fluidsProblem(fluids);
        if (!problem.isEmpty()) throw new IOException(problem);
        if (fluids != null) for (SemanticValue fluid : fluids.propertyValues().values()) {
            long amount = SemanticFields.integer(fluid, "amount", 0);
            if (amount <= 0) continue;
            byte[] key = data(fluid);
            int found = -1;
            for (int i = 0; i < result.size(); i++)
                if (Arrays.equals(result.get(i).data(), key)) { found = i; break; }
            if (found < 0) result.add(new Material(ID, 0, amount, key));
            else {
                Material previous = result.get(found);
                result.set(found, new Material(ID, 0, Math.addExact(previous.count, amount), key));
            }
        }
        return result;
    }

    public static Material material(SemanticValue fluid, long amount) throws IOException {
        return new Material(ID, 0, amount, data(fluid));
    }

    public static byte[] data(SemanticValue fluid) throws IOException {
        if (fluid == null) throw new IOException("流体材料缺少命名负载");
        String problem = GregTechMetaResources.fluidProblem(fluid);
        if (!problem.isEmpty()) throw new IOException(problem);
        SemanticValue spec = SemanticValue.properties(
            SemanticValue.property("version", SemanticValue.intValue(1)),
            SemanticValue.property("fluid", SemanticValue.text(SemanticFields.text(fluid, "fluid"))));
        SemanticValue tag = SemanticFields.get(fluid, "tag");
        if (tag != null) spec = SemanticFields.with(spec, "tag", tag);
        return encode(spec);
    }

    public static SemanticValue decode(MaterialDemand.Row row) throws IOException {
        if (!ID.equals(row.identity) || row.damage != 0) throw new IOException("流体材料身份或damage不符");
        byte[] bytes = row.data();
        if (bytes == null || bytes.length > MaterialDemand.MAX_DATA_BYTES) throw new IOException("流体材料缺少有界规范资料");
        DataInputStream scan = new DataInputStream(new ByteArrayInputStream(bytes));
        ValueCodec.MemorySize size = ValueCodec.scanMemory(scan);
        if (scan.available() != 0 || Math.addExact(size.retainedBytes, size.temporaryBytes) > MaterialDemand.MAX_PAGE_BYTES)
            throw new IOException("流体材料规范超过工作集或含尾随资料");
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes));
        SemanticValue spec = ValueCodec.read(input);
        SemanticValue version = SemanticFields.get(spec, "version"), tag = SemanticFields.get(spec, "tag");
        String name = SemanticFields.text(spec, "fluid");
        if (spec.type != SemanticValue.Type.PROPERTIES || spec.propertyValues().size() != (tag == null ? 2 : 3)
            || version == null || version.type != SemanticValue.Type.INT || version.bits() != 1 || name == null || name.isEmpty()
            || tag != null && tag.type != SemanticValue.Type.PROPERTIES || !Arrays.equals(bytes, encode(spec)))
            throw new IOException("流体材料不是唯一规范的命名身份与完整tag");
        return spec;
    }

    private static byte[] encode(SemanticValue spec) throws IOException {
        if (spec.memoryBytes() > MaterialDemand.MAX_PAGE_BYTES / 2) throw new IOException("流体规范工作集超过额度");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ValueCodec.write(new DataOutputStream(bytes), spec);
        if (bytes.size() > MaterialDemand.MAX_DATA_BYTES) throw new IOException("流体规范资料超过额度");
        return bytes.toByteArray();
    }
}
