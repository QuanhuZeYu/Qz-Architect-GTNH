package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 固定用途目标投影；原记录及 raw 来源不变，Actual 使用原完整语义。 */
final class GregTechInitialContents {
    private GregTechInitialContents() {}
    static SemanticValue project(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechMetaResources.Owners resourceOwners, InitialContents contents) {
        state = GregTechMetaResources.normalize(state, profiles);
        SemanticValue resources = SemanticFields.get(state, "resources"), source = SemanticFields.get(state, "properties");
        Set<String> removed = new LinkedHashSet<>();
        if (!contents.fluids) removed.add("fluids");
        if (!contents.energy) { removed.add("stored_energy"); removed.add("stored_steam"); }
        boolean configurationInventory = false;
        Set<GregTechMetaProfiles.Profile> configuredOwners = new LinkedHashSet<>();
        SemanticValue configured = SemanticFields.get(state, "profiles");
        for (String id : configured == null || configured.type != SemanticValue.Type.PROPERTIES ? java.util.Collections.<String>emptySet() : configured.propertyValues().keySet()) {
            GregTechMetaProfiles.Profile profile = profiles.find(id);
            if (profile == null) continue;
            configurationInventory |= profile.configurationInventory();
            configuredOwners.add(profile);
        }
        // 复用本用途已冻结的 owner；逐格重新枚举会回调无关 profile 的 resourceKeys，超出按记录闭包。
        for (java.util.Map.Entry<String, GregTechMetaProfiles.Profile> owner : resourceOwners.byKey.entrySet()) {
            if (!resourceOwners.reachable(owner.getValue(), state)) continue;
            if (owner.getValue().initialResource(owner.getKey(), contents)) continue;
            removed.add(owner.getKey());
            if (source != null && (SemanticFields.get(resources, owner.getKey()) != null || configuredOwners.contains(owner.getValue())))
                for (String root : owner.getValue().resourceSourceFields()) source = SemanticFields.without(source, root);
        }
        if (resources != null && resources.type == SemanticValue.Type.PROPERTIES && !removed.isEmpty())
            resources = SemanticFields.without(resources, removed.toArray(new String[0]));
        if (!contents.inventory && !configurationInventory) {
            state = SemanticFields.without(state, "inventory", "ordinary_inventory", "record_item");
            SemanticValue inventory = SemanticFields.get(source, "Inventory");
            // 正式模板已在所属profile；保NBT容器类型以满足配置来源合同，只退出普通库存值。
            if (inventory != null && inventory.type == SemanticValue.Type.PROPERTIES && SemanticFields.get(inventory, "values") != null)
                source = SemanticFields.with(source, "Inventory", SemanticFields.with(inventory, "values", SemanticValue.list(java.util.Collections.emptyList())));
            else if (inventory != null && inventory.type == SemanticValue.Type.LIST)
                source = SemanticFields.with(source, "Inventory", SemanticValue.list(java.util.Collections.emptyList()));
        }
        if (source != null && source.type == SemanticValue.Type.PROPERTIES) {
            Set<String> sourceRemoved = new LinkedHashSet<>();
            for (String root : source.propertyValues().keySet()) {
                if (!contents.fluids && (GregTechFluidPipeProfile.sourceIndex(root) >= 0 || root.equals("mFluid0") || root.equals("mFluidOut") || root.equals("mOutputFluid"))
                    || !contents.energy && (root.equals("mStoredEnergy") || root.equals("mStoredSteam"))) sourceRemoved.add(root);
            }
            if (!sourceRemoved.isEmpty()) source = SemanticFields.without(source, sourceRemoved.toArray(new String[0]));
            state = SemanticFields.with(state, "properties", source);
        }
        // 显式空 resources 是“未声明任何资源目标”，阻止旧原根在下一次 normalize 重新提升。
        return SemanticFields.with(SemanticFields.without(state, "fluids", "stored_energy", "stored_steam"), "resources",
            resources == null ? SemanticValue.properties() : resources);
    }
}
