package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 虫洞精确来源只读；正常save会提升共享主端，不用于观察。 */
final class GregTechWormholeFacts {
    static final String TYPE="gregtech.common.tileentities.machines.multi.MTEWormholeGenerator",MACHINE="multimachine.wormhole";
    static final String ENHANCED="gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",MULTI="gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    static boolean matches(Object value) { return value!=null&&TYPE.equals(value.getClass().getName()); }
    static IOException gap(String message) { return new ForgeBlockContent.HostEncodingGap("GT虫洞："+message); }
    static Field exact(Class<?> type,String name,String owner,Class<?> expected,boolean privateField) throws ReflectiveOperationException,IOException {
        Class<?> c=type; Field found=null; while(c!=null) { try { found=c.getDeclaredField(name); break; } catch(NoSuchFieldException absent) { c=c.getSuperclass(); } }
        if(found==null||!owner.equals(found.getDeclaringClass().getName())||found.getType()!=expected||Modifier.isStatic(found.getModifiers())||privateField&&!Modifier.isPrivate(found.getModifiers())||!privateField&&!Modifier.isPublic(found.getModifiers())) throw gap("字段最近声明变化："+name);
        if(privateField) found.setAccessible(true); return found;
    }
    static SemanticValue checked(SemanticValue value) throws IOException { String p=GregTechWormholeProfile.INSTANCE.validate(value); if(!p.isEmpty()) throw gap(p); return value; }
    static final class Source {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field overclocks,inventory,quantum; final Method size,realInventory,active;
        Source(Object prototype) throws ReflectiveOperationException,IOException {
            if(!matches(prototype)) throw gap("精确叶不符"); type=prototype.getClass();
            if(!ENHANCED.equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry=GregTechMetaFacts.registry(prototype,TYPE,13115,MACHINE,"虫洞"); carrier=GregTechMetaFacts.carrier(type);
            method(type,"saveNBTData",TYPE,void.class,NBTTagCompound.class); method(type,"loadNBTData",TYPE,void.class,NBTTagCompound.class);
            overclocks=exact(type,"mAllowOverclocks",TYPE,boolean.class,true);
            quantum=exact(type,"qeSingularity",TYPE,ItemStack.class,true);
            inventory=field(type,"mInventory",GregTechMetaFacts.COMMON,ItemStack[].class);
            realInventory=method(type,"getRealInventory",GregTechMetaFacts.COMMON,ItemStack[].class); size=GregTechInventoryAbi.size(type,GregTechMetaFacts.COMMON);
            active=method(carrier.carrierType,"isActive",GregTechMetaFacts.BASE,boolean.class); shape(prototype);
        }
        void shape(Object meta) throws IOException {
            if(meta==null||meta.getClass()!=type) throw gap("运行class变化"); Object a=read(inventory,meta);
            if(!(a instanceof ItemStack[])||((ItemStack[])a).length!=2||call(realInventory,meta)!=a||!Integer.valueOf(2).equals(call(size,meta))) throw gap("普通两槽backing变化");
        }
        void require(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
            registry.published("虫洞"); if(d==null||d.id!=13115||d.prototype()!=registry.prototype) throw gap("固定用途身份变化"); Object m=meta==null?registry.prototype:meta; shape(m);
            if(!MACHINE.equals(call(registry.name,m))) throw gap("canonical变化"); carrier.present(m,13115,d.baseType,true,"虫洞");
        }
        SemanticValue decode(NBTTagCompound raw) throws IOException { NBTTagCompound n=new NBTTagCompound(); if(raw.hasKey("mAllowOverclocks")) n.setTag("mAllowOverclocks",raw.getTag("mAllowOverclocks").copy()); else n.setBoolean("mAllowOverclocks",false); return ForgeSemanticNbt.project(n); }
        SemanticValue configuration(Object meta) throws IOException { shape(meta); NBTTagCompound n=new NBTTagCompound(); n.setBoolean("mAllowOverclocks",(Boolean)read(overclocks,meta)); return ForgeSemanticNbt.project(n); }
        void requireTargetInventory(SemanticValue state) throws IOException {
            SemanticValue inventory=club.heiqi.qz_architect.core.content.SemanticFields.get(state,"inventory"); if(inventory==null) return;
            SemanticValue entries=club.heiqi.qz_architect.core.content.SemanticFields.get(inventory,"items"); if(entries==null||entries.type!=SemanticValue.Type.LIST) throw gap("目标库存缺少完整items");
            ItemStack q=(ItemStack)read(quantum,registry.prototype);
            for(SemanticValue entry:entries.list()) { ItemStack item=club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec.stack(club.heiqi.qz_architect.core.content.SemanticFields.get(entry,"item"));
                if(item!=null&&q!=null&&q.isItemEqual(item)&&item.hasTagCompound()&&item.getTagCompound().hasKey("freq",4)) throw gap("目标量子奇点完整频道NBT已保留；不能在载体load中建立共享网络");
            }
        }
        boolean hasFrequency(Object meta) throws IOException {
            shape(meta); ItemStack q=(ItemStack)read(quantum,meta);
            for(ItemStack item:(ItemStack[])read(inventory,meta)) if(item!=null&&q!=null&&q.isItemEqual(item)&&item.hasTagCompound()&&item.getTagCompound().hasKey("freq",4)) return true; return false;
        }
    }
    static final class Operations {
        final Source source; final GregTechWormholeResourceFacts resources; final Method tool,owner,privateAccess;
        Operations(Source source) throws ReflectiveOperationException,IOException {
            this.source=source; resources=new GregTechWormholeResourceFacts(source);
            tool=method(source.type,"onScrewdriverRightClick",TYPE,void.class,ForgeDirection.class,EntityPlayer.class,float.class,float.class,float.class,ItemStack.class);
            owner=method(source.carrier.carrierType,"getOwnerUuid",GregTechMetaFacts.BASE,UUID.class); privateAccess=method(source.carrier.carrierType,"privateAccess",GregTechMetaFacts.BASE,boolean.class);
        }
        void preflight(ForgeGregTechMachines.Definition d,SemanticValue wanted,Object meta) throws IOException { checked(wanted); source.require(d,meta); if(meta!=null) resources.requireColdLive(meta); }
        TileEntity actor(ForgeGregTechMachines.Definition d,Object meta,EntityPlayer actor) throws IOException {
            if(meta==null) { GregTechActors.require(actor==null?null:actor.worldObj,actor); return null; }
            TileEntity tile=source.carrier.live(meta,13115,d.baseType,true,"虫洞正常工具配置");
            GregTechActors.require(tile.getWorldObj()==null?(actor==null?null:actor.worldObj):tile.getWorldObj(),actor);
            if(tile.getWorldObj()!=null&&((Boolean)call(privateAccess,tile)&&!actor.getUniqueID().equals(call(owner,tile))||!tile.getWorldObj().canMineBlock(actor,tile.xCoord,tile.yCoord,tile.zCoord)||!actor.canPlayerEdit(tile.xCoord,tile.yCoord,tile.zCoord,1,actor.getHeldItem()))) throw gap("原生私有访问或编辑权限不足");
            if(actor.isSneaking()) throw gap("正常虫洞超频工具要求玩家不蹲"); return tile;
        }
        void apply(ForgeGregTechMachines.Definition d,SemanticValue wanted,Object meta,EntityPlayer player) throws IOException {
            preflight(d,wanted,meta); if(wanted.equals(source.configuration(meta))) return;
            TileEntity tile=actor(d,meta,player); if(tile==null||tile.getWorldObj()==null) throw gap("工具配置需要正常世界载体");
            Object previousOwner=call(owner,tile); ItemStack[] backing=(ItemStack[])read(source.inventory,meta),references=backing.clone(),copies=new ItemStack[backing.length];
            for(int i=0;i<copies.length;i++) copies[i]=backing[i]==null?null:backing[i].copy();
            // 冷态已证明无链接/频道，以下完整NBT保存不会执行共享主端提升。
            NBTTagCompound before=new NBTTagCompound(); tile.writeToNBT(before);
            call(tool,meta,ForgeDirection.NORTH,player,0.5F,0.5F,0.5F,player.getHeldItem());
            source.require(d,meta); resources.requireColdLive(meta); NBTTagCompound after=new NBTTagCompound(); tile.writeToNBT(after);
            before.removeTag("mAllowOverclocks"); after.removeTag("mAllowOverclocks");
            if(!before.equals(after)||!java.util.Objects.equals(previousOwner,call(owner,tile))||read(source.inventory,meta)!=backing||!wanted.equals(source.configuration(meta))) throw gap("正常工具修改越出超频配置或回读不符");
            for(int i=0;i<copies.length;i++) if(backing[i]!=references[i]||!ItemStack.areItemStacksEqual(backing[i],copies[i])) throw gap("工具配置改变库存");
        }
    }
}
