package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.world.World;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；同TE只刷新派生锁；完整替换另提交原生更新队列，不遍历图或写锁集合。 */
final class GregTechPipeCoverHandling {
    private static final String BASE = "gregtech.api.metatileentity.BaseMetaPipeEntity", PIPE = "gregtech.api.metatileentity.MetaPipeEntity";
    private final Class<?> base, pipe, cable, frame;
    private final Method current, reload, name, allowed;
    private final Field baseConnections, metaConnections;
    private final ReplacementAbi replacement;
    private final String replacementProblem;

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
        ReplacementAbi prepared = null; String problem = "";
        try { prepared = new ReplacementAbi(loader); }
        catch (ReflectiveOperationException | LinkageError failure) { problem = "管道完整替换通知ABI不可用：" + failure.getMessage(); }
        replacement = prepared; replacementProblem = problem;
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
    /** detached新TE与旧TE是两个接收者；不复用同TE配置凭据，也不保存旧MTE。 */
    void beforeReplacement(ForgeBlockContent.RestoreContext context, Object prototype) throws IOException {
        prototype(prototype);
        Object next = carrier(context.replacement, false);
        if (next == null || next.getClass() != prototype.getClass() || !call(name, prototype).equals(call(name, next)))
            throw gap("管道完整替换的新载体与固定原型不符");
        connections(context.replacement, next, context.target.state);
        if (!Boolean.valueOf(SemanticFields.flag(context.target.state, "work_allowed")).equals(call(allowed, context.replacement)))
            throw gap("管道完整替换候选工作许可与目标不符");
        if (context.previous != null) {
            if (context.previousBlock != context.targetBlock || context.previousMetadata != context.targetMetadata)
                throw gap("已有管道完整替换尚不支持主体或metadata变化");
            Object old = carrier(context.previous, false);
            if (old == null || old.getClass() != next.getClass() || !call(name, old).equals(call(name, next)))
                throw gap("管道完整替换前后命名原型不符");
            connections(context.previous, old, context.target.state);
        }
        requireUpdates(context.world, next.getClass() == frame);
    }
    /** before/after都读取原开关；不擅自开启被原系统禁用的更新。 */
    private void requireUpdates(World world, boolean structural) throws IOException {
        if (replacement == null) throw gap(replacementProblem);
        if (world == null || world.isRemote || Boolean.TRUE.equals(call(replacement.dummy, null, world))
            || !Boolean.TRUE.equals(call(replacement.enabled, null))
            || structural && !Boolean.TRUE.equals(call(replacement.threadEnabled, null)))
            throw gap("GT原生派生更新队列当前不接受完整替换通知");
    }
    void submitReplacement(TileEntity tile) throws IOException {
        Object meta = carrier(tile, false); requireWorld(tile);
        boolean structural = meta.getClass() == frame;
        requireUpdates(tile.getWorldObj(), structural);
        // 此处只提交原生队列：GT自己的END tick和后续自然tick负责清旧图、建新图及重新计算锁。
        // 新TE的reloadLocks可能因图尚未建立而无操作；返回不代表旧图已清或networkReady。
        if (!Boolean.TRUE.equals(call(structural ? replacement.machineUpdate : replacement.cableUpdate, null,
            tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord)))
            throw new IOException("GT原生完整替换更新通知未受理");
    }
    private static final class ReplacementAbi {
        final Method dummy, enabled, threadEnabled, cableUpdate, machineUpdate;
        ReplacementAbi(ClassLoader loader) throws ReflectiveOperationException {
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader),
                updates = Class.forName("gregtech.api.threads.RunnableMachineUpdate", false, loader);
            dummy = api.getMethod("isDummyWorld", World.class);
            enabled = updates.getMethod("isEnabled"); threadEnabled = updates.getMethod("isCurrentThreadEnabled");
            cableUpdate = api.getMethod("causeCableUpdate", World.class, int.class, int.class, int.class);
            machineUpdate = api.getMethod("causeMachineUpdate", World.class, int.class, int.class, int.class);
            for (Method method : new Method[] {dummy, cableUpdate, machineUpdate}) requireStatic(method, api);
            requireStatic(enabled, updates); requireStatic(threadEnabled, updates);
        }
        private static void requireStatic(Method method, Class<?> owner) throws NoSuchMethodException {
            require(method, owner, boolean.class);
            if (!Modifier.isStatic(method.getModifiers())) throw new NoSuchMethodException(method.getName() + "不是原生静态入口");
        }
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
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (InvocationTargetException failure) { throw new IOException("管道盖板原生方法失败：" + method.getName(), failure.getCause()); }
        catch (ReflectiveOperationException failure) { throw gap("管道盖板ABI不可调用：" + method.getName()); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
