package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToggleVisualCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 正文拥有连接许可；原生attach入口仅同步当前格子的缓存，不推进tick或保存位置键。 */
public final class GregTechToggleVisualCoverBinding {
    private static final String TOGGLE = "gtPlusPlus.xmod.gregtech.common.covers.CoverToggleVisual",
        LEGACY = "gregtech.common.covers.CoverLegacyData", COVER = "gregtech.common.covers.Cover",
        HOST = "gregtech.api.interfaces.tileentity.ICoverable", BASE_TILE = "gregtech.api.metatileentity.BaseTileEntity",
        COVERABLE = "gregtech.api.metatileentity.CoverableTileEntity";

    private GregTechToggleVisualCoverBinding() {}

    public static GregTechCoverBindings.Binding binding() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return TOGGLE; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!TOGGLE.equals(facts.implementation) || facts.minimumTickRate != 1 || facts.defaultTickRate != 1
                    || !facts.allowsAddition || !facts.builtinPlacer || !facts.constructorIntegers.isEmpty()) return null;
                try {
                    requireNativeAbi(facts.nativeType);
                    GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.standard(TOGGLE, 1, false,
                        new ToggleData(), new LocalConnections(facts.nativeType)).prepare(facts);
                    return GregTechCoverObservation.attach(prepared, facts, LEGACY, -1, 0, 1, 0, null);
                } catch (ReflectiveOperationException failure) { throw new IOException("显示切换盖板原生ABI不可用", failure); }
            }
        };
    }

    private static void requireNativeAbi(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> legacy = type.getSuperclass();
        if (legacy == null || !LEGACY.equals(legacy.getName()) || legacy.getSuperclass() == null || !COVER.equals(legacy.getSuperclass().getName()))
            throw gap("显示切换盖板原生继承链变化");
        method(type, "getMinimumTickRate", TOGGLE, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "doCoverThings", TOGGLE, void.class, byte.class, long.class);
        method(type, "onPlayerAttach", TOGGLE, void.class, EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", TOGGLE, void.class);
        method(type, "getConnectionState", TOGGLE, boolean.class);
        method(type, "getRedstoneInput", TOGGLE, byte.class, byte.class);
        for (String name : new String[] { "letsEnergyIn", "letsEnergyOut", "letsRedstoneGoIn", "letsRedstoneGoOut" })
            method(type, name, TOGGLE, boolean.class);
        for (String name : new String[] { "letsItemsIn", "letsItemsOut" }) method(type, name, TOGGLE, boolean.class, int.class);
        for (String name : new String[] { "letsFluidIn", "letsFluidOut" }) method(type, name, TOGGLE, boolean.class, Fluid.class);
        staticMethod(type, "getCoverConnections", TOGGLE, boolean.class, ItemStack.class);
        staticMethod(type, "generateUniqueKey", TOGGLE, String.class, ForgeDirection.class, nativeClass(HOST, type.getClassLoader()));
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers())
            || staticField(type, "MAX_TICK_RATE_ADDITION", COVER, int.class).getInt(null) != 1200)
            throw gap("显示切换盖板原生读取或周期声明变化");
        Method reader = legacy.getDeclaredMethod("readDataFromNbt", NBTBase.class);
        if (reader.getReturnType() != void.class || !Modifier.isProtected(reader.getModifiers()) || Modifier.isStatic(reader.getModifiers()))
            throw gap("显示切换盖板原生INT读取声明变化");
        try {
            type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            throw gap("显示切换盖板原生INT读取被覆盖");
        } catch (NoSuchMethodException absent) { /* 使用已核Legacy读取。 */ }
    }

    private static final class LocalConnections implements GregTechCoverBindings.Hooks {
        private final Class<?> nativeType, prototypeType, hostType, coverableType;
        private final Method connectionState, attach, asItem, absoluteTile, coverAtSide;
        private final Field coveredTile, coverSide;

        LocalConnections(Class<?> type) throws ReflectiveOperationException, IOException {
            nativeType = type;
            ClassLoader loader = type.getClassLoader();
            prototypeType = nativeClass(GregTechMetaFacts.META, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            coverableType = nativeClass(HOST, loader);
            if (!coverableType.isAssignableFrom(hostType) || !TileEntity.class.isAssignableFrom(hostType))
                throw gap("显示切换盖板标准机器载体声明变化");
            connectionState = method(type, "getConnectionState", TOGGLE, boolean.class);
            attach = method(type, "onPlayerAttach", TOGGLE, void.class, EntityPlayer.class, ItemStack.class);
            asItem = method(type, "asItemStack", COVER, ItemStack.class);
            absoluteTile = method(hostType, "getIGregTechTileEntity", BASE_TILE, nativeClass(GregTechMetaFacts.TILE, loader),
                int.class, int.class, int.class);
            coverAtSide = method(hostType, "getCoverAtSide", COVERABLE, nativeClass(COVER, loader), ForgeDirection.class);
            Class<?> cover = nativeClass(COVER, loader);
            coveredTile = contextField(cover, "coveredTile", WeakReference.class);
            coverSide = contextField(cover, "coverSide", ForgeDirection.class);
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!prototypeType.isInstance(prototype)) throw gap("显示切换盖板需要标准MetaTileEntity原型");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (host == null || host.getClass() != hostType || !coverableType.isInstance(host))
                throw gap("显示切换盖板需要标准BaseMetaTileEntity载体");
        }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public boolean requiresAfterReload() { return true; }
        @Override public void preflightRemoval(Object host) throws IOException {
            throw gap("显示切换盖板的位置缓存需要原生移除，当前完整替换保留该载体");
        }
        @Override public void afterApplyCover(Object host, Object cover, SemanticValue configuration) throws IOException {
            preflightCarrier(host);
            String problem = GregTechToggleVisualCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            if (cover == null || cover.getClass() != nativeType) throw gap("显示切换盖板刷新偏离固定确切类型");
            TileEntity tile = (TileEntity) host;
            World world = tile.getWorldObj();
            // 原生键生成失败会悄悄返回随机键；先证明所有查询都指向同一真实格子，候选载体不写缓存。
            if (world == null || world.provider == null || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != host
                || call(absoluteTile, host, tile.xCoord, tile.yCoord, tile.zCoord) != host)
                throw gap("显示切换盖板缓存刷新需要原世界格子的真实载体");
            WeakReference<?> reference = (WeakReference<?>) read(coveredTile, cover);
            ForgeDirection side = (ForgeDirection) read(coverSide, cover);
            if (reference == null || reference.get() != host || side == null || side == ForgeDirection.UNKNOWN
                || call(coverAtSide, host, side) != cover)
                throw gap("显示切换盖板缓存刷新实例与原生载体侧面不符");
            boolean allowed = SemanticFields.get(configuration, "connections_allowed").bits() != 0;
            if ((Boolean) call(connectionState, cover) != allowed) throw gap("显示切换盖板原生正文与正式连接配置不符");
            ItemStack nativeItem = (ItemStack) call(asItem, cover);
            if (nativeItem == null || nativeItem.getItem() == null) throw gap("显示切换盖板原生材料身份不可读");
            // 这份NBT仅作已核onPlayerAttach的缓存输入，材料与持久物品身份仍沿共同plain合同。
            ItemStack bootstrap = new ItemStack(nativeItem.getItem(), 1, nativeItem.getItemDamage());
            NBTTagCompound root = new NBTTagCompound(), custom = new NBTTagCompound();
            custom.setBoolean("AllowConnections", allowed);
            root.setTag("CustomCoverMeta", custom);
            bootstrap.setTagCompound(root);
            call(attach, cover, null, bootstrap);
            if ((Boolean) call(connectionState, cover) != allowed) throw gap("显示切换盖板刷新后正式连接配置变化");
        }
    }

    private static Field contextField(Class<?> owner, String name, Class<?> type) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name);
        int modifiers = field.getModifiers();
        if (field.getType() != type || !Modifier.isProtected(modifiers) || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers))
            throw gap("显示切换盖板原生上下文字段变化：" + name);
        field.setAccessible(true);
        return field;
    }

    private static final class ToggleData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagInt)) throw gap("显示切换盖板原生正文需要INT");
            int value = ((NBTTagInt) body).func_150287_d();
            if (value != 0 && value != 1) throw gap("显示切换盖板原生连接值需要0或1");
            return SemanticValue.properties(SemanticValue.property("connections_allowed", SemanticValue.bool(value == 1)));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechToggleVisualCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(SemanticFields.get(configuration, "connections_allowed").bits() != 0 ? 1 : 0);
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
