package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** exact9399来源、normal配置与四槽配置资源共属一个固定EntryFacts。 */
public final class GregTechIndustrialApiaryBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.common.tileentities.machines.basic.MTEIndustrialApiary";
    private static final Set<Integer> UPGRADES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(7, 8, 9, 10)));
    private final Object prototype;
    private final GregTechIndustrialApiaryCodec.SourceFacts source;
    private final GregTechIndustrialApiaryCodec.Facts operations;
    private final String sourceProblem, operationProblem;
    public GregTechIndustrialApiaryBinding() { prototype = null; source = null; operations = null; sourceProblem = "工业蜂房未绑定原型"; operationProblem = sourceProblem; }
    private GregTechIndustrialApiaryBinding(Object prototype) {
        this.prototype = prototype;
        GregTechIndustrialApiaryCodec.SourceFacts captured = null; String decode = "";
        try { captured = new GregTechIndustrialApiaryCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { decode = "工业蜂房来源固定ABI不可用：" + ForgeGregTechMachines.cause(unavailable); }
        source = captured; sourceProblem = decode;
        GregTechIndustrialApiaryCodec.Facts installed = null; String problem = "";
        if (captured != null) try { installed = new GregTechIndustrialApiaryCodec.Facts(captured.type); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "工业蜂房normal配置/升级ABI不可用：" + ForgeGregTechMachines.cause(unavailable); }
        else problem = decode;
        operations = installed; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechIndustrialApiaryBinding(prototype) : null; }
    private GregTechIndustrialApiaryCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechIndustrialApiaryCodec.sourceSlots(definition, prototype, this);
        if (source == null) throw GregTechIndustrialApiaryCodec.gap(sourceProblem); source.definition(definition); return source;
    }
    private GregTechIndustrialApiaryCodec.Facts operations(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechIndustrialApiaryCodec.gap(operationProblem); return operations;
    }
    GregTechIndustrialApiaryResources resources(ForgeGregTechMachines.Definition definition) throws IOException {
        return new GregTechIndustrialApiaryResources(this, definition, source(definition), operations(definition));
    }
    @Override public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { return resources(definition); }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechIndustrialApiaryProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechIndustrialApiaryCodec.BASIC.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            operations(definition);
            String problem = GregTechIndustrialApiaryProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechIndustrialApiaryProfile.ID), state);
            if (!problem.isEmpty()) return problem;
            problem = GregTechIndustrialApiaryProfile.inventoryProblem(SemanticFields.get(state, "inventory")); if (!problem.isEmpty()) return problem;
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory != null) for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
                if (GregTechIndustrialApiaryProfile.upgradeSlot(SemanticFields.integer(entry, "slot", -1))) return "工业蜂房配置升级只能由所属资源owner付料";
            resources(definition).require(GregTechIndustrialApiaryProfile.resource(state)); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        int count = GregTechIndustrialApiaryCodec.sourceSlots(definition, prototype, this);
        // 离线捕获声明原21槽；现场普通IInventory经来源事实核形后交Host通用视图，升级7..10仍由资源owner隐藏。
        if (meta == null) return count;
        source(definition).shape(meta); return -1;
    }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return UPGRADES; }
    @Override public Set<Integer> ownedInventorySlots(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException {
        String problem = GregTechIndustrialApiaryProfile.INSTANCE.resourceProblem(resources); if (!problem.isEmpty()) throw GregTechIndustrialApiaryCodec.gap(problem); return UPGRADES;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (slots != GregTechIndustrialApiaryCodec.sourceSlots(definition, prototype, this)) throw GregTechIndustrialApiaryCodec.gap("工业蜂房来源须为原21槽");
        return GregTechIndustrialApiaryCodec.capture(source);
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        GregTechIndustrialApiaryCodec.sourceSlots(definition, prototype, this);
        return SemanticValue.properties(SemanticValue.property(GregTechIndustrialApiaryProfile.RESOURCE, GregTechIndustrialApiaryResources.capture(source)));
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        // 来源材料不依normal setter可用性；实际升级物品由同一固定SourceFacts完整观察。
        GregTechIndustrialApiaryCodec.SourceFacts fixed = source(definition);
        return SemanticValue.properties(SemanticValue.property(GregTechIndustrialApiaryProfile.RESOURCE,
            new GregTechIndustrialApiaryResources(this, definition, fixed, operations).observe(meta)));
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { resources(definition).require(SemanticFields.get(resources, GregTechIndustrialApiaryProfile.RESOURCE)); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = GregTechIndustrialApiaryProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw GregTechIndustrialApiaryCodec.gap(problem);
        operations(definition); if (meta != null) source(definition).live(definition, meta);
        // 此时新机升级可能尚待已预扣prehook安装；当前缓存max不构成来源能力门禁。
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta); operations(definition).apply(source(definition), definition, meta, values);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue state) throws IOException {
        return source(definition).configuration(definition, meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        for (String key : Arrays.asList("mSpeed", "mLockedSpeed", "mAutoQueen")) tag.removeTag(key);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); tag.setInteger("mSpeed", SemanticFields.integer(values, "speed", 0));
        tag.setBoolean("mLockedSpeed", SemanticFields.flag(values, "locked_speed")); tag.setBoolean("mAutoQueen", SemanticFields.flag(values, "auto_queen"));
    }
    @Override public void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {
        resources(definition).writeTag(SemanticFields.get(resources, GregTechIndustrialApiaryProfile.RESOURCE), tag);
    }
}
