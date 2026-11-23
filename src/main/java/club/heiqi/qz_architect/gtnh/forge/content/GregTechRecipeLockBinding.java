package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility.ItemId;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRecipeLockProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265 的正式配方锁。当前配方表和重新计算的成本共同决定能否恢复。 */
final class GregTechRecipeLockBinding {
    private static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private static final String CHECK = GregTechRecipeLockProfile.SOURCE_CHECK;
    private static final String ENABLED = "mLockedToSingleRecipe";
    private static final int MAX_STACKS = 64, MAX_RECIPES = 8192, MAX_CANDIDATES = 128;
    private static final List<String> SIGNATURE_FIELDS = Arrays.asList("recipemap", "inputs", "outputs", "fInputs", "fOutputs",
        "inputChances", "chances", "fluidInputChances", "fluidOutputChances", "eut", "duration", "specialValue");
    private static final OutputStream HASH_SINK = new OutputStream() {
        @Override public void write(int value) {}
        @Override public void write(byte[] bytes, int offset, int length) {}
    };
    private static final ItemStack[] NO_ITEMS = new ItemStack[0];
    private static final FluidStack[] NO_FLUIDS = new FluidStack[0];

    private GregTechRecipeLockBinding() {}

    static Object currentMap(Object meta) throws IOException {
        MachineAccess access = access(meta);
        return GregTechAbi.call(access.recipeMap, meta);
    }

    static SemanticValue capture(Object expectedMap, NBTTagCompound source, boolean enabled) throws IOException {
        if (!source.hasKey(CHECK)) return enabled ? GregTechRecipeLockProfile.NEXT_RECIPE : GregTechRecipeLockProfile.DISABLED;
        if (!enabled || !source.hasKey(CHECK, 10)) throw gap("来源的具体配方锁与原生开关不一致");
        return captureCheck(map(expectedMap), source.getCompoundTag(CHECK));
    }

    static SemanticValue observe(Object meta) throws IOException {
        MachineAccess access = access(meta);
        SingleRecipeCheck existing = (SingleRecipeCheck) GregTechAbi.call(access.getCheck, meta);
        boolean enabled = (Boolean) GregTechAbi.call(access.getEnabled, meta);
        if (existing == null) return enabled ? GregTechRecipeLockProfile.NEXT_RECIPE : GregTechRecipeLockProfile.DISABLED;
        RecipeMap<?> map = map(GregTechAbi.call(access.recipeMap, meta));
        if (!enabled || existing.getRecipeMap() != map) throw gap("现场配方锁不属于当前启用的配方表");
        return captureCheck(map, existing.writeToNBT());
    }

    private static SemanticValue captureCheck(RecipeMap<?> map, NBTTagCompound source) throws IOException {
        if (!source.hasKey("recipemap", 8) || !map.unlocalizedName.equals(source.getString("recipemap"))
            || !source.hasKey("eut", 3) || !source.hasKey("duration", 3) || !source.hasKey("specialValue", 3))
            throw gap("来源签名缺失或配方表不符");
        checkSourceShape(source);
        NBTTagCompound sourceSignature = signatureTag(source);
        GTRecipe recipe = unique(map, source.getInteger("eut"), source.getInteger("duration"), source.getInteger("specialValue"),
            candidate -> identity(map, candidate) != null && sourceSignature.equals(signatureTag(emptyCheck(map, candidate).writeToNBT())));
        SemanticValue identity = identity(map, recipe);
        String problem = GregTechRecipeLockProfile.validate(identity);
        if (!problem.isEmpty()) throw gap(problem);
        NBTTagCompound rebuilt = rebuild(map, recipe).writeToNBT();
        if (!sameCost(source, rebuilt, "itemCost", 10) || !sameCost(source, rebuilt, "fluidCost", 8))
            throw gap("来源缓存成本与当前配方可验证成本不同");
        return identity;
    }

    static void preflight(Object expectedMap, SemanticValue lock) throws IOException {
        prepare(expectedMap, lock);
    }

    private static SingleRecipeCheck prepare(Object expectedMap, SemanticValue lock) throws IOException {
        String problem = GregTechRecipeLockProfile.validate(lock);
        if (!problem.isEmpty()) throw gap(problem);
        if (!GregTechRecipeLockProfile.isExact(lock)) return null;
        RecipeMap<?> map = map(expectedMap);
        if (!map.unlocalizedName.equals(SemanticFields.text(lock, "map"))) throw gap("正式锁配方表不属于目标模式");
        int eut = SemanticFields.integer(lock, "eut", 0), duration = SemanticFields.integer(lock, "duration", 0);
        int special = SemanticFields.integer(lock, "special_value", 0);
        return rebuild(map, unique(map, eut, duration, special, candidate -> lock.equals(identity(map, candidate))));
    }

    static void write(Object expectedMap, SemanticValue lock, NBTTagCompound tag) throws IOException {
        SingleRecipeCheck rebuilt = prepare(expectedMap, lock);
        tag.setBoolean(ENABLED, GregTechRecipeLockProfile.isEnabled(lock));
        tag.removeTag(CHECK);
        if (rebuilt != null) tag.setTag(CHECK, rebuilt.writeToNBT());
    }

    static void apply(Object meta, SemanticValue lock) throws IOException {
        MachineAccess access = access(meta);
        boolean enabled = GregTechRecipeLockProfile.isEnabled(lock);
        if (enabled && !Boolean.TRUE.equals(GregTechAbi.call(access.supports, meta))) throw gap("现场控制器没有配方锁能力");
        boolean currentEnabled = (Boolean) GregTechAbi.call(access.getEnabled, meta);
        Object currentCheck = GregTechAbi.call(access.getCheck, meta);
        if (currentEnabled == enabled && (GregTechRecipeLockProfile.isExact(lock)
            ? currentCheck != null && lock.equals(observe(meta)) : currentCheck == null)) return;
        SingleRecipeCheck rebuilt = prepare(GregTechRecipeLockProfile.isExact(lock) ? GregTechAbi.call(access.recipeMap, meta) : null, lock);
        GregTechAbi.call(access.setEnabled, meta, enabled);
        GregTechAbi.call(access.setCheck, meta, rebuilt);
        if (!Boolean.valueOf(enabled).equals(GregTechAbi.call(access.getEnabled, meta)) || GregTechAbi.call(access.getCheck, meta) != rebuilt)
            throw gap("现场锁开关或新建配方检查器读回不符");
    }

    private interface Matcher { boolean matches(GTRecipe recipe) throws IOException; }

    private static GTRecipe unique(RecipeMap<?> map, int eut, int duration, int special, Matcher matcher) throws IOException {
        Collection<GTRecipe> recipes = map.getAllRecipes();
        if (recipes.size() > MAX_RECIPES) throw gap("当前配方表超过专项检索上限");
        GTRecipe found = null;
        int candidates = 0;
        for (GTRecipe recipe : recipes) {
            if (recipe.mEUt != eut || recipe.mDuration != duration || recipe.mSpecialValue != special || !recipe.mEnabled || recipe.mFakeRecipe) continue;
            if (++candidates > MAX_CANDIDATES) throw gap("当前配方签名的候选数超过专项上限");
            if (!bounded(recipe) || !matcher.matches(recipe)) continue;
            if (found != null) throw gap("当前配方签名匹配多个已注册配方");
            found = recipe;
        }
        if (found == null) throw gap("当前配方表找不到可验证的配方签名");
        return found;
    }

    private static boolean bounded(GTRecipe recipe) {
        return recipe.mInputs != null && recipe.mInputs.length <= MAX_STACKS && recipe.mOutputs != null && recipe.mOutputs.length <= MAX_STACKS
            && recipe.mFluidInputs != null && recipe.mFluidInputs.length <= MAX_STACKS && recipe.mFluidOutputs != null && recipe.mFluidOutputs.length <= MAX_STACKS
            && bounded(recipe.mInputChances) && bounded(recipe.mOutputChances) && bounded(recipe.mFluidInputChances) && bounded(recipe.mFluidOutputChances);
    }

    private static boolean bounded(int[] chances) { return chances == null || chances.length <= MAX_STACKS; }

    private static SingleRecipeCheck emptyCheck(RecipeMap<?> map, GTRecipe recipe) {
        return SingleRecipeCheck.builder(map).setBefore(NO_ITEMS, NO_FLUIDS).setAfter(NO_ITEMS, NO_FLUIDS).setRecipe(recipe).build();
    }

    private static SingleRecipeCheck rebuild(RecipeMap<?> map, GTRecipe recipe) throws IOException {
        if (recipe.getClass() != GTRecipe.class || recipe.mSpecialItems != null || recipe.mAltFluidInputs != null
            || !deterministic(recipe.mInputChances) || !deterministic(recipe.mFluidInputChances))
            throw gap("当前配方的输入消耗不能由专项重建");
        ItemStack[] items = new ItemStack[recipe.mInputs.length];
        FluidStack[] fluids = new FluidStack[recipe.mFluidInputs.length];
        long itemTotal = 0, fluidTotal = 0;
        Map<Object, Integer> expectedItems = new HashMap<>(), expectedFluids = new HashMap<>();
        for (int i = 0; i < items.length; i++) {
            ItemStack stack = recipe.mInputs[i];
            if (stack == null) continue;
            if (stack.stackSize < 0 || stack.getItemDamage() == OreDictionary.WILDCARD_VALUE) throw gap("物品输入数量或子类型不确定");
            items[i] = stack.copy();
            items[i].stackSize = Math.max(1, stack.stackSize);
            itemTotal += items[i].stackSize;
        }
        for (int i = 0; i < fluids.length; i++) {
            FluidStack stack = recipe.mFluidInputs[i];
            if (stack == null) continue;
            if (stack.amount <= 0 || stack.tag != null) throw gap("流体输入数量或标签不能用原生配方检查器表示");
            fluids[i] = stack.copy();
            fluidTotal += stack.amount;
        }
        if (itemTotal > Integer.MAX_VALUE || fluidTotal > Integer.MAX_VALUE || itemTotal + fluidTotal == 0)
            throw gap("配方输入总量超出可验证域");
        for (ItemStack stack : recipe.mInputs) if (stack != null)
            expectedItems.merge(ItemId.create(stack).writeToNBT(), stack.stackSize, Integer::sum);
        for (FluidStack stack : recipe.mFluidInputs) if (stack != null)
            expectedFluids.merge(stack.getFluid().getName(), stack.amount, Integer::sum);
        if (!recipe.isRecipeInputEqual(false, fluids, items)) throw gap("配方原型输入不能通过原生匹配");
        SingleRecipeCheck.Builder builder = SingleRecipeCheck.builder(map).setRecipe(recipe).setBefore(items, fluids);
        // 只消费配方原型的副本，逐项证明原生单轮消耗，保留零消耗催化物。
        recipe.consumeInput(1, fluids, items);
        for (int i = 0; i < items.length; i++) if (items[i] != null && items[i].stackSize != (recipe.mInputs[i].stackSize == 0 ? 1 : 0))
            throw gap("原生物品消耗与注册配方输入不符");
        for (FluidStack stack : fluids) if (stack != null && stack.amount != 0) throw gap("原生流体消耗与注册配方输入不符");
        SingleRecipeCheck rebuilt = builder.setAfter(items, fluids).build();
        NBTTagCompound written = rebuilt.writeToNBT();
        if (!expectedItems.equals(costs(written, "itemCost", 10)) || !expectedFluids.equals(costs(written, "fluidCost", 8)))
            throw gap("原生 Builder 的成本或催化物与注册配方不符");
        // 只把刚生成的可信缓存交给原生加载器，确认重新进世界时仍选择同一配方。
        SingleRecipeCheck reloaded = SingleRecipeCheck.tryLoad(map, written);
        if (reloaded == null || reloaded.getRecipeMap() != map || reloaded.getRecipe() != recipe)
            throw gap("重建的配方锁不能由原生加载器查回同一配方");
        NBTTagCompound readBack = reloaded.writeToNBT();
        if (!sameCost(written, readBack, "itemCost", 10) || !sameCost(written, readBack, "fluidCost", 8))
            throw gap("重建的配方锁不能由原生加载器读回同一成本");
        return rebuilt;
    }

    private static boolean deterministic(int[] chances) {
        if (chances == null) return true;
        for (int chance : chances) if (chance != 10000) return false;
        return true;
    }

    private static SemanticValue identity(RecipeMap<?> map, GTRecipe recipe) throws IOException {
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException("JVM 缺少 SHA-256", unavailable); }
        try (DataOutputStream out = new DataOutputStream(new DigestOutputStream(HASH_SINK, digest))) {
            if (!writeItems(out, recipe.mInputs) || !writeItems(out, recipe.mOutputs)
                || !writeFluids(out, recipe.mFluidInputs) || !writeFluids(out, recipe.mFluidOutputs)) return null;
            writeChances(out, recipe.mInputChances);
            writeChances(out, recipe.mOutputChances);
            writeChances(out, recipe.mFluidInputChances);
            writeChances(out, recipe.mFluidOutputChances);
            out.writeBoolean(recipe.isNBTSensitive);
            out.writeBoolean(recipe.mNeedsEmptyOutput);
            out.writeBoolean(recipe.mCanBeBuffered);
        }
        return GregTechRecipeLockProfile.exact(map.unlocalizedName, recipe.mEUt, recipe.mDuration, recipe.mSpecialValue, digest.digest());
    }

    private static boolean writeItems(DataOutputStream out, ItemStack[] stacks) throws IOException {
        out.writeInt(stacks.length);
        for (ItemStack stack : stacks) {
            out.writeBoolean(stack != null);
            if (stack == null) continue;
            if (stack.hasTagCompound() || stack.getItem() == null) return false;
            GameRegistry.UniqueIdentifier id = GameRegistry.findUniqueIdentifierFor(stack.getItem());
            if (id == null || !writeName(out, id.toString())) return false;
            out.writeInt(stack.getItemDamage());
            out.writeInt(stack.stackSize);
        }
        return true;
    }

    private static boolean writeFluids(DataOutputStream out, FluidStack[] stacks) throws IOException {
        out.writeInt(stacks.length);
        for (FluidStack stack : stacks) {
            out.writeBoolean(stack != null);
            if (stack == null) continue;
            if (stack.tag != null || stack.getFluid() == null) return false;
            String name = stack.getFluid().getName();
            if (FluidRegistry.getFluid(name) != stack.getFluid() || !writeName(out, name)) return false;
            out.writeInt(stack.amount);
        }
        return true;
    }

    private static boolean writeName(DataOutputStream out, String text) throws IOException {
        if (text == null || text.isEmpty() || text.length() > 128) return false;
        out.writeUTF(text);
        return true;
    }

    private static void writeChances(DataOutputStream out, int[] chances) throws IOException {
        out.writeInt(chances == null ? -1 : chances.length);
        if (chances != null) for (int chance : chances) out.writeInt(chance);
    }

    private static NBTTagCompound signatureTag(NBTTagCompound tag) {
        NBTTagCompound signature = new NBTTagCompound();
        for (String key : SIGNATURE_FIELDS)
            if (tag.hasKey(key)) signature.setTag(key, tag.getTag(key));
        return signature;
    }

    private static boolean sameCost(NBTTagCompound left, NBTTagCompound right, String key, int idType) {
        Map<Object, Integer> actual = costs(left, key, idType);
        return actual != null && actual.equals(costs(right, key, idType));
    }

    private static Map<Object, Integer> costs(NBTTagCompound tag, String key, int idType) {
        NBTTagList entries = compoundList(tag, key);
        if (entries == null) return null;
        Map<Object, Integer> result = new HashMap<>();
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            if (entry.func_150296_c().size() != 2 || !entry.hasKey("id", idType) || !entry.hasKey("count", 3)) return null;
            Object id;
            if (idType == 10) {
                NBTTagCompound item = entry.getCompoundTag("id");
                if (item.func_150296_c().size() != 2 || !item.hasKey("item", 2) || !item.hasKey("meta", 2)) return null;
                id = item;
            } else {
                String fluid = entry.getString("id");
                if (fluid.isEmpty() || fluid.length() > 128) return null;
                id = fluid;
            }
            int count = entry.getInteger("count");
            if (count < (idType == 10 ? 0 : 1) || result.put(id, count) != null) return null;
        }
        return result;
    }

    private static NBTTagList compoundList(NBTTagCompound tag, String field) {
        if (!tag.hasKey(field, 9)) return null;
        NBTTagList list = (NBTTagList) tag.getTag(field);
        if (list.tagCount() > MAX_STACKS || (list.tagCount() != 0 && list.func_150303_d() != 10)) return null;
        return list;
    }

    private static void checkSourceShape(NBTTagCompound tag) throws IOException {
        if (tag.func_150296_c().size() > SIGNATURE_FIELDS.size() + 2) throw gap("来源缓存字段超过固定格式");
        for (Object key : tag.func_150296_c())
            if (!SIGNATURE_FIELDS.contains(key) && !"itemCost".equals(key) && !"fluidCost".equals(key))
                throw gap("来源缓存含未知字段");
        for (String field : new String[] {"inputs", "outputs", "fInputs", "fOutputs"}) {
            NBTTagList list = compoundList(tag, field);
            if (list == null) throw gap("来源输入或输出列表超出可验证域");
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound entry = list.getCompoundTagAt(i);
                if (entry.hasNoTags()) continue;
                if (field.startsWith("f")) {
                    if (entry.func_150296_c().size() != 2 || !entry.hasKey("FluidName", 8)
                        || entry.getString("FluidName").length() > 128 || !entry.hasKey("Amount", 3))
                        throw gap("来源流体堆栈超出可验证域");
                } else if (entry.func_150296_c().size() != 3 || !entry.hasKey("id", 2) || !entry.hasKey("Damage", 2)
                    || (!entry.hasKey("Count", 1) && !entry.hasKey("Count", 3))) {
                    throw gap("来源物品堆栈超出可验证域");
                }
            }
        }
        for (String field : new String[] {"inputChances", "chances", "fluidInputChances", "fluidOutputChances"})
            if (tag.hasKey(field) && (!tag.hasKey(field, 11) || !bounded(tag.getIntArray(field))))
                throw gap("来源概率列表超出可验证域");
    }

    private static RecipeMap<?> map(Object value) throws IOException {
        if (!(value instanceof RecipeMap<?>)) throw gap("没有固定的原生配方表");
        RecipeMap<?> map = (RecipeMap<?>) value;
        if (RecipeMap.ALL_RECIPE_MAPS.get(map.unlocalizedName) != map) throw gap("原生配方表不再是已注册实例");
        return map;
    }

    private static MachineAccess access(Object meta) throws IOException {
        if (meta == null) throw gap("现场缺少标准多方块控制器");
        try { return new MachineAccess(meta.getClass()); }
        catch (ReflectiveOperationException | LinkageError unavailable) { throw GregTechAbi.expectedGap("GT正式配方锁公开ABI未准入", unavailable); }
        catch (IOException unavailable) { throw GregTechAbi.expectedGap("GT正式配方锁控制器方法声明未准入", unavailable); }
    }

    private static final class MachineAccess {
        final Method recipeMap, supports, getEnabled, setEnabled, getCheck, setCheck;
        MachineAccess(Class<?> type) throws ReflectiveOperationException, IOException {
            Class<?> base = GregTechAbi.nativeClass(MULTI, type.getClassLoader());
            if (!base.isAssignableFrom(type)) throw gap("现场不是标准多方块控制器");
            // 模式的当前表及锁能力允许由机器覆写，虚调用经过同一个原生签名。
            recipeMap = GregTechAbi.method(base, "getRecipeMap", MULTI, RecipeMap.class);
            supports = GregTechAbi.method(base, "supportsSingleRecipeLocking", MULTI, boolean.class);
            // 两代浮选的锁getter代表材料身份，最近声明在精确叶；setter与检查器仍归Multi。
            // 空材料/空检查器仍须走正式observe与读回，不能为安装成功跳过资格或返回伪造disabled。
            String enabledOwner = GregTechFlotationMaterialLockFacts.MODERN.equals(type.getName())
                || GregTechFlotationMaterialLockFacts.LEGACY.equals(type.getName()) ? type.getName() : MULTI;
            getEnabled = GregTechAbi.method(type, "isRecipeLockingEnabled", enabledOwner, boolean.class);
            setEnabled = GregTechAbi.method(type, "setRecipeLocking", MULTI, void.class, boolean.class);
            getCheck = GregTechAbi.method(type, "getSingleRecipeCheck", MULTI, SingleRecipeCheck.class);
            setCheck = GregTechAbi.method(type, "setSingleRecipeCheck", MULTI, void.class, SingleRecipeCheck.class);
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) {
        return new ForgeBlockContent.HostEncodingGap("GT正式配方锁：" + message);
    }
}
