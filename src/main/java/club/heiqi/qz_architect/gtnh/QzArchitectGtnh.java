package club.heiqi.qz_architect.gtnh;

import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import cpw.mods.fml.common.Mod;

@Mod(modid = "qz_architect_gtnh", name = "Qz Architect GTNH", version = Tags.VERSION, dependencies = "required-after:qz_architect")
public final class QzArchitectGtnh {
    /** FML生命周期事件直接转发已准入物品映射的失效事实。 */
    @Mod.EventHandler
    public void onIdMapping(cpw.mods.fml.common.event.FMLModIdMappingEvent event) {
        if (ContentMod.GREG_TECH.supportedHost()) {
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.onIdMapping(event);
        }
    }
}
