package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidPipeCodec;

/** 所属创造恢复保留原生差异；有料安装和现场补液由共同流程处理。 */
public final class GregTechFluidPipeOperations extends GregTechFluidOperations<GregTechFluidPipeCodec.Store> {
    public GregTechFluidPipeOperations(GregTechFluidPipeCodec.Store store) { super(store, "流体管"); }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return store.configurationState(meta, target); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException {
        store.preflightTopology(meta, target); if (!fluids(target).equals(store.read(meta))) throw new IOException("流体管普通配置须保现场流体；资源变化归所属 INSTALL/恢复");
    }
    @Override public void preflightNew(SemanticValue target) throws IOException { store.preflightNew(target); }
    @Override public void preflightRestoreNew(SemanticValue target) throws IOException {
        store.preflightRestoreNew(target);
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        store.require(target); SemanticValue held = store.read(meta);
        if (newMachine && !held.propertyValues().isEmpty()) throw new IOException("流体管新主体须空，已有流体不能抵扣或覆盖");
        store.prepare(meta, target, true); return new RestoreToken(this, store.tile(meta), target, held);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof RestoreToken)) throw new IOException("流体管恢复缺所属 token");
        RestoreToken held = (RestoreToken) token;
        Object currentMeta = store.meta(tile);
        // 原 loadMetaTileNBT 总会 newMetaEntity；跨 load 核同 TE/注册身份及资源，不要求旧 MTE/数组引用。
        if (held.owner != this || held.used || definition != store.definition() || held.tile != tile || !target.equals(held.target)
            || !held.fluids.equals(store.read(currentMeta))) throw new IOException("流体管恢复角色/原载体/现场资源发生变化");
        GregTechFluidPipeCodec.Session session = store.prepare(currentMeta, target, true); held.used = true;
        session.write(() -> installedCurrent(tile, definition, currentMeta)); tile.markDirty();
    }
    private static final class RestoreToken {
        final GregTechFluidPipeOperations owner; final TileEntity tile; final SemanticValue target, fluids; boolean used;
        RestoreToken(GregTechFluidPipeOperations owner, TileEntity tile, SemanticValue target, SemanticValue fluids) { this.owner = owner; this.tile = tile; this.target = target; this.fluids = fluids; }
    }
}
