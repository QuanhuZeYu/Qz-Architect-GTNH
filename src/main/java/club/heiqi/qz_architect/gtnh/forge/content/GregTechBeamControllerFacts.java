package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBeamControllerProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 仅束流三叶共用的身份描述与配置事实，不扩展为通用字段写框架。 */
final class GregTechBeamControllerFacts {
    static final String PARENT="gregtech.common.tileentities.machines.multi.beamcrafting.MTEBeamMultiBase";
    static final String MULTI="gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    enum Kind {
        COLLIDER(3013,"MTELargeHadronCollider","multimachine.large-hadron-collider"),
        CRAFTER(3015,"MTEBeamCrafter","multimachine.beam-crafter"),
        STABILIZER(3018,"MTEBeamStabilizer","multimachine.beam-stabilizer");
        final int id; final String type,machine;
        Kind(int id,String name,String machine) { this.id=id; this.type="gregtech.common.tileentities.machines.multi.beamcrafting."+name; this.machine=machine; }
        static Kind find(Object value) { if(value!=null) for(Kind k:values()) if(k.type.equals(value.getClass().getName())) return k; return null; }
    }
    static final class Source {
        final Kind kind; final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save,realInventory,size,active,parallel;
        final Field inventory; final Map<String,Field> configuration=new LinkedHashMap<>();
        Source(Object prototype) throws ReflectiveOperationException,IOException {
            kind=Kind.find(prototype); if(kind==null) throw gap("未声明的精确型号"); type=prototype.getClass();
            if(!PARENT.equals(type.getSuperclass().getName())) throw gap("束流直接父类变化");
            registry=GregTechMetaFacts.registry(prototype,kind.type,kind.id,kind.machine,"束流控制器"); carrier=GregTechMetaFacts.carrier(type);
            save=method(type,"saveNBTData",kind.type,void.class,NBTTagCompound.class);
            realInventory=method(type,"getRealInventory",GregTechMetaFacts.COMMON,ItemStack[].class);
            size=GregTechInventoryAbi.size(type,GregTechMetaFacts.COMMON);
            inventory=field(type,"mInventory",GregTechMetaFacts.COMMON,ItemStack[].class);
            active=method(carrier.carrierType,"isActive",GregTechMetaFacts.BASE,boolean.class);
            parallel=method(type,"getMaxParallelRecipes",kind==Kind.CRAFTER?kind.type:MULTI,int.class);
            method(type,"onFirstTick",kind==Kind.CRAFTER?kind.type:GregTechMetaFacts.COMMON,void.class,nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity"));
            method(type,"onRemoval",MULTI,void.class); method(type,"onBlockDestroyed",GregTechMetaFacts.META,void.class);
            if(kind!=Kind.CRAFTER) for(String root:roots()) configuration.put(root,publicField(type,nativeName(root),decimal(root)?double.class:int.class));
            shape(prototype);
        }
        Set<String> roots() { return kind==Kind.COLLIDER?GregTechBeamControllerProfile.COLLIDER:GregTechBeamControllerProfile.STABILIZER; }
        void shape(Object meta) throws IOException {
            if(meta==null||meta.getClass()!=type) throw gap("精确运行class变化");
            Object backing=read(inventory,meta);
            if(!(backing instanceof ItemStack[])||((ItemStack[])backing).length!=2||call(realInventory,meta)!=backing||!Integer.valueOf(2).equals(call(size,meta))) throw gap("普通两槽backing变化");
            if(!Integer.valueOf(kind==Kind.CRAFTER?1024:1).equals(call(parallel,meta))) throw gap("束流固定并行容量变化");
        }
        void require(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
            registry.published("束流控制器"); if(d==null||d.prototype()!=registry.prototype||d.id!=kind.id) throw gap("固定用途身份变化");
            Object actual=meta==null?registry.prototype:meta; shape(actual);
            if(!kind.machine.equals(call(registry.name,actual))) throw gap("canonical变化"); carrier.present(actual,kind.id,d.baseType,true,"束流控制器");
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound raw=new NBTTagCompound(); call(save,meta,raw); return raw; }
        NBTTagCompound resourceSnapshot(Object meta) throws IOException {
            NBTTagCompound raw=saved(meta); Object tile=carrier.tile(meta);
            raw.setBoolean("mActive",tile!=null&&(Boolean)call(active,tile)); return raw;
        }
        SemanticValue decode(NBTTagCompound raw) throws IOException {
            NBTTagCompound values=new NBTTagCompound();
            for(String root:roots()) {
                if(raw.hasKey(root)) values.setTag(root,raw.getTag(root).copy());
                else if(decimal(root)) values.setDouble(root,0D); else values.setInteger(root,0);
            }
            return ForgeSemanticNbt.project(values);
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw=new NBTTagCompound();
            for(Map.Entry<String,Field> e:configuration.entrySet()) if(decimal(e.getKey())) raw.setDouble(e.getKey(),(Double)read(e.getValue(),meta)); else raw.setInteger(e.getKey(),(Integer)read(e.getValue(),meta));
            SemanticValue actual=ForgeSemanticNbt.project(raw);
            if(!actual.equals(decode(saved(meta)))) throw gap("GUI字段与原生保存不一致"); return actual;
        }
        void defaults(NBTTagCompound tag) {
            for(String root:roots()) {
                if(decimal(root)) tag.setDouble(root,root.equals("playerBeamEnergy")?1.0E9D:0D);
                else tag.setInteger(root,root.equals("playerAccelCycles")?10:root.equals("playerTargetBeamRate")?100:root.equals("calcInputBeamRate")||root.equals("calcNumCycles")?1:0);
            }
        }
    }
    static final class Operations {
        final Source source; final Map<String,Field> writes=new LinkedHashMap<>(); final GregTechBeamResourceFacts resources; final Method owner, privateAccess;
        Operations(Source source) throws ReflectiveOperationException,IOException {
            this.source=source; resources=new GregTechBeamResourceFacts(source);
            owner=method(source.carrier.carrierType,"getOwnerUuid",GregTechMetaFacts.BASE,UUID.class);
            privateAccess=method(source.carrier.carrierType,"privateAccess",GregTechMetaFacts.BASE,boolean.class);
            for(Map.Entry<String,Field> entry:source.configuration.entrySet()) {
                Field f=publicField(source.type,nativeName(entry.getKey()),decimal(entry.getKey())?double.class:int.class);
                if(!f.equals(entry.getValue())) throw gap("公开配置写入口变化"); writes.put(entry.getKey(),f);
            }
            method(source.type,"loadNBTData",source.kind.type,void.class,NBTTagCompound.class);
        }
        void preflight(ForgeGregTechMachines.Definition d,SemanticValue wanted,Object meta) throws IOException {
            checked(wanted); source.require(d,meta); if(meta!=null) { source.configuration(meta); resources.requireColdLive(meta); }
        }
        TileEntity actor(ForgeGregTechMachines.Definition d,Object meta,EntityPlayer player) throws IOException {
            if(meta==null) { GregTechActors.require(player==null?null:player.worldObj,player); return null; }
            TileEntity tile=source.carrier.live(meta,source.kind.id,d.baseType,true,"束流GUI配置");
            if(tile.getWorldObj()==null) { GregTechActors.require(player==null?null:player.worldObj,player); return tile; }
            GregTechActors.require(tile.getWorldObj(),player);
            if((Boolean)call(privateAccess,tile)&&!player.getUniqueID().equals(call(owner,tile))||!tile.getWorldObj().canMineBlock(player,tile.xCoord,tile.yCoord,tile.zCoord)||!player.canPlayerEdit(tile.xCoord,tile.yCoord,tile.zCoord,1,player.getHeldItem())) throw gap("配置需要满足原生私有访问规则及目标编辑权限");
            return tile;
        }
        void apply(ForgeGregTechMachines.Definition d,SemanticValue wanted,Object meta,EntityPlayer player) throws IOException {
            preflight(d,wanted,meta); SemanticValue current=source.configuration(meta); if(wanted.equals(current)) return;
            TileEntity tile=actor(d,meta,player); if(tile==null) throw gap("配置缺少载体");
            Object previousOwner=call(owner,tile); ItemStack[] backing=(ItemStack[])read(source.inventory,meta);
            ItemStack[] references=backing.clone(),copies=new ItemStack[backing.length]; for(int i=0;i<copies.length;i++) copies[i]=backing[i]==null?null:backing[i].copy();
            NBTTagCompound before=new NBTTagCompound(); tile.writeToNBT(before); NBTTagCompound values=ForgeSemanticNbt.compound(wanted);
            // 生产265的GUI C2S callback逐项直接赋public字段；不调用private lambda或整机load。
            try { for(Map.Entry<String,Field> entry:writes.entrySet()) {
                if(current.propertyValues().get(entry.getKey()).equals(wanted.propertyValues().get(entry.getKey()))) continue;
                if(decimal(entry.getKey())) entry.getValue().setDouble(meta,values.getDouble(entry.getKey())); else entry.getValue().setInt(meta,values.getInteger(entry.getKey()));
            } } catch(IllegalAccessException failure) { throw gap("公开GUI字段不可写："+expectedFailure(failure)); }
            if(actor(d,meta,player)!=tile||!java.util.Objects.equals(previousOwner,call(owner,tile))||read(source.inventory,meta)!=backing) throw gap("配置改变载体、owner或库存backing");
            for(int i=0;i<copies.length;i++) if(backing[i]!=references[i]||!ItemStack.areItemStacksEqual(copies[i],backing[i])) throw gap("配置改变完整实物");
            NBTTagCompound after=new NBTTagCompound(); tile.writeToNBT(after);
            for(String root:source.roots()) { before.removeTag(root); after.removeTag(root); }
            // 这两叶save只投影字段，不派生配置外cache；完整NBT差量必须只落所属roots。
            if(!before.equals(after)||!wanted.equals(source.configuration(meta))) throw gap("GUI写入改变所属配置之外的完整NBT");
            resources.requireColdLive(meta); ((IInventory)meta).markDirty();
        }
    }
    static String nativeName(String root) { return root.equals("playerBeamEnergy")?"playerTargetBeamEnergyeV":root.equals("playerAccelCycles")?"playerTargetAccelerationCycles":root; }
    static boolean decimal(String root) { return root.contains("Energy"); }
    static Field publicField(Class<?> type,String name,Class<?> value) throws ReflectiveOperationException,IOException {
        Field f=type.getField(name); int flags=f.getModifiers(); if(f.getDeclaringClass()!=type||f.getType()!=value||!Modifier.isPublic(flags)||Modifier.isStatic(flags)||Modifier.isFinal(flags)) throw gap("公开GUI字段ABI变化："+name); return f;
    }
    static void checked(SemanticValue value) throws IOException { String problem=GregTechBeamControllerProfile.INSTANCE.validate(value); if(!problem.isEmpty()) throw gap(problem); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("束流控制器："+message); }
}
