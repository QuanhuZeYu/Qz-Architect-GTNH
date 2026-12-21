package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import static club.heiqi.qz_architect.core.content.SemanticFields.get;
import static club.heiqi.qz_architect.core.content.SemanticFields.integer;
import static club.heiqi.qz_architect.core.content.SemanticFields.text;
import static club.heiqi.qz_architect.core.content.SemanticFields.value;
import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.ForgeDirection;

import com.enderio.core.common.util.DyeColor;

import crazypants.enderio.conduit.ConnectionMode;
import crazypants.enderio.conduit.IConduit;
import crazypants.enderio.machine.RedstoneControlMode;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitKind;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** Ender IO 导管束的独立快照映射。捕获不构造原生导管；安装只向尚未入网的新管件写入逐项生成的配置。 */
final class ConduitCodec {
    private static final short VERSION = 1;
    private static final ForgeDirection[] SIDES = ForgeDirection.VALID_DIRECTIONS.clone();
    private static final ConnectionMode[] MODES = ConnectionMode.values();
    private static final RedstoneControlMode[] CONTROLS = RedstoneControlMode.values();

    private ConduitCodec() {}

    static SemanticValue read(ConduitCatalog catalog, NBTTagCompound data) throws HostEncodingGap {
        if (data == null || !ConduitCatalog.TILE_ID.equals(data.getString("id"))
            || !data.hasKey("nbtVersion", 2) || data.getShort("nbtVersion") != VERSION || !data.hasKey("conduits", 9))
            throw new HostEncodingGap("导管束缺少固定版本的原生实体资料");
        if (!"null".equals(data.getString("facadeId")) || data.hasKey("facadeType"))
            throw new HostEncodingGap("导管束伪装板需要独立材料与涂装能力");
        for (Object key : data.func_150296_c()) {
            if (!Arrays.asList("id", "x", "y", "z", "nbtVersion", "conduits", "facadeId", "facadeMeta").contains(key))
                throw new HostEncodingGap("导管束含未声明的附加部件");
        }
        NBTTagList entries = (NBTTagList) data.getTag("conduits");
        if (entries.tagCount() == 0 || entries.tagCount() > ConduitSemantics.MAX_FAMILIES || entries.func_150303_d() != 10)
            throw new HostEncodingGap("导管束管件数量或类型无效");
        Map<String, SemanticValue> pipes = new TreeMap<>();
        Map<String, SemanticValue> links = new TreeMap<>();
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            String type = entry.getString("conduitType");
            ConduitCatalog.Binding binding = catalog.source(type);
            ConduitKind kind = binding.kind;
            if (pipes.containsKey(kind.family) || !entry.hasKey("conduit", 10))
                throw new HostEncodingGap("导管束包含重复管位或缺失管件配置");
            NBTTagCompound body = entry.getCompoundTag("conduit");
            int damage = binding.damage(type, body);
            links.put(kind.family, connections(body));
            pipes.put(kind.family, pipe(kind, damage, body));
        }
        SemanticValue state = SemanticValue.properties(
            property("block_entity", SemanticValue.bool(true)),
            property("semantic_complete", SemanticValue.bool(true)),
            property("conduits", value(pipes)),
            property("relations", SemanticValue.properties(property("conduits", value(links)))));
        String problem = ConduitSemantics.problem(state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        return state;
    }

    private static SemanticValue connections(NBTTagCompound body) throws HostEncodingGap {
        int connected = directions(body, "connections");
        int external = directions(body, "externalConnections");
        Map<String, SemanticValue> links = new TreeMap<>();
        for (ForgeDirection side : SIDES) {
            String link = (connected & side.flag) != 0 ? "conduit" : (external & side.flag) != 0 ? "external" : "none";
            links.put(name(side), SemanticValue.text(link));
        }
        return value(links);
    }

    private static int directions(NBTTagCompound body, String key) throws HostEncodingGap {
        int[] directions = body.getIntArray(key);
        if (!body.hasKey(key, 11) || directions.length > SIDES.length) throw new HostEncodingGap("导管邻接方向集合无效");
        int mask = 0;
        for (int direction : directions) {
            if (direction < 0 || direction >= SIDES.length || (mask & SIDES[direction].flag) != 0)
                throw new HostEncodingGap("导管邻接方向越界或重复");
            mask |= SIDES[direction].flag;
        }
        return mask;
    }

    private static SemanticValue pipe(ConduitKind kind, int damage, NBTTagCompound body) throws HostEncodingGap {
        Map<String, SemanticValue> pipe = new TreeMap<>();
        pipe.put("item", SemanticValue.text(kind.item));
        pipe.put("damage", SemanticValue.intValue(damage));
        if (kind == ConduitKind.REDSTONE && damage == 1) pipe.put("switch_on", SemanticValue.bool(flag(body, "switchOn")));
        if (kind == ConduitKind.FLUID && !kind.channels(damage))
            pipe.put("locked_fluid", SemanticValue.text(ConduitFluids.lock(body)));
        int roundRobin = 0;
        if (kind == ConduitKind.FLUID && kind.channels(damage)) {
            roundRobin = number(body, "roundRobin", 3, 63);
            if ((roundRobin & ~63) != 0) throw new HostEncodingGap("流体轮询含未知方向");
        }
        Map<String, SemanticValue> faces = new TreeMap<>();
        for (ForgeDirection side : SIDES) {
            Map<String, SemanticValue> face = new TreeMap<>();
            String suffix = "." + side.name();
            ConnectionMode mode = mode(body, kind, damage, side, face);
            face.put("mode", SemanticValue.text(name(mode)));
            if (kind.extractor()) {
                int control = number(body, (kind.power() ? "pRsMode" : "extRM") + suffix, 2,
                    (kind.power() ? RedstoneControlMode.IGNORE : RedstoneControlMode.ON).ordinal());
                if (control < 0 || control >= CONTROLS.length) throw new HostEncodingGap("导管红石控制模式无效");
                face.put("redstone_mode", SemanticValue.text(name(CONTROLS[control])));
                face.put("redstone_color", color(body, (kind.power() ? "pRsCol" : "extSC") + suffix, DyeColor.RED));
            }
            if (kind.channels(damage)) {
                face.put("input_color", color(body, "inSC" + suffix, DyeColor.GREEN));
                face.put("output_color", color(body, "outSC" + suffix, DyeColor.GREEN));
                if (kind == ConduitKind.ITEM) {
                    rejectUpgrades(body, suffix);
                    face.put("priority", SemanticValue.intValue(number(body, "priority" + suffix, 3, 0)));
                    face.put("self_feed", SemanticValue.bool(flag(body, "selfFeed" + suffix)));
                    face.put("round_robin", SemanticValue.bool(flag(body, "roundRobin" + suffix)));
                } else {
                    face.put("round_robin", SemanticValue.bool((roundRobin & side.flag) != 0));
                    face.put("input_filter", ConduitFluids.filter(body, "inFilts" + suffix));
                    face.put("output_filter", ConduitFluids.filter(body, "outFilts" + suffix));
                }
            }
            faces.put(name(side), value(face));
        }
        pipe.put("faces", value(faces));
        return value(pipe);
    }

    private static ConnectionMode mode(NBTTagCompound body, ConduitKind kind, int damage, ForgeDirection side,
        Map<String, SemanticValue> face) throws HostEncodingGap {
        boolean insulated = kind.insulated(damage);
        ConnectionMode defaultMode = kind == ConduitKind.ITEM || kind == ConduitKind.FLUID ? ConnectionMode.INPUT
            : insulated ? ConnectionMode.NOT_SET : ConnectionMode.IN_OUT;
        int mode = slot(body, "conModes", side, defaultMode.ordinal());
        if (mode < 0 || mode >= MODES.length) throw new HostEncodingGap("导管连接模式无效");
        if (insulated || kind == ConduitKind.OC) {
            int color = slot(body, "signalColors", side, -1);
            if (color == -1) color = (insulated ? DyeColor.RED : DyeColor.SILVER).ordinal();
            face.put("signal_color", SemanticValue.intValue(color));
        }
        if (insulated) {
            int forced = slot(body, "forcedConnections", side, -1);
            int strong = slot(body, "signalStrengths", side, 0);
            if (forced < -1 || forced >= MODES.length || strong < 0 || strong > 1)
                throw new HostEncodingGap("绝缘红石导管强制模式或输出强度无效");
            face.put("forced", SemanticValue.text(forced == -1 ? "not_set" : name(MODES[forced])));
            face.put("strong", SemanticValue.bool(strong == 1));
            // 原生随外部方块的加入与移除切换 IN_OUT / NOT_SET，只有强制面才是独立开关。
            if (forced == -1 && MODES[mode] == ConnectionMode.IN_OUT) return ConnectionMode.NOT_SET;
        }
        return MODES[mode];
    }

    private static void rejectUpgrades(NBTTagCompound body, String suffix) throws HostEncodingGap {
        if (body.hasKey("speedUpgrades" + suffix) || body.hasKey("functionUpgrades" + suffix)
            || body.hasKey("inputFilterUpgrades" + suffix) || body.hasKey("outputFilterUpgrades" + suffix)
            || body.hasKey("inFilts" + suffix) || body.hasKey("outFilts" + suffix))
            throw new HostEncodingGap("物品导管的升级件与过滤器需要独立材料及配置能力");
    }

    private static int slot(NBTTagCompound body, String key, ForgeDirection side, int fallback) throws HostEncodingGap {
        if (!body.hasKey(key)) return fallback;
        byte[] array = body.getByteArray(key);
        if (array.length != SIDES.length) throw new HostEncodingGap("导管配置需要完整六面数组：" + key);
        return array[side.ordinal()];
    }

    private static SemanticValue color(NBTTagCompound body, String key, DyeColor fallback) throws HostEncodingGap {
        return SemanticValue.intValue(number(body, key, 2, fallback.ordinal()));
    }

    static boolean flag(NBTTagCompound data, String key) throws HostEncodingGap {
        int bit = number(data, key, 1, 0);
        if (bit != 0 && bit != 1) throw new HostEncodingGap("导管开关值无效：" + key);
        return bit == 1;
    }

    private static int number(NBTTagCompound data, String key, int type, int fallback) throws HostEncodingGap {
        if (!data.hasKey(key)) return fallback;
        if (!data.hasKey(key, type)) throw new HostEncodingGap("导管字段类型错误：" + key);
        return data.getInteger(key);
    }

    static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    static void configure(IConduit fresh, ConduitKind kind, int damage, SemanticValue pipe, int isolated)
        throws HostEncodingGap {
        NBTTagCompound body = new NBTTagCompound();
        // ME 工厂已按当前真实玩家生成归属；绝不取来源的 playerID。其余类型从空配置开始。
        if (kind == ConduitKind.ME) fresh.writeToNBT(body);
        if (kind.power()) body.setShort("subtype", (short) damage);
        if (kind == ConduitKind.REDSTONE && damage == 1) body.setBoolean("switchOn", SemanticFields.flag(pipe, "switch_on"));
        if (kind == ConduitKind.FLUID && !kind.channels(damage)) ConduitFluids.writeLock(body, text(pipe, "locked_fluid"));
        byte[] modes = new byte[SIDES.length];
        byte[] forced = new byte[SIDES.length];
        byte[] colors = new byte[SIDES.length];
        byte[] strengths = new byte[SIDES.length];
        int roundRobin = 0;
        for (ForgeDirection side : SIDES) {
            SemanticValue face = get(get(pipe, "faces"), name(side));
            int index = side.ordinal();
            String suffix = "." + side.name();
            // 尚未挂载时调用 OC 的 setConnectionMode 会访问世界；临时隔离只编码在这份新配置里。
            modes[index] = (isolated & side.flag) == 0 ? mode(text(face, "mode")) : (byte) ConnectionMode.DISABLED.ordinal();
            if (kind.extractor()) {
                RedstoneControlMode control = RedstoneControlMode.valueOf(text(face, "redstone_mode").toUpperCase(Locale.ROOT));
                body.setShort((kind.power() ? "pRsMode" : "extRM") + suffix, (short) control.ordinal());
                body.setShort((kind.power() ? "pRsCol" : "extSC") + suffix, (short) integer(face, "redstone_color", -1));
            }
            if (kind.channels(damage)) {
                body.setShort("inSC" + suffix, (short) integer(face, "input_color", -1));
                body.setShort("outSC" + suffix, (short) integer(face, "output_color", -1));
                boolean round = SemanticFields.flag(face, "round_robin");
                if (kind == ConduitKind.ITEM) {
                    body.setInteger("priority" + suffix, integer(face, "priority", 0));
                    body.setBoolean("selfFeed" + suffix, SemanticFields.flag(face, "self_feed"));
                    body.setBoolean("roundRobin" + suffix, round);
                } else {
                    if (round) roundRobin |= side.flag;
                    ConduitFluids.writeFilter(body, "inFilts" + suffix, get(face, "input_filter"));
                    ConduitFluids.writeFilter(body, "outFilts" + suffix, get(face, "output_filter"));
                }
            }
            if (kind.insulated(damage) || kind == ConduitKind.OC) colors[index] = (byte) integer(face, "signal_color", -1);
            if (kind.insulated(damage)) {
                String force = text(face, "forced");
                forced[index] = "not_set".equals(force) ? (byte) -1 : mode(force);
                strengths[index] = (byte) (SemanticFields.flag(face, "strong") ? 1 : 0);
            }
        }
        body.setByteArray("conModes", modes);
        if (kind == ConduitKind.FLUID && kind.channels(damage)) body.setInteger("roundRobin", roundRobin);
        if (kind.insulated(damage) || kind == ConduitKind.OC) body.setByteArray("signalColors", colors);
        if (kind.insulated(damage)) {
            body.setByteArray("forcedConnections", forced);
            body.setByteArray("signalStrengths", strengths);
        }
        fresh.readFromNBT(body, VERSION);
    }

    private static byte mode(String value) {
        return (byte) ConnectionMode.valueOf(value.toUpperCase(Locale.ROOT)).ordinal();
    }
}
