package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.content.vanilla.VanillaSpatialContracts;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeVanillaStateCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsStructure;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts.Definition;

public final class MalisisBlockAdapter implements ForgeBlockContent.Adapter {

        private final String identity;
        private final boolean malisis;
        private final SemanticValue[] projections;
        private final ForgeSourceInput sourceInput;
        private static final String[] DOOR_CONFIGURATION = { "door_centered", "door_movement", "door_opening_time",
            "door_sound", "door_redstone", "door_double_door", "door_auto_close_time" };

        boolean hasInternalTile(int metadata) {
            return VanillaSpatialContracts.kind(identity) != VanillaSpatialContracts.Kind.DOOR || (metadata & 8) == 0;
        }

        String configurationProblem(Interpretation target, int metadata) {
            SemanticValue expected = decode(metadata);
            if (expected == null) return "当前宿主门状态缺少已声明的原版语义投影";
            for (Map.Entry<String, SemanticValue> field : target.state.propertyValues().entrySet()) {
                String key = field.getKey();
                if (expected.propertyValues().containsKey(key) || key.equals("block_entity")
                    || key.equals("semantic_complete")) continue;
                if (key.equals("properties")) {
                    String problem = propertiesProblem(target.state, field.getValue());
                    if (!problem.isEmpty()) return problem;
                    continue;
                }
                if (!configurationField(key)) return "替换宿主门尚未声明此目标数据能力：" + key;
                if (!target.tileEntity || !hasInternalTile(metadata)) return "目标门配置缺少可承载的实体成员";
                SemanticValue.Type kind = key.equals("door_movement") || key.equals("door_sound")
                    ? SemanticValue.Type.TEXT : key.equals("door_opening_time") || key.equals("door_auto_close_time")
                        ? SemanticValue.Type.INT : SemanticValue.Type.BOOLEAN;
                if (field.getValue().type != kind) return "目标门配置字段类型不符：" + key;
            }
            return "";
        }

        private static boolean configurationField(String key) {
            for (String known : DOOR_CONFIGURATION) if (known.equals(key)) return true;
            return false;
        }

        private String propertiesProblem(SemanticValue state, SemanticValue properties) {
            if (properties.type != SemanticValue.Type.PROPERTIES) return "目标门来源属性不是正式字段集";
            for (Map.Entry<String, SemanticValue> field : properties.propertyValues().entrySet()) {
                String key = field.getKey();
                // block/item 是历史宿主数字身份，id/坐标是容器边界；动画与供电属于目标现场。
                if (key.equals("id")) {
                    String expected = VanillaSpatialContracts.kind(identity) == VanillaSpatialContracts.Kind.DOOR
                        ? "doorTileEntity" : "trapDoorTileEntity";
                    if (field.getValue().type != SemanticValue.Type.TEXT || !expected.equals(field.getValue().text()))
                        return "目标门来源实体类型尚未声明";
                    continue;
                }
                if (key.equals("x") || key.equals("y") || key.equals("z") || key.equals("block")
                    || key.equals("item") || key.equals("state")) {
                    if (field.getValue().type != SemanticValue.Type.INT) return "目标门来源字段类型不符：" + key;
                    continue;
                }
                if (key.equals("powered")) {
                    if (field.getValue().type != SemanticValue.Type.BYTE) return "目标门供电来源类型不符";
                    continue;
                }
                String formal = key.equals("centered") ? "door_centered" : key.equals("movement") ? "door_movement"
                    : key.equals("openingTime") ? "door_opening_time" : key.equals("sound") ? "door_sound"
                    : key.equals("redstone") ? "door_redstone" : key.equals("doubleDoor") ? "door_double_door"
                    : key.equals("autoCloseTime") ? "door_auto_close_time" : null;
                if (formal == null) return "目标门来源配置尚无安装声明：" + key;
                SemanticValue value = field.getValue(), declared = SemanticFields.get(state, formal);
                if (key.equals("centered") || key.equals("redstone") || key.equals("doubleDoor")) {
                    if (value.type != SemanticValue.Type.BYTE) return "目标门布尔来源类型不符：" + key;
                    value = SemanticValue.bool(value.bits() != 0);
                }
                if (!value.equals(declared)) return "目标门来源配置尚未归入正式语义：" + key;
            }
            return "";
        }

        public MalisisBlockAdapter(String identity, boolean malisis) {
            this(identity, malisis, false);
        }

        public MalisisBlockAdapter(String identity, boolean malisis, boolean vanillaProjection) {
            this.identity = identity;
            this.malisis = malisis;
            this.sourceInput = new ForgeSourceInput();
            projections = vanillaProjection ? new SemanticValue[16] : null;
            if (projections == null) return;
            // 旧卡片保留原版目标语义；候选编码的方向来自已声明的替换宿主规则。
            // 原版独有的 up、variant 仍参加匹配，倾斜门与未声明的上半部来源位保持能力缺口。
            for (int metadata = 0; metadata < projections.length; metadata++) {
                SemanticValue host = MalisisDoorsStateCodec.decode(identity, metadata),
                    vanilla = ForgeVanillaStateCodec.decodeSpatial(identity, metadata);
                if (host == null || vanilla == null) continue;
                for (String key : vanilla.propertyValues()
                    .keySet()) {
                    SemanticValue value = SemanticFields.get(host, key);
                    if (value != null) vanilla = SemanticFields.with(vanilla, key, value);
                }
                projections[metadata] = vanilla;
            }
        }

        private MalisisBlockAdapter(MalisisBlockAdapter source, ForgeSourceInput sourceInput) {
            this.identity = source.identity; this.malisis = source.malisis;
            this.projections = source.projections; this.sourceInput = sourceInput;
        }

        @Override public ForgeBlockContent.Adapter snapshot(String identity, club.heiqi.qz_architect.core.content.ContentSemantics semantics, ForgeSourceInput sourceInput) {
            return new MalisisBlockAdapter(this, sourceInput);
        }

        private SemanticValue decode(int metadata) {
            if (projections != null) return metadata < 0 || metadata >= projections.length ? null : projections[metadata];
            return malisis ? MalisisDoorsStateCodec.decode(identity, metadata)
                : ForgeVanillaStateCodec.decodeSpatial(identity, metadata);
        }

        @Override
        public int encode(SemanticValue state) {
            if (state == null || state.type != SemanticValue.Type.PROPERTIES) return -1;
            for (int metadata = 0; metadata < 16; metadata++) {
                SemanticValue expected = decode(metadata);
                if (expected == null) continue;
                boolean matches = true;
                for (Map.Entry<String, SemanticValue> field : expected.propertyValues()
                    .entrySet()) {
                    SemanticValue actual = SemanticFields.get(state, field.getKey());
                    if (actual == null && field.getKey()
                        .equals("variant")) actual = SemanticValue.intValue(0);
                    if (actual == null && field.getKey()
                        .equals("up")) actual = SemanticValue.text("up");
                    if (!field.getValue()
                        .equals(actual)) {
                        matches = false;
                        break;
                    }
                }
                if (matches) return metadata;
            }
            return -1;
        }

        @Override
        public SemanticValue observe(int metadata, NBTTagCompound data) {
            try {
                SemanticValue state = sourceInput.observeContent(
                    malisis && projections == null ? MalisisDoorsContracts.source(identity).contract : identity,
                    metadata,
                    data);
                if (projections == null) return state;
                if (data != null) state = GtnhSourceInput.doorConfiguration(state, data);
                SemanticValue projected = decode(metadata);
                if (projected == null) return SemanticFields.with(
                    state,
                    "semantic_gap",
                    SemanticValue.text("当前宿主门状态缺少已声明的原版语义投影"));
                for (Map.Entry<String, SemanticValue> field : projected.propertyValues()
                    .entrySet()) state = SemanticFields.with(state, field.getKey(), field.getValue());
                return state;
            } catch (IOException error) {
                throw new IllegalArgumentException("宿主状态映射失败", error);
            }
        }
    
    @Override public String installationIdentity(String contract) { return identity; }
    @Override public String installationProblem(Interpretation target, int metadata, boolean provider) {
        MalisisBlockAdapter projected = projections == null ? null : this;
        if (projected == null) return provider == target.tileEntity ? "" : "目标附加状态与宿主安装能力不符";
        String problem = projected.configurationProblem(target, metadata);
        if (!problem.isEmpty()) return problem;
        if (!provider || target.tileEntity && !projected.hasInternalTile(metadata))
            return "替换宿主不能承载目标门配置";
        for (String key : new String[] { "door_movement", "door_sound" }) {
            String requested = SemanticFields.text(target.state, key);
            if (requested == null) continue;
            try {
                Object option = Class.forName("net.malisis.doors.door.DoorRegistry")
                    .getMethod(key.equals("door_movement") ? "getMovement" : "getSound", String.class)
                    .invoke(null, requested);
                if (option == null) return "替换宿主缺少目标门配置能力：" + key;
            } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException error) {
                return "替换宿主门配置端口不可用：" + key;
            } catch (java.lang.reflect.InvocationTargetException error) {
                throw new IllegalStateException("读取宿主门配置注册失败：" + key, error.getCause());
            }
        }
        return "";
    }

    public boolean internalTileEntity() { return projections != null; }


    @Override public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile, Interpretation target) throws IOException {
        ForgeBlockContent.Adapter adapter = target == null || !hostIdentity.equals(target.identity) ? null : this;
        boolean vanillaProjection = adapter instanceof MalisisBlockAdapter && ((MalisisBlockAdapter) adapter).projections != null;
        NBTTagCompound data = null;
        String identity = vanillaProjection ? target.identity : content.semanticIdentity(hostIdentity);
        if (tile != null && (hostIdentity.equals("minecraft:flower_pot") || hostIdentity.equals("minecraft:skull")
            || hostIdentity.equals("minecraft:noteblock") || identity.equals("minecraft:beacon")
            || club.heiqi.qz_architect.content.vanilla.VanillaSignText.sign(hostIdentity))) {
            data = new NBTTagCompound();
            tile.writeToNBT(data);
        }
        Definition observed = vanillaProjection ? MalisisDoorsContracts.source(hostIdentity)
            : MalisisDoorsContracts.contract(identity);
        if (tile != null && observed != null
            && (observed.family == MalisisDoorsContracts.Family.DOOR
                || observed.family == MalisisDoorsContracts.Family.TRAPDOOR
                || observed.family == MalisisDoorsContracts.Family.FENCE_GATE)) {
            data = new NBTTagCompound();
            try {
                Object descriptor = tile.getClass()
                    .getMethod("getDescriptor")
                    .invoke(tile);
                if (descriptor != null) descriptor.getClass()
                    .getMethod("writeNBT", NBTTagCompound.class)
                    .invoke(descriptor, data);
                // centered 是实体自身字段，descriptor 只保存运动、声音等配置。
                data.setBoolean("centered", (Boolean) tile.getClass().getMethod("isCentered").invoke(tile));
            } catch (ReflectiveOperationException error) {
                throw new IOException("读取门配置失败：" + identity, error);
            }
        }
        SemanticValue state = vanillaProjection ? adapter.observe(metadata, data)
            : sourceInput.observeContent(identity, metadata, data);
        if (club.heiqi.qz_architect.content.vanilla.VanillaChestNames.supports(identity)) {
            String name = club.heiqi.qz_architect.platform.forge.construction.ForgeChestNames.name(tile);
            state = SemanticFields.with(state, name == null ? "semantic_gap" : "name",
                SemanticValue.text(name == null ? "现场箱体不是精确原版TileEntityChest" : name));
        }
        boolean semanticTile = tile != null;
        if (vanillaProjection) {
            MalisisBlockAdapter projected = (MalisisBlockAdapter) adapter;
            if ((tile != null) != projected.hasInternalTile(metadata)) state = SemanticFields.with(
                state, "semantic_gap", SemanticValue.text("替换宿主门的内部实体与成员角色不符"));
            // schema 只选所要求的配置字段；字段值始终由真实 descriptor 读取。
            semanticTile = target.tileEntity && tile != null;
        }
        if (target != null && identity.equals(target.identity)) {
            // 已有完整 ENTRY 只比较其声明的配置维度；新增配置不使旧蓝图凭空增加需求。
            for (String key : MalisisBlockAdapter.DOOR_CONFIGURATION)
                if (SemanticFields.get(target.state, key) == null) state = SemanticFields.without(state, key);
        }
        state = SemanticFields.with(state, "block_entity", SemanticValue.bool(semanticTile));
        return content.semantics().interpret(
            new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, state),
            SpatialTransform.identity(1, 1, 1));
    }


    @Override public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag, SpatialTransform transform, long localX, long localY, long localZ) throws IOException {
        SemanticValue state = value.state;
        ForgeDoorConfiguration.write(tag, state);
        for (String[] pair : new String[][] { { "frame", "frameMetadata" }, { "topMaterial", "topMaterialMetadata" },
            { "bottomMaterial", "bottomMaterialMetadata" }, { "block1", "metadata1" }, { "block2", "metadata2" },
            { "BlockID", "BlockMetadata" }, { "block", "metadata" } }) {
            SemanticValue material = SemanticFields.get(state, "material_" + pair[0]);
            if (material == null) continue;
            String identity = SemanticFields.text(material, "identity");
            Definition materialDefinition = MalisisDoorsContracts.contract(identity);
            Block block = registered(materialDefinition == null ? identity : materialDefinition.identity);
            if (block == null) throw new HostEncodingGap("宿主缺少组合材质：" + identity);
            SemanticValue nested = SemanticFields.get(material, "state");
            int metadata = content.encode(identity, nested);
            if (metadata < 0) throw new HostEncodingGap("宿主不能编码组合材质姿态：" + identity);
            if (pair[0].equals("block")) tag.setString(pair[0], (String) Block.blockRegistry.getNameForObject(block));
            else tag.setInteger(pair[0], Block.getIdFromBlock(block));
            tag.setInteger(pair[1], metadata);
        }
        SemanticValue directions = SemanticFields.get(state, "directions");
        if (directions != null) {
            net.minecraft.nbt.NBTTagList list = new net.minecraft.nbt.NBTTagList();
            for (SemanticValue entry : directions.list()) {
                SemanticValue fields = SemanticFields.get(entry, "properties");
                NBTTagCompound direction = fields == null ? new NBTTagCompound() : ForgeSemanticNbt.compound(fields);
                direction.removeTag("direction");
                writeDirection(direction, entry, "facing", "direction", false);
                list.appendTag(direction);
            }
            tag.setTag("Directions", list);
        }
        SemanticValue main = SemanticFields.get(value.relations, "main");
        if (main != null) {
            long[] point = relation(main, transform);
            tag.setInteger("mainBlockX", Math.toIntExact(point[0]));
            tag.setInteger("mainBlockY", Math.toIntExact(point[1]));
            tag.setInteger("mainBlockZ", Math.toIntExact(point[2]));
            tag.setBoolean("mainBlockSet", true);
            SemanticValue mainState = SemanticFields.get(main, "state");
            String mainIdentity = SemanticFields.text(main, "identity");
            if (mainState == null || mainIdentity == null) throw new IOException("正式主格缺少命名状态");
            int mainMetadata = content.encode(mainIdentity, mainState);
            if (mainMetadata < 0) throw new HostEncodingGap("宿主不能编码正式主格状态");
            tag.setInteger("mainBlockMeta", mainMetadata);
        }
        SemanticValue structure = SemanticFields.get(state, "structure");
        if (structure != null) {
            SemanticValue attributes = SemanticFields.get(structure, "attributes");
            NBTTagCompound multi = attributes == null ? new NBTTagCompound() : ForgeSemanticNbt.compound(attributes);
            String facing = SemanticFields.text(structure, "facing");
            String[] faces = { "down", "up", "north", "south", "west", "east", "none" };
            for (int i = 0; i < faces.length; i++) if (faces[i].equals(facing)) multi.setInteger("direction", i);
            double[][] bounds = club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsStructure
                .canonicalBounds(structure);
            if (bounds != null) for (int i = 0; i < 3; i++) {
                multi.setDouble(new String[] { "minX", "minY", "minZ" }[i], bounds[0][i]);
                multi.setDouble(new String[] { "maxX", "maxY", "maxZ" }[i], bounds[1][i]);
            }
            SemanticValue origin = SemanticFields.get(value.relations, "structure");
            if (origin != null) {
                long[] point = relation(origin, transform);
                multi.setInteger("x", Math.toIntExact(point[0]));
                multi.setInteger("y", Math.toIntExact(point[1]));
                multi.setInteger("z", Math.toIntExact(point[2]));
            }
            tag.setTag("multiBlock", multi);
        }
    }
    @Override public void clearProjected(NBTTagCompound tag, Interpretation value) {
        String identity = value.identity;
        Definition definition = MalisisDoorsContracts.contract(identity);
        if (definition != null) {
            if (definition.family == MalisisDoorsContracts.Family.DOOR
                || definition.family == MalisisDoorsContracts.Family.TRAPDOOR
                || definition.family == MalisisDoorsContracts.Family.FENCE_GATE)
                remove(tag, "centered", "movement", "openingTime");
            remove(
                tag,
                "frame",
                "frameMetadata",
                "topMaterial",
                "topMaterialMetadata",
                "bottomMaterial",
                "bottomMaterialMetadata",
                "block1",
                "metadata1",
                "block2",
                "metadata2",
                "BlockID",
                "BlockMetadata",
                "block",
                "metadata",
                "copiedTileEntity",
                "Directions",
                "mainBlockX",
                "mainBlockY",
                "mainBlockZ",
                "mainBlockSet",
                "mainBlockMeta",
                "multiBlock");
        }
    }

    private static Block registered(String identity) { Block block = (Block) Block.blockRegistry.getObject(identity); return block != null && identity.equals(Block.blockRegistry.getNameForObject(block)) ? block : null; }
    private static void remove(NBTTagCompound tag, String... keys) { for (String key : keys) tag.removeTag(key); }
    private static long[] relation(SemanticValue relation, SpatialTransform transform) throws IOException { long[] point = new long[3]; for (int i = 0; i < 3; i++) { SemanticValue value = SemanticFields.get(relation, new String[] { "x", "y", "z" }[i]); if (value == null || value.type != SemanticValue.Type.LONG) throw new IOException("正式关系坐标缺失"); point[i] = value.bits(); } return point; }
    private static void writeDirection(NBTTagCompound tag, SemanticValue state, String key, String target, boolean shortValue) { String value = SemanticFields.text(state, key); String[] sides = { "down", "up", "north", "south", "west", "east" }; for (int i = 0; i < sides.length; i++) if (sides[i].equals(value)) { if (shortValue) tag.setShort(target, (short) i); else tag.setInteger(target, i); return; } }
    @Override public boolean configure(TileEntity tile, NBTTagCompound fresh, SemanticValue state, int metadata) throws IOException {
        if (tile.getClass()
            .getName()
            .startsWith("net.malisis.doors.")
            && (state.propertyValues().containsKey("door_centered") || state.propertyValues().containsKey("door_movement")
                || state.propertyValues().containsKey("door_opening_time") || state.propertyValues().containsKey("door_sound")
                || state.propertyValues().containsKey("door_redstone") || state.propertyValues().containsKey("door_double_door")
                || state.propertyValues().containsKey("door_auto_close_time"))) {
            try {
                Object descriptor = tile.getClass()
                    .getMethod("getDescriptor")
                    .invoke(tile);
                if (descriptor != null) descriptor.getClass()
                    .getMethod("writeNBT", NBTTagCompound.class)
                    .invoke(descriptor, fresh);
            } catch (NoSuchMethodException | IllegalAccessException | java.lang.reflect.InvocationTargetException error) {
                throw new IOException("模组门默认描述符不能初始化", error);
            }
            ForgeDoorConfiguration.write(fresh, state);
            // 普通开合归稳定终态；动画时钟和来源供电信号由目标世界继续维护。
            fresh.setInteger("state", (metadata & 4) != 0 ? 2 : 0);
            return true;
        }
        return false;
    }
}
