package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 所属 Store 提供原生步骤，同格资源由共同协议预检、执行和回证。 */
public abstract class GregTechFluidOperations<S extends GregTechFluidStore> implements GregTechResourceOperations {
    protected final S store;
    private final String name;
    private final GregTechFluidResourceAction coordinator;
    protected GregTechFluidOperations(S store, String name) {
        this.store = Objects.requireNonNull(store); this.name = name; coordinator = new GregTechFluidResourceAction(store, name);
    }
    @Override public LocalAction localAction() { return coordinator; }
    @Override public Set<String> builtinResourceKeys() { return store.builtinResourceKeys(); }
    @Override public void writeBuiltinResources(SemanticValue target, NBTTagCompound tag, boolean existing) throws IOException {
        if (builtinResourceKeys().contains("fluids") && GregTechMetaResources.resource(target, "fluids") != null) store.writeTag(target, tag, existing);
    }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        return coordinator.quote(actual, mode, force, content);
    }
    @Override public Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        return GregTechResourceCoordinator.execute(coordinator, world, p, action, content, actor, live);
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition != store.definition()) throw new IOException(name + "新机不属于本次固定资源分派");
        Object meta = store.meta(tile);
        if (!store.read(meta).propertyValues().isEmpty()) throw new IOException(name + "新机通道须全空，不抵扣既有资源");
        GregTechFluidStore.FillSession session = store.prepareFill(meta, target);
        session.preflight(); session.write(() -> installedCurrent(tile, definition, meta)); tile.markDirty();
    }
    protected final boolean installedCurrent(TileEntity tile, ForgeGregTechMachines.Definition definition, Object meta) {
        try { return tile.getWorldObj() != null && tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) == tile
            && definition.matches(tile) && store.meta(tile) == meta; }
        catch (ReflectiveOperationException | IOException | RuntimeException failure) { return false; }
    }
    protected static SemanticValue fluids(SemanticValue state) {
        SemanticValue value = GregTechMetaResources.resource(state, "fluids");
        return value == null ? SemanticValue.properties() : value;
    }
}
