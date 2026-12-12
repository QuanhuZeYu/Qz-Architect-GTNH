package club.heiqi.qz_architect.building.multipart;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import club.heiqi.qz_architect.building.multipart.MultipartState.Part;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;

/** 保存名是原生协议，不使用运行期材料数字编号。 */
final class MultipartTags implements ForgeSourceInput.SourceAdapter {
    private static final String[] KINDS = { "face", "hollow", "corner", "edge", "post" };
    private static final String[] IDS = { "mcr_face", "mcr_hllw", "mcr_cnr", "mcr_edge", "mcr_post" };

    static SemanticValue gap(String message) {
        return SemanticValue.properties(
            SemanticValue.property(ForgeSourceInput.COMPLETE, SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(message)));
    }

    @Override
    public SemanticValue decode(String identity, int metadata) {
        return metadata == 0 ? SemanticValue.properties() : gap("未知同格载体元数据：" + metadata);
    }

    @Override
    public SemanticValue extras(String identity, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) {
        // 宿主已投影通用实体字段，只有前一步明确的元数据缺口才阻止解析原生部件。
        if (SemanticFields.get(state, "semantic_gap") != null) return state;
        return read(data);
    }

    static SemanticValue read(NBTTagCompound data) {
        if (data == null || !"savedMultipart".equals(data.getString("id")) || !data.hasKey("parts", 9)) {
            return gap("同格载体缺少可读取的原生部件");
        }
        for (Object name : data.func_150296_c()) {
            if (!"id".equals(name) && !"parts".equals(name) && !"x".equals(name) && !"y".equals(name)
                && !"z".equals(name)) return gap("同格载体含未知数据：" + name);
        }
        NBTTagList list = data.getTagList("parts", 10);
        if (list.tagCount() == 0 || list.tagCount() > MultipartState.MAX_PARTS) return gap("同格部件数量异常");
        List<Part> parts = new ArrayList<>(list.tagCount());
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            String id = tag.getString("id");
            String kind = null;
            for (int j = 0; j < IDS.length; j++) {
                if (IDS[j].equals(id)) kind = KINDS[j];
            }
            if (kind == null) return gap("不支持的同格部件：" + id);
            if (tag.func_150296_c().size() != 3 || !tag.hasKey("material", 8) || !tag.hasKey("shape", 1)) {
                return gap("微方块含未知或缺失的部件数据：" + id);
            }
            int shape = tag.getByte("shape") & 255;
            Part part = new Part(kind, tag.getString("material"), shape & 15, shape >>> 4);
            if (!part.valid()) return gap("微方块材料或槽位异常：" + id);
            parts.add(part);
        }
        SemanticValue value = new MultipartState(parts).value();
        return MultipartState.decode(value) == null ? gap("微方块槽位冲突") : value;
    }

    static void write(NBTTagCompound tag, MultipartState state) {
        NBTTagList parts = new NBTTagList();
        for (Part part : state.parts) parts.appendTag(tag(part));
        tag.setString("id", "savedMultipart");
        tag.setTag("parts", parts);
    }

    static NBTTagCompound tag(Part part) {
        NBTTagCompound tag = new NBTTagCompound();
        for (int i = 0; i < KINDS.length; i++) {
            if (KINDS[i].equals(part.kind)) tag.setString("id", IDS[i]);
        }
        tag.setString("material", part.material);
        tag.setByte("shape", (byte) ((part.size << 4) | part.slot));
        return tag;
    }
}
