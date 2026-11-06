package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源解码独立于操作 ABI；现场读回也独立于 setter 可用性。 */
final class GregTechJukeboxCodec {
    static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final String ROOT = "gregtech.api.metatileentity.", META = ROOT + "MetaTileEntity", COMMON = ROOT + "CommonMetaTileEntity";
    private static final String TIERED = ROOT + "implementations.MTETieredMachineBlock", TANK = ROOT + "implementations.MTEBasicTank";
    private static final String INTERFACE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechJukeboxCodec() {}

    static int sourceTier(ForgeGregTechMachines.Definition definition, Object prototype, GregTechMetaBindings.Binding binding) throws IOException {
        if (definition == null || definition.prototype() != prototype || !GregTechJukeboxBinding.supported(prototype)
            || definition.profiles.binding(GregTechJukeboxProfile.ID) != binding || definition.pipe)
            throw gap("唱片机来源不属本次固定 Binding");
        int tier = GregTechJukeboxProfile.tier(definition.nativeCanonical);
        if (tier < 0 || definition.id != GregTechJukeboxProfile.nativeId(tier)) throw gap("唱片机来源不属已核五款注册");
        return tier;
    }
    static SemanticValue capture(NBTTagCompound source, int tier) throws IOException {
        NBTTagCompound owned = new NBTTagCompound();
        for (String key : GregTechJukeboxProfile.INSTANCE.sourceFields()) if (source.hasKey(key)) owned.setTag(key, source.getTag(key).copy());
        String invalid = GregTechJukeboxProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(owned));
        if (!invalid.isEmpty()) throw gap(invalid);
        // 原 load 对缺省配置沿用构造默认值；首次 tick 前 save 本来就省略这四根。
        SemanticValue value = GregTechJukeboxProfile.values(!source.hasKey("loopMode") || source.getBoolean("loopMode"),
            source.hasKey("shuffleMode") && source.getBoolean("shuffleMode"),
            source.hasKey("playbackVolume") ? source.getDouble("playbackVolume") * 16 : GregTechJukeboxProfile.maximumRange(tier),
            source.hasKey("p2pVolume") ? source.getDouble("p2pVolume") * 16 : 64);
        invalid = GregTechJukeboxProfile.validate(value, tier);
        if (!invalid.isEmpty()) throw gap(invalid);
        return value;
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type, baseType; final Object[] registry;
        final Field registryField, tier, inputs, outputs, maximumTier, vanillaVolume;
        final Method name, size, real, base, baseMeta, baseId, loop, shuffle, playback, p2p, listening, distance;
        final int id, tierValue, metadata, itemId; final String canonical, itemName; final Item item;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {GregTechJukeboxBinding.TYPE, BASIC, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechJukeboxCodec.class.getClassLoader()))
                    throw gap("唱片机父链或 classSpace 变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            if (!IInventory.class.isAssignableFrom(type)) throw gap("唱片机缺少本地 IInventory");
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader);
            registryField = api.getField("METATILEENTITIES"); field(registryField, api.getName(), Class.forName("[L" + INTERFACE + ";", false, loader), true, true);
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int candidate = 14301; candidate <= 14305; candidate++) if (registry.length > candidate && registry[candidate] == prototype) {
                if (found >= 0) throw gap("唱片机原型重复注册"); found = candidate;
            }
            if (found < 0) throw gap("唱片机原型不属已核五款注册");
            id = found; tierValue = id - 14300; canonical = GregTechJukeboxProfile.machine(tierValue);
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, false, true);
            inputs = type.getField("mInputSlotCount"); field(inputs, BASIC, int.class, false, true);
            outputs = type.getField("mOutputItems"); field(outputs, BASIC, ItemStack[].class, false, true);
            field(type.getField("mInventory"), COMMON, ItemStack[].class, false, true);
            field(type.getField("INPUT_SLOTS"), GregTechJukeboxBinding.TYPE, int.class, true, true);
            if (type.getField("INPUT_SLOTS").getInt(null) != 21) throw gap("唱片机输入槽常量变化");
            name = owned(type, "getMetaName", COMMON, String.class, false);
            size = GregTechInventoryAbi.size(type, COMMON); real = owned(type, "getRealInventory", COMMON, ItemStack[].class, false);
            GregTechInventoryAbi.get(type, COMMON);
            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            base = owned(type, "getBaseMetaTileEntity", META, tile, false);
            baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName(INTERFACE, false, loader), false);
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class, false);
            owned(type, "saveNBTData", GregTechJukeboxBinding.TYPE, void.class, false, NBTTagCompound.class);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class, false), prototype)).intValue();
            ItemStack body = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, false, long.class), prototype, 1L);
            if (body == null || body.stackSize != 1 || body.getItemDamage() != id || body.getTagCompound() != null || body.getItem() == null
                || body.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("唱片机原成品身份变化");
            item = body.getItem(); itemId = Item.getIdFromItem(item); itemName = (String) Item.itemRegistry.getNameForObject(item);
            if (itemName == null) throw gap("唱片机成品缺少命名注册身份");
            loop = owned(type, "isLoopMode", GregTechJukeboxBinding.TYPE, boolean.class, false);
            shuffle = owned(type, "isShuffleMode", GregTechJukeboxBinding.TYPE, boolean.class, false);
            playback = owned(type, "getPlaybackBlockRange", GregTechJukeboxBinding.TYPE, double.class, false);
            p2p = owned(type, "getP2PBlockRange", GregTechJukeboxBinding.TYPE, double.class, false);
            Class<?> balance = Class.forName(GregTechJukeboxBinding.TYPE + "$BalanceMath", false, loader);
            maximumTier = balance.getField("MAX_TIER"); field(maximumTier, balance.getName(), int.class, true, false);
            vanillaVolume = balance.getField("VANILLA_JUKEBOX_RANGE"); field(vanillaVolume, balance.getName(), double.class, true, false);
            listening = owned(balance, "listeningVolume", balance.getName(), double.class, true, int.class);
            distance = owned(balance, "volumeToAttenuationDistance", balance.getName(), double.class, true, double.class);
            shape(prototype); registered();
        }
        void registered() throws IOException {
            try {
                if (registryField.get(null) != registry || registry[id] != prototype || Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item)
                    throw gap("唱片机固定原型或成品注册代际变化");
                if (maximumTier.getInt(null) != 5 || vanillaVolume.getDouble(null) != 4
                    || ((Double) call(listening, null, tierValue)) * 16 != GregTechJukeboxProfile.maximumRange(tierValue)
                    || ((Double) call(distance, null, 1.0)) != 16) throw gap("唱片机正常音量规则与固定事实不符");
            } catch (IllegalAccessException failure) { throw new IOException("唱片机固定注册事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("唱片机 Definition 与固定原型事实不符");
            registered(); ItemStack body = definition.stack();
            if (body.getItem() != item || body.getItemDamage() != id || body.stackSize != 1 || body.getTagCompound() != null) throw gap("唱片机 Definition 成品变化");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !canonical.equals(call(name, meta)) || !Integer.valueOf(28).equals(call(size, meta)))
                throw gap("唱片机现场类型、命名或 backing 槽形状变化");
            Object inventory = call(real, meta);
            if (!(inventory instanceof ItemStack[]) || ((ItemStack[]) inventory).length != 28) throw gap("唱片机真实 backing 槽形状变化");
            try {
                Object pending = outputs.get(meta);
                if (tier.getByte(meta) != tierValue || inputs.getInt(meta) != 21 || !(pending instanceof ItemStack[]) || ((ItemStack[]) pending).length != 1)
                    throw gap("唱片机等级或输入输出布局变化");
            } catch (IllegalAccessException failure) { throw new IOException("唱片机固定布局读取失败", failure); }
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            definition(definition); shape(meta); Object candidate = call(base, meta);
            if (!baseType.isInstance(candidate) || !(candidate instanceof TileEntity) || call(baseMeta, candidate) != meta
                || !Integer.valueOf(id).equals(call(baseId, candidate))) throw gap("唱片机当前载体或 MTE 引用变化");
            TileEntity tile = (TileEntity) candidate;
            if (tile.isInvalid() || tile.getWorldObj() == null || tile.getWorldObj().isRemote
                || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) throw gap("唱片机配置需要当前服务端真实现场");
            return tile;
        }
        SemanticValue configuration(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            live(definition, meta);
            SemanticValue value = GregTechJukeboxProfile.values((Boolean) call(loop, meta), (Boolean) call(shuffle, meta),
                (Double) call(playback, meta), (Double) call(p2p, meta));
            String invalid = GregTechJukeboxProfile.validate(value, tierValue);
            if (!invalid.isEmpty()) throw gap(invalid);
            return value;
        }
    }
    static final class Facts {
        final Method loop, shuffle, playback, p2p;
        Facts(Class<?> type) throws ReflectiveOperationException, IOException {
            GregTechInventoryAbi.set(type, META);
            owned(type, "loadNBTData", GregTechJukeboxBinding.TYPE, void.class, false, NBTTagCompound.class);
            owned(type, "initDefaultModes", BASIC, void.class, false, NBTTagCompound.class);
            ClassLoader loader = type.getClassLoader();
            owned(type, "newMetaEntity", GregTechJukeboxBinding.TYPE, Class.forName(INTERFACE, false, loader), false,
                Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader));
            loop = owned(type, "setLoopMode", GregTechJukeboxBinding.TYPE, void.class, false, boolean.class);
            shuffle = owned(type, "setShuffleMode", GregTechJukeboxBinding.TYPE, void.class, false, boolean.class);
            playback = owned(type, "setPlaybackBlockRange", GregTechJukeboxBinding.TYPE, void.class, false, double.class);
            p2p = owned(type, "setP2PBlockRange", GregTechJukeboxBinding.TYPE, void.class, false, double.class);
        }
        void apply(SourceFacts source, ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
            TileEntity tile = source.live(definition, meta);
            // 与 GUI 的 C2S 回调一致；范围 setter 负责现存声音源及 P2P 发射列表通知。
            try {
                call(loop, meta, SemanticFields.flag(value, "loop")); call(shuffle, meta, SemanticFields.flag(value, "shuffle"));
                call(playback, meta, GregTechJukeboxProfile.range(value, "playback_range"));
                call(p2p, meta, GregTechJukeboxProfile.range(value, "p2p_range"));
            } finally { tile.markDirty(); }
            if (!value.equals(source.configuration(definition, meta))) throw gap("唱片机正常配置入口完整读回不符");
        }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> returns, boolean isStatic, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments);
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != returns || !Modifier.isPublic(method.getModifiers())
            || Modifier.isStatic(method.getModifiers()) != isStatic) throw gap("唱片机公开方法 ABI 不符：" + name);
        return method;
    }
    private static void field(Field field, String owner, Class<?> type, boolean isStatic, boolean isFinal) throws IOException {
        int modifiers = field.getModifiers();
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != type || !Modifier.isPublic(modifiers)
            || Modifier.isStatic(modifiers) != isStatic || Modifier.isFinal(modifiers) != isFinal) throw gap("唱片机公开字段 ABI 不符：" + field.getName());
    }
    static Object call(Method method, Object owner, Object... arguments) throws IOException {
        try { return method.invoke(owner, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("唱片机公开 API 调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
