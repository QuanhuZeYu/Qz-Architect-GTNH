package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Collection;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import crazypants.enderio.conduit.IConduit;
import crazypants.enderio.conduit.item.IItemConduit;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 导管束继承多个可选模组接口。只在发布时按公开签名绑定所需操作，不扫描其他可选方法。 */
final class ConduitBundleAccess {
    private final Class<?> type;
    private final MethodHandle get;
    private final MethodHandle all;
    private final MethodHandle facade;
    private final MethodHandle add;

    static ConduitBundleAccess bind() {
        try {
            return new ConduitBundleAccess();
        } catch (ReflectiveOperationException | LinkageError missing) {
            return null;
        }
    }

    private ConduitBundleAccess() throws ReflectiveOperationException {
        type = Class.forName(ConduitCatalog.TILE, false, ConduitBundleAccess.class.getClassLoader()).asSubclass(TileEntity.class);
        get = method("getConduit", IConduit.class, Class.class);
        all = method("getConduits", Collection.class);
        facade = method("hasFacade", boolean.class);
        add = method("addConduit", void.class, IConduit.class);
    }

    private MethodHandle method(String name, Class<?> result, Class<?>... args) throws ReflectiveOperationException {
        MethodType signature = MethodType.methodType(result, args);
        return MethodHandles.publicLookup().findVirtual(type, name, signature)
            .asType(signature.insertParameterTypes(0, TileEntity.class));
    }

    IConduit get(TileEntity tile, Class<? extends IConduit> base) throws HostEncodingGap {
        try {
            return (IConduit) get.invokeExact(tile, base);
        } catch (Throwable failure) {
            throw gap(failure);
        }
    }

    void checkReadable(TileEntity tile) throws HostEncodingGap {
        // 原生保存会把过滤条件写回升级物品本身。动态查询须在序列化前排除这些管件。
        IConduit pipe = get(tile, IItemConduit.class);
        if (pipe == null) return;
        if (!(pipe instanceof IItemConduit)) throw new HostEncodingGap("物品管位类型不符");
        IItemConduit item = (IItemConduit) pipe;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if (item.getInputFilterUpgrade(side) != null || item.getOutputFilterUpgrade(side) != null
                || item.getSpeedUpgrade(side) != null || item.getFunctionUpgrade(side) != null) {
                throw new HostEncodingGap("物品导管含过滤或升级件");
            }
        }
    }

    void requireEmpty(TileEntity tile) throws HostEncodingGap {
        if (tile == null || tile.isInvalid() || tile.getClass() != type) throw new HostEncodingGap("缺少有效的原生导管束载体");
        boolean occupied;
        try {
            Collection<?> parts = (Collection<?>) all.invokeExact(tile);
            occupied = !parts.isEmpty() || (boolean) facade.invokeExact(tile);
        } catch (Throwable failure) {
            throw gap(failure);
        }
        if (occupied) throw new HostEncodingGap("已接入网络或含伪装板的管束须先由原生工具拆除");
    }

    void add(TileEntity tile, IConduit conduit) throws HostEncodingGap {
        try {
            add.invokeExact(tile, conduit);
        } catch (Throwable failure) {
            throw gap(failure);
        }
    }

    private static HostEncodingGap gap(Throwable failure) {
        if (failure instanceof Error) throw (Error) failure;
        HostEncodingGap gap = new HostEncodingGap("原生导管束操作失败：" + failure.getMessage());
        gap.initCause(failure);
        return gap;
    }
}
