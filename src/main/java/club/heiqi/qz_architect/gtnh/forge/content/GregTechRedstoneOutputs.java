package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 数组与现场setter共用独立声明面；未声明及检测托管面保留fresh，绝不缺省覆盖为0。 */
final class GregTechRedstoneOutputs {
    private GregTechRedstoneOutputs() {}
    private static SemanticValue declared(SemanticValue state) throws IOException {
        SemanticValue outputs = SemanticFields.get(GregTechCoverState.normalize(state), "redstone_outputs");
        if (outputs == null) return null;
        if (outputs.type != SemanticValue.Type.PROPERTIES) throw new ForgeBlockContent.HostEncodingGap("GT红石输出需要侧面properties");
        for (String side : outputs.propertyValues().keySet()) {
            SemanticValue value = SemanticFields.get(outputs, side);
            if (!GregTechCoverState.SIDES.contains(side) || value.type != SemanticValue.Type.INT || value.bits() < 0 || value.bits() > 15)
                throw new ForgeBlockContent.HostEncodingGap("GT独立红石输出无效：" + side);
        }
        return outputs;
    }
    static void merge(SemanticValue state, NBTTagCompound fresh) throws IOException {
        SemanticValue outputs = declared(state);
        if (outputs == null || outputs.propertyValues().isEmpty()) return;
        // 新载体没有保存根时，GT265 CoverableTileEntity原生构造默认六面均为0。
        // 同TE则从当前fresh数组合并，不能从蓝图properties恢复检测快照。
        if (fresh.hasKey("mRedstoneSided") && !fresh.hasKey("mRedstoneSided", 7))
            throw new ForgeBlockContent.HostEncodingGap("GT当前红石保存根不是BYTES");
        byte[] values = fresh.hasKey("mRedstoneSided") ? fresh.getByteArray("mRedstoneSided").clone() : new byte[6];
        if (values.length != GregTechCoverState.SIDES.size()) throw new ForgeBlockContent.HostEncodingGap("GT当前红石数组不是六侧");
        for (String side : outputs.propertyValues().keySet())
            values[GregTechCoverState.SIDES.indexOf(side)] = (byte) SemanticFields.get(outputs, side).bits();
        fresh.setByteArray("mRedstoneSided", values);
    }
    static void apply(Object host, SemanticValue state, Method setter) throws IOException {
        SemanticValue outputs = declared(state);
        if (outputs == null) return;
        for (String side : outputs.propertyValues().keySet())
            GregTechAbi.call(setter, host, ForgeDirection.getOrientation(GregTechCoverState.SIDES.indexOf(side)),
                (byte) SemanticFields.get(outputs, side).bits());
    }
}
