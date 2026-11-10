package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import com.mojang.authlib.GameProfile;
import club.heiqi.qz_architect.content.vanilla.VanillaVehicles;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Target;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.platform.forge.construction.ForgeConstructionChunks;
import club.heiqi.qz_architect.platform.forge.construction.ForgeVehicleHosts;
import club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumBoats;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeEtFuturumBoatInput;
import cpw.mods.fml.common.Loader;

public final class GtnhVehicleAdapters {
    private GtnhVehicleAdapters() {}
    public static void install() {
        ForgeVehicleHosts.registerIdentity(EtFuturumBoats.BOAT, "qz:etfuturum", null);
        if (Loader.isModLoaded("Railcraft") || Loader.isModLoaded("Botania") || Loader.isModLoaded("etfuturum")) {
            for (String identity : VanillaVehicles.IDENTITIES) ForgeVehicleHosts.register(identity, "qz:gtnh-vehicle", "qz:vanilla", new ForgeVehicleHosts.Adapter() {
                public Class<?> implementation(String name) throws IOException { return ForgeRailcraftCarts.implementation(name); }
                public Entity create(WorldServer world, String name) throws IOException { return ForgeRailcraftCarts.create(world, name); }
                public boolean defaults(Entity entity) throws IOException { return ForgeRailcraftCarts.defaults(entity); }
                public boolean sourceDefaults(String name, String sourceClass, NBTTagCompound tag) throws IOException { return ForgeRailcraftCarts.sourceDefaults(name, sourceClass, tag); }
                public void sourceFields(String sourceClass, NBTTagCompound tag, Set<String> fields) {
                    if (tag.hasKey(ForgeRailcraftTntPersistence.KEY)) fields.add(ForgeRailcraftTntPersistence.KEY);
                    if (ForgeRailcraftCarts.explosiveSource(sourceClass)) fields.addAll(Arrays.asList("Primed", "Fuse", "blastRadius"));
                }
                public void encodeDefaults(String name, NBTTagCompound tag) throws IOException { ForgeRailcraftCarts.encodeDefaults(name, tag); }
                public String problem(String name) throws IOException { if (VanillaVehicles.BOAT.equals(name)) { String problem = ForgeEtFuturumBoatHost.nativeProblem(); if (!problem.isEmpty()) return problem; } implementation(name); return ""; }
                public void initializeOwner(Entity entity, GameProfile player) throws IOException { ForgeRailcraftCarts.initializeOwner(entity, player); }
                public boolean ownedBy(Entity entity, GameProfile player) throws IOException { return ForgeRailcraftCarts.ownedBy(entity, player); }
                public void activate(Entity entity) throws IOException { ForgeRailcraftTntPersistence.activate(entity); }
            });
            String[] sources = { "MinecartRideable", "MinecartChest", "MinecartFurnace", "MinecartTNT" };
            String[] classes = { "EntityCartBasic", "EntityCartChest", "EntityCartFurnace", "EntityCartTNT" };
            for (int index = 0; index < sources.length; index++) {
                String source = sources[index], implementation = "mods.railcraft.common.carts." + classes[index];
                ForgeVehicleHosts.registerSource(source, implementation, "qz:railcraft", () -> ForgeRailcraftCarts.sourceContract(source, implementation));
            }
            ForgeVehicleHosts.behavior(new ForgeVehicleHosts.Behavior() {
                public boolean extensions(Entity entity, Map<?, ?> properties) throws IOException { return ForgeRailcraftTntPersistence.extensions(entity, properties); }
                public boolean derivedData(Entity entity, NBTTagCompound data) throws IOException { return ForgeRailcraftCarts.derivedData(entity, data); }
                public Entity captureOwner(Entity entity, WorldServer world, Chunk chunk, CaptureRequest request) throws IOException { return ForgeEtFuturumBoatHost.captureOwner(entity, world, chunk, request); }
                public Entity captureOwner(Entity entity, WorldServer world, Chunk chunk, CaptureRequest request, ForgeVehicleHosts.Snapshot hosts) throws IOException { return ForgeEtFuturumBoatHost.captureOwner(entity, world, chunk, request, hosts); }
            });
        }
        if (Loader.isModLoaded("etfuturum")) ForgeVehicleHosts.register(EtFuturumBoats.BOAT, "qz:etfuturum", null, new ForgeVehicleHosts.Adapter() {
            public Class<?> implementation(String identity) throws IOException { try { return Class.forName(ForgeEtFuturumBoatHost.BOAT_CLASS); } catch (ClassNotFoundException error) { throw new IOException("双座船实现缺失", error); } }
            public boolean customCreation() { return true; }
            public Entity create(WorldServer world, Target target) throws IOException { return ForgeEtFuturumBoatHost.create(world, target); }
            public boolean configuration(Entity entity) throws IOException { return ForgeEtFuturumBoatHost.configuration(entity); }
            public boolean configuration(Entity entity, ForgeVehicleHosts.Snapshot hosts) throws IOException { return ForgeEtFuturumBoatHost.configuration(entity, hosts); }
            public boolean boat() { return true; }
            public boolean ignoreOccupant(Entity entity, WorldServer world) throws IOException { return ForgeEtFuturumBoatHost.derivedSeat(entity, world); }
            public boolean ignoreOccupant(Entity entity, WorldServer world, ForgeVehicleHosts.Snapshot hosts) throws IOException { return ForgeEtFuturumBoatHost.derivedSeat(entity, world, hosts); }
            public String problem(String identity) throws IOException { return ForgeEtFuturumBoatHost.installationProblem(); }
            public List<Material> materials(Interpretation value) throws IOException { return ForgeEtFuturumBoatHost.materials(); }
            public NBTTagCompound encode(Interpretation value) throws IOException { return ForgeEtFuturumBoatInput.encode(value); }
            public Outcome execute(WorldServer world, Action action, ForgeConstructionChunks chunks, BooleanSupplier live) throws IOException { return ForgeEtFuturumBoatHost.execute(world, action, chunks, live); }
            public Outcome execute(WorldServer world, Action action, ForgeConstructionChunks chunks, BooleanSupplier live, ForgeVehicleHosts.Snapshot hosts) throws IOException { return ForgeEtFuturumBoatHost.execute(world, action, chunks, live, hosts); }
        });
    }
}
