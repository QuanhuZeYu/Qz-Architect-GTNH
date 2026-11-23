package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** loadComplete 命名原型快照与 world 字段投影；成品 mID 和 world metadata 分属不同编码。 */
public final class GregTechMetaContent {
    private static volatile Map<String, ForgeGregTechMachines.Definition> definitions = Collections.emptyMap();
    private GregTechMetaContent() {}

    static void publish(Map<String, ForgeGregTechMachines.Definition> values) {
        definitions = Collections.unmodifiableMap(new HashMap<>(values));
    }

    /** 每个既有Snapshot固定一次载体ABI；输入/输出没有public setter，消音沿public setter通知。 */
    static MachineConfigurationFacts bindMachineConfiguration(Object prototype) {
        if (ForgeGregTechMachines.inherits(prototype.getClass(), "gregtech.api.metatileentity.MetaPipeEntity"))
            return new MachineConfigurationFacts(false, prototype.getClass(), null, null, null, null, null, null, "");
        try {
            Class<?> owner = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, prototype.getClass().getClassLoader());
            java.lang.reflect.Field input = machineFlag(owner, "mInputDisabled"), output = machineFlag(owner, "mOutputDisabled");
            java.lang.reflect.Method getBase = prototype.getClass().getMethod("getBaseMetaTileEntity");
            java.lang.reflect.Method getMuffler = owner.getMethod("isMuffled"), setMuffler = owner.getMethod("setMuffler", boolean.class);
            if (!getBase.getReturnType().getName().equals("gregtech.api.interfaces.tileentity.IGregTechTileEntity")
                || !getBase.getDeclaringClass().getName().equals("gregtech.api.metatileentity.MetaTileEntity")
                || !java.lang.reflect.Modifier.isFinal(getBase.getModifiers()) || java.lang.reflect.Modifier.isStatic(getBase.getModifiers())
                || getMuffler.getReturnType() != boolean.class || getMuffler.getDeclaringClass() != owner
                || setMuffler.getReturnType() != void.class || setMuffler.getDeclaringClass() != owner
                || java.lang.reflect.Modifier.isStatic(getMuffler.getModifiers()) || java.lang.reflect.Modifier.isStatic(setMuffler.getModifiers()))
                throw new NoSuchMethodException("BaseMetaTileEntity共同开关方法ABI不符");
            return new MachineConfigurationFacts(true, prototype.getClass(), owner, input, output, getBase, getMuffler, setMuffler, "");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return new MachineConfigurationFacts(true, prototype.getClass(), null, null, null, null, null, null,
                "GT机器共同开关固定ABI不可用：" + unavailable.getClass().getSimpleName());
        }
    }

    private static java.lang.reflect.Field machineFlag(Class<?> owner, String name) throws ReflectiveOperationException {
        java.lang.reflect.Field field = owner.getDeclaredField(name);
        int modifiers = field.getModifiers();
        if (field.getType() != boolean.class || !java.lang.reflect.Modifier.isPrivate(modifiers)
            || java.lang.reflect.Modifier.isStatic(modifiers) || java.lang.reflect.Modifier.isFinal(modifiers))
            throw new NoSuchFieldException("BaseMetaTileEntity共同开关字段ABI不符：" + name);
        field.setAccessible(true);
        return field;
    }

    public static final class MachineConfigurationFacts {
        private final boolean machine;
        private final Class<?> metaType, owner;
        private final java.lang.reflect.Field input, output;
        private final java.lang.reflect.Method getBase, getMuffler, setMuffler;
        private final String problem;
        private MachineConfigurationFacts(boolean machine, Class<?> metaType, Class<?> owner, java.lang.reflect.Field input,
            java.lang.reflect.Field output, java.lang.reflect.Method getBase, java.lang.reflect.Method getMuffler,
            java.lang.reflect.Method setMuffler, String problem) {
            this.machine = machine; this.metaType = metaType; this.owner = owner; this.input = input; this.output = output;
            this.getBase = getBase; this.getMuffler = getMuffler; this.setMuffler = setMuffler; this.problem = problem;
        }
        public String problem() { return problem; }
        public boolean available() { return machine && problem.isEmpty(); }
        public void preflight(SemanticValue state, Object meta) throws IOException {
            String invalid = GregTechMetaState.machineConfigurationProblem(state);
            if (!invalid.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(invalid);
            boolean declared = false;
            for (Map.Entry<String, String> flag : GregTechMetaState.MACHINE_FLAGS.entrySet()) if (SemanticFields.get(state, flag.getKey()) != null) declared = true;
            if (!declared) return;
            if (!machine) throw new ForgeBlockContent.HostEncodingGap("GT管线不承载机器共同开关");
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
            if (meta != null) {
                if (!metaType.isInstance(meta)) throw new ForgeBlockContent.HostEncodingGap("GT机器共同开关MTE类型与固定原型不符");
                try { requireTile(getBase.invoke(meta)); }
                catch (ReflectiveOperationException failure) { throw new IOException("GT机器共同开关载体ABI调用失败", ForgeGregTechMachines.cause(failure)); }
            }
        }
        private void requireTile(Object tile) throws ForgeBlockContent.HostEncodingGap {
            if (!available() || !owner.isInstance(tile)) throw new ForgeBlockContent.HostEncodingGap(
                problem.isEmpty() ? "GT机器共同开关缺少固定BaseMetaTileEntity现场" : problem);
        }
        SemanticValue observe(SemanticValue state, TileEntity tile) throws IOException {
            requireTile(tile);
            try {
                state = SemanticFields.with(state, "machine_input_disabled", SemanticValue.bool(input.getBoolean(tile)));
                state = SemanticFields.with(state, "machine_output_disabled", SemanticValue.bool(output.getBoolean(tile)));
                return SemanticFields.with(state, "machine_muffled", SemanticValue.bool((Boolean) getMuffler.invoke(tile)));
            } catch (ReflectiveOperationException failure) { throw new IOException("GT机器共同开关读回失败", ForgeGregTechMachines.cause(failure)); }
        }
        void apply(SemanticValue state, TileEntity tile) throws IOException {
            requireTile(tile);
            boolean writeStarted = false;
            try {
                if (SemanticFields.get(state, "machine_input_disabled") != null && input.getBoolean(tile) != SemanticFields.flag(state, "machine_input_disabled")) {
                    writeStarted = true;
                    input.setBoolean(tile, SemanticFields.flag(state, "machine_input_disabled"));
                }
                if (SemanticFields.get(state, "machine_output_disabled") != null && output.getBoolean(tile) != SemanticFields.flag(state, "machine_output_disabled")) {
                    writeStarted = true;
                    output.setBoolean(tile, SemanticFields.flag(state, "machine_output_disabled"));
                }
                if (SemanticFields.get(state, "machine_muffled") != null && (Boolean) getMuffler.invoke(tile) != SemanticFields.flag(state, "machine_muffled")) {
                    writeStarted = true;
                    setMuffler.invoke(tile, SemanticFields.flag(state, "machine_muffled"));
                }
            } catch (ReflectiveOperationException failure) { throw new IOException("GT机器共同开关写入已发起，需由调用方核实回执", ForgeGregTechMachines.cause(failure)); }
            finally { if (writeStarted) tile.markDirty(); }
        }
        void write(SemanticValue state, NBTTagCompound tag) throws IOException {
            preflight(state, null);
            for (Map.Entry<String, String> flag : GregTechMetaState.MACHINE_FLAGS.entrySet())
                if (SemanticFields.get(state, flag.getKey()) != null) tag.setBoolean(flag.getValue(), SemanticFields.flag(state, flag.getKey()));
        }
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

    /** 投影已声明的配置/资源根及所属decoder要求保留的来源证据；证据根不成为可恢复配置。 */
    private static NBTTagCompound boundedSource(ForgeGregTechMachines.Definition definition, NBTTagCompound data) {
        Set<String> declared = definition.profiles.sourceFields();
        NBTTagCompound source = new NBTTagCompound();
        for (Object key : data.func_150296_c()) {
            String root = (String) key;
            if (!declared.contains(root) && !COMMON_SOURCE.contains(root)
                && !definition.profiles.retainsSourceEvidence(root)) continue;
            source.setTag(root, data.getTag(root).copy());
        }
        return source;
    }

    /** 共同配置迁移与真实资源观察消费的固定根；不含运行过程资料。 */
    private static final Set<String> COMMON_SOURCE = Collections.unmodifiableSet(new java.util.LinkedHashSet<>(java.util.Arrays.asList(
        "mWorks", "mItemTransfer", "mFluidTransfer", "mAllowInputFromOutputSide", "mDisableFilter", "mDisableMultiStack",
        "mInputDisabled", "mOutputDisabled", "mMuffler", "mColor", "mRedstoneSided", "mStrongRedstone", "mConnections",
        "mDisableInput", "mFluid", "mFluidOut", "mStoredEnergy", "mStoredSteam", "Inventory", "gt.covers")));
    static SemanticValue capture(ForgeGregTechMachines.Definition definition, String name, NBTTagCompound data, int slots, boolean fresh,
        SemanticValue observations) throws IOException {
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
        SemanticValue state = definition.family.equals("basic") ? GregTechCapture.basicMachine(name, data)
            : SemanticValue.properties(SemanticValue.property("machine", SemanticValue.text(name)),
                SemanticValue.property("family", SemanticValue.text(definition.family)));
        state = SemanticFields.with(state, "properties", ForgeSemanticNbt.project(boundedSource(definition, data)));
        if (!layoutProblem.isEmpty()) state = gap(state, layoutProblem);
        if (!definition.pipe && !definition.family.equals("basic") && data.hasKey("mFacing", 2)) {
            int side = data.getShort("mFacing");
            if (side >= 0 && side < 6) state = SemanticFields.with(state, "facing", SemanticValue.text(GregTechMetaState.SIDES.get(side)));
        }
        if (definition.pipe && data.hasKey("mConnections", 1))
            state = SemanticFields.with(state, "connection_flags", SemanticValue.intValue(data.getByte("mConnections") & 192));
        // mLastReceivedFrom是收货/本tick接收历史，仅保同份properties，不提升为目标配置。
        NBTTagCompound inventoryData = (NBTTagCompound) data.copy();
        GregTechMetaBindings.Captured captured = definition.profiles.capture(definition, data, inventoryData, slots, observations);
        if (!captured.profiles.propertyValues().isEmpty()) state = SemanticFields.with(state, "profiles", captured.profiles);
        state = withCapturedResources(state, captured.resources, data);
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
        else if (GregTechStandardControllerType.find(definition.prototype()) == GregTechStandardControllerType.INDUSTRIAL_CHISEL
            && !SemanticFields.get(inventory, "items").list().isEmpty())
            state = gap(state, "工业复印机的保留槽含实物，保留原始库存来源");
        else state = SemanticFields.with(state, "inventory", inventory);
        state = captureFluids(definition, data, state);
        state = SemanticFields.with(state, "block_entity", SemanticValue.bool(true));
        String previous = SemanticFields.text(state, "semantic_gap");
        state = GregTechCoverContent.captureState(state, data, fresh, definition.prototype(), definition.covers);
        String coverGap = SemanticFields.text(state, "semantic_gap");
        if (previous != null && coverGap != null && !previous.equals(coverGap)) state = gap(state, previous);
        state = definition.profiles.normalize(SemanticFields.with(state, "semantic_complete", SemanticValue.bool(true)));
        if (!definition.pipe && !definition.profiles.machineConfiguration().problem().isEmpty())
            state = gap(state, definition.profiles.machineConfiguration().problem());
        return state;
    }

    /** 原生能源与所属资源使用相同提升规则，完整捕获和资源保持共同消费。 */
    private static SemanticValue withCapturedResources(SemanticValue state, SemanticValue resources, NBTTagCompound data) throws IOException {
        if (resources.propertyValues().isEmpty()) return state;
        for (String[] field : new String[][] {{"stored_energy", "mStoredEnergy"}, {"stored_steam", "mStoredSteam"}})
            if (data.hasKey(field[1])) resources = SemanticFields.with(resources, field[0], ForgeSemanticNbt.project(data.getTag(field[1])));
        return SemanticFields.with(state, "resources", resources);
    }
    private static SemanticValue captureFluids(ForgeGregTechMachines.Definition definition, NBTTagCompound data, SemanticValue state) throws IOException {
        Map<String, SemanticValue> fluids = new java.util.TreeMap<>();
        boolean multi=GregTechMultiInputBinding.supported(definition.prototype());
        for (Object key : data.func_150296_c()) if (data.hasKey((String) key, 10)) {
            String slot=(String)key;
            if (definition.family.equals("basic") && slot.equals("mOutputFluid")) continue; // 配方待产物不成为初装料。
            if(!definition.profiles.localFluidSource(definition,slot))continue;
            if(multi){int index=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.sourceIndex(slot);
                if(index<0)continue;slot=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.slot(index);}
            NBTTagCompound fluid = data.getCompoundTag((String) key);
            if (fluid.hasKey("FluidName", 8) && fluid.hasKey("Amount", 3)) fluids.put(slot, ForgeSemanticNbt.project(fluid));
        }
        state = SemanticFields.with(state, "fluids", SemanticFields.value(fluids));
        state = GregTechFluidPipeBinding.captureState(definition, data, state);
        return state;
    }

    public static SemanticValue observe(TileEntity tile) throws IOException {
        String canonical = GregTechCapture.basicMachineName(tile);
        if (canonical == null || !(tile instanceof IInventory)) return null;
        ForgeBlockContent content = ForgeBlockContent.snapshot();
        // 身份解析只读真实ID，保存前沿本次固定合同持有完整live资源证据。
        ForgeGregTechMachines naming = ForgeGregTechMachines.from(content);
        String name = naming.sourceNameBound(canonical, GregTechLiveResourceObservation.identity(tile));
        if (name == null) return null;
        String contract = naming.contractBound(name);
        if (contract == null) return null;
        ForgeGregTechMachines bound = ForgeGregTechMachines.from(content, contract);
        GregTechLiveResourceObservation held = GregTechLiveResourceObservation.capture(tile, bound.observedDefinitionBound(tile));
        if (held == null) return null;
        NBTTagCompound data = new NBTTagCompound();
        tile.writeToNBT(data);
        if (!name.equals(naming.sourceNameBound(canonical, data))) throw new ForgeBlockContent.HostEncodingGap("GT保存前后来源命名变化");
        return observe(tile, held.definition, name, data, held);
    }

    static SemanticValue observe(TileEntity tile, Map<String, ForgeGregTechMachines.Definition> definitions, GregTechMachineNames names) throws IOException {
        String canonical = GregTechCapture.basicMachineName(tile);
        if (canonical == null || !(tile instanceof net.minecraft.inventory.IInventory)) return null;
        GregTechLiveResourceObservation held = GregTechLiveResourceObservation.capture(tile, definitions, names);
        if (held == null) return null;
        NBTTagCompound data = new NBTTagCompound();
        tile.writeToNBT(data);
        String name = names.resolve(canonical, data);
        held.requireCurrent(tile, observedDefinition(tile, definitions, name));
        return observe(tile, held.definition, name, data, held);
    }

    static SemanticValue observe(TileEntity tile, Map<String, ForgeGregTechMachines.Definition> definitions, GregTechMachineNames names,
        String canonical, NBTTagCompound data) throws IOException {
        String name = names.resolve(canonical, data);
        ForgeGregTechMachines.Definition definition = observedDefinition(tile, definitions, name);
        if (definition == null) return null;
        // 此重载接收调用方已有的NBT；不能把此处补证宣称为保存前观察。
        return observe(tile, definition, name, data, GregTechLiveResourceObservation.capture(tile, definition));
    }

    private static SemanticValue observe(TileEntity tile, ForgeGregTechMachines.Definition definition, String name,
        NBTTagCompound data, GregTechLiveResourceObservation held) throws IOException {
        if (held == null) return null;
        held.requireCurrent(tile, definition);
        int slots;
        Object meta;
        try {
            meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            slots = definition.profiles.captureInventorySlots(definition, meta);
            if (slots < 0) slots = ((IInventory) tile).getSizeInventory();
        } catch (ReflectiveOperationException failure) {
            throw new IOException("GT所属本地库存观察失败", ForgeGregTechMachines.cause(failure));
        }
        SemanticValue observations = GregTechHatchBindings.captureAppearanceObservation(definition, tile, meta);
        SemanticValue liveResources = held.resources;
        if (liveResources != null) for (Map.Entry<String, SemanticValue> fact : liveResources.propertyValues().entrySet())
            observations = SemanticFields.with(observations, fact.getKey(), fact.getValue());
        SemanticValue state = capture(definition, name, data, slots, true, observations);
        if (state == null) return null;
        try { state = definition.profiles.observeConfiguration(definition, meta, state); }
        catch (ForgeBlockContent.HostEncodingGap unavailable) { state = gap(state, unavailable.getMessage()); }
        if (!definition.pipe) try { state = definition.profiles.machineConfiguration().observe(state, tile); }
        catch (IOException unavailable) { state = gap(state, unavailable.getMessage()); }
        try { state = SemanticFields.with(state, "covers", GregTechCoverContent.observe(tile, definition.covers)); }
        catch (ForgeBlockContent.HostEncodingGap coverGap) { state = gap(state, coverGap.getMessage()); }
        return SemanticFields.without(state, "inventory", "properties");
    }

    private static ForgeGregTechMachines.Definition observedDefinition(TileEntity tile, Map<String, ForgeGregTechMachines.Definition> definitions, String name) throws IOException {
        if (name == null) return null;
        ForgeGregTechMachines.Definition definition = definitions.get(name);
        if (definition == null) return null;
        try { return definition.matches(tile) ? definition : null; }
        catch (ReflectiveOperationException failure) { throw new IOException("GT读回身份ABI失败", ForgeGregTechMachines.cause(failure)); }
    }

    /** 资源保持只读取本次固定身份与资源；owner始终取得含原Inventory的完整保存资料。 */
    static SemanticValue readResources(TileEntity tile, Map<String, ForgeGregTechMachines.Definition> definitions, GregTechMachineNames names) throws IOException {
        String canonical = GregTechCapture.basicMachineName(tile);
        if (canonical == null || !(tile instanceof IInventory)) return null;
        GregTechLiveResourceObservation held = GregTechLiveResourceObservation.capture(tile, definitions, names);
        if (held == null) return null;
        NBTTagCompound data = new NBTTagCompound();
        tile.writeToNBT(data);
        String name = names.resolve(canonical, data);
        ForgeGregTechMachines.Definition definition = observedDefinition(tile, definitions, name);
        held.requireCurrent(tile, definition);
        SemanticValue observations = held.resources;
        GregTechMetaBindings.ResourceCapture captured = definition.profiles.captureResources(definition, data, observations);
        SemanticValue state = SemanticValue.properties(SemanticValue.property("machine", SemanticValue.text(name)));
        if (!definition.family.equals("basic")) state = SemanticFields.with(state, "family", SemanticValue.text(definition.family));
        // 资源normalizer保留各owner原typed根；现场overlay只改所属资源，不改写raw证据。
        SemanticValue source = SemanticValue.properties();
        for (String root : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (data.hasKey(root)) source = SemanticFields.with(source, root, ForgeSemanticNbt.project(data.getTag(root)));
        for (String root : definition.profiles.resourceSourceFields())
            if (data.hasKey(root)) source = SemanticFields.with(source, root, ForgeSemanticNbt.project(data.getTag(root)));
        state = SemanticFields.with(state, "properties", source);
        if (definition.multiInput != null && definition.profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.ID))
            state = SemanticFields.with(state, "profiles", SemanticValue.properties(SemanticValue.property(
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.ID,
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.values())));
        state = captureFluids(definition, data, withCapturedResources(state, captured.resources, data));
        state = definition.profiles.normalizeResources(state);
        if (!captured.problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(captured.problem);
        String problem = SemanticFields.text(state, "semantic_gap");
        if (problem != null && !problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        problem = definition.profiles.resourceProblem(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        return SemanticFields.get(state, "resources");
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

    /** 标准控制器原位配置：只执行实际改变的所属setter，不重载MTE或回放运行资料。 */
    static void configureControllerDirect(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition,
        Object meta, SemanticValue observed, net.minecraft.entity.player.EntityPlayer actor) throws ReflectiveOperationException, IOException {
        GregTechMetaCommonConfiguration.WorkPermission work = GregTechMetaCommonConfiguration.prepareWorkPermission(tile, state, definition);
        String mode = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile.ID;
        if (definition.profiles.configuration().profileIds.contains(mode)) applyControllerProfile(definition, state, observed, meta, actor, mode);
        for (String id : definition.profiles.configuration().profileIds)
            if (!mode.equals(id)) applyControllerProfile(definition, state, observed, meta, actor, id);
        if (SemanticFields.get(state, "color") != null && !java.util.Objects.equals(SemanticFields.get(state, "color"), SemanticFields.get(observed, "color")))
            tile.getClass().getMethod("setColorization", byte.class).invoke(tile, (byte) SemanticFields.integer(state, "color", -1));
        definition.profiles.machineConfiguration().apply(state, tile);
        if (work != null) work.apply();
        else if (SemanticFields.get(state, "work_allowed") != null) {
            boolean wanted = SemanticFields.flag(state, "work_allowed");
            if (wanted != (Boolean) tile.getClass().getMethod("isAllowedToWork").invoke(tile))
                tile.getClass().getMethod(wanted ? "enableWorking" : "disableWorking").invoke(tile);
        }
    }
    private static void applyControllerProfile(ForgeGregTechMachines.Definition definition, SemanticValue state, SemanticValue observed,
        Object meta, net.minecraft.entity.player.EntityPlayer actor, String id) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(id);
        SemanticValue wanted = GregTechMetaProfiles.values(state, id);
        // 模式setter可能清理配方锁，后续profile必须重读，不能只比较写前快照。
        SemanticValue current = binding.observeConfiguration(definition, meta, GregTechMetaProfiles.values(observed, id));
        if (!java.util.Objects.equals(wanted, current)) binding.apply(definition, wanted, meta, actor);
    }
    public static void configure(TileEntity tile, SemanticValue state) throws ReflectiveOperationException, IOException { ForgeGregTechMachines.configure(tile, state); }

    static void configure(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws ReflectiveOperationException, IOException { configure(tile, state, definition, null); }

    static void configure(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition, net.minecraft.entity.player.EntityPlayer actor) throws ReflectiveOperationException, IOException {
        state = definition.profiles.normalize(state);
        Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        definition.profiles.preflight(definition, state, meta);
        definition.profiles.machineConfiguration().preflight(state, meta);
        if (SemanticFields.get(state, "color") != null) tile.getClass().getMethod("setColorization", byte.class).invoke(tile, (byte) SemanticFields.integer(state, "color", -1));
        GregTechRedstoneOutputs.apply(tile, state, tile.getClass().getMethod("setOutputRedstoneSignal", ForgeDirection.class, byte.class));
        if (SemanticFields.get(state, "strong_redstone") != null) tile.getClass().getMethod("setStrongRedstone", byte.class).invoke(tile, (byte) GregTechMetaState.bits(SemanticFields.get(state, "strong_redstone")));
        if (!definition.pipe) definition.profiles.machineConfiguration().apply(state, tile);
        definition.profiles.apply(definition, state, meta, actor);
        if (ForgeGregTechMachines.inherits(tile.getClass(), "gregtech.api.metatileentity.BaseMetaPipeEntity")) {
            if (SemanticFields.get(state, "connections") != null
                && !club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile.automaticTopology(state)) {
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
            if (amount != null && definition.energyStore != null && (key.equals("stored_energy") && definition.energyStore.preservesRawEnergy()
                || key.equals("stored_steam") && definition.energyStore.preservesRawSteam())) {
                definition.energyStore.require(state);
                continue;
            }
            if (amount != null && amount.bits() > 0 && amount.bits() > definition.resourceCapacity(key))
                throw new ForgeBlockContent.HostEncodingGap("GT目标资源超过原型容量或缺少承载能力：" + key);
        }
        if(GregTechCompressedInputBinding.supported(definition.prototype())){
            if(definition.compressedInput==null)throw new ForgeBlockContent.HostEncodingGap("压缩库缺固定资源事实");
            if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile.RESOURCE) != null) definition.compressedInput.require(state);return;
        }
        if(GregTechMultiInputBinding.supported(definition.prototype())){
            if(definition.multiInput==null)throw new ForgeBlockContent.HostEncodingGap("MultiInput缺固定四槽资源能力");
            if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids") != null) definition.multiInput.require(state);return;
        }
        if (GregTechFluidPipeBinding.supported(definition.prototype())) { if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids") != null) GregTechFluidPipeBinding.requireResources(definition, state); return; }
        SemanticValue fluids = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids");
        if (fluids == null) return;
        if (GregTechBasicFluidStore.supported(definition.prototype())) {
            if (definition.basicFluid == null) throw new ForgeBlockContent.HostEncodingGap("Basic缺固定输入流体能力");
            definition.basicFluid.require(state); return;
        }
        // 固定单罐已拥有槽名、容量、命名引用与完整tag校验；通用映射只处理尚未绑定Tank的族。
        if (definition.fluidTank != null && !fluids.propertyValues().isEmpty()) {
            definition.fluidTank.require(state); return;
        }
        for (Map.Entry<String, SemanticValue> tank : fluids.propertyValues().entrySet()) {
            tankField(definition, tank.getKey());
            String name = SemanticFields.text(tank.getValue(), "fluid");
            if (net.minecraftforge.fluids.FluidRegistry.getFluid(name) == null)
                throw new ForgeBlockContent.HostEncodingGap("宿主缺少流体：" + name);
            long capacity = definition.resourceCapacity("fluid");
            if (capacity <= 0 || SemanticFields.integer(tank.getValue(), "amount", -1) > capacity)
                throw new ForgeBlockContent.HostEncodingGap("GT目标流体超过原型槽容量或缺少承载能力：" + tank.getKey());
            GregTechMetaCodec.fluidTag(tank.getValue());
        }
    }

    static String tankField(ForgeGregTechMachines.Definition definition, String tank) throws IOException {
        if (GregTechFluidPipeBinding.supported(definition.prototype())) return GregTechFluidPipeBinding.tankField(definition, tank);
        if (GregTechGasTurbineBinding.supported(definition.prototype())) {
            if (tank.equals("input")) return "mFluid";
            throw new ForgeBlockContent.HostEncodingGap("燃气轮机只有input燃料槽");
        }
        if(definition.multiInput!=null){int index=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.index(tank);
            if(index<0)throw new ForgeBlockContent.HostEncodingGap("MultiInput未声明正式槽："+tank);return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile.sourceRoot(index);}
        if (definition.family.equals("basic")) {
            if (tank.equals("input")) return "mFluid";
            if (tank.equals("output")) return "mFluidOut";
            if (tank.equals("recipe_output")) return "mOutputFluid";
        }
        if (definition.family.equals("fluid_pipe") && tank.equals("channel_0")) return "mFluid";
        // 固定Tank已核唯一mFluid ABI；持久槽由能力归属决定，避免每添单罐重复维护profile白名单。
        if (tank.equals("input") && definition.fluidTank != null) return "mFluid";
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

    /** 历史便捷入口明确采用当前默认表；实际adapter入口始终传本用途固定Definition。 */
    public static ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner) {
        return inventory(tile, owner, definitions.get(SemanticFields.text(owner.state, "machine")));
    }
    static ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner, ForgeGregTechMachines.Definition fixed) {
        return inventory(tile, owner, fixed, null);
    }
    static ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner, ForgeGregTechMachines.Definition fixed, java.util.UUID actor) {
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (fixed == null || !fixed.matches(tile))
                throw new IllegalStateException("GT库存缺少匹配的固定原型，不能回退到代理库存");
            if (!(meta instanceof IInventory) || !(tile instanceof IInventory))
                throw new IllegalStateException("GT固定库存载体不再提供原库存接口，不能回退到默认库存");
            ForgeInventoryConstruction.Access local = fixed.profiles.localInventory(fixed, owner.state, tile, meta, actor);
            if (local != null) return local;
            if (fixed.digitalChest != null && fixed.profiles.resourceProblem(owner.state).isEmpty()
                && club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile.resource(owner.state) != null)
                return new ForgeInventoryConstruction.Access() {
                    // 仍保持原3槽坐标，generic视图中owner槽为空且不可写；不能返回null触发Host的默认IInventory回退。
                    public int size() { return 3; }
                    public ItemStack get(int slot) { return null; }
                    public boolean accepts(int slot, ItemStack item) { return false; }
                    public int limit(int slot, ItemStack item) { return 0; }
                    public void set(int slot, ItemStack item) { throw new IllegalStateException("数字箱owner槽只能由整体资源INSTALL写入"); }
                };
            if(GregTechCompressedInputBinding.supported(fixed.prototype())){
                if(fixed.compressedInput==null)throw new IllegalStateException("压缩库不能回退为INT普通库存");
                try{fixed.compressedInput.shape(meta);}catch(IOException unavailable){throw new IllegalStateException("压缩总线原库资格失败",unavailable);}
                return new ForgeInventoryConstruction.Access(){
                    public int size(){return fixed.compressedInput.ordinarySlots();}public ItemStack get(int slot){return null;}public boolean accepts(int slot,ItemStack item){return false;}public int limit(int slot,ItemStack item){return 0;}
                    public void set(int slot,ItemStack item){throw new IllegalStateException("压缩库实物仅经AE资源INSTALL，raw0仅ghost");}
                };
            }
            if(GregTechLongDistanceBinding.supported(fixed.prototype())) {
                if(fixed.longDistanceFacts==null)throw new IllegalStateException("长距端点缺固定本地库存事实");
                try{fixed.longDistanceFacts.shape(meta,false);}catch(IOException unavailable){throw new IllegalStateException("长距本地slot0资格失效",unavailable);}
            }
            final java.util.Set<Integer> hidden = new java.util.HashSet<>(fixed.profiles.hiddenInventorySlots(fixed));
            if(GregTechHatchBindings.humongous(fixed.prototype())) {
                if(fixed.inputFacts==null)throw new IllegalStateException("Humongous库存缺固定布局，不能回退为普通库存");
                try{fixed.inputFacts.shape(meta);}catch(IOException unavailable){throw new IllegalStateException("Humongous现场三槽布局不可用",unavailable);}
                hidden.add(2);
            }
            if(GregTechMultiInputBinding.supported(fixed.prototype())){
                if(fixed.multiInput==null)throw new IllegalStateException("MultiInput缺固定布局，不能回退generic库存");
                try{fixed.multiInput.shape(meta);}catch(IOException gap){throw new IllegalStateException("MultiInput非实物槽资格失败",gap);}
                hidden.addAll(java.util.Arrays.asList(0,1,2,3));
            }
            return new GregTechInventoryAccess(tile, meta, fixed, hidden);
        } catch (IOException unavailable) { throw new IllegalStateException("GT所属本地库存不可用，不能回退为代理库存", unavailable); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("读取GT库存载体失败", ForgeGregTechMachines.cause(error)); }
    }
}
