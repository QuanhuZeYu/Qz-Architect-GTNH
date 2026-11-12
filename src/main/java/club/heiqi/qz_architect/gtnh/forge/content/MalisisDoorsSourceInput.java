package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts.Definition;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts.Family;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsStructure;

/** MalisisDoors 来源按配置、材质与空间关系投影，嵌套内容沿所属输入解码。 */
final class MalisisDoorsSourceInput {
    private MalisisDoorsSourceInput() {}

    static SemanticValue extras(ForgeSourceInput input, String contract, SemanticValue state,
        NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        state = replacementDoorConfiguration(contract, state, data);
        Definition definition = MalisisDoorsContracts.contract(contract);
        if (definition != null && data != null) {
            if (definition.family == Family.DOOR || definition.family == Family.TRAPDOOR
                || definition.family == Family.FENCE_GATE) state = doorConfiguration(state, data);
            // 顺序同时决定缺口的后写优先与异常前已完成的投影。
            state = numericMaterials(input, state, data, captured, x, y, z);
            state = namedMaterial(input, state, data);
            state = directions(state, data);
            state = mainRelation(input, contract, state, data, captured, x, y, z);
            state = structure(state, data, captured, x, y, z);
        }
        return state;
    }

    private static SemanticValue replacementDoorConfiguration(String contract, SemanticValue state,
        NBTTagCompound data) {
        if (data != null && data.hasKey("id", 8)) {
            String type = data.getString("id");
            club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.Kind kind = club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.kind(contract);
            if ((kind == club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.Kind.DOOR || kind == club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts.Kind.TRAPDOOR)
                && type.startsWith("malisisdoors.") && (type.endsWith("Door") || type.endsWith("TrapDoor"))) state = doorConfiguration(state, data);
        }
        return state;
    }

    /** 来源与宿主观察共用正式门配置；来源值只补齐尚未声明的字段。 */
    static SemanticValue doorConfiguration(SemanticValue state, NBTTagCompound data) {
        if (data == null) return state;
        state = putMissing(state, "door_centered", SemanticValue.bool(data.getBoolean("centered")));
        if (data.hasKey("movement", 8))
            state = putMissing(state, "door_movement", SemanticValue.text(data.getString("movement")));
        if (data.hasKey("openingTime", 3))
            state = putMissing(state, "door_opening_time", SemanticValue.intValue(data.getInteger("openingTime")));
        if (data.hasKey("sound", 8))
            state = putMissing(state, "door_sound", SemanticValue.text(data.getString("sound")));
        if (data.hasKey("redstone", 1))
            state = putMissing(state, "door_redstone", SemanticValue.bool(data.getBoolean("redstone")));
        if (data.hasKey("doubleDoor", 1))
            state = putMissing(state, "door_double_door", SemanticValue.bool(data.getBoolean("doubleDoor")));
        if (data.hasKey("autoCloseTime", 3))
            state = putMissing(state, "door_auto_close_time", SemanticValue.intValue(data.getInteger("autoCloseTime")));
        return state;
    }

    private static SemanticValue numericMaterials(ForgeSourceInput input, SemanticValue state,
        NBTTagCompound data, boolean captured, long x, long y, long z) throws IOException {
        for (String[] pair : new String[][] { { "frame", "frameMetadata" },
            { "topMaterial", "topMaterialMetadata" }, { "bottomMaterial", "bottomMaterialMetadata" },
            { "block1", "metadata1" }, { "block2", "metadata2" }, { "BlockID", "BlockMetadata" } }) {
            if (!data.hasKey(pair[0], 3)) continue;
            if (!captured) {
                state = gap(state, "旧组合材质的数字方块身份缺少捕获时命名映射");
                continue;
            }
            int id = data.getInteger(pair[0]);
            if (id == 0) continue;
            Block block = Block.getBlockById(id);
            String identity = block == null ? null : (String) Block.blockRegistry.getNameForObject(block);
            if (identity == null) {
                state = gap(state, "组合材质缺少命名身份：" + pair[0]);
                continue;
            }
            boolean modded = block.getClass()
                .getName()
                .startsWith("net.malisis.doors.");
            Definition nestedDefinition = modded ? MalisisDoorsContracts.source(identity) : null;
            String nestedContract = nestedDefinition == null ? identity : nestedDefinition.contract;
            SemanticValue nested = decode(input, identity, data.getInteger(pair[1]), modded);
            if (pair[0].equals("BlockID") && data.hasKey("copiedTileEntity", 10)) {
                NBTTagCompound copied = data.getCompoundTag("copiedTileEntity");
                nested = GtnhSourceInput.extras(
                    input,
                    nestedContract,
                    nested,
                    copied,
                    true,
                    x + (long) copied.getInteger("x") - data.getInteger("x"),
                    y + (long) copied.getInteger("y") - data.getInteger("y"),
                    z + (long) copied.getInteger("z") - data.getInteger("z"));
            }
            state = putMissing(
                state,
                "material_" + pair[0],
                SemanticValue.properties(
                    SemanticValue.property("identity", SemanticValue.text(nestedContract)),
                    SemanticValue.property("state", nested)));
        }
        return state;
    }

    private static SemanticValue namedMaterial(ForgeSourceInput input, SemanticValue state,
        NBTTagCompound data) {
        if (data.hasKey("block", 8)) {
            String identity = data.getString("block");
            Definition nestedDefinition = MalisisDoorsContracts.source(identity);
            String nestedContract = nestedDefinition == null ? identity : nestedDefinition.contract;
            state = putMissing(
                state,
                "material_block",
                SemanticValue.properties(
                    SemanticValue.property("identity", SemanticValue.text(nestedContract)),
                    SemanticValue.property(
                        "state",
                        decode(input, identity, data.getInteger("metadata"), nestedDefinition != null))));
        }
        return state;
    }

    private static SemanticValue directions(SemanticValue state, NBTTagCompound data) throws IOException {
        if (data.hasKey("Directions", 9)) {
            net.minecraft.nbt.NBTTagList directions = data.getTagList("Directions", 10);
            java.util.List<SemanticValue> values = new java.util.ArrayList<>();
            for (int i = 0; i < directions.tagCount(); i++) {
                NBTTagCompound entry = directions.getCompoundTagAt(i);
                int facing = entry.getInteger("direction");
                if (!entry.hasKey("direction", 3) || facing < 0 || facing >= 6)
                    throw new IOException("来源方向集合缺少有效方向");
                values.add(
                    SemanticValue.properties(
                        SemanticValue.property(
                            "facing",
                            SemanticValue
                                .text(new String[] { "down", "up", "north", "south", "west", "east" }[facing])),
                        SemanticValue.property(
                            "properties",
                            SemanticFields.without(ForgeSemanticNbt.project(entry), "direction"))));
            }
            state = putMissing(state, "directions", SemanticValue.list(values));
        }
        return state;
    }

    private static SemanticValue mainRelation(ForgeSourceInput input, String contract, SemanticValue state,
        NBTTagCompound data, boolean captured, long x, long y, long z) {
        if (data.getBoolean("mainBlockSet")) {
            if (captured) {
                SemanticValue relation = SemanticValue.properties(
                    SemanticValue.property("kind", SemanticValue.text("main")),
                    SemanticValue.property(
                        "x",
                        SemanticValue.longValue(x + (long) data.getInteger("mainBlockX") - data.getInteger("x"))),
                    SemanticValue.property(
                        "y",
                        SemanticValue.longValue(y + (long) data.getInteger("mainBlockY") - data.getInteger("y"))),
                    SemanticValue.property(
                        "z",
                        SemanticValue.longValue(z + (long) data.getInteger("mainBlockZ") - data.getInteger("z"))));
                String owner = contract;
                int helper = owner.indexOf("_collisionHelper_");
                if (helper >= 0) owner = owner.substring(0, helper);
                Definition ownerDefinition = MalisisDoorsContracts.contract(owner);
                if (ownerDefinition != null) {
                    relation = SemanticFields.with(relation, "identity", SemanticValue.text(owner));
                    relation = SemanticFields.with(
                        relation,
                        "state",
                        decode(input, ownerDefinition.identity, data.getInteger("mainBlockMeta"), true));
                } else state = gap(state, "主格链接缺少明确语义身份");
                state = putMissing(
                    state,
                    "relations",
                    SemanticValue.properties(SemanticValue.property("main", relation)));
            } else state = gap(state, "旧主格绝对链接缺少正式局部关系");
        }
        return state;
    }

    private static SemanticValue structure(SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) throws IOException {
        if (data.hasKey("multiBlock", 10)) {
            NBTTagCompound multi = data.getCompoundTag("multiBlock");
            int direction = multi.hasKey("direction", 3) ? multi.getInteger("direction") : 6;
            if (direction < 0 || direction > 6) throw new IOException("多格来源方向非法");
            double[] low = null, high = null;
            if (multi.hasKey("minX") || multi.hasKey("maxX")) {
                low = new double[3];
                high = new double[3];
                for (int a = 0; a < 3; a++) {
                    String min = new String[] { "minX", "minY", "minZ" }[a],
                        max = new String[] { "maxX", "maxY", "maxZ" }[a];
                    if (!multi.hasKey(min, 6) || !multi.hasKey(max, 6)) throw new IOException("多格来源缺少完整DOUBLE边界");
                    low[a] = multi.getDouble(min);
                    high[a] = multi.getDouble(max);
                    if (!Double.isFinite(low[a]) || !Double.isFinite(high[a]) || low[a] > high[a])
                        throw new IOException("多格来源边界非法");
                }
            }
            SemanticValue attributes = SemanticFields.without(
                ForgeSemanticNbt.project(multi),
                "x",
                "y",
                "z",
                "direction",
                "minX",
                "minY",
                "minZ",
                "maxX",
                "maxY",
                "maxZ");
            state = putMissing(
                state,
                "structure",
                MalisisDoorsStructure.from(
                    new String[] { "down", "up", "north", "south", "west", "east", "none" }[direction],
                    low,
                    high,
                    attributes));
            if (captured) {
                SemanticValue relations = SemanticFields.get(state, "relations");
                if (relations == null) relations = SemanticValue.properties();
                SemanticValue origin = SemanticValue.properties(
                    SemanticValue.property(
                        "x",
                        SemanticValue.longValue(x + (long) multi.getInteger("x") - data.getInteger("x"))),
                    SemanticValue.property(
                        "y",
                        SemanticValue.longValue(y + (long) multi.getInteger("y") - data.getInteger("y"))),
                    SemanticValue.property(
                        "z",
                        SemanticValue.longValue(z + (long) multi.getInteger("z") - data.getInteger("z"))));
                state = SemanticFields
                    .with(state, "relations", SemanticFields.with(relations, "structure", origin));
            } else state = gap(state, "旧多格来源缺少正式局部锚点");
        }
        return state;
    }

    private static SemanticValue putMissing(SemanticValue state, String key, SemanticValue value) { return SemanticFields.get(state, key) == null ? SemanticFields.with(state, key, value) : state; }
    private static SemanticValue gap(SemanticValue state, String message) { return SemanticFields.with(state, "semantic_gap", SemanticValue.text(message)); }
    private static SemanticValue decode(ForgeSourceInput input, String identity, int metadata, boolean modded) { return input.decodeContent(modded && MalisisDoorsContracts.source(identity) != null ? MalisisDoorsContracts.source(identity).contract : identity, metadata); }
}
