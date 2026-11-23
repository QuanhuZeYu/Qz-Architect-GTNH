package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 共享链接仅做完整只读快照；原机save/tryPromote/disconnect均不属于观察入口。 */
final class GregTechWormholeResourceFacts {
    static final String LINK=GregTechWormholeFacts.TYPE+"$WormholeLink";
    final GregTechWormholeFacts.Source source; final Field link,unloading,progress,duration,items,fluids;
    final Map<String,Field> linked=new LinkedHashMap<>();
    final Method energy,steam,loadItem;
    GregTechWormholeResourceFacts(GregTechWormholeFacts.Source source) throws ReflectiveOperationException,IOException {
        this.source=source; Class<?> type=source.type,linkType=nativeClass(LINK);
        energy=method(type,"getEUVar",GregTechMetaFacts.META,long.class); steam=method(type,"getSteamVar",GregTechMetaFacts.META,long.class);
        Class<?> utility=nativeClass("gregtech.api.util.GTUtility",type.getClassLoader());
        loadItem=staticMethod(utility,"loadItem",utility.getName(),ItemStack.class,NBTTagCompound.class);
        link=GregTechWormholeFacts.exact(type,"mLink",GregTechWormholeFacts.TYPE,linkType,true);
        unloading=GregTechWormholeFacts.exact(type,"mIsUnloading",GregTechWormholeFacts.TYPE,boolean.class,true);
        progress=field(type,"mProgresstime",GregTechWormholeFacts.MULTI,int.class); duration=field(type,"mMaxProgresstime",GregTechWormholeFacts.MULTI,int.class);
        items=field(type,"mOutputItems",GregTechWormholeFacts.MULTI,ItemStack[].class); fluids=field(type,"mOutputFluids",GregTechWormholeFacts.MULTI,FluidStack[].class);
        add(linkType,"mFrequency",long.class,false); add(linkType,"mMaster",WeakReference.class,false); add(linkType,"mSlave",WeakReference.class,false);
        add(linkType,"mSendAmounts",long[].class,false); add(linkType,"mReceiveAmounts",long[].class,false);
        add(linkType,"mAvgSendAmounts",long[][].class,false); add(linkType,"mAvgReceiveAmounts",long[][].class,false);
        add(linkType,"mWormholeEnergy",double.class,false); add(linkType,"mPendingEnergy",double.class,true);
    }
    private void add(Class<?> type,String name,Class<?> value,boolean privateField) throws ReflectiveOperationException,IOException { Field f=GregTechWormholeFacts.exact(type,name,LINK,value,privateField); f.setAccessible(true); linked.put(name,f); }
    static boolean root(String key) { return GregTechWormholeResourceProfile.ROOTS.contains(key)||key.startsWith("mOutputItem")||key.startsWith("mOutputFluid"); }
    static NBTTagCompound evidence(NBTTagCompound raw) { NBTTagCompound n=new NBTTagCompound(); for(Object k:raw.func_150296_c()) if(root((String)k)) n.setTag((String)k,raw.getTag((String)k).copy()); return n; }
    static SemanticValue resource(NBTTagCompound raw) throws IOException { return GregTechWormholeResourceProfile.resources(ForgeSemanticNbt.project(evidence(raw))); }
    /** 只统一已证无权益的缺根/零值布局；原始properties及非冷态typed段原样保留。 */
    SemanticValue projectRaw(NBTTagCompound raw) throws IOException {
        requireRawCold(raw); return GregTechWormholeResourceProfile.resources(ForgeSemanticNbt.project(coldLayout(evidence(raw))));
    }
    SemanticValue retainedLive(Object meta,NBTTagCompound snapshot) throws IOException {
        requireColdLive(meta,snapshot);
        NBTTagCompound original=evidence(snapshot); original.removeTag("liveLink");
        return GregTechWormholeResourceProfile.resources(ForgeSemanticNbt.project(coldLayout(original)));
    }
    private static NBTTagCompound coldLayout(NBTTagCompound raw) {
        NBTTagCompound copy=(NBTTagCompound)raw.copy();
        copy.setBoolean("mActive",false);
        for(String key:new String[]{"mProgresstime","mMaxProgresstime","mOutputItemsLength","mOutputFluidsLength"}) copy.setInteger(key,0);
        return copy;
    }
    void requireRawCold(NBTTagCompound raw) throws IOException {
        requireCold(raw);
        if(raw.hasKey("liveLink")) throw GregTechWormholeFacts.gap("原始来源含非原生现场链接根，完整typed证据已保留");
        for(String key:new String[]{"mStoredEnergy","mStoredSteam"}) if(raw.hasKey(key)&&(!raw.hasKey(key,4)||raw.getLong(key)!=0L)) throw GregTechWormholeFacts.gap("本体非零或坏类型余额已保留："+key);
        NBTTagList entries=GregTechInventorySourceLayout.checkIndices(raw,2,"虫洞原始两槽");
        if(entries!=null) {
            ItemStack quantum=(ItemStack)read(source.quantum,source.registry.prototype);
            if(quantum==null) throw GregTechWormholeFacts.gap("频道物品身份不可用");
            for(int at=0;at<entries.tagCount();at++) {
                ItemStack item=(ItemStack)call(loadItem,null,entries.getCompoundTagAt(at));
                if(item==null||item.getItem()==null||item.stackSize<=0) throw GregTechWormholeFacts.gap("原始库存物品无法完整解码");
                if(quantum.isItemEqual(item)&&item.hasTagCompound()&&item.getTagCompound().hasKey("freq",4)) throw GregTechWormholeFacts.gap("原始频道物品已保留，不能以未链接冷态回放");
            }
        }
    }
    static SemanticValue network(NBTTagCompound raw) throws IOException {
        NBTTagCompound n=new NBTTagCompound(); n.setBoolean("linked",raw.hasKey("mLink")); n.setLong("frequency",0L);
        if(raw.hasKey("mLink",10)) { NBTTagCompound a=raw.getCompoundTag("mLink"); if(a.hasKey("mFrequency")) n.setTag("frequency",a.getTag("mFrequency").copy()); }
        return ForgeSemanticNbt.project(n);
    }
    SemanticValue networkLive(Object meta) throws IOException {
        source.shape(meta); Object l=read(link,meta); NBTTagCompound n=new NBTTagCompound(); n.setBoolean("linked",l!=null); n.setLong("frequency",l==null?0L:(Long)read(linked.get("mFrequency"),l)); return ForgeSemanticNbt.project(n);
    }
    NBTTagCompound snapshot(Object meta) throws IOException {
        source.shape(meta); NBTTagCompound raw=new NBTTagCompound(); Object tile=source.carrier.tile(meta);
        raw.setBoolean("mActive",tile!=null&&(Boolean)call(source.active,tile)); raw.setInteger("mProgresstime",(Integer)read(progress,meta)); raw.setInteger("mMaxProgresstime",(Integer)read(duration,meta));
        ItemStack[] outItems=(ItemStack[])read(items,meta); FluidStack[] outFluids=(FluidStack[])read(fluids,meta);
        raw.setInteger("mOutputItemsLength",outItems==null?0:outItems.length); raw.setInteger("mOutputFluidsLength",outFluids==null?0:outFluids.length);
        if(outItems!=null) for(int i=0;i<outItems.length;i++) if(outItems[i]!=null) { NBTTagCompound n=new NBTTagCompound(); outItems[i].writeToNBT(n); raw.setTag("mOutputItem"+i,n); }
        if(outFluids!=null) for(int i=0;i<outFluids.length;i++) if(outFluids[i]!=null) { NBTTagCompound n=new NBTTagCompound(); outFluids[i].writeToNBT(n); raw.setTag("mOutputFluid"+i,n); }
        Object l=read(link,meta); NBTTagCompound live=new NBTTagCompound(); live.setBoolean("present",l!=null); live.setBoolean("unloading",(Boolean)read(unloading,meta)); live.setBoolean("frequencyItem",source.hasFrequency(meta));
        if(l!=null) for(Map.Entry<String,Field> e:linked.entrySet()) {
            Object value=read(e.getValue(),l); String key=e.getKey();
            if(value instanceof Long) live.setLong(key,(Long)value);
            else if(value instanceof Double) live.setDouble(key,(Double)value);
            else if(e.getValue().getType()==long[].class) { long[] a=(long[])value; live.setBoolean(key+"Null",a==null); if(a!=null) live.setTag(key,longs(a)); }
            else if(e.getValue().getType()==long[][].class) { long[][] a=(long[][])value; live.setBoolean(key+"Null",a==null); if(a!=null) { NBTTagList rows=new NBTTagList(); for(long[] row:a) { NBTTagCompound n=new NBTTagCompound(); n.setBoolean("null",row==null); if(row!=null) n.setTag("values",longs(row)); rows.appendTag(n); } live.setTag(key,rows); } }
            else { NBTTagCompound endpoint=new NBTTagCompound(); Object target=value==null?null:((WeakReference<?>)value).get(); endpoint.setBoolean("referenceNull",value==null); endpoint.setBoolean("present",target!=null); endpoint.setBoolean("self",target==meta); if(target!=null) { endpoint.setString("class",target.getClass().getName()); if(target.getClass()==source.type) { Object t=source.carrier.tile(target); if(t instanceof TileEntity) { TileEntity te=(TileEntity)t; endpoint.setInteger("x",te.xCoord); endpoint.setInteger("y",te.yCoord); endpoint.setInteger("z",te.zCoord); if(te.getWorldObj()!=null) endpoint.setInteger("dimension",te.getWorldObj().provider.dimensionId); } } } live.setTag(key,endpoint); }
        }
        raw.setTag("liveLink",live); return raw;
    }
    private static NBTTagList longs(long[] values) { NBTTagList out=new NBTTagList(); for(long value:values) out.appendTag(new net.minecraft.nbt.NBTTagLong(value)); return out; }
    static void requireCold(NBTTagCompound raw) throws IOException {
        if(raw.hasKey("mLink")) throw GregTechWormholeFacts.gap("共享链接原证据已保留，不能迁移或克隆");
        for(String key:new String[]{"mProgresstime","mMaxProgresstime","mOutputItemsLength","mOutputFluidsLength"}) if(raw.hasKey(key)&&(!raw.hasKey(key,3)||raw.getInteger(key)!=0)) throw GregTechWormholeFacts.gap("已付处理/待产物证据已保留："+key);
        if(raw.hasKey("mActive")&&(!raw.hasKey("mActive",1)||raw.getBoolean("mActive"))) throw GregTechWormholeFacts.gap("虫洞仍活动");
        for(Object k:raw.func_150296_c()) if((((String)k).startsWith("mOutputItem")||((String)k).startsWith("mOutputFluid"))&&!k.equals("mOutputItemsLength")&&!k.equals("mOutputFluidsLength")) throw GregTechWormholeFacts.gap("待产物完整证据需要原机保留");
        if(raw.hasKey("liveLink")) {
            if(!raw.hasKey("liveLink",10)) throw GregTechWormholeFacts.gap("现场链接证据类型不符"); NBTTagCompound n=raw.getCompoundTag("liveLink");
            for(String k:new String[]{"present","unloading","frequencyItem"}) if(!n.hasKey(k,1)||n.getByte(k)!=0) throw GregTechWormholeFacts.gap("链接/卸载/频道物品仍在现场："+k);
            if(n.func_150296_c().size()!=3) throw GregTechWormholeFacts.gap("非空链接现场权益证据已保留");
        }
    }
    void requireColdLive(Object meta) throws IOException { requireColdLive(meta,snapshot(meta)); }
    void requireColdLive(Object meta,NBTTagCompound snapshot) throws IOException {
        requireCold(snapshot);
        if(source.hasFrequency(meta)||(Long)call(energy,meta)!=0L||(Long)call(steam,meta)!=0L) throw GregTechWormholeFacts.gap("现场频道物品或本体余额尚未清空");
    }
    void requireTarget(SemanticValue state) throws IOException {
        source.requireTargetInventory(state);
        SemanticValue all=SemanticFields.get(state,"resources"),raw=SemanticFields.get(all,GregTechWormholeResourceProfile.KEY),live=SemanticFields.get(all,GregTechWormholeResourceProfile.LIVE_KEY);
        if(raw==null) throw GregTechWormholeFacts.gap("目标缺少原始虫洞typed资源");
        for(SemanticValue value:new SemanticValue[]{raw,live}) if(value!=null) { NBTTagCompound n=ForgeSemanticNbt.compound(value); if(!value.equals(ForgeSemanticNbt.project(n))) throw GregTechWormholeFacts.gap("虫洞资源无损往返失败"); for(Object k:n.func_150296_c()) if(!root((String)k)) throw GregTechWormholeFacts.gap("虫洞资源未知根"); requireCold(n); }
        SemanticValue properties=SemanticFields.get(state,"properties"); if(properties!=null) requireRawCold(ForgeSemanticNbt.compound(properties));
        SemanticValue network=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,GregTechWormholeProfile.Network.ID); requireNetwork(network);
    }
    static void requireNetwork(SemanticValue value) throws IOException { String p=GregTechWormholeProfile.Network.INSTANCE.validate(value); if(!p.isEmpty()) throw GregTechWormholeFacts.gap(p); if(SemanticFields.get(value,"linked").bits()!=0) throw GregTechWormholeFacts.gap("网络身份意图已保留，当前不迁移或重建共享链接"); }
}
