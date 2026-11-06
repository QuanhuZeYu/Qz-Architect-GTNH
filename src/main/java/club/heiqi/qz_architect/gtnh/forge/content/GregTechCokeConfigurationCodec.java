package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.common.util.FakePlayer;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 标准236的两个配置角色只消费共同纯语义；来源事实不依赖正常写入ABI。 */
final class GregTechCokeConfigurationCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTECokeOven", CANONICAL = "multimachine.cokeoven";
    static final String ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",
        MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase", META = "gregtech.api.metatileentity.MetaTileEntity",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        ALIGNMENT = "com.gtnewhorizon.structurelib.alignment.IAlignment", EXTENDED = "com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing";
    static final String[] CONFIG = {"inputSeparation", "batchMode", "mLockedToSingleRecipe", "voidingMode", "voidExcess", "alwaysMaxParallel", "powerPanelMaxParallel", "makePowerfailEvents"};
    private static final GregTechAlignmentProfile ALIGN = new GregTechAlignmentProfile();
    private static final GregTechMultiblockProfile MODES = new GregTechMultiblockProfile();
    private GregTechCokeConfigurationCodec() {}
    static boolean supported(Object prototype) { return prototype != null && prototype.getClass().getName().equals(TYPE); }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
    private static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechCokeConfigurationCodec.class.getClassLoader()); }
    private static Method method(Class<?> type, String owner, String name, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(name, parameters);
        if (value.getDeclaringClass() != nativeClass(owner) || value.getReturnType() != result || !Modifier.isPublic(value.getModifiers()) || Modifier.isStatic(value.getModifiers())) throw gap("Coke配置公开ABI声明变化：" + name);
        return value;
    }
    static Object call(Method method, Object receiver, Object... arguments) throws IOException {
        try { return method.invoke(receiver, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("Coke配置原API失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static SemanticValue modes(boolean locked) {
        return SemanticValue.properties(SemanticValue.property("input_separation", SemanticValue.bool(false)), SemanticValue.property("batch", SemanticValue.bool(false)),
            SemanticValue.property("recipe_lock", SemanticValue.text(locked ? "next_recipe" : "disabled")), SemanticValue.property("voiding", SemanticValue.text("all")),
            SemanticValue.property("parallel", SemanticValue.properties(SemanticValue.property("use_maximum", SemanticValue.bool(true)), SemanticValue.property("limit", SemanticValue.intValue(1)))),
            SemanticValue.property("powerfail_events", SemanticValue.bool(true)));
    }
    static void validateModes(SemanticValue values) throws IOException {
        String invalid = MODES.validate(values); if (!invalid.isEmpty()) throw gap(invalid);
        if (!values.equals(modes("next_recipe".equals(SemanticFields.text(values, "recipe_lock"))))) throw gap("Coke只有正常螺丝刀可切换配方锁，其余共享模式须为原构造默认");
    }
    static final class SourceFacts {
        final Object prototype, registry;
        final Field table;
        final Class<?> type, carrier;
        final int metadata;
        final Method name, base, meta, id, baseMetadata, stack, front;
        final AlignmentFacts alignment;
        final ModeFacts modes;
        SourceFacts(Object prototype, boolean alignmentRole) throws ReflectiveOperationException, IOException {
            if (!supported(prototype)) throw gap("Coke配置不是标准236原型");
            this.prototype = prototype; type = prototype.getClass(); carrier = nativeClass(BASE);
            if (type != nativeClass(TYPE)) throw gap("Coke配置ClassLoader变化");
            String[] chain = {ENHANCED, "gregtech.api.metatileentity.implementations.MTETooltipMultiBlockBase", MULTI, META, COMMON};
            Class<?> parent = type; for (String expected : chain) { parent = parent.getSuperclass(); if (parent != nativeClass(expected)) throw gap("Coke配置父链变化"); }
            Class<?> imeta = nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity"), igt = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity");
            table = nativeClass("gregtech.api.GregTechAPI").getField("METATILEENTITIES"); int flags = table.getModifiers();
            if (table.getDeclaringClass() != nativeClass("gregtech.api.GregTechAPI") || table.getType() != Array.newInstance(imeta, 0).getClass() || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("Coke配置注册表声明变化");
            registry = table.get(null);
            name = method(type, COMMON, "getMetaName", String.class); base = method(type, META, "getBaseMetaTileEntity", igt);
            baseMetadata = method(type, TYPE, "getTileEntityBaseType", byte.class); metadata = ((Number) call(baseMetadata, prototype)).intValue();
            if (metadata < 0 || metadata > 15) throw gap("Coke配置普通方块载体metadata越界");
            meta = method(carrier, BASE, "getMetaTileEntity", imeta); id = method(carrier, BASE, "getMetaTileID", int.class);
            front = method(carrier, BASE, "getFrontFacing", ForgeDirection.class); stack = method(type, META, "getStackForm", ItemStack.class, long.class);
            published(); alignment = alignmentRole ? new AlignmentFacts(this) : null; modes = alignmentRole ? null : new ModeFacts(this);
        }
        void layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !CANONICAL.equals(call(name, value)) || ((Number) call(baseMetadata, value)).intValue() != metadata) throw gap("Coke配置本体身份或普通载体变化");
        }
        void published() throws IOException {
            try { if (table.get(null) != registry || registry == null || Array.getLength(registry) <= 236 || Array.get(registry, 236) != prototype) throw gap("Coke配置固定注册代际变化"); }
            catch (IllegalAccessException failure) { throw new IOException("Coke配置注册表不可读", failure); }
            layout(prototype);
            ItemStack product = (ItemStack) call(stack, prototype, 1L);
            if (product == null || product.stackSize != 1 || product.getItem() == null || !product.getItem().getClass().getName().equals("gregtech.common.blocks.ItemMachines")
                || product.getItem() != Item.itemRegistry.getObject("gregtech:gt.blockmachines") || product.getItemDamage() != 236 || product.hasTagCompound()) throw gap("Coke配置正常成品变化");
        }
        void definition(ForgeGregTechMachines.Definition definition, Object binding, String profile) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != 236 || !CANONICAL.equals(definition.nativeCanonical) || definition.baseType != metadata
                || definition.pipe || definition.circuitSlot != -1 || definition.profiles.binding(profile) != binding) throw gap("Coke配置不属于本用途固定236角色");
        }
        TileEntity live(Object value) throws IOException {
            published(); layout(value); Object current = call(base, value);
            if (current == null || current.getClass() != carrier || !(current instanceof TileEntity)) throw gap("Coke配置缺少正常BaseMetaTileEntity载体");
            TileEntity tile = (TileEntity) current;
            if (call(meta, tile) != value || ((Number) call(id, tile)).intValue() != 236 || tile.getWorldObj() == null || tile.getWorldObj().isRemote || tile.isInvalid()
                || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || tile.getBlockMetadata() != metadata) throw gap("Coke配置实时世界、本体或注册ID变化");
            return tile;
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException { published(); return alignment != null ? alignment.capture(raw) : modes.capture(raw); }
        SemanticValue current(Object value) throws IOException { live(value); return alignment != null ? alignment.current(value) : modes.current(value); }
        void target(SemanticValue values, Object value) throws IOException {
            published(); if (value != null) live(value);
            if (alignment != null) alignment.target(values, value); else { validateModes(values); modes.features(value == null ? prototype : value); if (value != null) modes.current(value); }
        }
    }
    static final class NativePose {
        final Object value; final SemanticValue pose; final ForgeDirection forward; final int rotation, flip;
        NativePose(Object value, SemanticValue pose, ForgeDirection forward, int rotation, int flip) { this.value = value; this.pose = pose; this.forward = forward; this.rotation = rotation; this.flip = flip; }
    }
    static final class AlignmentFacts {
        final SourceFacts source;
        final Class<?> extended;
        final Method get, provider, allowed;
        final Map<Object, NativePose> natives;
        final Map<SemanticValue, NativePose> canonical;
        final NativePose initial;
        AlignmentFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; extended = nativeClass(EXTENDED); Class<?> alignment = nativeClass(ALIGNMENT), limits = nativeClass("com.gtnewhorizon.structurelib.alignment.IAlignmentLimits");
            get = method(source.type, ENHANCED, "getExtendedFacing", extended); provider = method(source.type, ALIGNMENT, "getAlignment", alignment);
            allowed = method(source.type, ALIGNMENT, "isNewExtendedFacingValid", boolean.class, extended);
            method(source.type, TYPE, "getAlignmentLimits", limits);
            Method initialLimits = nativeClass(ENHANCED).getDeclaredMethod("getInitialAlignmentLimits");
            if (initialLimits.getReturnType() != limits || !Modifier.isProtected(initialLimits.getModifiers()) || Modifier.isStatic(initialLimits.getModifiers())) throw gap("Coke初始alignment limits声明变化");
            Method forward = method(extended, EXTENDED, "getRelativeForwardInWorld", ForgeDirection.class), up = method(extended, EXTENDED, "getRelativeUpInWorld", ForgeDirection.class);
            Class<?> rotations = nativeClass("com.gtnewhorizon.structurelib.alignment.enumerable.Rotation"), flips = nativeClass("com.gtnewhorizon.structurelib.alignment.enumerable.Flip");
            Method rotation = method(extended, EXTENDED, "getRotation", rotations), flip = method(extended, EXTENDED, "getFlip", flips);
            Method ri = method(rotations, rotations.getName(), "getIndex", int.class), fi = method(flips, flips.getName(), "getIndex", int.class);
            Object[] all = extended.getEnumConstants(); if (all == null || all.length != 96 || call(provider, source.prototype) != source.prototype) throw gap("Coke原生姿态枚举或provider变化");
            Map<Object, NativePose> nativeMap = new LinkedHashMap<>(); Map<SemanticValue, NativePose> canonicalMap = new HashMap<>(); Set<SemanticValue> physical = new HashSet<>();
            for (Object value : all) {
                int r = ((Number) call(ri, call(rotation, value))).intValue(), f = ((Number) call(fi, call(flip, value))).intValue(); ForgeDirection direction = (ForgeDirection) call(forward, value);
                if (direction == null || direction.ordinal() > 5 || r < 0 || r > 3 || f < 0 || f > 3) throw gap("Coke原生姿态编码越界");
                boolean valid = Boolean.TRUE.equals(call(allowed, source.prototype, value)), expected = direction.offsetY == 0 && ((f & 2) != 0 ? r == 2 : r == 0);
                if (valid != expected) throw gap("Coke UPRIGHT合法域变化");
                SemanticValue pose = GregTechAlignmentProfile.rotationPose(GregTechMetaState.SIDES.get(direction.ordinal()), r, f);
                ForgeDirection upward = (ForgeDirection) call(up, value);
                if (upward == null || upward.ordinal() > 5 || !GregTechMetaState.SIDES.get(upward.ordinal()).equals(SemanticFields.text(pose, "up"))) throw gap("Coke姿态实际轴与共同纯语义不符");
                if (!valid) continue;
                NativePose nativePose = new NativePose(value, pose, direction, r, f); nativeMap.put(value, nativePose); physical.add(pose);
                // 同一物理姿态接受16种合法来源；目标固定优先无vertical的r0/f0或f1，不改写来源来过门禁。
                if (r == 0 && (f == 0 || f == 1) && canonicalMap.put(pose, nativePose) != null) throw gap("Coke规范原生别名重复");
            }
            if (nativeMap.size() != 16 || physical.size() != 8 || canonicalMap.size() != 8 || !canonicalMap.keySet().equals(physical)) throw gap("Coke合法姿态或别名闭包变化");
            Field defaults = extended.getField("DEFAULT"); int flags = defaults.getModifiers();
            if (defaults.getDeclaringClass() != extended || defaults.getType() != extended || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("Coke原构造姿态DEFAULT声明变化");
            initial = nativeMap.get(defaults.get(null)); if (initial == null || initial.rotation != 0 || initial.flip != 0) throw gap("Coke原构造缺省姿态不在正常无翻转域");
            natives = Collections.unmodifiableMap(nativeMap); canonical = Collections.unmodifiableMap(canonicalMap);
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey("mFacing", 2) || !raw.hasKey("eRotation", 1) || !raw.hasKey("eFlip", 1)) throw gap("Coke来源缺少真实完整SHORT/BYTE姿态");
            for (NativePose pose : natives.values()) if (pose.forward.ordinal() == raw.getShort("mFacing") && pose.rotation == raw.getByte("eRotation") && pose.flip == raw.getByte("eFlip")) return pose.pose;
            throw gap("Coke来源姿态不在16个合法UPRIGHT原生表示内");
        }
        SemanticValue current(Object value) throws IOException {
            if (call(provider, value) != value) throw gap("Coke现场alignment provider变化"); NativePose pose = natives.get(call(get, value));
            if (pose == null || call(source.front, call(source.base, value)) != pose.forward || !Boolean.TRUE.equals(call(allowed, value, pose.value))) throw gap("Coke现场正面或合法完整姿态不符");
            return pose.pose;
        }
        NativePose target(SemanticValue values, Object value) throws IOException {
            String invalid = ALIGN.validate(values); if (!invalid.isEmpty()) throw gap(invalid); NativePose desired = canonical.get(values);
            if (desired == null) throw gap("Coke目标物理姿态不在UPRIGHT合法域"); Object actual = value == null ? source.prototype : value;
            if (call(provider, actual) != actual || !Boolean.TRUE.equals(call(allowed, actual, desired.value))) throw gap("Coke当前limits不接受目标完整姿态"); return desired;
        }
    }
    static final class ModeFacts {
        final Map<String, Method> reads;
        final Field modeName;
        ModeFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            Map<String, Method> entries = new HashMap<>(); Class<?> voiding = nativeClass("gregtech.api.enums.VoidingMode");
            for (String name : new String[] {"isInputSeparationEnabled", "isBatchModeEnabled", "isRecipeLockingEnabled", "isAlwaysMaxParallel", "makesPowerfailEvents", "supportsInputSeparation", "supportsBatchMode", "supportsVoidProtection", "supportsSingleRecipeLocking", "supportsMachineModeSwitch", "supportsPowerPanel"}) entries.put(name, method(source.type, MULTI, name, boolean.class));
            for (String name : new String[] {"getPowerPanelMaxParallel", "getMaxParallelRecipes"}) entries.put(name, method(source.type, MULTI, name, int.class));
            entries.put("getVoidingMode", method(source.type, MULTI, "getVoidingMode", voiding)); modeName = voiding.getField("name"); int flags = modeName.getModifiers();
            if (modeName.getDeclaringClass() != voiding || modeName.getType() != String.class || !Modifier.isPublic(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags)) throw gap("Coke命名voiding模式声明变化");
            reads = Collections.unmodifiableMap(entries); features(source.prototype); current(source.prototype);
        }
        Object read(String name, Object value) throws IOException { return call(reads.get(name), value); }
        void features(Object value) throws IOException {
            for (String name : new String[] {"supportsInputSeparation", "supportsBatchMode", "supportsVoidProtection", "supportsMachineModeSwitch"}) if (!Boolean.FALSE.equals(read(name, value))) throw gap("Coke固定不支持能力变化：" + name);
            for (String name : new String[] {"supportsSingleRecipeLocking", "supportsPowerPanel"}) if (!Boolean.TRUE.equals(read(name, value))) throw gap("Coke固定支持能力变化：" + name);
            if (((Number) read("getMaxParallelRecipes", value)).intValue() != 1) throw gap("Coke固定并行能力变化");
        }
        SemanticValue current(Object value) throws IOException {
            features(value); String voiding;
            try { voiding = (String) modeName.get(read("getVoidingMode", value)); } catch (IllegalAccessException | RuntimeException failure) { throw new IOException("Coke voiding模式不可读", failure); }
            if (!Boolean.FALSE.equals(read("isInputSeparationEnabled", value)) || !Boolean.FALSE.equals(read("isBatchModeEnabled", value)) || !"all".equals(voiding)
                || !Boolean.TRUE.equals(read("isAlwaysMaxParallel", value)) || ((Number) read("getPowerPanelMaxParallel", value)).intValue() != 1 || !Boolean.TRUE.equals(read("makesPowerfailEvents", value))) throw gap("Coke现场共享模式超出正常构造与玩家可达域");
            return modes(Boolean.TRUE.equals(read("isRecipeLockingEnabled", value)));
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException {
            // 只投影八个真实cfg/历史别名根；配方记忆、待产物和诊断payload不进入解析。
            NBTTagCompound config = new NBTTagCompound(); for (String key : CONFIG) if (raw.hasKey(key)) config.setTag(key, raw.getTag(key).copy());
            String invalid = MODES.sourceProblem(ForgeSemanticNbt.project(config)); if (!invalid.isEmpty()) throw gap(invalid);
            for (String key : new String[] {"inputSeparation", "batchMode", "mLockedToSingleRecipe", "alwaysMaxParallel", "makePowerfailEvents"}) if (!raw.hasKey(key, 1)) throw gap("Coke来源缺少明确配置开关：" + key);
            if (!raw.hasKey("voidingMode", 8) && !raw.hasKey("voidExcess", 1)) throw gap("Coke来源缺少明确voiding模式");
            String voiding = raw.hasKey("voidingMode", 8) ? raw.getString("voidingMode") : raw.getBoolean("voidExcess") ? "all" : "none";
            if (raw.getBoolean("inputSeparation") || raw.getBoolean("batchMode") || !"all".equals(voiding) || !raw.getBoolean("alwaysMaxParallel")
                || !raw.hasKey("powerPanelMaxParallel", 3) || raw.getInteger("powerPanelMaxParallel") != 1 || !raw.getBoolean("makePowerfailEvents")) throw gap("Coke来源共享配置超出正常默认域");
            return modes(raw.getBoolean("mLockedToSingleRecipe"));
        }
    }
    static void actor(EntityPlayer actor, TileEntity tile) throws IOException {
        // UUID已由施工请求解析；这里重核仍是该世界当前真实在线实例，不缓存玩家或世界。
        if (!(actor instanceof EntityPlayerMP) || actor instanceof FakePlayer || actor.isDead || actor.getUniqueID() == null || actor.worldObj == null || actor.worldObj.isRemote
            || tile != null && actor.worldObj != tile.getWorldObj()) throw gap("Coke正常工具配置缺少同世界真实在线操作者");
        Object found = null; for (Object candidate : actor.worldObj.playerEntities) if (candidate instanceof EntityPlayer && actor.getUniqueID().equals(((EntityPlayer) candidate).getUniqueID())) { if (found != null) throw gap("Coke操作者UUID实例不唯一"); found = candidate; }
        if (found != actor) throw gap("Coke请求操作者已离线或替换");
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setFront, checkedSet, setRecipe;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            if (source.alignment != null) {
                setFront = method(source.carrier, BASE, "setFrontFacing", void.class, ForgeDirection.class);
                checkedSet = method(source.type, ALIGNMENT, "checkedSetExtendedFacing", boolean.class, source.alignment.extended);
                method(source.type, ENHANCED, "setExtendedFacing", void.class, source.alignment.extended); method(source.type, ENHANCED, "onFacingChange", void.class);
                method(source.type, MULTI, "onMachineBlockUpdate", void.class); method(source.type, META, "shouldTriggerBlockUpdate", boolean.class); setRecipe = null;
            } else {
                setRecipe = method(source.type, MULTI, "setRecipeLocking", void.class, boolean.class);
                method(source.type, MULTI, "onScrewdriverRightClick", void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
                setFront = checkedSet = null;
            }
        }
        void apply(Object value, SemanticValue target, EntityPlayer player) throws IOException {
            TileEntity tile = source.live(value); actor(player, tile); source.target(target, value);
            if (source.alignment != null) {
                NativePose desired = source.alignment.target(target, value);
                if (!target.equals(source.alignment.current(value))) {
                    call(setFront, tile, desired.forward); actor(player, source.live(value));
                    // onFacingChange先修正方向，最后仍由当前limits裁决完整姿态；回读按物理等价，不强求raw别名。
                    source.alignment.target(target, value);
                    if (!Boolean.TRUE.equals(call(checkedSet, value, desired.value))) throw gap("Coke正常checked姿态配置未受理");
                }
            } else if (!target.equals(source.modes.current(value))) {
                actor(player, source.live(value)); call(setRecipe, value, "next_recipe".equals(SemanticFields.text(target, "recipe_lock")));
            }
            actor(player, source.live(value)); if (!target.equals(source.current(value))) throw gap("Coke正常配置完整物理/玩家模式读回不符"); tile.markDirty();
        }
        void writeNew(NBTTagCompound tag) {
            if (source.alignment != null) {
                // 与原Enhanced构造同取不可变ExtendedFacing.DEFAULT，不复制原型当前姿态或把目标配置回灌NBT。
                NativePose initial = source.alignment.initial; tag.setShort("mFacing", (short) initial.forward.ordinal()); tag.setByte("eRotation", (byte) initial.rotation); tag.setByte("eFlip", (byte) initial.flip);
            } else {
                // 原load对缺根不总是构造缺省；只补正常构造的六项初态，目标配方锁留给挂载后的公开setter。
                tag.setBoolean("inputSeparation", false); tag.setBoolean("batchMode", false); tag.setBoolean("mLockedToSingleRecipe", false); tag.setString("voidingMode", "all");
                tag.removeTag("voidExcess"); tag.setBoolean("alwaysMaxParallel", true); tag.setInteger("powerPanelMaxParallel", 1); tag.setBoolean("makePowerfailEvents", true);
            }
        }
    }
}
