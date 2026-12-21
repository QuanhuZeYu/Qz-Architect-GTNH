package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生管道刷新只处理现场的派生状态。连接掩码变化要求共同宿主持有两端既存配置的写入资格。 */
final class GregTechPipeGraphRestore {
    private final ReplacementAbi replacement;
    private final EmptySideAbi emptySide;
    private final String replacementProblem, emptySideProblem;

    GregTechPipeGraphRestore(ClassLoader loader, Class<?> base) {
        ReplacementAbi replacement = null;
        EmptySideAbi emptySide = null;
        String replacementProblem = "", emptySideProblem = "";
        try { replacement = new ReplacementAbi(loader); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) {
            replacementProblem = "管线更新通知 ABI 不可用：" + failure.getMessage();
        }
        try { emptySide = new EmptySideAbi(loader, base); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) {
            emptySideProblem = "电缆空侧原生解锁ABI不可用：" + failure.getMessage();
        }
        this.replacement = replacement;
        this.emptySide = emptySide;
        this.replacementProblem = replacementProblem;
        this.emptySideProblem = emptySideProblem;
    }

    void requireEmptySideRelease() throws IOException {
        if (emptySide == null) throw gap(emptySideProblem);
    }

    void releaseEmptyCableSide(TileEntity tile, ForgeDirection side) throws IOException {
        requireEmptySideRelease();
        // MTECable.reloadLocks 在节点分支跳过空侧。仅移除该侧由原TE持有的锁；路径分支仍交给 reloadLocks 重算。
        if (call(emptySide.node, tile) != null) call(emptySide.release, tile, tile, side);
    }

    void requireUpdate(World world, boolean structural) throws IOException {
        if (replacement == null) throw gap(replacementProblem);
        if (world == null || world.isRemote || Boolean.TRUE.equals(call(replacement.dummy, null, world))
            || !replacement.accepts(structural))
            throw gap("GT 原生队列当前不接受管线更新通知");
    }

    void submitUpdate(TileEntity tile, boolean structural) throws IOException {
        requireUpdate(tile.getWorldObj(), structural);
        // 这里只提交队列。GT自己的END tick和后续自然tick负责清旧图、建新图及重新计算锁。
        if (!Boolean.TRUE.equals(call(structural ? replacement.machineUpdate : replacement.cableUpdate, null,
            tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord)))
            throw new IOException("GT 原生管线更新通知未受理");
    }

    private static final class EmptySideAbi {
        final Method node, release;

        EmptySideAbi(ClassLoader loader, Class<?> base) throws ReflectiveOperationException, IOException {
            node = method(base, "getNode", base.getName(), nativeClass("gregtech.api.graphs.Node", loader));
            release = method(base, "removeFromLock", base.getName(), void.class, TileEntity.class, ForgeDirection.class);
        }
    }

    private static final class ReplacementAbi {
        final Method dummy, enabled, threadEnabled, cableUpdate, machineUpdate;
        final Field proxy;
        final Method manager;

        ReplacementAbi(ClassLoader loader) throws ReflectiveOperationException, IOException {
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader);
            dummy = staticMethod(api, "isDummyWorld", api.getName(), boolean.class, World.class);
            Class<?> updates = updateManager(loader);
            if (updates == null) {
                Class<?> queue = nativeClass("gregtech.api.threads.RunnableMachineUpdate", loader);
                proxy = null;
                manager = null;
                enabled = staticMethod(queue, "isEnabled", queue.getName(), boolean.class);
                threadEnabled = staticMethod(queue, "isCurrentThreadEnabled", queue.getName(), boolean.class);
            } else {
                Class<?> mod = nativeClass("gregtech.GTMod", loader);
                Class<?> side = nativeClass("gregtech.common.GTProxy", loader);
                proxy = staticField(mod, "proxy", mod.getName(), side);
                manager = method(side, "getRunnableUpdateManager", side.getName(), updates);
                enabled = method(updates, "isEnabled", updates.getName(), boolean.class);
                threadEnabled = method(updates, "isCurrentThreadEnabled", updates.getName(), boolean.class);
            }
            cableUpdate = staticMethod(api, "causeCableUpdate", api.getName(), boolean.class, World.class, int.class, int.class, int.class);
            machineUpdate = staticMethod(api, "causeMachineUpdate", api.getName(), boolean.class, World.class, int.class, int.class, int.class);
        }

        private static Class<?> updateManager(ClassLoader loader) {
            try {
                return nativeClass("gregtech.api.threads.RunnableUpdateManager", loader);
            } catch (ClassNotFoundException legacy) {
                return null;
            }
        }

        boolean accepts(boolean structural) throws IOException {
            // .279 由 GTProxy 持有队列。提交仍走 GregTechAPI，开关必须在每次提交前向同一侧实时查询。
            Object receiver = null;
            if (manager != null) {
                Object side = read(proxy, null);
                if (side == null) return false;
                receiver = call(manager, side);
                if (receiver == null) return false;
            }
            return Boolean.TRUE.equals(call(enabled, receiver))
                && (!structural || Boolean.TRUE.equals(call(threadEnabled, receiver)));
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) {
        return new ForgeBlockContent.HostEncodingGap(message);
    }
}
