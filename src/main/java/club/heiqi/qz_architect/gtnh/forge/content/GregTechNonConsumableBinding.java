package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNonConsumableProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 非消耗舱声明所属配置、物理槽与唯一资源owner；不依赖数字箱具体Store。 */
public final class GregTechNonConsumableBinding implements GregTechMetaBindings.Binding {
    private static final Set<Integer> OWNED = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(0, 1, 2)));
    final Object prototype; final GregTechNonConsumableCodec codec; final GregTechNonConsumableCodec.Normal normal;
    final IOException sourceFailure, normalFailure;
    public GregTechNonConsumableBinding() { prototype = null; codec = null; normal = null; sourceFailure = null; normalFailure = null; }
    private GregTechNonConsumableBinding(Object prototype) {
        this.prototype = prototype; GregTechNonConsumableCodec decoded = null; GregTechNonConsumableCodec.Normal operations = null; IOException sourceGap = null, normalGap = null;
        try { decoded = new GregTechNonConsumableCodec(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { sourceGap = GregTechAbi.expectedGap("非消耗舱来源ABI不可用", unavailable); }
        if (decoded != null) try { operations = new GregTechNonConsumableCodec.Normal(decoded); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { normalGap = GregTechAbi.expectedGap("非消耗舱正常AE操作ABI不可用", unavailable); }
        codec = decoded; normal = operations; sourceFailure = sourceGap; normalFailure = normalGap;
    }
    public static boolean supported(Object prototype) {
        return prototype != null && (GregTechNonConsumableCodec.NANITE.equals(prototype.getClass().getName()) || GregTechNonConsumableCodec.CATALYST.equals(prototype.getClass().getName()));
    }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechNonConsumableBinding(prototype) : null; }
    GregTechNonConsumableCodec source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (sourceFailure != null) throw sourceFailure; if (codec == null) throw GregTechNonConsumableCodec.gap("非消耗舱来源未固定"); codec.publication(definition); return codec;
    }
    GregTechNonConsumableCodec.Normal operations(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (normalFailure != null) throw normalFailure; if (normal == null) throw GregTechNonConsumableCodec.gap("非消耗舱正常操作未固定"); return normal;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechNonConsumableProfile.ID);
        if (!(binding instanceof GregTechNonConsumableBinding)) throw GregTechNonConsumableCodec.gap("非消耗舱外观缺少固定Binding");
        return ((GregTechNonConsumableBinding) binding).source(definition).tierValue;
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return true; }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) { return true; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() {
        // 非消耗父类load不调用Hatch；首版仅直接配置/正常INSTALL，不授予NBT重载角色。
        return new GregTechConfiguration.Declaration(Collections.singleton(GregTechNonConsumableProfile.ID), Arrays.asList("facing", "color", "work_allowed"), true, Collections.emptySet());
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { if (meta != null) source(definition).shape(meta); else source(definition); return 3; }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        final TileEntity tile, final Object meta) throws IOException {
        requireInventory(definition, tile, meta);
        return new ForgeInventoryConstruction.Access() {
            private void current() {
                try { requireInventory(definition, tile, meta); } catch (IOException unavailable) { throw new IllegalStateException("非消耗舱库存现场资格失效", unavailable); }
            }
            private void slot(int slot) {
                if (slot < 0 || slot >= 3) throw new IndexOutOfBoundsException("非消耗舱槽号越界");
                current();
            }
            // 0/1实物已由所属资源计费，2仅是显示镜像；保留三槽坐标，通用库存不再暴露或写入。
            public int size() { current(); return 3; }
            public ItemStack get(int slot) { slot(slot); return null; }
            public boolean accepts(int slot, ItemStack item) { slot(slot); return false; }
            public int limit(int slot, ItemStack item) { slot(slot); return 0; }
            public void set(int slot, ItemStack item) { slot(slot); throw new IllegalStateException("非消耗舱物品仅由所属资源INSTALL写入"); }
        };
    }
    private void requireInventory(ForgeGregTechMachines.Definition definition, TileEntity tile, Object meta) throws IOException {
        GregTechNonConsumableCodec fixed = source(definition);
        if (GregTechNonConsumableResources.meta(fixed, tile) != meta
            || fixed.carrier.present(meta, fixed.id, fixed.metadata, false, "非消耗舱库存") != tile)
            throw GregTechNonConsumableCodec.gap("非消耗舱库存MTE不是目标现场");
    }
    @Override public Set<Integer> ownedInventorySlots(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { preflightResources(definition, resources); return OWNED; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.singleton(2); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 3) throw GregTechNonConsumableCodec.gap("非消耗舱必须保留原三槽布局"); return source(definition).readConfiguration(source);
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        return SemanticValue.properties(SemanticValue.property(GregTechNonConsumableProfile.RESOURCE, source(definition).capture(source, definition.itemNames())));
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).configuration(meta); }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return SemanticValue.properties(SemanticValue.property(GregTechNonConsumableProfile.RESOURCE, source(definition).observe(meta)));
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { source(definition).require(SemanticFields.get(resources, GregTechNonConsumableProfile.RESOURCE), definition.itemNames()); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        source(definition); String problem = GregTechNonConsumableProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw GregTechNonConsumableCodec.gap(problem);
        if (meta != null) {
            source(definition).shape(meta);
            if (!SemanticFields.flag(values, "output_locked") && Boolean.TRUE.equals(GregTechAbi.call(operations(definition).allowedWork, source(definition).carrier.tile(meta)))) {
                SemanticValue held = source(definition).observe(meta);
                if (GregTechNonConsumableProfile.bulk(held) > 0 || !SemanticFields.get(held, "slots").list().isEmpty()) throw GregTechNonConsumableCodec.gap("非消耗舱首版需停用tick后才能解锁有料输出循环");
            }
        }
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); source(definition).configure(meta, values); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); tag.setBoolean("outputLocked", SemanticFields.flag(values, "output_locked")); }
    @Override public void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {
        preflightResources(definition, resources);
        // 物品由已预扣INSTALL正常注入；NBT编码只提交空载体，绝不重放数量。
        tag.setInteger("itemCount", 0); tag.removeTag("itemStack"); tag.setTag("Inventory", new net.minecraft.nbt.NBTTagList());
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { throw GregTechNonConsumableCodec.gap("非消耗舱首版仅直接配置和正常AE安装，尚无资源NBT重载闭环"); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = GregTechNonConsumableResources.meta(source(definition), tile); SemanticValue current = source(definition).observe(meta);
        if (!GregTechNonConsumableProfile.empty().equals(current)) throw GregTechNonConsumableCodec.gap("非消耗舱携物拆除尚未确认原生掉落守恒");
    }
    @Override public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { source(definition); return new GregTechNonConsumableResources(this, definition); }
}
