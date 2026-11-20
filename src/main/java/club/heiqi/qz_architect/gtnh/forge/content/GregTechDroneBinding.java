package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 精确265中心和Downlink用户配置；等级只由资源入口处理，原生缓存不复制。 */
public final class GregTechDroneBinding implements GregTechMetaBindings.Binding {
    public static final String CENTRE = "gregtech.common.tileentities.machines.multi.drone.MTEDroneCentre";
    public static final String DOWNLINK = "gregtech.common.tileentities.machines.multi.drone.MTEHatchDroneDownLink";
    private static final String CENTRE_NAME = "multimachine_dronecentre";
    private static final GregTechConfiguration.Declaration CENTRE_CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(GregTechDroneProfiles.CENTRE_ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private static final String MAINTENANCE = "gregtech.api.metatileentity.implementations.MTEHatchMaintenance";
    private final boolean centre;
    private final GregTechMetaProfiles.Profile profile;
    private final GregTechMultiblockBinding standard = new GregTechMultiblockBinding(true);
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();
    public GregTechDroneBinding(boolean centre) { this.centre = centre; profile = centre ? GregTechDroneProfiles.CENTRE : GregTechDroneProfiles.DOWNLINK; }
    public static boolean isCentre(Object meta) { return meta != null && CENTRE.equals(meta.getClass().getName()); }
    public static boolean isDownlink(Object meta) { return meta != null && DOWNLINK.equals(meta.getClass().getName()); }
    @Override public GregTechCoverContent.SidePolicy coverSidePolicy(Object prototype) {
        return centre && isCentre(prototype) ? GregTechCoverContent.standardControllerSidePolicy(prototype) : null;
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return centre ? CENTRE_CONFIGURATION : null; }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) {
        return centre && definition != null && !definition.pipe && (definition.id == 9400 || definition.id == 15568)
            && CENTRE_NAME.equals(definition.nativeCanonical) && definition.profiles.binding(GregTechDroneProfiles.CENTRE_ID) == this
            && accesses.containsKey(definition.prototype().getClass());
    }
    @Override public boolean requiredFor(Object prototype) { return centre ? isCentre(prototype) : isDownlink(prototype); }
    @Override public boolean probe(Object prototype) {
        if (!(centre ? isCentre(prototype) : isDownlink(prototype))) return false;
        if (centre && !standard.probe(prototype)) return false;
        synchronized (this) {
            if (accesses.containsKey(prototype.getClass())) return true;
            try {
                Access access = new Access(prototype.getClass(), centre);
                Map<Class<?>, Access> next = new HashMap<>(accesses); next.put(prototype.getClass(), access); accesses = Collections.unmodifiableMap(next);
                return true;
            } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { GregTechAbi.expectedFailure(unavailable); return false; }
        }
    }
    private Access access(ForgeGregTechMachines.Definition definition) throws IOException {
        if (centre && (definition.pipe || definition.id != 9400 && definition.id != 15568
            || !CENTRE_NAME.equals(definition.nativeCanonical) || definition.profiles.binding(GregTechDroneProfiles.CENTRE_ID) != this))
            throw gap("GT中心配置不属于固定 9400/15568 机主");
        Access access = accesses.get(definition.prototype().getClass());
        if (access == null) throw gap("GT Drone原型没有固定配置ABI");
        return access;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        access(definition);
        if (!centre) {
            if (source.hasKey("mRotation") && !source.hasKey("mRotation", 1)) throw gap("GT Downlink来源rotation不是BYTE");
            int rotation = source.getByte("mRotation");
            if (rotation < 0 || rotation >= GregTechDroneProfiles.ROTATIONS.size()) throw gap("GT Downlink来源rotation越界");
            return SemanticValue.properties(SemanticValue.property("key", SemanticValue.text(source.getString("key"))),
                SemanticValue.property("rotation", SemanticValue.text(GregTechDroneProfiles.ROTATIONS.get(rotation))));
        }
        if (source.hasKey("Group") && !source.hasKey("Group", 10)) throw gap("GT中心来源Group不是compound");
        NBTTagCompound groups = source.getCompoundTag("Group");
        if (groups.hasKey("size") && !groups.hasKey("size", 3)) throw gap("GT中心来源组数不是INT");
        int size = groups.getInteger("size"); if (size == 0) size = 8;
        // 缺席根沿原生零值默认；存在时严格核类型。size=0仍为八组，1..64与正式profile一致。
        if (size < 1 || size > 64) throw gap("GT中心来源组数需要1..64");
        List<SemanticValue> names = new ArrayList<>(size);
        for (int i = 0; i < size; i++) { String name = groups.getString(String.valueOf(i)); names.add(SemanticValue.text(name.isEmpty() ? String.valueOf(i) : name)); }
        return SemanticValue.properties(SemanticValue.property("standard", standard.capture(definition, source, physical, slots)),
            SemanticValue.property("key", SemanticValue.text(source.getString("key"))), SemanticValue.property("render", SemanticValue.bool(source.getBoolean("useRender"))),
            SemanticValue.property("sort", SemanticValue.text(source.getString("sort").toLowerCase(java.util.Locale.ROOT))),
            SemanticValue.property("groups", SemanticValue.list(names)), SemanticValue.property("active_group", SemanticValue.intValue(source.getInteger("activeGroup"))),
            SemanticValue.property("auto_update", SemanticValue.bool(source.getBoolean("dynamicUpdate"))),
            SemanticValue.property("record_enabled", SemanticValue.bool(source.getCompoundTag("productionData").getBoolean("Active"))));
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) {
        return !centre || standard.localFluidSource(definition, root);
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        if (!centre) return SemanticValue.properties();
        if (!source.hasKey("drone", 3)) throw gap("GT中心缺少INT成品Drone来源");
        access(definition); // 来源等级映射只消费固定事实，不由当前注册变化改判旧输入。
        return resource(source.getInteger("drone"));
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (!centre) return SemanticValue.properties();
        Access abi = access(definition);
        if (meta == null || meta.getClass() != abi.type) throw gap("GT中心成品资源现场不属固定精确原型");
        return resource((Integer) call(abi.level, meta));
    }
    private static SemanticValue resource(int grade) throws IOException {
        if (grade < 0 || grade > GregTechDroneProfiles.ITEMS.size()) throw gap("GT中心Drone等级没有原成品映射");
        return SemanticValue.properties(SemanticValue.property(GregTechDroneProfiles.RESOURCE, GregTechDroneProfiles.item(grade)));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = profile.validate(values); if (!problem.isEmpty()) throw gap(problem);
        Access abi = access(definition);
        if (meta != null && meta.getClass() != abi.type) throw gap("GT Drone配置现场不属固定精确原型");
        if (centre) {
            standard.preflight(definition, SemanticFields.get(values, "standard"), meta);
            if (meta != null) abi.local.preflight(meta, values);
        } else if (meta != null) save(abi, meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        if (meta == null) throw gap("GT Drone配置缺少现场MTE");
        Access abi = access(definition);
        if (!centre) {
            call(abi.setKey, meta, SemanticFields.text(values, "key")); // 原setter清连接并重寻，不能仅写NBT key。
            call(abi.setRotation, meta, abi.extended(SemanticFields.text(values, "rotation"), meta));
        } else {
            int held = (Integer) call(abi.level, meta);
            SemanticValue standardValues = SemanticFields.get(values, "standard");
            if (!standardValues.equals(standard.observeConfiguration(definition, meta, standardValues)))
                standard.apply(definition, standardValues, meta);
            abi.local.apply(meta, values);
            if (!Integer.valueOf(held).equals(call(abi.level, meta))) throw gap("GT中心用户配置改变了所属成品资源");
        }
        SemanticValue observed = centre ? observeConfiguration(definition, meta, values)
            : capture(definition, save(abi, meta), new NBTTagCompound(), 0);
        if (!values.equals(observed)) throw gap("GT Drone用户配置完整读回不符");
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        if (!centre) return values;
        Access abi = access(definition);
        if (meta == null || meta.getClass() != abi.type) throw gap("GT Drone配置观察现场不属固定精确原型");
        return abi.local.observe(meta, standard.observeConfiguration(definition, meta, SemanticFields.get(values, "standard")));
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 完整恢复消费新载体的运行根；各正式字段仍由同一 profile 认领。
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        if (!centre) { tag.setString("key", SemanticFields.text(values, "key")); tag.setByte("mRotation", (byte) GregTechDroneProfiles.ROTATIONS.indexOf(SemanticFields.text(values, "rotation"))); return; }
        standard.write(definition, SemanticFields.get(values, "standard"), tag);
        if (tag.hasKey("productionData")) {
            String history = GregTechDroneProfiles.historyProblem(ForgeSemanticNbt.project(tag.getCompoundTag("productionData")));
            if (!history.isEmpty()) throw gap(history);
        }
        for (String key : new String[] {"connectionNames", "connectionGroups"})
            if (tag.hasKey(key) && (!(tag.getTag(key) instanceof NBTTagList) || ((NBTTagList) tag.getTag(key)).tagCount() != 0))
                throw gap("GT中心原生连接元数据不能随完整恢复重放：" + key);
        writeUser(values, tag);
        // 新机维修状态由正常构造与原生命周期生成；sameTE保留fresh运行根。
        if (!tag.hasKey("mEUt")) tag.setLong("mEUt", 0L);
        if (!tag.hasKey("connectionNames")) tag.setTag("connectionNames", new NBTTagList());
        if (!tag.hasKey("connectionGroups")) tag.setTag("connectionGroups", new NBTTagList());
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException {
        if (!centre) return;
        int grade = GregTechDroneProfiles.grade(SemanticFields.get(resources, GregTechDroneProfiles.RESOURCE));
        if (grade < 0) throw gap("GT中心缺少完整成品资源");
        access(definition).verifyItem(grade);
    }
    @Override public void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {
        if (!centre) return;
        int grade = GregTechDroneProfiles.grade(SemanticFields.get(resources, GregTechDroneProfiles.RESOURCE));
        if (grade < 0) throw gap("GT中心缺少完整成品Drone资源");
        access(definition).verifyItem(grade);
        if (grade != 0) throw gap("GT中心已消费Drone付费恢复/升级/降级尚未开放，保留资源");
        if (tag.getInteger("drone") != 0) throw gap("GT中心原有已消费Drone不能通过配置移除");
        tag.setInteger("drone", 0);
    }
    private static NBTTagCompound save(Access abi, Object meta) throws IOException { NBTTagCompound source = new NBTTagCompound(); call(abi.save, meta, source); return source; }
    private static void writeUser(SemanticValue values, NBTTagCompound tag) {
        tag.setString("key", SemanticFields.text(values, "key")); tag.setBoolean("useRender", SemanticFields.flag(values, "render"));
        tag.setString("sort", SemanticFields.text(values, "sort").toUpperCase(java.util.Locale.ROOT));
        NBTTagCompound groups = new NBTTagCompound(); List<SemanticValue> names = SemanticFields.get(values, "groups").list(); groups.setInteger("size", names.size());
        for (int i = 0; i < names.size(); i++) groups.setString(String.valueOf(i), names.get(i).text());
        tag.setTag("Group", groups); tag.setInteger("activeGroup", SemanticFields.integer(values, "active_group", -1));
        tag.setBoolean("dynamicUpdate", SemanticFields.flag(values, "auto_update"));
        NBTTagCompound production = tag.getCompoundTag("productionData"); production.setBoolean("Active", SemanticFields.flag(values, "record_enabled")); tag.setTag("productionData", production);
    }
    private static final class Access {
        final Class<?> type;
        final Method save, setKey, setRotation, getExtended, withRotation, level;
        final GregTechDroneLocalConfiguration local;
        final Map<String, Object> rotations;
        final Map<Integer, Item> items;
        Access(Class<?> type, boolean centre) throws ReflectiveOperationException, IOException {
            this.type = type;
            save = method(type, "saveNBTData", centre ? CENTRE : DOWNLINK, void.class, NBTTagCompound.class);
            setKey = type.getMethod("setKey", String.class); requireOwner(setKey, centre ? CENTRE : DOWNLINK);
            if (centre) {
                level = method(type, "getDroneLevel", CENTRE, int.class);
                local = new GregTechDroneLocalConfiguration(type);
                Map<Integer, Item> captured = new HashMap<>();
                Class<?> drone = Class.forName("gregtech.common.items.ItemTierDrone", false, type.getClassLoader());
                Method grade = drone.getMethod("getLevel");
                for (int i = 0; i < GregTechDroneProfiles.ITEMS.size(); i++) {
                    Object item = Item.itemRegistry.getObject(GregTechDroneProfiles.ITEMS.get(i));
                    if (item == null || item.getClass() != drone || !Integer.valueOf(i + 1).equals(call(grade, item))) throw gap("GT原TierDrone命名物品注册不符");
                    MaterialContainer.Key material = ForgeStoredItems.key(new ItemStack((Item) item, 1, 0));
                    if (material == null || !GregTechDroneProfiles.ITEMS.get(i).equals(material.identity) || material.damage != 0 || material.tag() != null)
                        throw gap("GT原TierDrone成品完整材料key与干净单件语义不符");
                    captured.put(i + 1, (Item) item);
                }
                items = Collections.unmodifiableMap(captured); setRotation = null; getExtended = null; withRotation = null; rotations = Collections.emptyMap();
            } else {
                level = null; local = null;
                items = Collections.emptyMap();
                Class<?> extended = Class.forName("com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing", false, type.getClassLoader());
                Class<?> rotation = Class.forName("com.gtnewhorizon.structurelib.alignment.enumerable.Rotation", false, type.getClassLoader());
                getExtended = type.getMethod("getExtendedFacing"); requireOwner(getExtended, MAINTENANCE);
                setRotation = type.getMethod("setExtendedFacing", extended); requireOwner(setRotation, MAINTENANCE);
                withRotation = extended.getMethod("with", rotation);
                Map<String, Object> values = new HashMap<>();
                Method index = rotation.getMethod("getIndex");
                for (Object value : rotation.getEnumConstants()) { int i = ((Number) call(index, value)).intValue(); if (i < 0 || i > 3) throw gap("GT Downlink旋转枚举变化"); values.put(GregTechDroneProfiles.ROTATIONS.get(i), value); }
                if (values.size() != 4) throw gap("GT Downlink旋转域不完整"); rotations = Collections.unmodifiableMap(values);
            }
        }
        Object extended(String rotation, Object meta) throws IOException { return call(withRotation, call(getExtended, meta), rotations.get(rotation)); }
        void verifyItem(int grade) throws IOException {
            if (grade != 0 && Item.itemRegistry.getObject(GregTechDroneProfiles.ITEMS.get(grade - 1)) != items.get(grade)) throw gap("GT Drone成品注册代次已变化");
        }
    }
    private static void requireOwner(Method method, String owner) throws IOException { if (!method.getDeclaringClass().getName().equals(owner)) throw gap("GT Drone公开方法声明变化：" + method.getName()); }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
