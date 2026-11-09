package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 固定流体资源所有者提供原生事实与有料写入；规划和结果归类由共同施工流程负责。 */
public interface GregTechFluidStore {
    /** 原生 NBT 编码归属独立于持液施工；管道继续使用所属 profile 编码。 */
    default java.util.Set<String> builtinResourceKeys() { return java.util.Collections.emptySet(); }
    default void writeTag(SemanticValue target, net.minecraft.nbt.NBTTagCompound tag, boolean existing) throws IOException {
        throw new club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap("流体 owner 未提供声明的内建资源编码");
    }
    ForgeGregTechMachines.Definition definition();
    Object meta(TileEntity tile) throws IOException;
    SemanticValue read(Object meta) throws IOException;
    void require(SemanticValue target) throws IOException;
    List<Material> materials(SemanticValue target, SemanticValue held) throws IOException;
    /** 原生布局和配置准入归Store，返回本次准备的完整正差。 */
    FillSession prepareFill(Object meta, SemanticValue target) throws IOException;
    /** 生存新机资格独立于创造候选准入；默认交回正常安装。 */
    default void preflightInstall(SemanticValue target) throws IOException {}
    /**
     * 公共有料流程先preflight后write；原生会话逐步核现场与授权，首个真实调用前置started。
     * 模拟结束须证明未变，发生变化或无法回证时抛Uncertain，不能退还预扣。
     */
    interface FillSession {
        List<Material> materials();
        void preflight() throws IOException;
        List<Material> write(BooleanSupplier live) throws IOException;
        default List<Material> write(BooleanSupplier live, GregTechResourceOperations.WriteBoundary boundary) throws IOException {
            boundary.begin(); return write(live);
        }
        boolean started();
    }
    /** 原生模拟发生变更或无法证明未变，必须保留预扣。 */
    class Uncertain extends GregTechResourceOperations.Uncertain {
        public Uncertain(String message) { super(message); }
        public Uncertain(String message, Throwable cause) { super(message, cause); }
    }
}
