package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源解码独立于操作 ABI；现场读回也独立于 setter 可用性。 */
final class GregTechJukeboxCodec {
    static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final String ROOT = "gregtech.api.metatileentity.", META = ROOT + "MetaTileEntity", COMMON = ROOT + "CommonMetaTileEntity";
    private static final String TIERED = ROOT + "implementations.MTETieredMachineBlock";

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
        // 原 load 对缺省配置沿用构造默认值；首次 tick 前 save 本来就省略这四根。
        SemanticValue value = GregTechJukeboxProfile.values(!source.hasKey("loopMode") || source.getBoolean("loopMode"),
            source.hasKey("shuffleMode") && source.getBoolean("shuffleMode"),
            source.hasKey("playbackVolume") ? source.getDouble("playbackVolume") * 16 : GregTechJukeboxProfile.maximumRange(tier),
            source.hasKey("p2pVolume") ? source.getDouble("p2pVolume") * 16 : 64);
        String invalid = GregTechJukeboxProfile.validate(value, tier);
        if (!invalid.isEmpty()) throw gap(invalid);
        return value;
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inputs, maximumTier, vanillaVolume;
        final Method name, size, real, loop, shuffle, playback, p2p, listening, distance;
        final int id, tierValue, metadata, itemId; final String canonical, itemName; final Item item;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            if (!IInventory.class.isAssignableFrom(type)) throw gap("唱片机缺少本地 IInventory");
            tier = field(type, "mTier", TIERED, byte.class);
            tierValue = tier.getByte(prototype); id = GregTechJukeboxProfile.nativeId(tierValue); canonical = GregTechJukeboxProfile.machine(tierValue);
            if (id < 0) throw gap("唱片机原型不属已核五款注册");
            registry = GregTechMetaFacts.registry(prototype, GregTechJukeboxBinding.TYPE, id, canonical, "唱片机");
            inputs = field(type, "mInputSlotCount", BASIC, int.class);
            field(type, "mInventory", COMMON, ItemStack[].class);
            if (staticField(type, "INPUT_SLOTS", GregTechJukeboxBinding.TYPE, int.class).getInt(null) != 21) throw gap("唱片机输入槽常量变化");
            name = registry.name;
            size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);

            carrier = GregTechMetaFacts.carrier(type);

            metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack body = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (body == null || body.stackSize != 1 || body.getItemDamage() != id || body.getTagCompound() != null || body.getItem() == null
                || body.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("唱片机原成品身份变化");
            item = body.getItem(); itemId = Item.getIdFromItem(item); itemName = (String) Item.itemRegistry.getNameForObject(item);
            if (itemName == null) throw gap("唱片机成品缺少命名注册身份");
            loop = method(type, "isLoopMode", GregTechJukeboxBinding.TYPE, boolean.class);
            shuffle = method(type, "isShuffleMode", GregTechJukeboxBinding.TYPE, boolean.class);
            playback = method(type, "getPlaybackBlockRange", GregTechJukeboxBinding.TYPE, double.class);
            p2p = method(type, "getP2PBlockRange", GregTechJukeboxBinding.TYPE, double.class);
            Class<?> balance = Class.forName(GregTechJukeboxBinding.TYPE + "$BalanceMath", false, loader);
            maximumTier = staticField(balance, "MAX_TIER", balance.getName(), int.class);
            vanillaVolume = staticField(balance, "VANILLA_JUKEBOX_RANGE", balance.getName(), double.class);
            listening = staticMethod(balance, "listeningVolume", balance.getName(), double.class, int.class);
            distance = staticMethod(balance, "volumeToAttenuationDistance", balance.getName(), double.class, double.class);
            shape(prototype); registered();
        }
        void registered() throws IOException {
            registry.published("唱片机");
            try {
                if (Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item)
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
                if (tier.getByte(meta) != tierValue || inputs.getInt(meta) != 21)
                    throw gap("唱片机等级或输入输出布局变化");
            } catch (IllegalAccessException failure) { throw new IOException("唱片机固定布局读取失败", failure); }
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            definition(definition); shape(meta); Object candidate = carrier.tile(meta);
            if (!carrier.carrierType.isInstance(candidate) || !(candidate instanceof TileEntity) || call(carrier.meta, candidate) != meta
                || !Integer.valueOf(id).equals(call(carrier.id, candidate))) throw gap("唱片机当前载体或 MTE 引用变化");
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

            loop = method(type, "setLoopMode", GregTechJukeboxBinding.TYPE, void.class, boolean.class);
            shuffle = method(type, "setShuffleMode", GregTechJukeboxBinding.TYPE, void.class, boolean.class);
            playback = method(type, "setPlaybackBlockRange", GregTechJukeboxBinding.TYPE, void.class, double.class);
            p2p = method(type, "setP2PBlockRange", GregTechJukeboxBinding.TYPE, void.class, double.class);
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
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
