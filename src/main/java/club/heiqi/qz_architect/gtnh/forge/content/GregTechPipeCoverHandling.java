package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；同TE只刷新派生锁；完整替换另提交原生更新队列，不遍历图或写锁集合。 */
final class GregTechPipeCoverHandling {
    private static final String BASE = "gregtech.api.metatileentity.BaseMetaPipeEntity", PIPE = "gregtech.api.metatileentity.MetaPipeEntity";
    private final Class<?> base, pipe, cable, frame;
    private final Method current, reload, name, allowed;
    private final Field baseConnections, metaConnections;
    private final GregTechPipeGraphRestore graph;
    private final ShutterRemovalAbi shutterRemoval;
    private final String shutterRemovalProblem;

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
        graph = new GregTechPipeGraphRestore(loader, base);
        ShutterRemovalAbi prepared = null;
        String problem = "";
        try { prepared = new ShutterRemovalAbi(loader, base); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) {
            problem = "管道快门拆除ABI不可用：" + failure.getMessage();
        }
        shutterRemoval = prepared;
        shutterRemovalProblem = problem;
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
        requireDeclaredWorkPermission(tile, state, "管道原生读取后的工作许可与正式目标不符");
    }
    /** 凭据保留原始请求；验证只消费归一视图，控制盖板的派生许可不作为恢复后置条件。 */
    private void requireDeclaredWorkPermission(TileEntity tile, SemanticValue state, String problem) throws IOException {
        state = GregTechCoverState.normalize(state);
        if (SemanticFields.get(state, "work_allowed") != null
            && !Boolean.valueOf(SemanticFields.flag(state, "work_allowed")).equals(call(allowed, tile))) throw gap(problem);
    }
    /** detached新TE与旧TE是两个接收者；不复用同TE配置凭据，也不保存旧MTE。 */
    void beforeReplacement(ForgeBlockContent.RestoreContext context, Object prototype) throws IOException {
        prototype(prototype);
        Object next = carrier(context.replacement, false);
        if (next == null || next.getClass() != prototype.getClass() || !call(name, prototype).equals(call(name, next)))
            throw gap("管道完整替换的新载体与固定原型不符");
        connections(context.replacement, next, context.target.state);
        requireDeclaredWorkPermission(context.replacement, context.target.state, "管道完整替换候选工作许可与目标不符");
        if (context.previous != null) {
            if (context.previousBlock != context.targetBlock || context.previousMetadata != context.targetMetadata)
                throw gap("已有管道完整替换尚不支持主体或metadata变化");
            Object old = carrier(context.previous, false);
            if (old == null || old.getClass() != next.getClass() || !call(name, old).equals(call(name, next)))
                throw gap("管道完整替换前后命名原型不符");
            connections(context.previous, old, context.target.state);
        }
        graph.requireReplacement(context.world, next.getClass() == frame);
    }

    void submitReplacement(TileEntity tile) throws IOException {
        Object meta = carrier(tile, false);
        requireWorld(tile);
        graph.submitReplacement(tile, meta.getClass() == frame);
    }

    void preflightShutterRemoval(TileEntity tile, ForgeDirection side, Object expectedCover, SemanticValue target,
        ItemStack expectedStack) throws IOException {
        if (shutterRemoval == null) throw gap(shutterRemovalProblem);
        if (side == null || side == ForgeDirection.UNKNOWN || expectedCover == null || expectedCover.getClass() != shutterRemoval.shutter)
            throw gap("管道拆除需要原位的确切原生快门");
        Object meta = requireCurrentPipe(tile, target);
        if (call(shutterRemoval.atSide, tile, side) != expectedCover || !Boolean.TRUE.equals(call(shutterRemoval.valid, expectedCover)))
            throw gap("待拆快门不再占用原侧");
        // 原生拆除会把本侧保存的输出置零。局部盖板动作仅准入无需覆盖独立或其它盖板输出的现场。
        SemanticValue outputs = SemanticFields.get(target, "redstone_outputs");
        if (SemanticFields.integer(outputs, GregTechCoverState.SIDES.get(side.ordinal()), 0) != 0
            || ((Byte) call(shutterRemoval.sidedRedstone, tile) & side.flag) != 0)
            throw gap("快门原生拆除会覆盖该侧红石输出");
        if (meta.getClass() == cable && (wantedConnections(target) & side.flag) != 0) graph.requireEmptySideRelease();
        // detachCover 会经过同一原生 ore unify，拆前先核其退料仍与固定注册的正式材料相符。
        ItemStack original = (ItemStack) call(shutterRemoval.asItem, expectedCover);
        ItemStack unified = (ItemStack) call(shutterRemoval.unify, null, true, original);
        if (!matchesReturn(expectedStack, unified)) throw gap("快门原生退料与固定材料不符");
    }

    ItemStack detachShutter(TileEntity tile, ForgeDirection side, Object expectedCover, SemanticValue target,
        ItemStack expectedStack) throws IOException {
        preflightShutterRemoval(tile, side, expectedCover, target, expectedStack);
        // 原生 detach 返回物品并处理盖板生命周期，不在世界生成 EntityItem。
        ItemStack returned = (ItemStack) call(shutterRemoval.detach, tile, side);
        if (!matchesReturn(expectedStack, returned)) throw new IOException("快门实际原生退料与拆前预检不符");
        return returned;
    }

    void finishShutterRemoval(TileEntity tile, ForgeDirection side, SemanticValue target) throws IOException {
        if (shutterRemoval == null || side == null || side == ForgeDirection.UNKNOWN) throw gap("管道拆除侧缺少有效入口");
        Object meta = requireCurrentPipe(tile, target);
        Object currentCover = call(shutterRemoval.atSide, tile, side);
        if (currentCover == null || Boolean.TRUE.equals(call(shutterRemoval.valid, currentCover)))
            throw new IOException("快门原生拆除后该侧未读回为空");
        if (meta.getClass() == cable && (wantedConnections(target) & side.flag) != 0) graph.releaseEmptyCableSide(tile, side);
        afterApply(tile);
        requireCurrentPipe(tile, target);
    }

    private Object requireCurrentPipe(TileEntity tile, SemanticValue target) throws IOException {
        if (tile == null || tile.getClass() != base) throw gap("快门拆除只支持原生管道载体");
        requireWorld(tile);
        Object meta = carrier(tile, false);
        connections(tile, meta, target);
        return meta;
    }

    private static boolean matchesReturn(ItemStack expected, ItemStack actual) {
        return expected != null && actual != null && expected.stackSize == 1 && ItemStack.areItemStacksEqual(expected, actual);
    }

    private static final class ShutterRemovalAbi {
        final Class<?> shutter;
        final Method atSide, valid, asItem, unify, detach, sidedRedstone;

        ShutterRemovalAbi(ClassLoader loader, Class<?> base) throws ReflectiveOperationException, IOException {
            Class<?> owner = nativeClass("gregtech.api.metatileentity.CoverableTileEntity", loader);
            Class<?> cover = nativeClass("gregtech.common.covers.Cover", loader);
            Class<?> unificator = nativeClass("gregtech.api.util.GTOreDictUnificator", loader);
            shutter = nativeClass("gregtech.common.covers.CoverShutter", loader);
            // 确切快门使用基类的无副作用拆除 hook 和无配置物品表示。
            method(shutter, "onCoverRemoval", cover.getName(), void.class);
            asItem = method(shutter, "asItemStack", cover.getName(), ItemStack.class);
            valid = method(shutter, "isValid", cover.getName(), boolean.class);
            atSide = method(base, "getCoverAtSide", owner.getName(), cover, ForgeDirection.class);
            detach = method(base, "detachCover", owner.getName(), ItemStack.class, ForgeDirection.class);
            sidedRedstone = method(base, "getSidedRedstoneMask", owner.getName(), byte.class);
            unify = staticMethod(unificator, "get", unificator.getName(), ItemStack.class, boolean.class, ItemStack.class);
        }
    }

    private static int wantedConnections(SemanticValue state) {
        return GregTechMetaState.bits(SemanticFields.get(state, "connections")) | SemanticFields.integer(state, "connection_flags", 0);
    }

    private void connections(TileEntity tile, Object meta, SemanticValue state) throws IOException {
        int wanted = wantedConnections(state);
        try {
            if ((baseConnections.getByte(tile) & 255) != wanted || (metaConnections.getByte(meta) & 255) != wanted)
                throw gap("管道连接掩码变化需要共同受理两端既存配置");
        } catch (IllegalAccessException failure) { throw gap("管道连接字段不可读取"); }
    }
    static void requireWorld(TileEntity tile) throws IOException {
        World world = tile.getWorldObj();
        if (world == null || world.isRemote || tile.isInvalid()
            || !world.getChunkProvider().chunkExists(tile.xCoord >> 4, tile.zCoord >> 4)
            || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile)
            throw gap("管道盖板刷新需要原世界中的同一现场TE");
    }
    private static void require(Method method, Class<?> owner, Class<?> result) throws NoSuchMethodException {
        if (method.getDeclaringClass() != owner || method.getReturnType() != result) throw new NoSuchMethodException(method.getName() + "声明或返回类型不符");
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
