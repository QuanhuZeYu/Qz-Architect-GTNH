package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBasicFluidStore;

/** 所属创造恢复保留原生差异；有料安装和现场补液由共同流程处理。 */
public final class GregTechBasicFluidOperations extends GregTechFluidOperations<GregTechBasicFluidStore> {
    public GregTechBasicFluidOperations(GregTechBasicFluidStore store) { super(store, "Basic输入流体"); }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return store.configurationState(meta, target); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException {
        store.require(target); if (!fluids(target).equals(store.read(meta))) throw new IOException("Basic输入流体普通配置须保现场流体；资源变化归所属 INSTALL/恢复");
    }
    @Override public void preflightNew(SemanticValue target) throws IOException { store.require(target); }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        store.require(target); SemanticValue held = store.read(meta);
        // Host先createAndLoadEntity，再交付脱离世界的创造候选；此时应已完整加载目标双罐。
        if (newMachine && !GregTechBasicFluidStore.fluids(target).equals(held)) throw new IOException("Basic创造候选原生load双罐读回不符");
        return new RestoreToken(this, store.tile(meta), target);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof RestoreToken)) throw new IOException("Basic输入流体恢复缺所属 token");
        RestoreToken held = (RestoreToken) token;
        Object currentMeta = store.meta(tile);
        // 原 loadMetaTileNBT 总会 newMetaEntity；跨 load 核同 TE/注册身份及资源，不要求旧 MTE/数组引用。
        if (held.owner != this || held.used || definition != store.definition() || held.tile != tile || !target.equals(held.target)
            || !GregTechBasicFluidStore.fluids(target).equals(store.read(currentMeta))) throw new IOException("Basic恢复角色/原载体/双罐原生load读回不符");
        held.used = true; tile.markDirty();
    }
    private static final class RestoreToken {
        final GregTechBasicFluidOperations owner; final TileEntity tile; final SemanticValue target; boolean used;
        RestoreToken(GregTechBasicFluidOperations owner, TileEntity tile, SemanticValue target) { this.owner = owner; this.tile = tile; this.target = target; }
    }
}
