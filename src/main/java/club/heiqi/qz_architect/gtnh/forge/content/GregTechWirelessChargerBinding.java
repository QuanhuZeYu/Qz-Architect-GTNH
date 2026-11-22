package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechWirelessChargerCodec.gap;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessChargerProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 只通过新载体原生读取恢复目标模式。现场操作保持原生 MTE 与无线索引。 */
public final class GregTechWirelessChargerBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechWirelessChargerCodec.TYPE;
    private static final String ID = GregTechWirelessChargerProfile.ID;
    private static final String LABEL = GregTechWirelessChargerCodec.LABEL;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Arrays.asList("facing", "color", "work_allowed"), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final GregTechWirelessChargerCodec facts;
    private final String unavailable;

    public GregTechWirelessChargerBinding() {
        facts = null;
        unavailable = "尚未绑定固定原型";
    }

    private GregTechWirelessChargerBinding(Object prototype) {
        GregTechWirelessChargerCodec found = null;
        String problem = "";
        try { found = new GregTechWirelessChargerCodec(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) {
            problem = "固定事实不可用：" + GregTechAbi.expectedFailure(failure);
        }
        facts = found;
        unavailable = problem;
    }

    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return supported(prototype) ? new GregTechWirelessChargerBinding(prototype) : null;
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechWirelessChargerBinding ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }

    private static GregTechWirelessChargerBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(ID);
        if (!(binding instanceof GregTechWirelessChargerBinding)) throw gap("缺少所属固定配置");
        return (GregTechWirelessChargerBinding) binding;
    }

    private static GregTechWirelessChargerBinding required(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding declaration = definition == null ? null : definition.profiles.requiredBinding(ID);
        if (!(declaration instanceof GregTechWirelessChargerBinding)) throw gap("缺少冻结原声明无线充电器事实");
        return (GregTechWirelessChargerBinding) declaration;
    }
    private GregTechWirelessChargerCodec requiredSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (required(definition) != this) throw gap("原声明事实不属于当前固定用途");
        return fixedSource(definition);
    }
    private GregTechWirelessChargerCodec requireSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (bound(definition) != this) throw gap("固定用途变化");
        return fixedSource(definition);
    }
    private GregTechWirelessChargerCodec fixedSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (facts == null) throw gap(unavailable);
        facts.definition(definition);
        return facts;
    }

    private GregTechWirelessChargerCodec requireEnergy(ForgeGregTechMachines.Definition definition) throws IOException {
        return energyFacts(definition, requireSource(definition));
    }
    private GregTechWirelessChargerCodec energyFacts(ForgeGregTechMachines.Definition definition, GregTechWirelessChargerCodec source) throws IOException {
        if (!definition.profiles.machineConfiguration().available() || definition.energyStore == null
            || !definition.energyStore.preservesRawEnergy() || definition.energyStore.nominalCapacity() != source.capacity)
            throw gap("缺少额定容量一致的共同配置和 EU Store");
        return source;
    }

    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechWirelessChargerCodec source = required(definition).requiredSource(definition);
        source.shape(source.prototype);
        return source.tier;
    }

    /** 在真实物品放置前作裁决，避免安装后才发现构造配置与请求不同。 */
    @Override public void preflightSurvivalInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), null);
        if (!GregTechWirelessChargerProfile.defaults().equals(GregTechMetaProfiles.values(state, ID)))
            throw gap("生存新装只支持原生远程锁定默认配置，可在现场用螺丝刀修改");
    }

    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechWirelessChargerBinding declaration = required(definition);
            declaration.energyFacts(definition, declaration.requiredSource(definition));
        }
        catch (IOException failure) { return failure.getMessage(); }
        return GregTechWirelessChargerProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, ID), state);
    }

    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechWirelessChargerCodec source = requireSource(definition);
        source.shape(meta == null ? source.prototype : meta);
        return 0;
    }

    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition,
        SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechWirelessChargerCodec source = requireSource(definition);
        return source.layout.access(() -> {
            source.shape(meta);
            if (source.carrier.present(meta, source.registry.id, definition.baseType, false, LABEL) != tile)
                throw gap("零槽视图归属变化");
        }, LABEL);
    }

    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }

    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw,
        NBTTagCompound physical, int slots) throws IOException {
        requireSource(definition);
        if (slots != 0) throw gap("捕获需要零槽布局");
        GregTechWirelessChargerCodec.checkNoMaterials(raw);
        return GregTechWirelessChargerCodec.decode(raw);
    }

    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta,
        SemanticValue values) throws IOException {
        return requireSource(definition).configuration(meta);
    }

    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechWirelessChargerCodec source = requireEnergy(definition);
        String problem = GregTechWirelessChargerProfile.INSTANCE.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        if (meta == null) source.shape(source.prototype);
        else if (!values.equals(source.configuration(meta))) {
            // 叶回调绕过父层的工具、点击和扣费，重复执行还会重放缓存清空与聊天。
            throw gap("原位模式或锁定变化需要玩家真实使用螺丝刀");
        }
    }

    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
    }

    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        GregTechWirelessChargerCodec.encode(values, tag);
    }

    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        throw gap("原位重载会换掉无线充电器运行实例");
    }

    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("仅完整恢复支持原生读取");
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, null);
        // 宿主先从目标NBT创建独立候选，挂载后才允许现场回证。
        if (!wanted.equals(requireSource(definition).candidate(meta, tile))) throw gap("新载体原生读取配置不符");
    }

    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role) || meta == null) throw gap("恢复角色或载体变化");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta);
    }
}
