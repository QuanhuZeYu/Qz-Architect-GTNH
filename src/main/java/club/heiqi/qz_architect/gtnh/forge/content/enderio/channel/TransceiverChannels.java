package club.heiqi.qz_architect.gtnh.forge.content.enderio.channel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import com.mojang.authlib.GameProfile;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.ChannelLinks;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.ChannelLinks.Port;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.machine.transceiver.Channel;
import crazypants.enderio.machine.transceiver.ChannelType;
import crazypants.enderio.machine.transceiver.PacketAddRemoveChannel;
import crazypants.enderio.machine.transceiver.ServerChannelRegister;
import crazypants.enderio.machine.transceiver.TileTransceiver;
import crazypants.enderio.network.PacketHandler;

/** 只注册由实例派生的新网络。解绑仅移除本机收发端口，不删除世界中其他机器使用的频道。 */
final class TransceiverChannels {
    private static final Pattern ADDRESS = Pattern.compile("qz-([A-Za-z0-9_-]{22})-([a-z0-9]{1,6})");
    private static final boolean[] DIRECTIONS = { true, false };

    private TransceiverChannels() {}

    interface Visitor {
        void accept(Channel channel, Port port) throws IOException;
    }

    private static Set<Channel> channels(TileTransceiver tile, ChannelType type, boolean send) {
        return send ? tile.getSendChannels(type) : tile.getRecieveChannels(type);
    }

    static void visit(TileTransceiver tile, Visitor visitor) throws IOException {
        for (ChannelType type : ChannelType.values()) {
            for (boolean send : DIRECTIONS) {
                for (Channel channel : channels(tile, type, send)) {
                    if (channel.getType() != type || channel.getName() == null || channel.getUser() == null) {
                        throw new HostEncodingGap("收发器原生频道身份不完整");
                    }
                    if (channel.isPublic()) visitor.accept(channel, send ? Port.PUBLIC_SEND : Port.PUBLIC_RECEIVE);
                    else visitor.accept(channel, send ? Port.PRIVATE_SEND : Port.PRIVATE_RECEIVE);
                }
            }
        }
    }

    static GameProfile profile(World world, UUID actor, SemanticValue state) throws HostEncodingGap {
        String restricted = SemanticFields.text(state, ChannelLinks.PRIVATE_KEY);
        if (restricted == null) return null;
        String scope = SemanticFields.text(state, ChannelLinks.SCOPE);
        if (actor == null || !restricted.equals(ChannelLinks.privateKey(scope, actor))) {
            throw new HostEncodingGap("收发器私有频道须由当前实例所有者施工");
        }
        for (Object entry : world.playerEntities) {
            if (!(entry instanceof EntityPlayerMP) || entry instanceof FakePlayer) continue;
            EntityPlayerMP player = (EntityPlayerMP) entry;
            if (player.worldObj == world && !player.isDead && actor.equals(player.getUniqueID())
                && actor.equals(player.getGameProfile().getId())) return player.getGameProfile();
        }
        throw new HostEncodingGap("收发器私有频道需要当前世界的在线玩家");
    }

    static void checkOwner(TileTransceiver tile, UUID actor) throws IOException {
        visit(tile, (channel, port) -> {
            if (port.restricted && !channel.getUser().getUUID().equals(actor)) {
                throw new HostEncodingGap("不能改动其他玩家的私有收发端点");
            }
        });
    }

    static void apply(TileTransceiver tile, SemanticValue state, UUID actor) throws IOException {
        GameProfile player = profile(tile.getWorldObj(), actor, state);
        checkOwner(tile, actor);
        for (ChannelType type : ChannelType.values()) {
            for (Channel previous : new ArrayList<>(tile.getSendChannels(type))) tile.removeSendChanel(previous);
            for (Channel previous : new ArrayList<>(tile.getRecieveChannels(type))) tile.removeRecieveChanel(previous);
        }
        SemanticValue links = SemanticFields.get(state, ChannelLinks.LINKS);
        String scope = SemanticFields.text(state, ChannelLinks.SCOPE);
        for (Map.Entry<String, SemanticValue> entry : links.propertyValues().entrySet()) {
            ChannelType type = ChannelType.valueOf(entry.getKey());
            for (Map.Entry<String, SemanticValue> lane : entry.getValue().propertyValues().entrySet()) {
                Port port = Port.valueOf(lane.getKey());
                for (SemanticValue group : lane.getValue().list()) {
                    String name = ChannelLinks.address(scope, (int) group.bits());
                    Channel channel = port.restricted ? new Channel(name, player, type) : new Channel(name, type);
                    connect(tile, channel, port);
                }
            }
        }
    }

    private static void connect(TileTransceiver tile, Channel channel, Port port) throws IOException {
        ServerChannelRegister register = ServerChannelRegister.instance;
        // 首次原生更新会清除未登记的端口；新增须同时让在线客户端收到可选频道。
        if (!register.getChannelsForType(channel.getType()).contains(channel)) {
            register.addChannel(channel);
            if (!register.getChannelsForType(channel.getType()).contains(channel)) {
                throw new IOException("收发器频道未能登记");
            }
            PacketHandler.INSTANCE.sendToAll(new PacketAddRemoveChannel(channel, true));
        }
        if (port.send) tile.addSendChanel(channel);
        else tile.addRecieveChanel(channel);
    }

    /** 现场独立反解实例域和组号。外部网络只报告差异，不把名称、账号或原生 NBT 暴露给检查结果。 */
    static SemanticValue observe(TileTransceiver tile) throws IOException {
        SemanticValue state = TransceiverCodec.configuration(tile);
        Reading reading = new Reading();
        try {
            visit(tile, reading);
        } catch (HostEncodingGap foreign) {
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text(foreign.getMessage()));
        }
        if (reading.scope == null) return state;
        state = SemanticFields.with(state, ChannelLinks.LINKS, reading.links.value());
        state = SemanticFields.with(state, ChannelLinks.SCOPE, SemanticValue.text(reading.scope));
        if (reading.owner != null) {
            String key = ChannelLinks.privateKey(reading.scope, reading.owner);
            state = SemanticFields.with(state, ChannelLinks.PRIVATE_KEY, SemanticValue.text(key));
        }
        return state;
    }

    private static final class Reading implements Visitor {
        final ChannelLinks.Builder links = new ChannelLinks.Builder();
        String scope;
        UUID owner;
        int count;

        @Override
        public void accept(Channel channel, Port port) throws IOException {
            if (++count > TransceiverContent.MAX_PORTS) throw new HostEncodingGap("收发器频道超出现场观察额度");
            Matcher address = ADDRESS.matcher(channel.getName());
            if (!address.matches() || scope != null && !scope.equals(address.group(1))
                || !ServerChannelRegister.instance.getChannelsForType(channel.getType()).contains(channel)) {
                throw new HostEncodingGap("现场收发器连接到其他网络或存在未登记端口");
            }
            scope = address.group(1);
            int group;
            try {
                group = Integer.parseInt(address.group(2), Character.MAX_RADIX);
            } catch (NumberFormatException invalid) {
                throw new HostEncodingGap("现场收发器频道不属于实例域");
            }
            if (group <= 0 || !ChannelLinks.address(scope, group).equals(channel.getName())) {
                throw new HostEncodingGap("现场收发器频道不属于实例域");
            }
            if (port.restricted) {
                UUID current = channel.getUser().getUUID();
                if (owner != null && !owner.equals(current)) throw new HostEncodingGap("现场收发器存在不同的私有归属");
                owner = current;
            }
            links.add(channel.getType().name(), port, group);
        }
    }
}
