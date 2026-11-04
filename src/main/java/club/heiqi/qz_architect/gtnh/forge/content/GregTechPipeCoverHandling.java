package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；只刷新GT265已核电缆和框架的派生锁，不接触拓扑、邻格或私有锁集合。 */
final class GregTechPipeCoverHandling {
    private static final String BASE = "gregtech.api.metatileentity.BaseMetaPipeEntity", PIPE = "gregtech.api.metatileentity.MetaPipeEntity";
    private final Class<?> base, pipe, cable, frame;
    private final Method current, reload, name, allowed;
    private final Field baseConnections, metaConnections;

    GregTechPipeCoverHandling(ClassLoader loader) throws IOException {
        try {
            base = Class.forName(BASE, false, loader); pipe = Class.forName(PIPE, false, loader);
            cable = Class.forName("gregtech.api.metatileentity.implementations.MTECable", false, loader);
            frame = Class.forName("gregtech.api.metatileentity.implementations.MTEFrame", false, loader);
            Class<?> meta = Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader);
            current = base.getMethod("getMetaTileEntity"); reload = base.getMethod("reloadLocks"); name = pipe.getMethod("getMetaName");
            allowed = base.getMethod("isAllowedToWork");
            require(current, base, meta); require(reload, base, void.class); require(allowed, base, boolean.class);
            require(cable.getMethod("reloadLocks"), cable, void.class);
            require(frame.getMethod("reloadLocks"), pipe, void.class);
            if (name.getReturnType() != String.class) throw new NoSuchMethodException("getMetaName返回类型不符");
            baseConnections = base.getField("mConnections"); metaConnections = pipe.getField("mConnections");
            if (baseConnections.getDeclaringClass() != base || metaConnections.getDeclaringClass() != pipe
                || baseConnections.getType() != byte.class || metaConnections.getType() != byte.class)
                throw new NoSuchFieldException("mConnections字段归属不符");
        } catch (ReflectiveOperationException | LinkageError failure) { throw gap("管道盖板派生刷新ABI不可用：" + failure.getMessage()); }
    }

    static boolean isPipe(Object value) { return inherits(value, BASE) || inherits(value, PIPE); }
    private static boolean inherits(Object value, String name) {
        if (value == null) return false;
        for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass()) if (name.equals(type.getName())) return true;
        return false;
    }
    void prototype(Object value) throws IOException {
        if (isPipe(value) && (value.getClass() != cable && value.getClass() != frame)) throw gap("快门管道原型仅准入确切MTECable和MTEFrame");
    }
    Object carrier(Object host, boolean allowEmpty) throws IOException {
        if (!isPipe(host)) return null;
        if (host.getClass() != base) throw gap("快门管道载体不是确切BaseMetaPipeEntity");
        Object meta = call(current, host);
        if (meta == null && allowEmpty) return null;
        if (meta == null || meta.getClass() != cable && meta.getClass() != frame) throw gap("快门管道当前MTE未绑定或尚未准入");
        return meta;
    }
    void preflightCarrier(Object host) throws IOException { carrier(host, false); }
    void afterApply(Object host) throws IOException {
        if (!isPipe(host)) return;
        carrier(host, false);
        if (!(host instanceof TileEntity)) throw gap("管道载体不是TileEntity");
        TileEntity tile = (TileEntity) host;
        requireWorld(tile);
        // 原螺丝刀同样调用此入口；每次由Base重新读取当前MTE，不保存readFromNBT前的旧对象。
        // 验收不能使用MTECable.getInfoData/扫描器：该读取自身会path.reloadLocks，可能掩盖刷新缺失。
        call(reload, host);
    }
    void beforeRestore(TileEntity tile, Object prototype, SemanticValue state) throws IOException {
        prototype(prototype);
        if (prototype == null || prototype.getClass() != cable && prototype.getClass() != frame) throw gap("管道恢复目标原型尚未准入");
        Object existing = carrier(tile, true);
        requireWorld(tile);
        if (existing != null) {
            if (existing.getClass() != prototype.getClass() || !call(name, prototype).equals(call(name, existing)))
                throw gap("管道恢复前现场与固定命名原型不符");
            // 直接同步两份mConnections不会触发原生图失效；既有管道的拓扑变化必须写前拒绝。
            connections(tile, existing, state);
        }
    }
    void afterRestore(TileEntity tile, Object prototype, SemanticValue state) throws IOException {
        Object meta = carrier(tile, false);
        if (meta.getClass() != prototype.getClass() || !call(name, prototype).equals(call(name, meta))) throw gap("管道读取后的命名原型不符");
        connections(tile, meta, state); requireWorld(tile);
        if (!Boolean.valueOf(SemanticFields.flag(state, "work_allowed")).equals(call(allowed, tile)))
            throw gap("管道原生读取后的工作许可与正式目标不符");
    }
    private void connections(TileEntity tile, Object meta, SemanticValue state) throws IOException {
        int wanted = GregTechMetaState.bits(SemanticFields.get(state, "connections")) | SemanticFields.integer(state, "connection_flags", 0);
        try {
            if ((baseConnections.getByte(tile) & 255) != wanted || (metaConnections.getByte(meta) & 255) != wanted)
                throw gap("已有管道连接掩码变化尚无单格图恢复合同");
        } catch (IllegalAccessException failure) { throw gap("管道连接字段不可读取"); }
    }
    static void requireWorld(TileEntity tile) throws IOException {
        if (tile.getWorldObj() == null || tile.getWorldObj().isRemote
            || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile)
            throw gap("管道盖板刷新需要原世界中的同一现场TE");
    }
    private static void require(Method method, Class<?> owner, Class<?> result) throws NoSuchMethodException {
        if (method.getDeclaringClass() != owner || method.getReturnType() != result) throw new NoSuchMethodException(method.getName() + "声明或返回类型不符");
    }
    private static Object call(Method method, Object target) throws IOException {
        try { return method.invoke(target); }
        catch (InvocationTargetException failure) { throw new IOException("管道盖板原生方法失败：" + method.getName(), failure.getCause()); }
        catch (ReflectiveOperationException failure) { throw gap("管道盖板ABI不可调用：" + method.getName()); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
