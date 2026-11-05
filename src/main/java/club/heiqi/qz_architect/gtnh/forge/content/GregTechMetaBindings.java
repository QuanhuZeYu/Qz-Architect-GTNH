package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 本仓宿主binding在loadComplete按实际类能力组合为不可变快照。 */
public final class GregTechMetaBindings {
    public interface Binding {
        boolean probe(Object prototype);
        SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException;
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException;
        void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException;
        void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException;
    }
    private static final ContentRegistry<Binding> REGISTRY = new ContentRegistry<>("gregtech:configuration_host");
    private static final Set<String> IDS = new LinkedHashSet<>();
    static {
        // 内建条目在类初始化期间直接装配，不发出重发布回调。
        REGISTRY.register(GregTechMetaProfiles.CIRCUIT, "qz:gregtech", null, new GregTechMetaCircuitBinding()); IDS.add(GregTechMetaProfiles.CIRCUIT);
        REGISTRY.register(GregTechMetaProfiles.INPUT_BUS, "qz:gregtech", null, new GregTechMetaInputBusBinding()); IDS.add(GregTechMetaProfiles.INPUT_BUS);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID, "qz:gregtech", null, new GregTechAlignmentBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID);
        REGISTRY.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID, "qz:gregtech", null, new GregTechMultiblockBinding()); IDS.add(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID);
        REGISTRY.register(GregTechHatchProfiles.APPEARANCE_ID, "qz:gregtech", null, GregTechHatchBindings.appearance()); IDS.add(GregTechHatchProfiles.APPEARANCE_ID);
        REGISTRY.register(GregTechHatchProfiles.FLUID_OUTPUT_ID, "qz:gregtech", null, GregTechHatchBindings.fluidOutput()); IDS.add(GregTechHatchProfiles.FLUID_OUTPUT_ID);
        REGISTRY.register(GregTechHatchProfiles.ITEM_OUTPUT_ID, "qz:gregtech", null, GregTechHatchBindings.itemOutput()); IDS.add(GregTechHatchProfiles.ITEM_OUTPUT_ID);
        REGISTRY.register(GregTechHatchProfiles.FLUID_INPUT_ID, "qz:gregtech", null, GregTechHatchBindings.fluidInput()); IDS.add(GregTechHatchProfiles.FLUID_INPUT_ID);
    }
    private GregTechMetaBindings() {}
    /** 注册事件先验证完整新组合，再提交并重发宿主revision，热路径只使用已绑定快照。 */
    public static void register(String id, String provider, String replaces, Binding binding) {
        synchronized (ForgeBlockContent.class) {
            ContentRegistry<Binding> next = REGISTRY.snapshot();
            next.register(id, provider, replaces, binding);
            Set<String> names = new LinkedHashSet<>(IDS); names.add(id);
            Catalog catalog = new Catalog(next, names, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.profilesSnapshot());
            ForgeGregTechMachines prepared = ForgeGregTechMachines.recompose(catalog);
            REGISTRY.register(id, provider, replaces, binding); IDS.add(id);
            ForgeGregTechMachines.publishReplacement(prepared);
        }
    }
    static Catalog catalog(ContentRegistry<GregTechMetaProfiles.Profile> semantics) { return new Catalog(REGISTRY.snapshot(), IDS, semantics); }
    /** 普通块表重发进入原机器发布链；旧Catalog和Definition持有的背景表保持不变。 */
    static void publishBlockTable() {
        synchronized (ForgeBlockContent.class) {
            ForgeGregTechMachines.publishReplacement(ForgeGregTechMachines.recompose(
                catalog(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.profilesSnapshot())));
        }
    }
    static final class Catalog {
        final ContentRegistry<Binding> host;
        final ContentRegistry<GregTechMetaProfiles.Profile> semantics;
        final Set<String> names;
        final GregTechHatchContext hatchContext;
        Catalog(ContentRegistry<Binding> host, Set<String> names, ContentRegistry<GregTechMetaProfiles.Profile> semantics) {
            this(host, names, semantics, new GregTechHatchContext(GregTechBlockContent.namedBlocks()));
        }
        private Catalog(ContentRegistry<Binding> host, Set<String> names, ContentRegistry<GregTechMetaProfiles.Profile> semantics, GregTechHatchContext hatchContext) {
            this.host = host.snapshot(); this.semantics = semantics.snapshot(); this.hatchContext = hatchContext;
            this.names = Collections.unmodifiableSet(new LinkedHashSet<>(names));
        }
        Catalog withProfiles(ContentRegistry<GregTechMetaProfiles.Profile> profiles) { return new Catalog(host, names, profiles, hatchContext); }
        Snapshot compose(Object prototype) {
            List<Entry> values = new ArrayList<>(); Set<String> fields = new LinkedHashSet<>();
            for (String id : names) {
                Binding binding = host.find(id);
                if (!binding.probe(prototype)) continue;
                GregTechMetaProfiles.Profile profile = semantics.find(id);
                if (profile == null) throw new IllegalStateException("GT宿主profile缺少纯语义：" + id);
                for (String field : profile.sourceFields()) if (!fields.add(field)) throw new IllegalStateException("GT配置来源字段重复认领：" + field);
                values.add(new Entry(id, binding, profile));
            }
            return new Snapshot(values, host.revision(), semantics, hatchContext);
        }
    }
    private static final class Entry {
        final String id;
        final Binding binding;
        final GregTechMetaProfiles.Profile profile;
        Entry(String id, Binding binding, GregTechMetaProfiles.Profile profile) { this.id = id; this.binding = binding; this.profile = profile; }
    }
    static final class Captured {
        final SemanticValue profiles;
        final String problem;
        Captured(SemanticValue profiles, String problem) { this.profiles = profiles; this.problem = problem; }
    }
    public static final class Snapshot {
        public final long hostRevision, semanticRevision;
        private final List<Entry> entries;
        private final ContentRegistry<GregTechMetaProfiles.Profile> semantics;
        private final GregTechHatchContext hatchContext;
        public GregTechHatchContext hatchContext() { return hatchContext; }
        Snapshot(List<Entry> entries, long hostRevision, ContentRegistry<GregTechMetaProfiles.Profile> semantics, GregTechHatchContext hatchContext) {
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.hostRevision = hostRevision;
            this.semantics = semantics.snapshot();
            this.semanticRevision = semantics.revision();
            this.hatchContext = hatchContext;
        }
        String problem(SemanticValue state, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.Snapshot covers) { return SemanticFields.get(state, "family") == null
            ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachines.problem(state, semantics, covers)
            : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.problem(state, semantics, covers); }
        String sourceProblem(SemanticValue state, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.Snapshot covers) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.sourceProblem(state, semantics, covers); }
        public boolean has(String id) { for (Entry entry : entries) if (entry.id.equals(id)) return true; return false; }
        Captured capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
            SemanticValue profiles = SemanticValue.properties();
            String gap = "";
            SemanticValue projected = ForgeSemanticNbt.project(source);
            for (Entry entry : entries) {
                try {
                    SemanticValue value = entry.binding.capture(definition, source, physical, slots);
                    String problem = entry.profile.validate(value);
                    if (problem.isEmpty()) problem = entry.profile.sourceProblem(projected);
                    if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                    profiles = SemanticFields.with(profiles, entry.id, value);
                } catch (IOException error) {
                    if (!gap.isEmpty()) gap += ";";
                    gap += entry.id + ":" + error.getMessage();
                }
            }
            return new Captured(profiles, gap);
        }
        void preflight(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            SemanticValue profiles = SemanticFields.get(state, "profiles");
            if (profiles == null) return;
            for (String id : profiles.propertyValues().keySet()) {
                Entry found = null;
                for (Entry entry : entries) if (entry.id.equals(id)) found = entry;
                if (found == null) throw new ForgeBlockContent.HostEncodingGap("GT原型未声明配置profile：" + id);
                SemanticValue value = SemanticFields.get(profiles, id);
                String problem = found.profile.validate(value);
                if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
                found.binding.preflight(definition, value, meta);
            }
        }
        void apply(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            preflight(definition, state, meta);
            for (Entry entry : entries) {
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (value != null) entry.binding.apply(definition, value, meta);
            }
        }
        void write(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag) throws IOException {
            preflight(definition, state, null);
            for (Entry entry : entries) {
                SemanticValue value = GregTechMetaProfiles.values(state, entry.id);
                if (value == null) continue;
                for (String key : entry.profile.sourceFields()) tag.removeTag(key);
                entry.binding.write(definition, value, tag);
            }
        }
    }
}
