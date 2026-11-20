package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlackHoleUtilityProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 模式沿原GUI公开setter；同机保MTE和控制器引用，新机只编码mode。 */
public final class GregTechBlackHoleUtilityBinding extends GregTechSensorBindingBase.Probed<GregTechBlackHoleUtilityBinding.Facts> {
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.compressor.MTEBlackHoleUtility";
    public static final int META_ID = GregTechBlackHoleUtilityProfile.NATIVE_ID;
    private static final String LABEL = "黑洞工具舱";
    private static final Sensor SENSOR = new Sensor(TYPE, META_ID, GregTechBlackHoleUtilityProfile.MACHINE,
        GregTechBlackHoleUtilityProfile.TIER, GregTechBlackHoleUtilityProfile.ID, GregTechBlackHoleUtilityProfile.INSTANCE, LABEL);
    public GregTechBlackHoleUtilityBinding() { super(SENSOR, "mode"); }
    public static boolean supported(Object prototype) { return SENSOR.supported(prototype); }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        return binding instanceof GregTechBlackHoleUtilityBinding && ((GregTechBlackHoleUtilityBinding) binding).available(definition);
    }
    public static boolean appearanceMatches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.profiles.binding(SENSOR.profileId) instanceof GregTechBlackHoleUtilityBinding;
    }
    public static Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        if (!(binding instanceof GregTechBlackHoleUtilityBinding)) throw gap(LABEL + "外观缺少本次固定Binding");
        return ((GregTechBlackHoleUtilityBinding) binding).source(definition);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String problem = SENSOR.required(definition, state);
        if (!problem.isEmpty() || definition == null || !supported(definition.prototype())) return problem;
        return definition.baseType == GregTechBlackHoleUtilityProfile.METADATA && definition.circuitSlot == -1
            ? "" : LABEL + "须为原生metadata3及无电路零槽布局";
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) {
        return available(definition) && definition.baseType == GregTechBlackHoleUtilityProfile.METADATA
            && definition.circuitSlot == -1;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override protected Facts bindPrototype(Source source) throws ReflectiveOperationException, IOException { return new Facts(source); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        Facts fixed = facts(definition); fixed.shape(meta == null ? definition.prototype() : meta, true); return 0;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition,
        SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final Facts fixed = facts(definition);
        return fixed.layout.access(() -> {
            facts(definition).shape(meta, true);
            if (call(fixed.base, meta) != tile) throw gap(LABEL + "零槽视图不是目标载体");
        }, LABEL);
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Facts fixed = facts(definition);
        if (tile == null || tile.getClass() != fixed.baseType) throw gap(LABEL + "移除载体不符");
        Object meta = call(fixed.baseMeta, tile); fixed.shape(meta, false);
        if (call(fixed.base, meta) != tile) throw gap(LABEL + "移除载体引用变化");
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile,
        EntityPlayer actor) throws IOException {
        Facts fixed = facts(definition);
        if (tile == null || tile.getClass() != fixed.baseType || tile.getWorldObj() != null || tile.isInvalid())
            throw gap(LABEL + "默认初始化仅允许独立新载体");
        Object meta = call(fixed.baseMeta, tile); fixed.shape(meta, true);
        call(fixed.defaults, meta, new NBTTagCompound());
        if (!Boolean.TRUE.equals(call(fixed.active, tile))) throw new IOException(LABEL + "正常新机激活回读不符");
        fixed.shape(meta, true);
    }
    @Override protected SemanticValue decode(Facts facts, NBTTagCompound source) throws IOException {
        return GregTechBlackHoleUtilityProfile.value(semanticMode(source.getInteger("mode")));
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta,
        EntityPlayer actor) throws IOException {
        if (meta != null) facts(definition).checkedSaved(meta);
    }
    @Override protected void configure(Facts facts, SemanticValue value, Object meta) throws IOException {
        boolean target = staticMode(value);
        if (!Boolean.valueOf(target).equals(call(facts.getMode, meta))) call(facts.setMode, meta, target);
    }
    @Override protected boolean configurationMatches(Facts facts, SemanticValue value, Object meta) throws IOException {
        return facts.checkedSaved(meta).getInteger("mode") == nativeMode(value);
    }
    // fresh只覆盖mode，运行输出与父背景不由目标配置回放。
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        throw gap(LABEL + "原位模式配置须对同一MTE调用公开setter");
    }
    @Override protected void encode(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) {
        tag.setInteger("mode", nativeMode(value));
    }
    private static boolean staticMode(SemanticValue value) { return GregTechBlackHoleUtilityProfile.STATIC.equals(SemanticFields.text(value, "mode")); }
    private static int nativeMode(SemanticValue value) { return staticMode(value) ? 1 : 2; }
    private static String semanticMode(int mode) throws IOException {
        if (mode == 1) return GregTechBlackHoleUtilityProfile.STATIC;
        if (mode == 2) return GregTechBlackHoleUtilityProfile.PULSE;
        throw gap(LABEL + "原模式须为已核编码1/2");
    }
    static final class Facts extends GregTechSensorBindingBase.Facts {
        final GregTechMetaFacts.ZeroSlotTiered layout;
        final GregTechMetaFacts.Carrier linked;
        final ZeroResources resources;
        final Method getMode, setMode, save, defaults, active;
        Facts(Source source) throws ReflectiveOperationException, IOException {
            super(source);
            layout = new GregTechMetaFacts.ZeroSlotTiered(prototype); linked = GregTechMetaFacts.carrier(type);
            if (layout.level != GregTechBlackHoleUtilityProfile.TIER || layout.metadata != GregTechBlackHoleUtilityProfile.METADATA)
                throw gap(LABEL + "原生等级或载体metadata变化");
            getMode = method(type, "getMode", TYPE, boolean.class);
            setMode = method(type, "setMode", TYPE, void.class, boolean.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            defaults = method(type, "initDefaultModes", TYPE, void.class, NBTTagCompound.class);
            active = method(baseType, "isActive", baseType.getName(), boolean.class);
            // 265真实owner：Common容量0，Meta能源/蒸汽0，Hatch四个容器/流体门禁false。
            resources = new ZeroResources(SENSOR, type);
            Method create = method(type, "newMetaEntity", TYPE, nativeClass(GregTechMetaFacts.MTE), nativeClass(GregTechMetaFacts.TILE));
            Object fresh = call(create, prototype, (Object) null);
            if (fresh == null || fresh.getClass() != type || call(base, fresh) != null) throw gap(LABEL + "正常新MTE构造不是独立实例");
            layout.shape(fresh, GregTechBlackHoleUtilityProfile.TIER, LABEL);
            NBTTagCompound initial = checkedSaved(fresh);
            if (initial.getInteger("mode") != 1 || initial.getBoolean("isOn"))
                throw gap(LABEL + "正常新机默认须为静态模式及关闭输出");
            shape(prototype, true);
        }
        NBTTagCompound checkedSaved(Object meta) throws IOException {
            NBTTagCompound tag = new NBTTagCompound(); call(save, meta, tag);
            if (!tag.hasKey("mode", 3) || !tag.hasKey("isOn", 1)) throw gap(LABEL + "公开save须返回INT模式及BYTE输出观察");
            int mode = tag.getInteger("mode");
            semanticMode(mode);
            if (!Boolean.valueOf(mode == 1).equals(call(getMode, meta))) throw gap(LABEL + "公开getter与存档模式不一致");
            return tag;
        }
        @Override void resources(Object meta) throws IOException {
            layout.shape(meta, GregTechBlackHoleUtilityProfile.TIER, LABEL); resources.verify(meta);
        }
        @Override void carrier(Object meta, Object carrier, boolean detached) throws IOException {
            if (linked.live(meta, META_ID, layout.metadata, detached, LABEL) != carrier) throw gap(LABEL + "原MTE与载体引用变化");
        }
        @Override void source(NBTTagCompound tag, int slots) throws IOException {
            super.source(tag, slots);
            if (!tag.hasKey("mode", 3)) throw gap(LABEL + "来源模式须为INT");
            semanticMode(tag.getInteger("mode"));
            GregTechMetaFacts.emptyInventory(tag, LABEL + "来源库存须为LIST", LABEL + "来源须为空库存");
            GregTechMetaFacts.zeroSteamNoFluid(tag, LABEL);
            if (tag.hasKey("mStoredEnergy") && (!tag.hasKey("mStoredEnergy", 4) || tag.getLong("mStoredEnergy") != 0))
                throw gap(LABEL + "来源含未承担的EU");
        }
        @Override ApplyGuard beforeApply(Object meta) throws IOException {
            ApplyGuard common = super.beforeApply(meta);
            // 压缩机的 utilityHatches 直接持有工具舱 MTE，原位配置通过保留该实例维持关联。
            TileEntity carrier = linked.live(meta, META_ID, layout.metadata, false, LABEL);
            World world = carrier.getWorldObj();
            int x = carrier.xCoord, y = carrier.yCoord, z = carrier.zCoord;
            Object retainedActive = call(active, carrier);
            NBTTagCompound retained = checkedSaved(meta); retained.removeTag("mode");
            return () -> {
                common.verify();
                if (call(base, meta) != carrier || call(baseMeta, carrier) != meta || carrier.getWorldObj() != world
                    || carrier.xCoord != x || carrier.yCoord != y || carrier.zCoord != z)
                    throw new IOException(LABEL + "模式配置更改了原MTE、载体或现场位置");
                if (!retainedActive.equals(call(active, carrier))) throw new IOException(LABEL + "模式配置改变了原载体激活状态");
                NBTTagCompound after = checkedSaved(meta); after.removeTag("mode");
                if (!retained.equals(after)) throw new IOException(LABEL + "模式配置改变了运行输出或父背景持久资料");
            };
        }
    }
}
