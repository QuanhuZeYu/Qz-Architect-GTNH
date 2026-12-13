package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChannel;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.SavedTileSurvey;

/** GT 的信号表不登记接收器。以各维度载体为端点，在首次遇到相关盖板时才调查。 */
final class GregTechChannelSurvey implements ForgeCaptureSource.Connections {
    private static final String LINKS = "gregtech:channel_links";
    private final GregTechCoverContent.Snapshot covers;
    private final WorldServer source;
    private final CaptureRequest area;
    private final GregTechChannelArea selection;
    private final BitSet occupied;
    private final List<Endpoint> pending = new ArrayList<>();
    private Census census;
    private WorldServer[] worlds;
    private Iterator<?> tiles;
    private int dimension, nextGroup, unconfirmed;
    private CompletableFuture<Void> saved;
    private boolean complete;

    // 捕获调查按选区证明闭环；施工调查必须包含目标框内的所有存量地址。
    GregTechChannelSurvey(GregTechCoverContent.Snapshot covers, WorldServer source, CaptureRequest area) {
        this.covers = covers;
        this.source = source;
        this.area = area;
        selection = area == null ? null : new GregTechChannelArea(source, area);
        occupied = area == null ? new BitSet() : null;
    }

    @Override public boolean ready(TileEntity tile, NBTTagCompound tag, long deadline, long availableBytes) {
        if (complete) return true;
        if (census == null && (!tag.hasKey("gt.covers", 9) || !hasChannels(tag.getTagList("gt.covers", 10)))) return true;
        return advance(deadline, availableBytes);
    }

    boolean available(int frequency) {
        return complete && census != null && !occupied.get(frequency);
    }

    boolean advance(long deadline, long availableBytes) {
        if (complete) return true;
        try {
            if (census == null) {
                Path root = source.getSaveHandler().getWorldDirectory().toPath();
                String folder = source.provider.getSaveFolder();
                census = new Census(covers, area, root, folder == null ? root : root.resolve(folder), availableBytes, occupied);
            }
            if (saved == null) {
                if (selection != null && !selection.scan(deadline, tile -> observe(tile, true))) return false;
                // 后台只读固定表与存盘。调查结束后再从宿主取活动的外部端点。
                saved = CompletableFuture.runAsync(census::checkSaved);
            }
            if (!saved.isDone()) return false;
            saved.join();
            if (!live(deadline)) return false;
        } catch (IOException | RuntimeException failure) {
            org.apache.logging.log4j.LogManager.getLogger(GregTechChannelSurvey.class)
                .warn(occupied == null ? "无法确认频道边界，本次捕获仅保留端点和非频道设置" : "无法确认目标存档的传统无线频道占用", failure);
            if (selection != null) selection.close();
            census = null;
        }
        worlds = null;
        tiles = null;
        complete = true;
        return true;
    }

    private boolean hasChannels(NBTTagList list) {
        for (int i = 0; i < list.tagCount(); i++) {
            if (covers.channelProfile(list.getCompoundTagAt(i).getInteger("id")) != null) return true;
        }
        return false;
    }

    private boolean live(long deadline) throws IOException {
        if (worlds == null) worlds = DimensionManager.getWorlds();
        while (dimension < worlds.length) {
            WorldServer world = worlds[dimension];
            // 列表在时间片之间发生结构变更时让调查失效，不能按旧下标越过端点。
            if (tiles == null) tiles = world.loadedTileEntityList.iterator();
            while (tiles.hasNext()) {
                if (System.nanoTime() >= deadline) return false;
                TileEntity tile = (TileEntity) tiles.next();
                if (area != null && source == world && GregTechChannelArea.contains(area, tile.xCoord, tile.yCoord, tile.zCoord)) continue;
                observe(tile, false);
            }
            tiles = null;
            dimension++;
        }
        return true;
    }

    private void observe(TileEntity tile, boolean inside) throws IOException {
        if (tile.isInvalid() || !GregTechCoverContent.isCarrier(tile)) return;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            SemanticValue cover = covers.observeChannel(tile, side);
            if (cover == null) continue;
            String profile = SemanticFields.text(cover, "profile");
            GregTechChannel network = GregTechChannel.network(profile);
            SemanticValue config = SemanticFields.get(cover, "configuration");
            if (occupied != null) {
                if (network == GregTechChannel.LEGACY) occupied.set(GregTechLegacyChannels.frequency(config));
                continue;
            }
            String address = address(network, config, owner(tile, network, config));
            if (address == null) continue;
            if (inside) census.record(address, tile, side.ordinal(), network.sends(profile, config));
            else census.groups.remove(address);
        }
    }

    private static String owner(TileEntity tile, GregTechChannel network, SemanticValue config) throws IOException {
        if (network != GregTechChannel.ENDER_FLUID || !SemanticFields.flag(config, "private_channel")) return "";
        Object owner = GregTechCoverContent.invoke(tile, "getOwnerUuid", new Class<?>[0]);
        return owner == null ? "" : owner.toString();
    }

    private static String address(GregTechChannel network, SemanticValue config, String owner) throws IOException {
        boolean restricted = SemanticFields.flag(config, "private_channel");
        if (network == GregTechChannel.LEGACY) {
            return "legacy:" + restricted + ":" + SemanticFields.integer(config, "frequency", -1);
        }
        if (network == GregTechChannel.WIRELESS) {
            String channel = SemanticFields.text(config, "channel");
            return "wireless:" + SemanticFields.text(config, "owner") + ":" + channel;
        }
        String channel = SemanticFields.text(config, "frequency");
        if (channel.isEmpty()) return null;
        if (restricted && owner.isEmpty()) throw new IOException("末影流体私有端点缺少归属");
        return "ender:" + (restricted ? owner : "") + ":" + channel;
    }

    @Override public SemanticValue capture(TileEntity tile, NBTTagCompound source, SemanticValue observations)
        throws IOException {
        pending.clear();
        if (!source.hasKey("gt.covers", 9)) return observations;
        NBTTagList list = source.getTagList("gt.covers", 10);
        if (!hasChannels(list)) return observations;
        // 第三方 writeToNBT 可能复用子树，只改独立副本；两份来源附件也不能带走原地址。
        list = (NBTTagList) list.copy();
        source.setTag("gt.covers", list);
        SemanticValue links = null;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound cover = list.getCompoundTagAt(i);
            int id = cover.getInteger("id");
            GregTechChannel network = GregTechChannel.network(covers.channelProfile(id));
            if (network == null) continue;
            NBTBase data = cover.getTag("d");
            int side = cover.getByte("s");
            if (side < 0 || side >= GregTechCoverState.SIDES.size()) throw new IOException("频道盖板侧面无效");
            SemanticValue link = connection(tile, id, side, data, network);
            if (link != null) links = SemanticFields.with(links, GregTechCoverState.SIDES.get(side), link);
            clearAddress(cover, data, network);
        }
        return links == null ? observations : SemanticFields.with(observations, LINKS, links);
    }

    private static void clearAddress(NBTTagCompound cover, NBTBase data, GregTechChannel network) {
        NBTTagCompound body = data instanceof NBTTagCompound ? (NBTTagCompound) data : new NBTTagCompound();
        if (network == GregTechChannel.LEGACY) body.setInteger("frequency", 0);
        else body.setString("frequency", "");
        if (network == GregTechChannel.WIRELESS) body.removeTag("uuid");
        else body.setBoolean("privateChannel", false);
        cover.setTag("d", body);
    }

    private SemanticValue connection(TileEntity tile, int id, int side, NBTBase data, GregTechChannel network) throws IOException {
        if (census == null) return null;
        SemanticValue config = covers.channelConfiguration(id, data);
        Group group = census.groups.get(address(network, config, owner(tile, network, config)));
        if (group == null) return null;
        boolean sends = network.sends(covers.channelProfile(id), config);
        pending.add(new Endpoint(group, member(tile, side, sends)));
        if (group.number == 0) group.number = ++nextGroup;
        boolean restricted = network == GregTechChannel.WIRELESS ? !SemanticFields.text(config, "owner").isEmpty()
            : SemanticFields.flag(config, "private_channel");
        return GregTechChannel.link(group.number, restricted);
    }

    private static String member(TileEntity tile, int side, boolean sends) {
        return tile.xCoord + ":" + tile.yCoord + ":" + tile.zCoord + ":" + side + ":" + sends;
    }

    @Override public void accepted() throws IOException {
        for (Endpoint endpoint : pending) {
            Group group = endpoint.group;
            if (!group.started) {
                unconfirmed += group.members.size();
                group.started = true;
            }
            if (!group.members.remove(endpoint.member)) throw changed();
            unconfirmed--;
        }
        pending.clear();
    }

    @Override public void verify() throws IOException {
        if (unconfirmed != 0) throw changed();
    }

    private static IOException changed() {
        return new IOException("捕获期间频道端点有变化，请在连接稳定后重新捕获");
    }

    static SemanticValue attach(SemanticValue state, SemanticValue observations) {
        SemanticValue links = SemanticFields.get(observations, LINKS);
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (links == null || covers == null) return state;
        for (Map.Entry<String, SemanticValue> link : links.propertyValues().entrySet()) {
            SemanticValue cover = SemanticFields.get(covers, link.getKey());
            if (cover != null) covers = SemanticFields.with(covers, link.getKey(),
                SemanticFields.with(cover, GregTechChannel.LINK, link.getValue()));
        }
        return SemanticFields.with(state, "covers", covers);
    }

    @Override public void close() {
        if (census != null) census.active = false;
        if (selection != null) selection.close();
        pending.clear();
        worlds = null;
        tiles = null;
        census = null;
        saved = null;
    }

    private static final class Endpoint {
        final Group group;
        final String member;

        Endpoint(Group group, String member) {
            this.group = group;
            this.member = member;
        }
    }

    private static final class Group {
        final Set<String> members = new HashSet<>();
        boolean input, output, started;
        int number;
    }

    private static final class Census {
        final Map<String, Group> groups = new HashMap<>();
        final GregTechCoverContent.Snapshot covers;
        final CaptureRequest area;
        final BitSet occupied;
        final Path root, directory;
        long remaining;
        volatile boolean active = true;

        Census(GregTechCoverContent.Snapshot covers, CaptureRequest area, Path root, Path directory, long available,
            BitSet occupied) {
            this.covers = covers;
            this.area = area;
            this.occupied = occupied;
            this.root = root;
            this.directory = directory;
            remaining = Math.min(4L * 1024 * 1024, available);
        }

        void record(String address, TileEntity tile, int side, boolean sends) throws IOException {
            Group group = groups.get(address);
            remaining -= 256L;
            if (group == null) {
                remaining -= 448L + 2L * address.length();
                if (groups.size() >= GregTechChannel.MAX_GROUP) throw new IOException("频道组数超过地址上限");
                group = new Group();
                groups.put(address, group);
            }
            if (remaining < 0) throw new IOException("频道端点调查超过持有额度");
            group.members.add(member(tile, side, sends));
            if (sends) group.output = true;
            else group.input = true;
        }

        void checkSaved() {
            // 存盘只提供反证；仅靠旧区块中的一端不能证明现在仍有收发双方。
            groups.values().removeIf(group -> !group.input || !group.output);
            if (occupied == null && groups.isEmpty()) return;
            try {
                SavedTileSurvey.scan(root, () -> active, this::exclude);
            } catch (IOException failure) {
                throw new CompletionException(failure);
            }
        }

        private void exclude(Path dimension, NBTTagCompound tile) {
            if (!tile.hasKey("gt.covers", 9)) return;
            if (area != null && dimension.equals(directory)
                && GregTechChannelArea.contains(area, tile.getInteger("x"), tile.getInteger("y"), tile.getInteger("z"))) return;
            NBTTagList list = tile.getTagList("gt.covers", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound entry = list.getCompoundTagAt(i);
                int id = entry.getInteger("id");
                GregTechChannel network = GregTechChannel.network(covers.channelProfile(id));
                if (network == null || occupied != null && network != GregTechChannel.LEGACY) continue;
                try {
                    SemanticValue config = covers.channelConfiguration(id, entry.getTag("d"));
                    if (occupied != null) occupied.set(GregTechLegacyChannels.frequency(config));
                    else groups.remove(address(network, config, tile.getString("mOwnerUuid")));
                } catch (IOException failure) {
                    throw new CompletionException(failure);
                }
            }
        }
    }
}
