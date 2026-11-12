package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;

import net.minecraft.nbt.NBTTagCompound;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;

/** 第三方命名与配置投影独立于宿主通用来源包装。 */
public final class GtnhSourceInput {
    private GtnhSourceInput() {}
    public static SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        return extras(new ForgeSourceInput(), contract, state, data, captured, x, y, z);
    }
    public static SemanticValue extras(ForgeSourceInput input, String contract, SemanticValue state, NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        if (contract.equals("gregtech:basic_machine") && data != null
            && !captured
            && data.hasKey("Inventory", 9)
            && SemanticFields.get(state, "inventory") == null) {
            // 历史清空意图在缺少正式槽数时反馈缺口，保留来源资料与目标现场。
            state = gap(state, data.getTagList("Inventory", 10).tagCount() == 0
                ? "旧GT空库存缺少正式槽位定义" : "旧GT库存物品数字身份缺少捕获时命名映射");
        }
        return MalisisDoorsSourceInput.extras(input, contract, state, data, captured, x, y, z);
    }
    /** 来源与宿主观察共用正式门配置；来源值只补齐尚未声明的字段。 */
    static SemanticValue doorConfiguration(SemanticValue state, NBTTagCompound data) {
        return MalisisDoorsSourceInput.doorConfiguration(state, data);
    }

    private static SemanticValue gap(SemanticValue state, String message) { return SemanticFields.with(state, "semantic_gap", SemanticValue.text(message)); }
}
