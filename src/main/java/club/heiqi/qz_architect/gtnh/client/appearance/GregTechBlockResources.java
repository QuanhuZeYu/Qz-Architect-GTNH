package club.heiqi.qz_architect.gtnh.client.appearance;

import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** sprite 由 GT 在现有方块图集中注册；发布代次让共同外观缓存重编译当前 UV。 */
public final class GregTechBlockResources {
    private static final GregTechBlockResources EVENTS = new GregTechBlockResources();
    private static boolean installed, pending;
    private static long revision;
    private GregTechBlockResources() {}
    public static synchronized void install() {
        if (installed) return;
        MinecraftForge.EVENT_BUS.register(EVENTS);
        installed = true;
    }
    @SubscribeEvent
    public void before(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        revision++;
        pending = true;
    }
    @SubscribeEvent
    public void after(TextureStitchEvent.Post event) {
        if (event.map.getTextureType() == 0) pending = true;
    }
    public static void publish() {
        if (!pending) return;
        pending = false;
        revision++;
    }
    public static long revision() { return revision; }
}
