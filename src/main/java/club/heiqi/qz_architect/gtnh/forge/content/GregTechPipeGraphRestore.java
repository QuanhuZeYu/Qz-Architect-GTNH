package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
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
            replacementProblem = "管道完整替换通知ABI不可用：" + failure.getMessage();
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

    void requireReplacement(World world, boolean structural) throws IOException {
        if (replacement == null) throw gap(replacementProblem);
        if (world == null || world.isRemote || Boolean.TRUE.equals(call(replacement.dummy, null, world))
            || !Boolean.TRUE.equals(call(replacement.enabled, null))
            || structural && !Boolean.TRUE.equals(call(replacement.threadEnabled, null)))
            throw gap("GT原生派生更新队列当前不接受完整替换通知");
    }

    void submitReplacement(TileEntity tile, boolean structural) throws IOException {
        requireReplacement(tile.getWorldObj(), structural);
        // 这里只提交队列。GT自己的END tick和后续自然tick负责清旧图、建新图及重新计算锁。
        if (!Boolean.TRUE.equals(call(structural ? replacement.machineUpdate : replacement.cableUpdate, null,
            tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord)))
            throw new IOException("GT原生完整替换更新通知未受理");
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

        ReplacementAbi(ClassLoader loader) throws ReflectiveOperationException, IOException {
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader);
            Class<?> updates = nativeClass("gregtech.api.threads.RunnableMachineUpdate", loader);
            dummy = staticMethod(api, "isDummyWorld", api.getName(), boolean.class, World.class);
            enabled = staticMethod(updates, "isEnabled", updates.getName(), boolean.class);
            threadEnabled = staticMethod(updates, "isCurrentThreadEnabled", updates.getName(), boolean.class);
            cableUpdate = staticMethod(api, "causeCableUpdate", api.getName(), boolean.class, World.class, int.class, int.class, int.class);
            machineUpdate = staticMethod(api, "causeMachineUpdate", api.getName(), boolean.class, World.class, int.class, int.class, int.class);
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) {
        return new ForgeBlockContent.HostEncodingGap(message);
    }
}
