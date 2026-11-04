package club.heiqi.qz_architect.gtnh.client.model;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;

import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** 实体和效果共同声明当前资源包OBJ，在资源加载阶段一次发布不可变快照。 */
public final class ObjModelResources {
    private static final ObjModelResources EVENTS = new ObjModelResources();
    private static final Set<String> SOURCES = new LinkedHashSet<>();
    private static Map<String, Entry> snapshot = Collections.emptyMap();
    private static long revision;
    private static boolean installed;
    private ObjModelResources() {}
    public static synchronized void registerResource(String path) {
        if (!path.matches("[a-z0-9_.-]+:[a-z0-9_./-]+[.]obj") || path.contains("..") || path.contains("//"))
            throw new IllegalArgumentException("OBJ须声明精确namespace资源路径：" + path);
        if (SOURCES.contains(path)) return;
        if (SOURCES.size() >= 32) throw new IllegalArgumentException("OBJ资源声明超过32项");
        SOURCES.add(path); revision = Math.incrementExact(revision);
    }
    public static synchronized void install() {
        if (installed) return;
        MinecraftForge.EVENT_BUS.register(EVENTS); installed = true;
    }
    public static ObjModel snapshot(String path) {
        Entry entry = snapshot.get(path);
        if (entry == null) throw new VanillaBlockAppearance.Unavailable("OBJ尚未完成当前资源加载：" + path);
        if (entry.problem != null) throw new VanillaBlockAppearance.Unavailable(entry.problem);
        return entry.model;
    }
    public static long revision() { return revision; }
    @SubscribeEvent public void reload(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        snapshot = Collections.emptyMap();
        Map<String, Entry> next = new LinkedHashMap<>();
        for (String path : SOURCES) try {
            next.put(path, new Entry(ObjModel.load(Minecraft.getMinecraft().getResourceManager(), new ResourceLocation(path)), null));
        } catch (IOException invalid) { next.put(path, new Entry(null, "当前资源包OBJ缺失或损坏：" + path + "；" + invalid.getMessage())); }
        snapshot = Collections.unmodifiableMap(next);
        revision = Math.incrementExact(revision);
    }
    private static final class Entry {
        final ObjModel model; final String problem;
        Entry(ObjModel model, String problem) { this.model = model; this.problem = problem; }
    }
}
