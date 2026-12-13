package club.heiqi.qz_architect.gtnh.forge.content.enderio.channel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

import org.apache.logging.log4j.LogManager;

import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.ChannelLinks;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.ChannelArea;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.SavedTileSurvey;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.machine.transceiver.Channel;
import crazypants.enderio.machine.transceiver.ServerChannelRegister;
import crazypants.enderio.machine.transceiver.TileTransceiver;

/** 注册表只证明频道存在。按选区现存的不同机器证明收发闭环，再以各维度存盘和活动端点排除外连。 */
final class TransceiverSurvey implements ForgeCaptureSource.Connections {
    static final String FACTS = "enderio:transceiver";
    private final WorldServer world;
    private final CaptureRequest area;
    private final ChannelArea selection;
    private final Map<Group, Integer> pending = new HashMap<>();
    private Census census;
    private CompletableFuture<Void> saved;
    private WorldServer[] worlds;
    private Iterator<?> tiles;
    private int dimension;
    private boolean complete;
    private int nextGroup;
    private String position;
    private int outstanding;

    TransceiverSurvey(WorldServer world, CaptureRequest area) {
        this.world = world;
        this.area = area;
        selection = new ChannelArea(world, area);
    }

    @Override
    public boolean ready(TileEntity tile, NBTTagCompound source, long deadline, long availableBytes) {
        if (complete) return true;
        if (census == null && source.getTagList("sendChannels", 10).tagCount() == 0
            && source.getTagList("recieveChannels", 10).tagCount() == 0) return true;
        try {
            if (census == null) {
                Path root = world.getSaveHandler().getWorldDirectory().toPath();
                String folder = world.provider.getSaveFolder();
                census = new Census(area, root, folder == null ? root : root.resolve(folder), availableBytes);
            }
            if (saved == null) {
                if (!selection.scan(deadline, candidate -> inspect(candidate, true))) return false;
                // 后台持有纯地址表和路径，不访问世界、原生注册表或 UserIdent 的玩家缓存。
                saved = CompletableFuture.runAsync(census::excludeSaved);
            }
            if (!saved.isDone()) return false;
            saved.join();
            if (!census.groups.isEmpty() && !excludeLive(deadline)) return false;
        } catch (IOException | RuntimeException uncertain) {
            // 地址和玩家名不能随异常文本进入日志。没有完整反证范围时宁可不保留连接。
            LogManager.getLogger(TransceiverSurvey.class).warn("无法确认收发器频道边界，仅保留机器配置：{}",
                uncertain.getClass().getSimpleName());
            close();
        }
        worlds = null;
        tiles = null;
        complete = true;
        return true;
    }

    private boolean excludeLive(long deadline) throws IOException {
        if (worlds == null) worlds = DimensionManager.getWorlds();
        while (dimension < worlds.length) {
            WorldServer current = worlds[dimension];
            if (tiles == null) tiles = current.loadedTileEntityList.iterator();
            while (tiles.hasNext()) {
                if (System.nanoTime() >= deadline) return false;
                TileEntity tile = (TileEntity) tiles.next();
                if (current == world && ChannelArea.contains(area, tile.xCoord, tile.yCoord, tile.zCoord)) continue;
                inspect(tile, false);
            }
            tiles = null;
            dimension++;
        }
        return true;
    }

    private void inspect(TileEntity candidate, boolean inside) throws IOException {
        if (!(candidate instanceof TileTransceiver) || candidate.isInvalid()) return;
        TileTransceiver tile = (TileTransceiver) candidate;
        boolean usable = inside && suitable(tile);
        String member = position(tile);
        TransceiverChannels.visit(tile, (channel, port) -> {
            if (port.restricted && !channel.getUser().getUUID().equals(area.owner)) return;
            String key = key(channel);
            if (inside) {
                boolean registered = ServerChannelRegister.instance.getChannelsForType(channel.getType()).contains(channel);
                census.record(key, member, port.send, registered && usable);
            } else {
                census.groups.remove(key);
            }
        });
    }

    private static boolean suitable(TileTransceiver tile) throws IOException {
        if (tile.getClass() != TileTransceiver.class) return false;
        try {
            return TransceiverSemantics.problem(TransceiverCodec.configuration(tile)).isEmpty();
        } catch (HostEncodingGap missing) {
            return false;
        }
    }

    private static String position(TileEntity tile) {
        return tile.xCoord + ":" + tile.yCoord + ":" + tile.zCoord;
    }

    private static String key(Channel channel) {
        return key(channel.getType().ordinal(), channel.isPublic(), channel.getName());
    }

    // 私有域已在宿主按捕获者筛选；同名公开频道及不同介质必须仍是不同组。
    private static String key(int type, boolean shared, String name) {
        return type + (shared ? ":public:" : ":private:") + name;
    }

    @Override
    public SemanticValue capture(TileEntity tile, NBTTagCompound source, SemanticValue observations) throws IOException {
        // 先于普通、创造两套附件分流清空整机资料，包括物品、能量、在途矿车、过滤器类名与原地址。
        source.func_150296_c().clear();
        source.setString("id", TransceiverContent.TILE_ID);
        pending.clear();
        position = position(tile);
        SemanticValue state;
        try {
            if (tile.getClass() != TileTransceiver.class) throw new HostEncodingGap("收发器原生实体类型不符");
            TileTransceiver current = (TileTransceiver) tile;
            state = TransceiverCodec.configuration(current);
            if (census != null && !census.groups.isEmpty()) state = attach(current, state);
        } catch (HostEncodingGap missing) {
            pending.clear();
            state = TransceiverCodec.gap(missing.getMessage());
        }
        return SemanticFields.with(observations, FACTS, state);
    }

    private SemanticValue attach(TileTransceiver tile, SemanticValue state) throws IOException {
        ChannelLinks.Builder links = new ChannelLinks.Builder();
        TransceiverChannels.visit(tile, (channel, port) -> {
            if (port.restricted && !channel.getUser().getUUID().equals(area.owner)) return;
            Group group = census.groups.get(key(channel));
            if (group == null) return;
            if (!ServerChannelRegister.instance.getChannelsForType(channel.getType()).contains(channel)) throw changed();
            if (group.number == 0) group.number = ++nextGroup;
            pending.merge(group, role(port.send), (old, next) -> old | next);
            links.add(channel.getType().name(), port, group.number);
        });
        return SemanticFields.with(state, ChannelLinks.LINKS, links.value());
    }

    @Override
    public void accepted() throws IOException {
        // 只有批次成功持有该格后才核销；同格双向收发是一个成员，必须同时核对两个角色。
        for (Map.Entry<Group, Integer> entry : pending.entrySet()) {
            Group group = entry.getKey();
            if (!group.started) {
                outstanding += group.members.size();
                group.started = true;
            }
            if (!entry.getValue().equals(group.members.remove(position))) throw changed();
            outstanding--;
        }
        pending.clear();
    }

    @Override
    public void verify() throws IOException {
        if (outstanding != 0) throw changed();
    }

    private static IOException changed() {
        return new IOException("捕获期间收发器端点或频道已变化，请在网络稳定后重新捕获");
    }

    @Override
    public void close() {
        if (census != null) census.active = false;
        selection.close();
        pending.clear();
        census = null;
        saved = null;
        worlds = null;
        tiles = null;
    }

    private static int role(boolean send) {
        return send ? 1 : 2;
    }

    private static final class Group {
        final Map<String, Integer> members = new HashMap<>();
        int roles;
        int number;
        boolean invalid;
        boolean started;
    }

    private static final class Census {
        final Map<String, Group> groups = new HashMap<>();
        final CaptureRequest area;
        final Path root;
        final Path directory;
        volatile boolean active = true;
        long remaining;

        Census(CaptureRequest area, Path root, Path directory, long available) {
            this.area = area;
            this.root = root;
            this.directory = directory;
            remaining = Math.min(4L * 1024 * 1024, available);
        }

        void record(String key, String position, boolean send, boolean usable) throws IOException {
            Group group = groups.get(key);
            remaining -= 256L;
            if (group == null) remaining -= 448L + 2L * key.length();
            if (remaining < 0) throw new IOException("收发器关系调查超过持有额度");
            if (group == null) {
                group = new Group();
                groups.put(key, group);
            }
            group.invalid |= !usable;
            group.roles |= role(send);
            group.members.merge(position, role(send), (old, next) -> old | next);
        }

        void excludeSaved() {
            groups.values().removeIf(group -> group.invalid || group.roles != 3 || group.members.size() < 2);
            if (groups.isEmpty()) return;
            try {
                SavedTileSurvey.scan(root, () -> active, this::exclude);
            } catch (IOException failure) {
                throw new CompletionException(failure);
            }
        }

        private void exclude(Path dimension, NBTTagCompound tile) {
            if (!TransceiverContent.TILE_ID.equals(tile.getString("id"))) return;
            if (directory.equals(dimension) && ChannelArea.contains(area, tile.getInteger("x"),
                tile.getInteger("y"), tile.getInteger("z"))) return;
            exclude(tile, "sendChannels");
            exclude(tile, "recieveChannels");
        }

        private void exclude(NBTTagCompound tile, String field) {
            if (!tile.hasKey(field)) return;
            if (!tile.hasKey(field, 9)) throw new IllegalArgumentException("收发器存盘频道列表类型不符");
            NBTTagList list = (NBTTagList) tile.getTag(field);
            if (list.tagCount() != 0 && list.func_150303_d() != 10) throw new IllegalArgumentException("收发器存盘频道类型不符");
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound channel = list.getCompoundTagAt(i);
                String name = channel.getString("name").trim();
                int type = channel.getShort("type");
                if (name.isEmpty() || !channel.hasKey("type", 2)) throw new IllegalArgumentException("收发器存盘频道缺少身份");
                String uuid = channel.getString("user.uuid");
                String login = channel.getString("user.login");
                if (channel.hasKey("user")) {
                    // 旧字段可能需要查询玩家缓存，后台只作保守排除。
                    groups.remove(key(type, true, name));
                    groups.remove(key(type, false, name));
                } else if ("nobody".equals(uuid) || uuid.isEmpty() && login.isEmpty()) {
                    groups.remove(key(type, true, name));
                } else {
                    UUID owner = uuid.isEmpty() ? UUID.nameUUIDFromBytes(("OfflinePlayer:" + login)
                        .getBytes(StandardCharsets.UTF_8)) : UUID.fromString(uuid);
                    if (owner.equals(area.owner)) groups.remove(key(type, false, name));
                }
            }
        }
    }
}
