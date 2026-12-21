package club.heiqi.qz_architect.building.lighting;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 只交换灯体字段。电量、光节点、调度时间和现场红石信号均留在各自世界。 */
enum LampTags {
    PANEL(Lamp.PANEL, Arrays.asList("4.9.5-GTNH", "4.10.5-GTNH", "4.11.0-GTNH", "4.11.13-GTNH",
        "4.12.6-GTNH", "4.12.38-GTNH", "4.12.39-GTNH", "4.12.43-GTNH", "4.12.44-GTNH", "4.12.47-GTNH",
        "4.12.50-GTNH", "4.12.51-GTNH", "4.12.53-GTNH"),
        "mrtjp.projectred.illumination.BlockLamp",
        "mrtjp.projectred.illumination.TileLamp", "tile.projectred.illumination.lamp|0", "inv", "pow", "sched"),
    CHANDELIER(Lamp.CHANDELIER, "BlockChandelier"),
    TORCH(Lamp.TORCH, "BlockMagnumTorch"),
    DISC(Lamp.DISC, Arrays.asList("2.7.4", "2.7.6", "2.8.22", "2.8.24", "2.9.26", "2.9.27", "2.9.28",
        "2.10.30", "2.10.32", "2.10.44", "2.10.46", "2.10.48", "2.10.51", "2.10.55", "2.10.56"),
        "crazypants.enderio.machine.light.BlockElectricLight",
        "crazypants.enderio.machine.light.TileElectricLight", "blockElectricLightTileEntity",
        "face", "isInverted", "requiresPower", "isWireless", "storedEnergyRF", "lightNodes"),
    STRIP(Lamp.STRIP, true, "SmallElectricFloodlight", "SmallFloodlight", "teRotationState", "Energy", "storageEU"),
    ELECTRIC(Lamp.ELECTRIC, true, "ElectricFloodlight", "ElectricFloodlight", "Energy", "storageEU"),
    CARBON(Lamp.CARBON, true, "CarbonFloodlight", "CarbonFloodlight", "timeRemaining");

    final Lamp lamp;
    private final List<String> versions;
    final String blockClass, tileClass, id;
    private final Set<String> keys = new HashSet<>(Arrays.asList("x", "y", "z", "id"));

    LampTags(Lamp lamp, String block) {
        this(lamp, Collections.singletonList("1.2.12"), "com.rwtema.extrautils.block." + block,
            "com.rwtema.extrautils.tileentity.TileEntityAntiMobTorch", "TileEntityAntiMobTorch");
    }

    LampTags(Lamp lamp, boolean flood, String block, String tile, String... fields) {
        this(lamp, Arrays.asList("1.3.0", "1.4.2", "1.4.4", "1.4.6", "1.5.4", "1.5.6"),
            "de.keridos.floodlights.block.Block" + block,
            "de.keridos.floodlights.tileentity.TileEntity" + tile,
            "floodlights:" + lamp.identity.substring(lamp.identity.indexOf(':') + 1), fields);
        keys.addAll(Arrays.asList("teDirection", "teState", "teMode", "inverted", "color", "owner", "Items", "wasActive"));
    }

    LampTags(Lamp lamp, List<String> versions, String blockClass, String tileClass, String id, String... fields) {
        this.lamp = lamp;
        this.versions = versions;
        this.blockClass = blockClass;
        this.tileClass = tileClass;
        this.id = id;
        keys.addAll(Arrays.asList(fields));
    }

    boolean supportsVersion(String version) {
        return versions.contains(version);
    }

    boolean fullFlood() {
        return this == ELECTRIC || this == CARBON;
    }

    int metadata(Lamp.State state) {
        return fullFlood() ? state.facing : state.metadata;
    }

    private static boolean flag(NBTTagCompound tag, String field) throws HostEncodingGap {
        if (!tag.hasKey(field, 1) || (tag.getByte(field) != 0 && tag.getByte(field) != 1)) {
            throw new HostEncodingGap("灯具开关字段无效：" + field);
        }
        return tag.getBoolean(field);
    }

    Lamp.State read(int meta, NBTTagCompound tag) throws HostEncodingGap {
        return read(meta, tag, true);
    }

    Lamp.State read(int meta, NBTTagCompound tag, boolean verifyMetadata) throws HostEncodingGap {
        if (tag == null || !id.equals(tag.getString("id"))) throw new HostEncodingGap("灯具实体缺失或类型不符");
        for (Object key : tag.func_150296_c()) {
            if (!keys.contains(key)) throw new HostEncodingGap("灯具含未声明字段：" + key);
        }
        Lamp.State state;
        if (lamp.flood()) {
            if (!tag.hasKey("teDirection", 1) || !tag.hasKey("color", 3) || !tag.hasKey("teState", 3)
                || tag.getInteger("teState") != 0) throw new HostEncodingGap("投光灯方向、颜色或光束控制模式不支持");
            if (tag.hasKey("Items") && (!tag.hasKey("Items", 9) || ((NBTTagList) tag.getTag("Items")).tagCount() != 0)) {
                throw new HostEncodingGap("仅支持空槽投光灯");
            }
            int face = tag.getByte("teDirection");
            if (verifyMetadata && fullFlood() && meta != face && meta != face + 6) {
                throw new HostEncodingGap("投光灯方向与灯体不符");
            }
            boolean turned = this == STRIP && flag(tag, "teRotationState");
            state = lamp.state(fullFlood() ? 0 : meta, face, tag.getInteger("color"), flag(tag, "inverted"),
                false, meta == 0 && turned);
        } else if (this == DISC) {
            // 0/1 是现场亮灭，不能当作型号。face 指向安装面，语义朝向指向出光面。
            if (meta != 0 && meta != 1) throw new HostEncodingGap("EnderIO 灯具亮灭状态越界");
            if (!tag.hasKey("face", 2) || flag(tag, "isWireless")) throw new HostEncodingGap("不支持无线灯或未知安装面");
            state = lamp.state(0, tag.getShort("face") ^ 1, 16, flag(tag, "isInverted"),
                flag(tag, "requiresPower"), false);
        } else {
            state = lamp.state(meta, this == TORCH ? 1 : 0, 16, this == PANEL && flag(tag, "inv"), false, false);
        }
        if (state == null) throw new HostEncodingGap("灯具型号、方向或颜色越界");
        return state;
    }

    void write(NBTTagCompound tag, Lamp.State state) {
        tag.setString("id", id);
        if (lamp.flood()) {
            tag.setByte("teDirection", (byte) state.facing);
            tag.setInteger("color", state.dye);
            tag.setBoolean("inverted", state.inverted);
            if (this == STRIP) tag.setBoolean("teRotationState", state.turned);
        } else if (this == DISC) {
            tag.setShort("face", (short) (state.facing ^ 1));
            tag.setBoolean("isInverted", state.inverted);
            tag.setBoolean("requiresPower", state.electric);
        } else if (this == PANEL) {
            tag.setBoolean("inv", state.inverted);
        }
    }

    private static void requireZero(NBTTagCompound tag, String field) throws HostEncodingGap {
        if (!tag.hasKey(field, 3) || tag.getInteger(field) != 0) {
            throw new HostEncodingGap("灯具储能或燃料不为空或字段无效：" + field);
        }
    }

    // 捕获只取灯体；改写现场或接纳新主体时，必须另证其没有待保留的资源和光节点。
    void checkIdle(NBTTagCompound tag) throws HostEncodingGap {
        if (lamp.flood()) {
            if (!tag.hasKey("Items", 9) || tag.hasKey("owner") || flag(tag, "teMode") || flag(tag, "wasActive")) {
                throw new HostEncodingGap("投光灯库存不明、已有所有者或光束仍在使用");
            }
            if (this == CARBON) {
                requireZero(tag, "timeRemaining");
            } else {
                requireZero(tag, "Energy");
                if (!tag.hasKey("storageEU", 6) || tag.getDouble("storageEU") != 0.0D) {
                    throw new HostEncodingGap("投光灯仍有 EU 储能或字段无效");
                }
            }
        } else if (this == DISC) {
            requireZero(tag, "storedEnergyRF");
            if (tag.hasKey("lightNodes") && (!tag.hasKey("lightNodes", 11) || tag.getIntArray("lightNodes").length != 0)) {
                throw new HostEncodingGap("灯具仍有关联光节点或节点字段无效");
            }
        }
    }

    Lamp.State inspectIdle(TileEntity tile, int metadata) throws HostEncodingGap {
        if (tile == null || tile.isInvalid() || !tileClass.equals(tile.getClass().getName())) {
            throw new HostEncodingGap("原生灯具实体不符");
        }
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        Lamp.State observed = read(metadata, tag);
        checkIdle(tag);
        return observed;
    }

    void verify(TileEntity tile, int metadata, Lamp.State state) throws HostEncodingGap {
        if (!state.value.equals(inspectIdle(tile, metadata).value)) {
            throw new HostEncodingGap("原生灯具未接受目标状态");
        }
    }
}
