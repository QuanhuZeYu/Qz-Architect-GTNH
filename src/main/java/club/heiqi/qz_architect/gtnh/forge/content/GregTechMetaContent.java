package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import gregtech.api.util.GTUtility;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachines;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** loadComplete 命名原型快照与 world 字段投影；成品 mID 和 world metadata 分属不同编码。 */
public final class GregTechMetaContent {
    private static volatile Map<String, ForgeGregTechMachines.Definition> definitions = Collections.emptyMap();
    private GregTechMetaContent() {}

    static void publish(Map<String, ForgeGregTechMachines.Definition> values) {
        definitions = Collections.unmodifiableMap(new HashMap<>(values));
    }

    public static String family(Object prototype) {
        String base = "gregtech.api.metatileentity.";
        for (String[] type : new String[][] {{"implementations.MTEBasicMachine", "basic"}, {"implementations.MTECable", "cable"},
            {"implementations.MTEFluidPipe", "fluid_pipe"}, {"implementations.MTEItemPipe", "item_pipe"}, {"implementations.MTEFrame", "frame"},
            {"MetaPipeEntity", "pipe"}})
            if (ForgeGregTechMachines.inherits(prototype.getClass(), base + type[0])) return type[1];
        return "machine";
    }

    static ForgeGregTechMachines.Definition definition(String name) { return definitions.get(name); }

    public static String contract(String name) {
        ForgeGregTechMachines.Definition value = definitions.get(name);
        if (value == null) return null;
        return value.family.equals("basic") ? GregTechContracts.BASIC_MACHINE
            : value.pipe ? GregTechContracts.META_PIPE : GregTechContracts.META_TILE;
    }

    public static SemanticValue capture(String name, NBTTagCompound data, int slots) throws IOException {
        club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent content = club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.snapshot();
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        String resolved = machines.sourceNameBound(name, data);
        String contract = machines.contractBound(resolved);
        if (contract == null) contract = GregTechContracts.META_TILE;
        club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.Adapter adapter = content.adapter(contract);
        if (!(adapter instanceof ForgeGregTechMachines)) return null;
        return resolved == null ? ((ForgeGregTechMachines) adapter).sourceGapBound(name, data)
            : ((ForgeGregTechMachines) adapter).captureBound(resolved, data, slots, false);
    }

    static SemanticValue capture(ForgeGregTechMachines.Definition definition, String name, NBTTagCompound data, int slots, boolean fresh) throws IOException {
        if (definition == null) return null;
        // 固定模块决定来源的物理布局，虚拟或远端代理不进入普通库存。
        String layoutProblem = "";
        try {
            int localSlots = definition.profiles.captureInventorySlots(definition, null);
            if (localSlots >= 0) {
                // 新捕获的负槽数保留前置现场拒绝；固定源布局仅用于继续解析已知材料。
                if (fresh && slots < 0) layoutProblem = "GT捕获未取得有效的所属本地库存现场布局";
                slots = localSlots;
            }
        } catch (ForgeBlockContent.HostEncodingGap unavailable) {
            layoutProblem = unavailable.getMessage();
        }
        SemanticValue state = definition.family.equals("basic") ? GregTechCapture.basicMachine(name, NbtSnapshot.encode(data))
            : SemanticValue.properties(SemanticValue.property("machine", SemanticValue.text(name)),
                SemanticValue.property("family", SemanticValue.text(definition.family)));
        state = SemanticFields.with(state, "properties", ForgeSemanticNbt.project(data));
        if (!layoutProblem.isEmpty()) state = gap(state, layoutProblem);
        if (!definition.pipe && !definition.family.equals("basic") && data.hasKey("mFacing", 2)) {
            int side = data.getShort("mFacing");
            if (side >= 0 && side < 6) state = SemanticFields.with(state, "facing", SemanticValue.text(GregTechMetaState.SIDES.get(side)));
        }
        if (definition.pipe && data.hasKey("mConnections", 1))
            state = SemanticFields.with(state, "connection_flags", SemanticValue.intValue(data.getByte("mConnections") & 192));
        // mLastReceivedFrom是收货/本tick接收历史，仅保同份properties，不提升为目标配置。
        NBTTagCompound inventoryData = (NBTTagCompound) data.copy();
        GregTechMetaBindings.Captured captured = definition.profiles.capture(definition, data, inventoryData, slots);
        if (!captured.profiles.propertyValues().isEmpty()) state = SemanticFields.with(state, "profiles", captured.profiles);
        if (!captured.resources.propertyValues().isEmpty()) {
            SemanticValue resources = captured.resources;
            for (String[] field : new String[][] {{"stored_energy", "mStoredEnergy"}, {"stored_steam", "mStoredSteam"}})
                if (data.hasKey(field[1])) resources = SemanticFields.with(resources, field[0], ForgeSemanticNbt.project(data.getTag(field[1])));
            state = SemanticFields.with(state, "resources", resources);
        }
        if (!captured.problem.isEmpty()) state = gap(state, captured.problem);
        if(GregTechHatchBindings.humongous(definition.prototype())) {
            if(definition.inputFacts==null)state=gap(state,"Humongous来源缺固定原型4/现场3布局事实");
            else try {
                String layout=definition.inputFacts.sourceProblem(data,slots);if(!layout.isEmpty())state=gap(state,layout);
            }catch(IOException unavailable){state=gap(state,unavailable.getMessage());}
            GregTechHatchBindings.InputFacts.project(inventoryData);
        }
        if(GregTechMultiInputBinding.supported(definition.prototype())) {
            if(definition.multiInput==null)state=gap(state,"MultiInput缺固定四槽能力，保留raw");
            else {String problem=definition.multiInput.sourceProblem(data,slots);if(!problem.isEmpty())state=gap(state,problem);}
            GregTechMultiInputBinding.projectInventory(inventoryData);
        }
        if(GregTechCompressedInputBinding.supported(definition.prototype())){
            inventoryData.setTag("Inventory",new net.minecraft.nbt.NBTTagList());
            slots=GregTechCompressedInputBinding.inputPrototype(definition.prototype())?1:0; // 输入raw0 ghost/输出backing0；AE资源不从普通库存计费。
            if(definition.compressedInput==null)state=gap(state,"压缩库固定事实不可用，保留原来源");
        }
        definition.profiles.projectOwnedInventory(definition, inventoryData, captured.resources);
        SemanticValue inventory = InventoryCapture.integerSlots(inventoryData, "Inventory", "IntSlot", slots);
        if (inventory == null) state = gap(state, "GT库存槽位或物品资料无法完整解释");
        else state = SemanticFields.with(state, "inventory", inventory);
        Map<String, SemanticValue> fluids = new java.util.TreeMap<>();
        boolean multi=GregTechMultiInputBinding.supported(definition.prototype());
        for (Object key : data.func_150296_c()) if (data.hasKey((String) key, 10)) {
            String slot=(String)key;
            if(!definition.profiles.localFluidSource(definition,slot))continue;
            if(multi){int index=-1;for(int i=0;i<4;i++)if(slot.equals("mFluid"+i)){index=i;break;}
                if(index<0)continue;slot=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.slot(index);}
            NBTTagCompound fluid = data.getCompoundTag((String) key);
            if (fluid.hasKey("FluidName", 8) && fluid.hasKey("Amount", 3)) fluids.put(slot, ForgeSemanticNbt.project(fluid));
        }
        state = SemanticFields.with(state, "fluids", SemanticFields.value(fluids));
        state = SemanticFields.with(state, "block_entity", SemanticValue.bool(true));
        String previous = SemanticFields.text(state, "semantic_gap");
        state = GregTechCoverContent.captureState(state, data, fresh, definition.covers);
        String coverGap = SemanticFields.text(state, "semantic_gap");
        if (previous != null && coverGap != null && !previous.equals(coverGap)) state = gap(state, previous);
        return definition.profiles.normalize(SemanticFields.with(state, "semantic_complete", SemanticValue.bool(true)));
    }

    public static SemanticValue observe(TileEntity tile) throws IOException { return ForgeGregTechMachines.from(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.snapshot()).observeBound(tile); }

    static SemanticValue observe(TileEntity tile, Map<String, ForgeGregTechMachines.Definition> definitions, GregTechMachineNames names) throws IOException {
        String canonical = GregTechCapture.basicMachineName(tile);
        if (canonical == null || !(tile instanceof net.minecraft.inventory.IInventory)) return null;
        NBTTagCompound data = new NBTTagCompound();
        tile.writeToNBT(data);
        String name = names.resolve(canonical, data);
        ForgeGregTechMachines.Definition definition = definitions.get(name);
        if (definition == null) return null;
        try { if (!definition.matches(tile)) return null; }
        catch (ReflectiveOperationException failure) { throw new IOException("GT读回身份ABI失败", ForgeGregTechMachines.cause(failure)); }
        int slots;
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            slots = definition.profiles.captureInventorySlots(definition, meta);
            if (slots < 0) slots = ((IInventory) tile).getSizeInventory();
        } catch (ReflectiveOperationException failure) {
            throw new IOException("GT所属本地库存观察失败", ForgeGregTechMachines.cause(failure));
        }
        SemanticValue state = capture(definition, name, data, slots, true);
        if (state == null) return null;
        try { state = SemanticFields.with(state, "covers", GregTechCoverContent.observe(tile, definition.covers)); }
        catch (ForgeBlockContent.HostEncodingGap coverGap) { state = gap(state, coverGap.getMessage()); }
        String problem = definition.profiles.sourceProblem(state, definition.covers.profiles);
        if (!problem.isEmpty()) state = gap(state, problem);
        return SemanticFields.without(state, "inventory", "properties");
    }

    private static SemanticValue gap(SemanticValue state, String problem) {
        String previous = SemanticFields.text(state, "semantic_gap");
        return SemanticFields.with(state, "semantic_gap", SemanticValue.text(previous == null || previous.isEmpty() ? problem : previous + ";" + problem));
    }

    public static SemanticValue observation(SemanticValue observed, SemanticValue target) { return observation(observed, target, null); }
    static SemanticValue observation(SemanticValue observed, SemanticValue target, GregTechMetaBindings.Snapshot profiles) {
        observed = profiles == null ? GregTechMachines.observation(observed, target) : profiles.observation(observed, target);
        for (String field : new String[] {"family", "connections", "connection_flags", "input_disabled"})
            if (SemanticFields.get(target, field) == null) observed = SemanticFields.without(observed, field);
        return observed;
    }

    public static void configure(TileEntity tile, SemanticValue state) throws ReflectiveOperationException, IOException { ForgeGregTechMachines.configure(tile, state); }

    static void configure(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws ReflectiveOperationException, IOException {
        Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        definition.profiles.preflight(definition, state, meta);
        if (SemanticFields.get(state, "color") != null) tile.getClass().getMethod("setColorization", byte.class).invoke(tile, (byte) SemanticFields.integer(state, "color", -1));
        SemanticValue outputs = SemanticFields.get(state, "redstone_outputs");
        if (outputs != null) for (String side : GregTechMetaState.SIDES)
            tile.getClass().getMethod("setOutputRedstoneSignal", ForgeDirection.class, byte.class).invoke(tile,
                ForgeDirection.valueOf(side.toUpperCase(java.util.Locale.ROOT)), (byte) SemanticFields.integer(outputs, side, 0));
        if (SemanticFields.get(state, "strong_redstone") != null) tile.getClass().getMethod("setStrongRedstone", byte.class).invoke(tile, (byte) GregTechMetaState.bits(SemanticFields.get(state, "strong_redstone")));
        definition.profiles.apply(definition, state, meta);
        if (ForgeGregTechMachines.inherits(tile.getClass(), "gregtech.api.metatileentity.BaseMetaPipeEntity")) {
            if (SemanticFields.get(state, "connections") != null) {
                byte bits = (byte) (GregTechMetaState.bits(SemanticFields.get(state, "connections")) | SemanticFields.integer(state, "connection_flags", 0));
                // 只写本格公开持久状态；connect/disconnect 会修改邻格，不用于单格事务。
                tile.getClass().getField("mConnections").setByte(tile, bits);
                meta.getClass().getField("mConnections").setByte(meta, bits);
            }
            if (SemanticFields.get(state, "input_disabled") != null)
                meta.getClass().getField("mDisableInput").setByte(meta, (byte) GregTechMetaState.bits(SemanticFields.get(state, "input_disabled")));
        }
        tile.markDirty();
    }

    /** 宿主资源映射核当前持久槽、命名流体和原型容量，不承担生存供给。 */
    static void resources(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        String owned = definition.profiles.resourceProblem(state);
        if (!owned.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(owned);
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, key);
            // 已核本地能源策略的raw LONG含overcap是原可保存值；额定cap仅属于增量操作写前条件。
            // 资格独立于appearance捕获成功，旧磨粉机及其它族仍走原容量上界。
            if (key.equals("stored_energy") && definition.energyStore != null && definition.energyStore.preservesRawEnergy()) {
                definition.energyStore.require(state);
                continue;
            }
            if (amount != null && amount.bits() > 0 && amount.bits() > definition.resourceCapacity(key))
                throw new ForgeBlockContent.HostEncodingGap("GT目标资源超过原型容量或缺少承载能力：" + key);
        }
        if(GregTechCompressedInputBinding.supported(definition.prototype())){
            if(definition.compressedInput==null)throw new ForgeBlockContent.HostEncodingGap("压缩库缺固定资源事实");
            definition.compressedInput.require(state);return;
        }
        if(GregTechMultiInputBinding.supported(definition.prototype())){
            if(definition.multiInput==null)throw new ForgeBlockContent.HostEncodingGap("MultiInput缺固定四槽资源能力");
            definition.multiInput.require(state);return;
        }
        SemanticValue fluids = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids");
        if (fluids == null) return;
        for (Map.Entry<String, SemanticValue> tank : fluids.propertyValues().entrySet()) {
            tankField(definition, tank.getKey());
            String name = SemanticFields.text(tank.getValue(), "fluid");
            if (net.minecraftforge.fluids.FluidRegistry.getFluid(name) == null)
                throw new ForgeBlockContent.HostEncodingGap("宿主缺少流体：" + name);
            long capacity = definition.resourceCapacity("fluid");
            if (capacity <= 0 || SemanticFields.integer(tank.getValue(), "amount", -1) > capacity)
                throw new ForgeBlockContent.HostEncodingGap("GT目标流体超过原型槽容量或缺少承载能力：" + tank.getKey());
            GregTechMetaCodec.fluidTag(tank.getValue());
            if (definition.fluidTank != null) definition.fluidTank.require(state);
        }
    }

    static String tankField(ForgeGregTechMachines.Definition definition, String tank) throws IOException {
        if(definition.multiInput!=null){int index=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.index(tank);
            if(index<0)throw new ForgeBlockContent.HostEncodingGap("MultiInput未声明正式槽："+tank);return "mFluid"+index;}
        if (definition.family.equals("basic")) {
            if (tank.equals("input")) return "mFluid";
            if (tank.equals("output")) return "mFluidOut";
            if (tank.equals("recipe_output")) return "mOutputFluid";
        }
        if (definition.family.equals("fluid_pipe") && tank.equals("channel_0")) return "mFluid";
        if (tank.equals("input") && definition.fluidTank != null
            && (definition.profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.FLUID_OUTPUT_ID)
                || definition.profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.FLUID_INPUT_ID)
                || definition.profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile.ID))) return "mFluid";
        throw new ForgeBlockContent.HostEncodingGap("GT原型未声明流体持久槽：" + tank);
    }

    /** 与 GT 265 配置包共用合法电路集合；完整数值和 NBT 必须对应集合中的实际成员。 */
    static ItemStack circuit(ForgeGregTechMachines.Definition definition, SemanticValue ghost) throws IOException {
        if (ghost == null) return null;
        if (definition == null || definition.circuitSlot < 0) throw new ForgeBlockContent.HostEncodingGap("GT原型没有可配置电路槽");
        if (ghost.type != SemanticValue.Type.PROPERTIES) throw new ForgeBlockContent.HostEncodingGap("GT幽灵电路不是compound");
        if (ghost.propertyValues().isEmpty()) return null;
        SemanticValue item = SemanticFields.get(ghost, "item");
        if (ghost.propertyValues().size() != 2 || SemanticFields.integer(ghost, "slot", -1) != definition.circuitSlot
            || item == null || SemanticFields.integer(item, "count", -1) != 1)
            throw new ForgeBlockContent.HostEncodingGap("GT原型电路槽与正式配置不符");
        ItemStack requested = ForgeInventoryCodec.stack(item);
        NBTTagCompound requestedTag = ForgeInventoryCodec.itemTag(item);
        for (ItemStack legal : GTUtility.getAllIntegratedCircuits()) {
            if (!GTUtility.areStacksEqual(legal, requested) || legal.getItemDamage() != requested.getItemDamage()) continue;
            ItemStack copy = legal.copy();
            copy.stackSize = 1;
            NBTTagCompound canonicalTag = new NBTTagCompound();
            copy.writeToNBT(canonicalTag);
            if (!canonicalTag.equals(requestedTag)) continue;
            SemanticValue hasNbt = SemanticFields.get(item, "has_nbt");
            if (hasNbt != null && (hasNbt.type != SemanticValue.Type.BOOLEAN || (hasNbt.bits() != 0) != copy.hasTagCompound())) continue;
            copy.stackSize = 0;
            return copy;
        }
        throw new ForgeBlockContent.HostEncodingGap("GT幽灵电路不属于当前合法集成电路集合或完整物品资料不匹配");
    }

    /** 实物槽按实际 MTE 方法验收；仅 basic 的电池/special GUI 槽补足自动化校验所排除的入口。 */
    /** 历史便捷入口明确采用当前默认表；实际adapter入口始终传本用途固定Definition。 */
    public static ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner) {
        return inventory(tile, owner, definitions.get(SemanticFields.text(owner.state, "machine")));
    }
    static ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner, ForgeGregTechMachines.Definition fixed) {
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (fixed == null || !fixed.matches(tile))
                throw new IllegalStateException("GT库存缺少匹配的固定原型，不能回退到代理库存");
            if (!(meta instanceof IInventory) || !(tile instanceof IInventory))
                throw new IllegalStateException("GT固定库存载体不再提供原库存接口，不能回退到默认库存");
            ForgeInventoryConstruction.Access local = fixed.profiles.localInventory(fixed, owner.state, tile, meta);
            if (local != null) return local;
            if (fixed != null && fixed.digitalChest != null && fixed.profiles.resourceProblem(owner.state).isEmpty()
                && club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile.resource(owner.state) != null)
                return new ForgeInventoryConstruction.Access() {
                    // 仍保持原3槽坐标，generic视图中owner槽为空且不可写；不能返回null触发Host的默认IInventory回退。
                    public int size() { return 3; }
                    public ItemStack get(int slot) { return null; }
                    public boolean accepts(int slot, ItemStack item) { return false; }
                    public int limit(int slot, ItemStack item) { return 0; }
                    public void set(int slot, ItemStack item) { throw new IllegalStateException("数字箱owner槽只能由整体资源INSTALL写入"); }
                };
            if(fixed!=null&&GregTechCompressedInputBinding.supported(fixed.prototype())){
                if(fixed.compressedInput==null)throw new IllegalStateException("压缩库不能回退为INT普通库存");
                try{fixed.compressedInput.shape(meta);}catch(IOException unavailable){throw new IllegalStateException("压缩总线原库资格失败",unavailable);}
                return new ForgeInventoryConstruction.Access(){
                    public int size(){return fixed.compressedInput.ordinarySlots();}public ItemStack get(int slot){return null;}public boolean accepts(int slot,ItemStack item){return false;}public int limit(int slot,ItemStack item){return 0;}
                    public void set(int slot,ItemStack item){throw new IllegalStateException("压缩库实物仅经AE资源INSTALL，raw0仅ghost");}
                };
            }
            if(fixed!=null&&GregTechLongDistanceBinding.supported(fixed.prototype())) {
                if(fixed.longDistanceFacts==null)throw new IllegalStateException("长距端点缺固定本地库存事实");
                try{fixed.longDistanceFacts.shape(meta,false);}catch(IOException unavailable){throw new IllegalStateException("长距本地slot0资格失效",unavailable);}
            }
            final java.util.Set<Integer> hidden = new java.util.HashSet<>(fixed==null ? Collections.emptySet() : fixed.profiles.hiddenInventorySlots(fixed));
            if(fixed!=null&&GregTechHatchBindings.humongous(fixed.prototype())) {
                if(fixed.inputFacts==null)throw new IllegalStateException("Humongous库存缺固定布局，不能回退为普通库存");
                try{fixed.inputFacts.shape(meta);}catch(IOException unavailable){throw new IllegalStateException("Humongous现场三槽布局不可用",unavailable);}
                hidden.add(2);
            }
            if(fixed!=null&&GregTechMultiInputBinding.supported(fixed.prototype())){
                if(fixed.multiInput==null)throw new IllegalStateException("MultiInput缺固定布局，不能回退generic库存");
                try{fixed.multiInput.shape(meta);}catch(IOException gap){throw new IllegalStateException("MultiInput非实物槽资格失败",gap);}
                hidden.addAll(java.util.Arrays.asList(0,1,2,3));
            }
            return new ForgeInventoryConstruction.Access() {
                final IInventory inventory = (IInventory) tile;
                private Object call(String name, Class<?>[] types, Object... args) {
                    try { return meta.getClass().getMethod(name, types).invoke(meta, args); }
                    catch (ReflectiveOperationException error) { throw new IllegalStateException("GT库存能力调用失败：" + name, ForgeGregTechMachines.cause(error)); }
                }
                public int size() { return inventory.getSizeInventory(); }
                public ItemStack get(int slot) { return hidden.contains(slot) ? null : inventory.getStackInSlot(slot); }
                public boolean accepts(int slot, ItemStack item) {
                    ForgeGregTechMachines.Definition definition = fixed;
                    if (definition == null || hidden.contains(slot) || slot == definition.circuitSlot || slot < 0 || slot >= size()) return false;
                    if (inventory.isItemValidForSlot(slot, item)) return true;
                    if (!definition.family.equals("basic")) return false;
                    int special = ((Number) call("getSpecialSlotIndex", new Class<?>[0])).intValue();
                    if (slot == special) return true;
                    for (String prefix : new String[] {"recharger", "decharger"}) {
                        int start = ((Number) call(prefix + "SlotStartIndex", new Class<?>[0])).intValue();
                        int count = ((Number) call(prefix + "SlotCount", new Class<?>[0])).intValue();
                        if (slot >= start && slot < start + count) return true;
                    }
                    return false;
                }
                public int limit(int slot, ItemStack item) {
                    if(hidden.contains(slot))return 0;
                    return ((Number) call("getStackSizeLimit", new Class<?>[] {int.class, ItemStack.class}, slot, item)).intValue();
                }
                public void set(int slot, ItemStack item) {
                    if (!accepts(slot, item) || item.stackSize > limit(slot, item)) throw new IllegalArgumentException("GT槽拒绝目标物品或堆叠数量");
                    // 原生setter经reobf映射；保留MTE直接写槽，避免载体统一化物品。
                    ((IInventory) meta).setInventorySlotContents(slot, item);
                    tile.markDirty();
                }
            };
        } catch (IOException unavailable) { throw new IllegalStateException("GT所属本地库存不可用，不能回退为代理库存", unavailable); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("读取GT库存载体失败", ForgeGregTechMachines.cause(error)); }
    }
}
