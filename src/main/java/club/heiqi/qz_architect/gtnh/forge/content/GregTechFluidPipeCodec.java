package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore.Uncertain;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 原生未提供按通道 fill；这里只经公开 fill/drain，并逐步核对完整通道结果。 */
public final class GregTechFluidPipeCodec {
    private static final String PIPE = "gregtech.api.metatileentity.MetaPipeEntity";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechFluidPipeCodec() {}
    public static final class Decoded {
        public final SemanticValue fluids;
        public final String problem;
        Decoded(SemanticValue fluids, String problem) { this.fluids = fluids; this.problem = problem; }
    }
    /** exact 类身份由 Binding 核定；源 decoder 独立于 fill/save/capacity ABI。 */
    static Decoded decode(NBTTagCompound source) throws IOException {
        Map<String, SemanticValue> fluids = new TreeMap<>(); String problem = "";
        for (Object raw : source.func_150296_c()) {
            String key = (String) raw; if (!key.startsWith("mFluid")) continue;
            int index = GregTechFluidPipeProfile.sourceIndex(key);
            if (index < 0 || !source.hasKey(key, 10)) { problem = append(problem, "未知流体根或类型：" + key); continue; }
            NBTTagCompound nativeValue = source.getCompoundTag(key);
            if (!nativeValue.hasKey("FluidName", 8) || nativeValue.getString("FluidName").isEmpty()
                || !nativeValue.hasKey("Amount", 3) || nativeValue.getInteger("Amount") < 0
                || nativeValue.hasKey("Tag") && !nativeValue.hasKey("Tag", 10)) {
                problem = append(problem, "流体管来源完整身份/数量/tag无效：" + key); continue;
            }
            SemanticValue value = SemanticValue.properties(
                SemanticValue.property("fluid", SemanticValue.text(nativeValue.getString("FluidName"))),
                SemanticValue.property("amount", SemanticValue.intValue(nativeValue.getInteger("Amount"))));
            if (nativeValue.hasKey("Tag")) value = SemanticFields.with(value, "tag", ForgeSemanticNbt.project(nativeValue.getCompoundTag("Tag")));
            fluids.put(GregTechFluidPipeProfile.slot(index), value);
            if (index >= GregTechFluidPipeProfile.MAX_CHANNELS) problem = append(problem, "来源含正常注册之外通道：" + key);
            for (Object field : nativeValue.func_150296_c())
                if (!Arrays.asList("FluidName", "Amount", "Tag").contains(field)) problem = append(problem, "流体管额外原流体字段保留 raw：" + key + "/" + field);
        }
        return new Decoded(SemanticFields.value(fluids), problem);
    }
    static String append(String previous, String next) { return previous.isEmpty() ? next : previous + ";" + next; }
    public static SemanticValue fluids(SemanticValue state) {
        SemanticValue value = GregTechMetaResources.resource(state, "fluids");
        return value == null ? SemanticValue.properties() : value;
    }
    public static SemanticValue withFluids(SemanticValue state, SemanticValue fluids) {
        return SemanticFields.with(state, "resources", SemanticFields.with(SemanticFields.get(state, "resources"), "fluids", fluids));
    }
    private static boolean sameKind(SemanticValue first, SemanticValue second) throws IOException {
        return first != null && second != null && Arrays.equals(GregTechFluidMaterials.data(first), GregTechFluidMaterials.data(second));
    }
    private static int amount(SemanticValue value) { return value == null ? 0 : SemanticFields.integer(value, "amount", -1); }
    private static SemanticValue quantity(SemanticValue value, int amount) { return SemanticFields.with(value, "amount", SemanticValue.intValue(amount)); }

    static final class Facts {
        final Object prototype; final Class<?> type; final Object[] registry; final int id, count, perChannel, total, rate; final String canonical;
        final Field registryField, countField, rateField, stacks, heat, gas, thickness, material, stats;
        final Object materialValue, statsValue; final int heatValue; final boolean gasValue, manualConnections; final float thicknessValue;
        final Method name, capacity, save, fill, drain, tankInfo, base, baseMeta, baseId, real, size;
        final Method connected, color;
        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            if (!GregTechFluidPipeBinding.supported(prototype) || type != Class.forName(type.getName(), false, GregTechFluidPipeCodec.class.getClassLoader())) throw gap("流体管 exact classSpace 不符");
            Class<?> nativePipe = Class.forName(GregTechFluidPipeBinding.TYPE, false, loader);
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader);
            registryField = staticField(api, "METATILEENTITIES", api.getName(), nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", loader));
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int i = 0; i < registry.length; i++) if (registry[i] == prototype) { if (found >= 0) throw gap("流体管原型注册身份重复"); found = i; }
            if (found < 0) throw gap("流体管原型未注册"); id = found;
            name = method(type, "getMetaName", COMMON, String.class); canonical = (String) call(name, prototype);
            countField = field(type, "mPipeAmount", GregTechFluidPipeBinding.TYPE, int.class); rateField = field(type, "mCapacity", GregTechFluidPipeBinding.TYPE, int.class);
            stacks = field(type, "mFluids", GregTechFluidPipeBinding.TYPE, FluidStack[].class); heat = field(type, "mHeatResistance", GregTechFluidPipeBinding.TYPE, int.class); gas = field(type, "mGasProof", GregTechFluidPipeBinding.TYPE, boolean.class);
            thickness = field(type, "mThickNess", GregTechFluidPipeBinding.TYPE, float.class); material = field(type, "mMaterial", GregTechFluidPipeBinding.TYPE, Class.forName("gregtech.api.enums.Materials", false, loader));
            count = countField.getInt(prototype); rate = rateField.getInt(prototype);
            if (!GregTechFluidPipeProfile.normalCount(count) || type != nativePipe && count != 1 || rate <= 0) throw gap("流体管正常单/四/九通道或 GT++ 单通道事实不符");
            perChannel = Math.toIntExact(Math.multiplyExact((long) rate, 20L)); total = Math.toIntExact(Math.multiplyExact((long) perChannel, count));
            heatValue = heat.getInt(prototype); gasValue = gas.getBoolean(prototype); thicknessValue = thickness.getFloat(prototype); materialValue = material.get(prototype);
            if (type == nativePipe) { stats = null; statsValue = null; }
            else { stats = field(type, "pipeStats", GregTechFluidPipeBinding.GTPLUS, nativeClass("gtPlusPlus.xmod.gregtech.registration.gregtech.GregtechConduits$PipeStats", loader)); statsValue = stats.get(prototype); if (statsValue == null) throw gap("GT++ 缺 PipeStats"); }
            capacity = method(type, "getCapacity", GregTechFluidPipeBinding.TYPE, int.class);
            save = method(type, "saveNBTData", GregTechFluidPipeBinding.TYPE, void.class, NBTTagCompound.class);
            manualConnections = manual(prototype);
            fill = method(type, "fill", PIPE, int.class, ForgeDirection.class, FluidStack.class, boolean.class);
            drain = method(type, "drain", GregTechFluidPipeBinding.TYPE, FluidStack.class, ForgeDirection.class, FluidStack.class, boolean.class);
            tankInfo = method(type, "getTankInfo", GregTechFluidPipeBinding.TYPE, FluidTankInfo[].class, ForgeDirection.class);
            base = method(type, "getBaseMetaTileEntity", PIPE, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader));
            Class<?> tile = Class.forName("gregtech.api.metatileentity.BaseMetaPipeEntity", false, loader);
            baseMeta = method(tile, "getMetaTileEntity", tile.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = method(tile, "getMetaTileID", tile.getName(), int.class);
            connected = method(type, "isConnectedAtSide", PIPE, boolean.class, ForgeDirection.class);
            color = method(tile, "getColorization", tile.getName(), byte.class);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class); size = GregTechInventoryAbi.size(type, COMMON);
            shape(prototype);
            for (FluidStack value : array(prototype)) if (value != null) throw gap("流体管原型含存量");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition == null || definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical)
                || !definition.pipe || !"fluid_pipe".equals(definition.family)) throw gap("流体管 Definition 与固定注册身份不符");
            shape(prototype);
        }
        boolean manual(Object value) throws IOException {
            NBTTagCompound nativeState = new NBTTagCompound(); call(save, value, nativeState);
            if (nativeState.hasKey("mConnections") && !nativeState.hasKey("mConnections", 1)) throw gap("流体管原生玩家连接字段类型变化");
            return nativeState.hasKey("mConnections", 1);
        }
        void layout(SemanticValue value, Object meta) throws IOException {
            String invalid = GregTechFluidPipeProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) throw gap(invalid);
            Boolean marker = GregTechFluidPipeProfile.manualConnections(value);
            if (manual(meta) != manualConnections || marker != null && marker.booleanValue() != manualConnections)
                throw gap("流体管 manual_connections 与当前原生持久玩家连接事实不同");
        }
        FluidStack[] array(Object value) throws IOException { try { return (FluidStack[]) stacks.get(value); } catch (IllegalAccessException failure) { throw new IOException("流体管公开数组不可读", failure); } }
        void shape(Object value) throws IOException {
            if (manual(value) != manualConnections) throw gap("流体管原生玩家连接持久模式变化");
            try {
                if (registryField.get(null) != registry || registry[id] != prototype || value == null || value.getClass() != type
                    || !canonical.equals(call(name, value)) || countField.getInt(value) != count || rateField.getInt(value) != rate || (Integer) call(capacity, value) != total
                    || heat.getInt(value) != heatValue || gas.getBoolean(value) != gasValue || Float.floatToIntBits(thickness.getFloat(value)) != Float.floatToIntBits(thicknessValue)
                    || material.get(value) != materialValue || stats != null && stats.get(value) != statsValue) throw gap("流体管固定身份/容量/材质/通道事实变化");
            } catch (IllegalAccessException failure) { throw new IOException("流体管公开事实不可读", failure); }
            FluidStack[] values = array(value); ItemStack[] inventory = (ItemStack[]) call(real, value);
            if (values == null || values.length != count || inventory == null || inventory.length != 0 || (Integer) call(size, value) != 0) throw gap("流体管真实通道或零库存形状变化");
            if (value != prototype) {
                Object tile = call(base, value);
                if (tile == null || call(baseMeta, tile) != value || (Integer) call(baseId, tile) != id) throw gap("流体管现场 TE/MTE 身份不符");
            }
        }
    }
    public static final class Store implements GregTechFluidStore {
        private final Facts facts; private final GregTechFluidFacts fluids; private final ForgeGregTechMachines.Definition definition;
        Store(Facts facts, GregTechFluidFacts fluids, ForgeGregTechMachines.Definition definition) { this.facts = facts; this.fluids = fluids; this.definition = definition; }
        public ForgeGregTechMachines.Definition definition() { return definition; }
        public void require(SemanticValue state) throws IOException {
            facts.definition(definition); String problem = GregTechFluidPipeProfile.layoutProblem(state, facts.count);
            if (problem.isEmpty()) problem = GregTechMetaResources.fluidsProblem(fluids(state));
            if (!problem.isEmpty()) throw gap(problem);
            SemanticValue normalized = definition.profiles.normalize(state);
            SemanticValue layout = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(normalized, GregTechFluidPipeProfile.ID);
            if (layout != null) facts.layout(layout, facts.prototype);
            if (!facts.manualConnections && GregTechFluidPipeProfile.manualConnections(layout) == null) {
                SemanticValue connections = SemanticFields.get(normalized, "connections"), flags = SemanticFields.get(normalized, "connection_flags");
                if (connections != null && (connections.type != SemanticValue.Type.LIST || !connections.list().isEmpty()) || flags != null && flags.bits() != 0)
                    throw gap("旧流体管显式连接缺完整来源布局证明，原生持久玩家连接入口未定");
            }
            for (String key : new String[] {"stored_energy", "stored_steam"}) {
                SemanticValue value = GregTechMetaResources.resource(state, key);
                if (value != null && (value.type != SemanticValue.Type.LONG || value.bits() != 0)) throw gap("流体管没有正常 EU/蒸汽存储入口：" + key);
            }
            for (Map.Entry<String, SemanticValue> entry : fluids(state).propertyValues().entrySet()) {
                int index = GregTechFluidPipeProfile.index(entry.getKey());
                if (index < 0 || index >= facts.count) throw gap("流体管未声明正式通道：" + entry.getKey());
                if (amount(entry.getValue()) > facts.perChannel) throw gap("流体管目标超过原型每通道容量");
                stack(entry.getValue(), amount(entry.getValue()));
            }
        }
        private FluidStack stack(SemanticValue value, int amount) throws IOException {
            // 唯一材料编码决定命名身份与完整 typed tag；固定流体事实核 delegate 代际。
            GregTechFluidMaterials.data(value); FluidStack stack = fluids.stack(value, amount);
            if (stack.getFluid().getID() <= 0) throw gap("流体管原生 fill 拒绝非正 fluid ID"); return stack;
        }
        public SemanticValue read(Object meta) throws IOException {
            facts.definition(definition); facts.shape(meta); FluidStack[] values = facts.array(meta);
            FluidTankInfo[] info = (FluidTankInfo[]) call(facts.tankInfo, meta, ForgeDirection.UNKNOWN);
            if (info == null || info.length != facts.count) throw gap("流体管公开 tankInfo 通道数变化");
            NBTTagCompound saved = new NBTTagCompound(); call(facts.save, meta, saved); Map<String, SemanticValue> result = new TreeMap<>();
            for (int i = 0; i < facts.count; i++) {
                if (info[i] == null || info[i].capacity != facts.perChannel || info[i].fluid != values[i]) throw gap("流体管 tankInfo 数量/引用/容量不符");
                String root = GregTechFluidPipeProfile.root(i);
                if (values[i] == null) { if (saved.hasKey(root)) throw gap("流体管空通道原 save 出现流体"); continue; }
                SemanticValue value = fluids.value(values[i]).semantic();
                if (amount(value) > facts.perChannel || !saved.hasKey(root, 10) || !GregTechMetaCodec.fluidTag(value).equals(saved.getCompoundTag(root))) throw gap("流体管完整 typed tag/数量原 save 读回不符");
                result.put(GregTechFluidPipeProfile.slot(i), value);
            }
            Decoded decoded = decode(saved);
            if (!decoded.problem.isEmpty() || !decoded.fluids.equals(SemanticFields.value(result))) throw gap("流体管原 save 有额外未归属流体通道");
            return SemanticFields.value(result);
        }
        public Object meta(net.minecraft.tileentity.TileEntity tile) throws IOException {
            Object meta = call(facts.baseMeta, tile); facts.shape(meta); if (call(facts.base, meta) != tile) throw gap("流体管现场载体变化"); return meta;
        }
        public net.minecraft.tileentity.TileEntity tile(Object meta) throws IOException {
            facts.shape(meta); Object tile = call(facts.base, meta);
            if (!(tile instanceof net.minecraft.tileentity.TileEntity)) throw gap("流体管原生载体不是 TE");
            return (net.minecraft.tileentity.TileEntity) tile;
        }
        public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { require(target); return withFluids(target, read(meta)); }
        public void preflightTopology(Object meta, SemanticValue target) throws IOException {
            require(target); facts.shape(meta);
            if (GregTechFluidPipeBinding.shutter(SemanticFields.get(target, "covers")) || GregTechFluidPipeBinding.shutter(GregTechCoverContent.observe(tile(meta), definition.covers)))
                throw gap("流体管通道恢复未接管快门派生锁");
            // 只有原 MTE save 显式声明的 GT6 玩家连接可核保持；Base TE 的网络镜像不参与门禁。
            NBTTagCompound nativeState = new NBTTagCompound(); call(facts.save, meta, nativeState);
            if (!nativeState.hasKey("mConnections")) return;
            if (!nativeState.hasKey("mConnections", 1)) throw gap("流体管原生玩家连接字段类型变化");
            int mask = 0, desired = 0;
            SemanticValue connections = SemanticFields.get(target, "connections");
            if (connections != null) {
                if (connections.type != SemanticValue.Type.LIST) throw gap("流体管连接方向须为列表");
                mask |= 63;
                desired |= GregTechMetaState.bits(connections);
            }
            SemanticValue flags = SemanticFields.get(target, "connection_flags");
            if (flags != null) { mask |= 192; desired |= (int) flags.bits(); }
            if ((nativeState.getByte("mConnections") & mask) != desired)
                throw gap("流体管资源动作保留当前玩家连接/标志，拓扑变更须原生独立能力");
        }
        public void preflightConfiguration(Object meta, SemanticValue target) throws IOException { preflightTopology(meta, target); definition.profiles.preflight(definition, configurationState(meta, target), meta); }
        @Override public Session prepareFill(Object meta, SemanticValue target) throws IOException {
            preflightConfiguration(meta, target); return new Session(this, meta, fluids(target), read(meta), false);
        }
        public Session prepare(Object meta, SemanticValue target, boolean restore) throws IOException { preflightTopology(meta, target); return new Session(this, meta, fluids(target), read(meta), restore); }
        public List<Material> materials(SemanticValue target, SemanticValue before) throws IOException { require(target); return new Session(this, null, fluids(target), before, false).materials(); }
        public void preflightNew(SemanticValue target) throws IOException {
            preflightNew(target, false);
        }
        public void preflightRestoreNew(SemanticValue target) throws IOException {
            preflightNew(target, true);
        }
        private void preflightNew(SemanticValue target, boolean replacement) throws IOException {
            require(target);
            if (newConnections(target) != 0 && !replacement && !fluids(target).propertyValues().isEmpty())
                throw gap("生存铺设已连接的流体管时须先关闭罐内流体初装");
            new Session(this, null, fluids(target), SemanticValue.properties(), false);
        }
        private int newConnections(SemanticValue target) throws IOException {
            SemanticValue connections = SemanticFields.get(target, "connections");
            SemanticValue flags = SemanticFields.get(target, "connection_flags");
            if (GregTechFluidPipeBinding.shutter(SemanticFields.get(target, "covers"))
                || flags != null && (flags.type != SemanticValue.Type.INT || flags.bits() != 0))
                throw gap("流体管新主体不支持快门或非零连接标志");
            if (connections == null) return 0;
            if (connections.type != SemanticValue.Type.LIST) throw gap("流体管连接方向须为列表");
            if (connections.list().isEmpty()) return 0;
            SemanticValue layout = GregTechMetaProfiles.values(definition.profiles.normalize(target), GregTechFluidPipeProfile.ID);
            if (!facts.manualConnections || !Boolean.TRUE.equals(GregTechFluidPipeProfile.manualConnections(layout)))
                throw gap("流体管非空连接需要原生持久玩家连接布局");
            return GregTechMetaState.bits(connections);
        }
        /** 邻居通知可晚于安装回执。即使没有要投入的流体，也不能让 GT 自检替邻管开关。 */
        public void checkPlacement(World world, int x, int y, int z, SemanticValue target) throws IOException {
            int mask = newConnections(target);
            if (!facts.manualConnections) return;
            int color = SemanticFields.integer(target, "color", -1);
            SemanticValue covers = GregTechCoverContent.covers(target, definition.covers);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                TileEntity neighbor = GregTechLoadedTiles.neighbor(world, x, y, z, side);
                boolean covered = SemanticFields.get(covers, GregTechCoverState.SIDES.get(side.ordinal())) != null;
                checkJoint(neighbor, side, (mask & side.flag) != 0, color, covered);
            }
        }
        void checkReplacement(ForgeBlockContent.RestoreContext context) throws IOException {
            SemanticValue target = context.target.state;
            newConnections(target);
            if (!facts.manualConnections) return;
            Object candidate = meta(context.replacement);
            preflightTopology(candidate, target);
            int color = (Byte) call(facts.color, context.replacement);
            Object previous = fluidPipe(context.previous);
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                boolean open = connected(candidate, side);
                if (previous != null && connected(previous, side) != open)
                    throw gap("流体管完整替换不能改变已有玩家连接：" + side);
                TileEntity neighbor = GregTechLoadedTiles.neighbor(context.world, context.x, context.y, context.z, side);
                checkJoint(neighbor, side, open, color, open && GregTechCoverContent.validCoverAt(context.replacement, side) != null);
            }
        }
        private void checkJoint(TileEntity neighbor, ForgeDirection side, boolean open, int color, boolean covered) throws IOException {
            Object other = fluidPipe(neighbor);
            if (other == null) return; // 朝向空位的开口可等待下一节，不提前改写对面。
            ForgeDirection opposite = side.getOpposite();
            if (open != connected(other, opposite)) throw gap("流体管与邻管的连接方向不对称：" + side);
            if (!open) return;
            int otherColor = (Byte) call(facts.color, neighbor);
            if (color >= 0 && otherColor >= 0 && color != otherColor)
                throw gap("流体管相邻连接染色不兼容：" + side);
            if (covered || GregTechCoverContent.validCoverAt(neighbor, opposite) != null)
                throw gap("流体管相接面带盖板，无法保证原生自检保留连接：" + side);
        }
        private Object fluidPipe(TileEntity tile) throws IOException {
            if (!GregTechPipeCoverHandling.isPipe(tile)) return null;
            Object meta = call(facts.baseMeta, tile);
            if (meta == null) throw gap("管道载体缺少有效原型，无法核实相邻连接");
            if (!ForgeGregTechMachines.inherits(meta.getClass(), GregTechFluidPipeBinding.TYPE)) return null;
            if (!GregTechFluidPipeBinding.supported(meta) || call(facts.base, meta) != tile)
                throw gap("无法确认既有流体管的连接归属");
            return meta;
        }
        private boolean connected(Object meta, ForgeDirection side) throws IOException {
            return (Boolean) call(facts.connected, meta, side);
        }
        public String tankField(String slot) throws IOException {
            facts.definition(definition); int index = GregTechFluidPipeProfile.index(slot);
            if (index < 0 || index >= facts.count) throw gap("流体管未声明通道：" + slot); return GregTechFluidPipeProfile.root(index);
        }
    }
    private static final class Step {
        final int amount; final SemanticValue fluid, after; final boolean drain;
        Step(int amount, SemanticValue fluid, SemanticValue after, boolean drain) { this.amount = amount; this.fluid = fluid; this.after = after; this.drain = drain; }
    }
    public static final class Session implements GregTechFluidStore.FillSession {
        private final Store owner; private final Object meta; private final FluidStack[] reference;
        private final SemanticValue before, desired; private final List<Step> steps = new ArrayList<>();
        private final List<Material> materials; private boolean consumed, started;
        Session(Store owner, Object meta, SemanticValue desired, SemanticValue before, boolean restore) throws IOException {
            this.owner = owner; this.meta = meta; this.before = before; this.desired = desired; reference = meta == null ? null : owner.facts.array(meta);
            String invalid = GregTechMetaResources.fluidsProblem(before); if (!invalid.isEmpty()) throw gap(invalid);
            SemanticValue working = before;
            if (restore) {
                for (int i = 0; i < owner.facts.count; i++) {
                    String slot = GregTechFluidPipeProfile.slot(i); SemanticValue held = SemanticFields.get(working, slot), wanted = SemanticFields.get(desired, slot);
                    if (held == null || Objects.equals(held, wanted) || sameKind(held, wanted) && amount(wanted) >= amount(held)) continue;
                    int remove = sameKind(held, wanted) ? amount(held) - amount(wanted) : amount(held);
                    if (remove < 0 || firstKind(working, held, owner.facts.count) != i) throw gap("流体管公开 keyed drain 仅选择首个同完整key通道，当前目标减少/改种不可独立到达");
                    SemanticValue remaining = amount(held) == remove ? null : quantity(held, amount(held) - remove);
                    working = remaining == null ? SemanticFields.without(working, slot) : SemanticFields.with(working, slot, remaining);
                    steps.add(new Step(remove, held, working, true));
                }
            }
            SemanticValue additions = SemanticValue.properties();
            for (int i = 0; i < owner.facts.count; i++) {
                String slot = GregTechFluidPipeProfile.slot(i); SemanticValue held = SemanticFields.get(working, slot), wanted = SemanticFields.get(desired, slot);
                if (held != null && (wanted == null || !sameKind(held, wanted) || amount(wanted) < amount(held))) throw gap("流体管保留空目标、异种/fulltag变化或超量通道");
                int delta = amount(wanted) - amount(held);
                if (delta == 0 && Objects.equals(held, wanted)) continue;
                int selected = select(working, wanted, owner.facts.count);
                if (selected != i) throw gap("流体管原 fill 选择 channel_" + selected + "，不能独立填充 " + slot + "；保留 holes/重复流体来源");
                working = SemanticFields.with(working, slot, wanted); steps.add(new Step(delta, wanted, working, false));
                additions = SemanticFields.with(additions, slot, quantity(wanted, delta));
            }
            if (!desired.equals(working)) throw gap("流体管含额外未声明通道");
            materials = GregTechFluidMaterials.materials(withFluids(SemanticValue.properties(), additions));
        }
        public List<Material> materials() { return Collections.unmodifiableList(materials); }
        public boolean started() { return started; }
        private void unchanged(SemanticValue expected) throws IOException {
            if (meta == null || reference != owner.facts.array(meta) || !expected.equals(owner.read(meta))) throw gap("流体管行动中的数组引用或 expected 变化");
        }
        /** 模拟即使抛异常也要核未变；无法证明未变的结果不能按首写前失败退还。 */
        private int simulate(Step step, SemanticValue expected) throws IOException {
            try { return (Integer) call(owner.facts.fill, meta, ForgeDirection.UNKNOWN, owner.stack(step.fluid, step.amount), false); }
            finally {
                try {
                    if (!expected.equals(owner.read(meta)) || reference != owner.facts.array(meta)) throw new Uncertain("流体管原 fill(false) 改变真实通道");
                } catch (Uncertain mutation) { throw mutation; }
                catch (IOException | RuntimeException failure) { throw new Uncertain("流体管原 fill(false) 后无法证明通道未变", failure); }
            }
        }
        /** 每次只核原 fill(false) 数量及不变性；后续通道由 exact 选择规则与真实写后读回共同证明。 */
        public void preflight() throws IOException {
            unchanged(before);
            for (Step step : steps) if (!step.drain) {
                int accepted = simulate(step, before);
                if (accepted != step.amount) throw gap("流体管原 fill(false) 未接受完整正差量");
            }
        }
        public List<Material> write(BooleanSupplier live) throws IOException { return write(live, null); }
        @Override public List<Material> write(BooleanSupplier live, GregTechResourceOperations.WriteBoundary boundary) throws IOException {
            if (consumed) throw gap("流体管行动已消费"); unchanged(before); consumed = true; SemanticValue expected = before;
            for (Step step : steps) {
                unchanged(expected); if (!live.getAsBoolean()) throw gap("流体管原写入边界授权或世界身份变化");
                if (step.drain) {
                    FluidStack request = owner.stack(step.fluid, step.amount == 0 ? 1 : step.amount);
                    if (boundary != null) boundary.begin(); started = true; FluidStack drained = (FluidStack) call(owner.facts.drain, meta, ForgeDirection.UNKNOWN, request, true);
                    if (step.amount == 0 ? drained != null : drained == null || drained.amount != step.amount || !request.isFluidEqual(drained))
                        throw new Uncertain("流体管原 keyed drain 未交付完整预期流体");
                } else {
                    FluidStack incoming = owner.stack(step.fluid, step.amount);
                    int accepted = simulate(step, expected);
                    if (accepted != step.amount) throw gap("流体管写前原 fill 拒绝完整正差量");
                    if (!live.getAsBoolean()) throw gap("流体管原 fill 前授权变化");
                    if (boundary != null) boundary.begin(); started = true; int written = (Integer) call(owner.facts.fill, meta, ForgeDirection.UNKNOWN, incoming, true);
                    if (written != step.amount) throw new Uncertain("流体管原 fill 返回量与已预扣正差不符");
                }
                expected = step.after; unchanged(expected);
            }
            if (!live.getAsBoolean() || !desired.equals(owner.read(meta))) throw new Uncertain("流体管写后授权或完整通道读回不符"); return materials();
        }
    }
    private static int firstKind(SemanticValue values, SemanticValue wanted, int count) throws IOException {
        for (int i = 0; i < count; i++) if (sameKind(SemanticFields.get(values, GregTechFluidPipeProfile.slot(i)), wanted)) return i;
        return -1;
    }
    private static int select(SemanticValue values, SemanticValue wanted, int count) throws IOException {
        int selected = -1;
        for (int i = 0; i < count; i++) {
            SemanticValue held = SemanticFields.get(values, GregTechFluidPipeProfile.slot(i));
            if (sameKind(held, wanted)) return i;
            if (held == null && selected < 0) selected = i;
        }
        return selected;
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
