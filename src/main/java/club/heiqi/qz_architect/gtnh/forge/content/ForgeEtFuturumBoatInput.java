package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaEntityCapture;



import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumBoats;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.EntityPose;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.gtnh.forge.construction.ForgeEtFuturumBoatHost;

/** 仅消费本次实时强关联证明；旧双记录来源保持缺口，重新捕获后才形成单船目标。 */
public final class ForgeEtFuturumBoatInput implements VanillaEntityCapture.Capability {
    private final String sourceVersion = ContentMod.ET_FUTURUM.installedVersion();
    private static final Set<String> BASE = new HashSet<>(Arrays.asList("id", "Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air",
        "OnGround", "Dimension", "Invulnerable", "PortalCooldown", "UUIDMost", "UUIDLeast"));

    private static boolean base(NBTTagCompound tag, boolean seat) {
        for (Object key : tag.func_150296_c())
            if (!BASE.contains(key) && !(seat ? key.equals("boatUUIDMost") || key.equals("boatUUIDLeast")
                : key.equals("Type") || key.equals("Domain") || key.equals("Seat"))) return false;
        // 捕获调用本体writeToNBT，身份另存于来源；原模组嵌套Seat则显式写id。已有id仍须精确匹配。
        if (seat && !tag.hasKey("id", 8) || tag.hasKey("id")
            && (!tag.hasKey("id", 8) || !tag.getString("id").equals(seat ? ForgeEtFuturumBoatHost.SEAT_ID : ForgeEtFuturumBoatHost.BOAT_ID))
            || !tag.hasKey("Pos", 9) || !tag.hasKey("Rotation", 9) || !tag.hasKey("Motion", 9)
            || !tag.hasKey("UUIDMost", 4) || !tag.hasKey("UUIDLeast", 4) || !tag.hasKey("Dimension", 3)
            || !tag.hasKey("Invulnerable", 1) || tag.getByte("Invulnerable") != 0
            || !tag.hasKey("OnGround", 1) || tag.getByte("OnGround") < 0 || tag.getByte("OnGround") > 1
            || !tag.hasKey("Air", 2) || tag.getShort("Air") != 300 || !tag.hasKey("Fire", 2)
            || tag.getShort("Fire") < -1 || tag.getShort("Fire") > 0 || !tag.hasKey("FallDistance", 5) || tag.getFloat("FallDistance") != 0
            || !tag.hasKey("PortalCooldown", 3) || tag.getInteger("PortalCooldown") != 0) return false;
        NBTTagList pos = tag.getTagList("Pos", 6), motion = tag.getTagList("Motion", 6), rotation = tag.getTagList("Rotation", 5);
        if (pos.tagCount() != 3 || motion.tagCount() != 3 || rotation.tagCount() != 2
            || !Float.isFinite(rotation.func_150308_e(0)) || rotation.func_150308_e(1) % 360 != 0) return false;
        // 原生水平阻尼会永久留下非正规数尾数；仅接纳不能改变坐标的此类残余。
        // 垂直速度仍须为零，现场捕获另核对原生包围盒也没有可表示的位移。
        for (int axis = 0; axis < 3; axis++) {
            double coordinate = pos.func_150309_d(axis), velocity = motion.func_150309_d(axis);
            if (!Double.isFinite(coordinate) || !Double.isFinite(velocity)
                || velocity != 0 && (axis == 1 || Math.abs(velocity) >= Double.MIN_NORMAL || coordinate + velocity != coordinate)) return false;
        }
        return true;
    }

    public static boolean pair(NBTTagCompound owner) {
        if (!base(owner, false) || !owner.hasKey("Type", 8) || !owner.getString("Type").equals("oak")
            || !owner.hasKey("Domain", 8) || !owner.getString("Domain").equals("minecraft") || !owner.hasKey("Seat", 10)) return false;
        NBTTagCompound seat = owner.getCompoundTag("Seat");
        return base(seat, true) && seat.hasKey("boatUUIDMost", 4) && seat.hasKey("boatUUIDLeast", 4)
            && seat.getLong("boatUUIDMost") == owner.getLong("UUIDMost") && seat.getLong("boatUUIDLeast") == owner.getLong("UUIDLeast")
            && seat.getTag("Pos").equals(owner.getTag("Pos")) && seat.getTag("Rotation").equals(owner.getTag("Rotation"))
            && seat.getInteger("Dimension") == owner.getInteger("Dimension");
    }

    @Override public boolean interpret(ForgeCaptureSource.EntityCell cell, club.heiqi.qz_architect.core.capture.ContentAssembler assembler) throws IOException {
        SemanticValue source = VanillaEntityCapture.source(cell, cell.nbt);
        if (!cell.derivedBoat || !ContentMod.ET_FUTURUM.supports(sourceVersion)
            || !ForgeEtFuturumBoatHost.BOAT_ID.equals(cell.identity)
            || !ForgeEtFuturumBoatHost.BOAT_CLASS.equals(cell.sourceClass)) return false;
        NBTTagCompound raw = NbtSnapshot.decode(cell.nbt);
        if (!pair(raw) || raw.getLong("UUIDMost") != cell.source.getMostSignificantBits()
            || raw.getLong("UUIDLeast") != cell.source.getLeastSignificantBits()) return false;
        NBTTagList pos = raw.getTagList("Pos", 6);
        double[] local = { cell.x, cell.y, cell.z };
        for (int axis = 0; axis < 3; axis++) {
            double origin = pos.func_150309_d(axis) - local[axis];
            if (!Double.isFinite(origin) || origin != Math.rint(origin)) return false;
        }
        NBTTagList angles = raw.getTagList("Rotation", 5);
        if (Float.floatToRawIntBits(angles.func_150308_e(0)) != Float.floatToRawIntBits(cell.yaw)
            || Float.floatToRawIntBits(angles.func_150308_e(1)) != Float.floatToRawIntBits(cell.pitch)) return false;
        source = SemanticFields.with(source, "mod_version", SemanticValue.text(sourceVersion));
        SemanticValue state = SemanticValue.properties(SemanticValue.property("pose", EntityPose.from(cell.x, cell.y, cell.z, cell.yaw, 0)),
            SemanticValue.property("wood_domain", SemanticValue.text("minecraft")), SemanticValue.property("wood_type", SemanticValue.text("oak")),
            SemanticValue.property("passenger_seat", SemanticValue.bool(true)), SemanticValue.property("source", source));
        assembler.entity(cell.source, cell.sequence, cell.x, cell.y, cell.z, cell.yaw, 0, EtFuturumBoats.BOAT, state);
        return true;
    }

    public static NBTTagCompound encode(club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation value) throws IOException {
        // 预览只需本体。派生seat由正式施工在同一动作中创建，不把来源UUID回写到目标世界。
        NBTTagCompound raw = new NBTTagCompound();
        raw.setString("id", ForgeEtFuturumBoatHost.BOAT_ID); raw.setString("Type", "oak"); raw.setString("Domain", "minecraft");
        SemanticValue pose = SemanticFields.get(value.state, "pose");
        double[] point = EntityPose.position(pose);
        NBTTagList pos = new NBTTagList(), rotation = new NBTTagList();
        for (double coordinate : point) pos.appendTag(new net.minecraft.nbt.NBTTagDouble(coordinate));
        rotation.appendTag(new net.minecraft.nbt.NBTTagFloat(club.heiqi.qz_architect.content.vanilla.VanillaVehicles.heading(pose)));
        rotation.appendTag(new net.minecraft.nbt.NBTTagFloat(0)); raw.setTag("Pos", pos); raw.setTag("Rotation", rotation);
        return raw;
    }
}
