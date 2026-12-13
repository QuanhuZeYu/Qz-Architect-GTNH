package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.call;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.method;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import org.apache.logging.log4j.LogManager;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** 生存新装和完整复原均在端点定型后重新定时；建图、供电和锁仍由 GT 自己处理。 */
public final class GregTechPowerUpdates {
    // GT 265 在年龄 > 20 且倒计时恰为 0 时建图。首轮邻居通知可将初值 30 改成 10，
    // 在年龄门槛前便越过零点；安装当场设置会被同一轮原生更新队列覆盖。
    private static final int WARMUP = 20;
    private static final int MAX_PENDING = 32768;
    private static final int PER_TICK = 256;
    private final Map<World, ArrayDeque<Endpoint>> queues = new IdentityHashMap<>();
    private final Method input, output, timer, delay, meta;

    GregTechPowerUpdates(Class<?> base) throws ReflectiveOperationException, IOException {
        String owner = base.getName();
        input = method(base, "isEnetInput", owner, boolean.class);
        output = method(base, "isEnetOutput", owner, boolean.class);
        timer = method(base, "getTimer", owner, long.class);
        delay = method(base, "setCableUpdateDelay", owner, void.class, int.class);
        meta = method(base, "getMetaTileEntity", owner, GregTechAbi.nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity"));
    }

    void register() {
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private boolean electrical(TileEntity tile) throws IOException {
        return (Boolean) call(input, tile) || (Boolean) call(output, tile);
    }

    void preflight(World world, TileEntity candidate) throws IOException {
        ArrayDeque<Endpoint> pending = queues.get(world);
        // 生存放置前尚无真实载体，不能在未挂载的原型上询问电气模式；满载时写前拒绝。
        if (pending != null && pending.size() >= MAX_PENDING && (candidate == null || electrical(candidate)))
            throw new ForgeBlockContent.HostEncodingGap("GT 供电端点待刷新队列已满");
    }

    void installed(TileEntity tile) throws IOException {
        if (!electrical(tile)) return;
        World world = tile.getWorldObj();
        preflight(world, tile);
        queues.computeIfAbsent(world, key -> new ArrayDeque<>())
            .addLast(new Endpoint(tile, call(meta, tile), world.getTotalWorldTime() + WARMUP));
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote) return;
        ArrayDeque<Endpoint> pending = queues.get(world);
        if (pending == null) return;
        long now = world.getTotalWorldTime();
        for (int i = 0; i < PER_TICK && !pending.isEmpty() && pending.peekFirst().due <= now; i++) {
            Endpoint endpoint = pending.removeFirst();
            TileEntity tile = endpoint.tile;
            if (tile.isInvalid() || tile.getWorldObj() != world || tile.xCoord != endpoint.x || tile.yCoord != endpoint.y
                || tile.zCoord != endpoint.z || !GregTechLoadedTiles.installed(tile)) continue;
            try {
                if (call(meta, tile) != endpoint.meta) continue;
                long age = (Long) call(timer, tile);
                // 实体可能晚于世界首刻开始工作。让下一次零点落在其自然可建图期内。
                int remaining = age >= WARMUP ? 1 : WARMUP - (int) age;
                call(delay, tile, remaining);
            } catch (IOException failure) {
                LogManager.getLogger(GregTechPowerUpdates.class).error("GT 电气端点重新定时失败，维度 "
                    + world.provider.dimensionId + " @ " + tile.xCoord + "," + tile.yCoord + "," + tile.zCoord, failure);
            }
        }
        if (pending.isEmpty()) queues.remove(world);
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (!event.world.isRemote) queues.remove(event.world);
    }

    private static final class Endpoint {
        final TileEntity tile;
        final Object meta;
        final int x, y, z;
        final long due;

        Endpoint(TileEntity tile, Object meta, long due) {
            this.tile = tile;
            this.meta = meta;
            this.x = tile.xCoord;
            this.y = tile.yCoord;
            this.z = tile.zCoord;
            this.due = due;
        }
    }
}
