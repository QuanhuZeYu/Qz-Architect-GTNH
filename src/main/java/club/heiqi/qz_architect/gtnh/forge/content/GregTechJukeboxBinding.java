package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** exact 五款注册各持有 final 事实；四项配置免工具，唱片仍归 Host 真实库存。 */
public final class GregTechJukeboxBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.common.tileentities.machines.basic.MTEBetterJukebox";
    private final Object prototype;
    private final GregTechJukeboxCodec.SourceFacts source;
    private final GregTechJukeboxCodec.Facts facts;
    private final String sourceProblem, operationProblem;
    public GregTechJukeboxBinding() { this(null, null, null, "唱片机尚未绑定固定来源事实", "唱片机尚未绑定固定操作事实"); }
    private GregTechJukeboxBinding(Object prototype, GregTechJukeboxCodec.SourceFacts source, GregTechJukeboxCodec.Facts facts,
        String sourceProblem, String operationProblem) {
        this.prototype = prototype; this.source = source; this.facts = facts; this.sourceProblem = sourceProblem; this.operationProblem = operationProblem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        GregTechJukeboxCodec.SourceFacts source = null; GregTechJukeboxCodec.Facts facts = null;
        String sourceProblem = "", operationProblem = "";
        try { source = new GregTechJukeboxCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) {
            sourceProblem = "唱片机固定来源读取 ABI 不可用：" + unavailable.getClass().getSimpleName() + ":" + unavailable.getMessage();
        }
        try { facts = new GregTechJukeboxCodec.Facts(prototype.getClass()); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) {
            operationProblem = "唱片机固定正常操作 ABI 不可用：" + unavailable.getClass().getSimpleName() + ":" + unavailable.getMessage();
        }
        return new GregTechJukeboxBinding(prototype, source, facts, sourceProblem, operationProblem);
    }
    private GregTechJukeboxCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechJukeboxCodec.sourceTier(definition, prototype, this);
        if (source == null) throw GregTechJukeboxCodec.gap(sourceProblem);
        source.definition(definition); return source;
    }
    private GregTechJukeboxCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition);
        if (facts == null) throw GregTechJukeboxCodec.gap(operationProblem);
        return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechJukeboxProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechJukeboxCodec.BASIC.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            int tier = GregTechJukeboxCodec.sourceTier(definition, prototype, this);
            String invalid = GregTechJukeboxProfile.validate(GregTechMetaProfiles.values(state, GregTechJukeboxProfile.ID), tier);
            if (!invalid.isEmpty()) return invalid;
            require(definition); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        int tier = GregTechJukeboxCodec.sourceTier(definition, prototype, this);
        if (slots != 28) throw GregTechJukeboxCodec.gap("唱片机来源须保持正常 backing 28 槽");
        // 来源四根的 known 解码不访问任何操作 Facts；原 Inventory 和完整 raw 留给 Host。
        return GregTechJukeboxCodec.capture(source, tier);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        int tier = GregTechJukeboxCodec.sourceTier(definition, prototype, this);
        String invalid = GregTechJukeboxProfile.validate(value, tier);
        if (!invalid.isEmpty()) throw GregTechJukeboxCodec.gap(invalid);
        require(definition);
        if (meta == null) source.shape(prototype); else source.live(definition, meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); require(definition).apply(source, definition, meta, value);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 保留当前载体的配置，确保 apply 仍经正常 setter 触发差异通知。
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        // 新载体先保持原生初始态；宿主 afterConfiguration 对 load 后的新 MTE 调用 apply。
        preflight(definition, value, null);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
    }
    /** 首次 tick 前 saveNBTData 省略配置，现场观察必须使用同一固定来源 getter；原始 NBT 保持原样。 */
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        return source(definition).configuration(definition, meta);
    }
}
