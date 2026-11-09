package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechGasTurbineFluidStore;

/** 单燃料沿共同流体流程；同格燃料与EU共同增加时一次完整预扣并在同服务器动作内交付。 */
public final class GregTechGasTurbineOperations extends GregTechFluidOperations<GregTechGasTurbineFluidStore> {
    public GregTechGasTurbineOperations(GregTechGasTurbineFluidStore store) { super(store, "燃气轮机燃料"); }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return store.configurationState(meta,target); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException {
        store.require(target); if (!fluids(target).equals(store.read(meta))) throw new IOException("燃气轮机普通配置须保现场燃料");
    }
    @Override public void preflightNew(SemanticValue target) throws IOException { store.require(target); }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        store.require(target);
        if (newMachine && !fluids(target).equals(store.read(meta))) throw new IOException("燃气轮机创造候选燃料原生load读回不符");
        return new RestoreToken(this,store.tile(meta),target);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof RestoreToken)) throw new IOException("燃气轮机恢复缺所属token");
        RestoreToken held=(RestoreToken)token;
        if (held.owner!=this || held.used || held.tile!=tile || definition!=store.definition() || !target.equals(held.target)
            || !fluids(target).equals(store.read(store.meta(tile)))) throw new IOException("燃气轮机恢复角色、载体或燃料回证不符");
        held.used=true; tile.markDirty();
    }
    private static final class RestoreToken {
        final GregTechGasTurbineOperations owner; final TileEntity tile; final SemanticValue target; boolean used;
        RestoreToken(GregTechGasTurbineOperations owner,TileEntity tile,SemanticValue target) { this.owner=owner;this.tile=tile;this.target=target; }
    }
}
