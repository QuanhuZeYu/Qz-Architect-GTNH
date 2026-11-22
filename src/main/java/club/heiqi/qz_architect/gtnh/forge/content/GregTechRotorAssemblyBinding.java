package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRotorAssemblyProfile.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechRotorAssemblyCodec.gap;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 只接管空载转子部件；转子的原生插取、控制器绑定和渲染票不属于蓝图。 */
public final class GregTechRotorAssemblyBinding implements GregTechMetaBindings.Binding {
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Arrays.asList("facing", "color", "work_allowed"), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final GregTechRotorAssemblyCodec facts;
    private final Throwable failure;

    public GregTechRotorAssemblyBinding() { facts = null; failure = null; }
    private GregTechRotorAssemblyBinding(Object prototype) {
        GregTechRotorAssemblyCodec found = null;
        Throwable unavailable = null;
        try { found = new GregTechRotorAssemblyCodec(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError problem) { unavailable = GregTechAbi.expectedFailure(problem); }
        facts = found;
        failure = unavailable;
    }

    public static boolean supported(Object prototype) {
        return prototype != null && GregTechRotorAssemblyCodec.TYPE.equals(prototype.getClass().getName());
    }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return supported(prototype) ? new GregTechRotorAssemblyBinding(prototype) : null;
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechRotorAssemblyBinding ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }

    private static GregTechRotorAssemblyBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding entry = definition == null ? null : definition.profiles.binding(ID);
        if (!(entry instanceof GregTechRotorAssemblyBinding)) throw gap("缺少所属空载能力");
        return (GregTechRotorAssemblyBinding) entry;
    }
    private static GregTechRotorAssemblyBinding required(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding declaration = definition == null ? null : definition.profiles.requiredBinding(ID);
        if (!(declaration instanceof GregTechRotorAssemblyBinding)) throw gap("缺少冻结原声明所属空载事实");
        return (GregTechRotorAssemblyBinding) declaration;
    }
    private GregTechRotorAssemblyCodec requiredSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (required(definition) != this) throw gap("原声明事实不属于当前固定用途");
        return fixedSource(definition);
    }
    private GregTechRotorAssemblyCodec source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (bound(definition) != this) throw gap("固定能力用途变化");
        return fixedSource(definition);
    }
    private GregTechRotorAssemblyCodec fixedSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (facts == null) throw GregTechAbi.expectedGap("转子组件固定原生事实不可用", failure);
        facts.definition(definition);
        return facts;
    }
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechRotorAssemblyCodec fixed = required(definition).requiredSource(definition);
        fixed.layout(meta == null ? fixed.prototype : meta, meta == null);
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechRotorAssemblyCodec fixed = required(definition).requiredSource(definition);
        fixed.empty(fixed.prototype, true);
        return TIER;
    }
    @Override public void preflightSurvivalInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, null);
        if (!defaults().equals(wanted)) throw gap("原生物品新装为动画开启；安装后才可用原生螺丝刀切换");
    }

    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { required(definition).requiredSource(definition); }
        catch (IOException unavailable) { return unavailable.getMessage(); }
        String invalid = INSTANCE.validate(GregTechMetaProfiles.values(state, ID), state);
        return invalid.isEmpty() ? GregTechHatchBindings.requiredAppearance(definition, state) : invalid;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechRotorAssemblyCodec.CONTROLLER.equals(root); }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.singleton(0); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        // 保留有载原资料，槽数只投影零普通槽；实际占槽由 captureResources 单独判错。
        requireHatchShape(definition, meta);
        return 0;
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition);
        GregTechRotorAssemblyCodec.physicalSource(raw);
        return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition);
        if (slots != 0) throw gap("普通库存必须为零槽");
        return GregTechRotorAssemblyCodec.decode(raw);
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        source(definition);
        String problem = inventoryProblem(SemanticFields.get(state, "inventory"));
        if (!problem.isEmpty()) throw gap(problem);
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition,
        SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechRotorAssemblyCodec fixed = source(definition);
        preflightLocalInventory(definition, state, tile.getWorldObj());
        fixed.empty(meta, false);
        if (fixed.carrier.present(meta, NATIVE_ID, definition.baseType, false, GregTechRotorAssemblyCodec.LABEL) != tile)
            throw gap("普通零槽视图载体不符");
        return new ForgeInventoryConstruction.Access() {
            private void require() {
                try { fixed.empty(meta, false); }
                catch (IOException problem) { throw new IllegalStateException("转子组件的零普通库存载体变化", problem); }
            }
            public int size() { require(); return 0; }
            public ItemStack get(int slot) { throw new IndexOutOfBoundsException("转子组件没有普通实物槽"); }
            public void set(int slot, ItemStack item) { throw new IndexOutOfBoundsException("转子组件没有普通实物槽"); }
            public boolean accepts(int slot, ItemStack item) { require(); return false; }
            public int limit(int slot, ItemStack item) { require(); return 0; }
        };
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        GregTechRotorAssemblyCodec fixed = source(definition);
        Object meta = GregTechAbi.call(fixed.carrier.meta, tile);
        fixed.empty(meta, false);
        if (fixed.carrier.live(meta, NATIVE_ID, definition.baseType, false, GregTechRotorAssemblyCodec.LABEL) != tile)
            throw gap("待替换现场载体变化");
        if (fixed.controller(meta)) throw gap("保留原生控制器仍认领的空舱；待原生解除形成后再替换");
    }

    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta,
        SemanticValue values) throws IOException { return source(definition).configuration(meta, false); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechRotorAssemblyCodec fixed = source(definition);
        String problem = INSTANCE.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        if (meta == null) fixed.empty(fixed.prototype, true);
        else if (!values.equals(fixed.configuration(meta, false))) throw gap("动画变化需要实际潜行螺丝刀交互，不在原位重放");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        GregTechRotorAssemblyCodec.encode(values, tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        throw gap("禁止原位重载，保留现场实例和控制器引用");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("只有新载体支持原生完整恢复");
        GregTechRotorAssemblyCodec fixed = source(definition);
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, null);
        fixed.detached(meta, tile);
        if (!wanted.equals(fixed.configuration(meta, true)) || fixed.controller(meta))
            throw gap("新载体原生动画、空载或未挂载状态回证不符");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        GregTechRotorAssemblyCodec fixed = source(definition);
        if (!CONFIGURATION.reloadRoles.contains(role) || meta == null
            || fixed.carrier.live(meta, NATIVE_ID, definition.baseType, false, GregTechRotorAssemblyCodec.LABEL) != tile)
            throw gap("恢复角色或实际载体变化");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta);
    }
}
