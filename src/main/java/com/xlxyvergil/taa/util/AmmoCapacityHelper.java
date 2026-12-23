package com.xlxyvergil.taa.util;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.pojo.data.gun.FeedType;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.AttachmentDataUtils;
import com.xlxyvergil.taa.attribute.EntityAttributeRegistry;
import com.xlxyvergil.taa.compat.kubejs.KubeJSEventHelper;
import com.xlxyvergil.taa.context.PanelDrawScope;
import com.xlxyvergil.taa.context.ShooterContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;

/**
 * 弹匣容量计算工具类。
 * <p>
 * 新的统一口径由 {@link #getEffectiveCapacity(ItemStack, GunData, LivingEntity)} 提供：
 * TAA 在 TaCZ {@code getAmmoCountWithAttachment} 的原生取值点应用一次
 * {@code magazine_capacity}，随后 GunsmithLib 等外部模组通过
 * {@code @ModifyReturnValue} 对返回值做的修正自然包在 TAA 结果之外，
 * 即 {@code EXTERNAL(TAA(native))}，不依赖 Mixin 的优先级排序。
 * 新口径不会调用 CLIENT 的 KubeJS 显示事件。
 * <p>
 * 为了不破坏已有外部调用者（如旧 TCC/TCCLib），旧的
 * {@link #resolveBaseCapacity}/{@link #applyCapacity}/{@link #computeFinalAmmoCapacity}
 * 保留原有签名和旧兼容链语义，仅由外部遗留调用使用，TAA 自己的拦截与 UI 不再调用它们。
 */
public class AmmoCapacityHelper {

    /**
     * 正在穿透 TAA 的容量修正、读取“其他模组修正后的 TaCZ getter 值”期间置位。
     * 此时 TAA 的原生取值修正必须原样返回，避免重复应用或递归。
     */
    private static final ThreadLocal<int[]> EXTERNAL_READ_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    /**
     * 正在执行 TaCZ 容量 getter 内部的原生 {@code GunData.getAmmoAmount()} 读取期间置位。
     * 此时面板显示值不能替换原生基础容量，否则会把显示值当作原生值再次计算。
     */
    private static final ThreadLocal<int[]> RAW_BASE_READ_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    public static boolean shouldSkipCapacityModifier(ItemStack gunItem) {
        if (gunItem == null || gunItem.isEmpty()) {
            return false;
        }
        IGun iGun = IGun.getIGunOrNull(gunItem);
        if (iGun == null) {
            return false;
        }
        ResourceLocation gunId = iGun.getGunId(gunItem);
        if (gunId == null) {
            return false;
        }
        var optIndex = TimelessAPI.getCommonGunIndex(gunId);
        if (optIndex.isEmpty()) {
            return false;
        }
        var reloadData = optIndex.get().getGunData().getReloadData();
        // 背包直读型（INVENTORY）跳过
        return reloadData != null && reloadData.getType() == FeedType.INVENTORY;
    }

    // ==================== 新口径（TAA 自身唯一使用） ====================

    /** 当前线程是否正在穿透 TAA 修正、读取外部模组修正后的 TaCZ 容量 getter。 */
    public static boolean isReadingExternalCapacity() {
        return EXTERNAL_READ_DEPTH.get()[0] > 0;
    }

    private static void beginExternalRead() {
        EXTERNAL_READ_DEPTH.get()[0]++;
    }

    private static void endExternalRead() {
        int[] depth = EXTERNAL_READ_DEPTH.get();
        if (depth[0] > 0) {
            depth[0]--;
        }
        if (depth[0] == 0) {
            EXTERNAL_READ_DEPTH.remove();
        }
    }

    /** 当前线程是否正在读取容量 getter 内部的 GunData 原生基础值。 */
    public static boolean isReadingRawBaseCapacity() {
        return RAW_BASE_READ_DEPTH.get()[0] > 0;
    }

    /** 标记本次 GunData.getAmmoAmount() 调用必须返回枪包原生值，不替换成面板展示值。 */
    public static void beginRawBaseRead() {
        RAW_BASE_READ_DEPTH.get()[0]++;
    }

    /** 与 {@link #beginRawBaseRead()} 成对调用，异常时也必须在 finally 中释放。 */
    public static void endRawBaseRead() {
        int[] depth = RAW_BASE_READ_DEPTH.get();
        if (depth[0] > 0) {
            depth[0]--;
        }
        if (depth[0] == 0) {
            RAW_BASE_READ_DEPTH.remove();
        }
    }

    /**
     * 在 TaCZ {@code getAmmoCountWithAttachment} 的原生取值点应用一次 TAA 属性。
     * 只接受未经其他模组返回值修正的原生容量值；外部返回值修正由 TaCZ getter 的后续注入处理。
     * 无射击者、INVENTORY 直读型、重入或穿透读取时原样返回。
     */
    public static int applyNativeCapacity(int nativeCapacity, ItemStack gunItem, @Nullable LivingEntity shooter) {
        if (shooter == null || isReadingExternalCapacity() || PanelDrawScope.isComputing()
                || gunItem == null || gunItem.isEmpty() || shouldSkipCapacityModifier(gunItem)) {
            return nativeCapacity;
        }
        PanelDrawScope.beginCompute();
        try {
            return applyMagazineAttribute(nativeCapacity, shooter);
        } finally {
            PanelDrawScope.endCompute();
        }
    }

    /**
     * 对 TaCZ 原生扩容弹匣容量表逐项应用一次 TAA 属性（返回副本，不修改 GunData 内数组）。
     * 无射击者、穿透读取、重入或 INVENTORY 直读型时原样返回。
     */
    public static int[] applyNativeCapacityTable(int[] nativeCapacities, ItemStack gunItem,
                                                  @Nullable LivingEntity shooter) {
        if (nativeCapacities == null || shooter == null || isReadingExternalCapacity()
                || PanelDrawScope.isComputing() || gunItem == null || gunItem.isEmpty()
                || shouldSkipCapacityModifier(gunItem)) {
            return nativeCapacities;
        }
        int[] scaled = nativeCapacities.clone();
        PanelDrawScope.beginCompute();
        try {
            for (int i = 0; i < scaled.length; i++) {
                scaled[i] = applyMagazineAttribute(scaled[i], shooter);
            }
        } finally {
            PanelDrawScope.endCompute();
        }
        return scaled;
    }

    /**
     * 读取“原生容量 + 其他模组对 TaCZ getter 的返回值修正”，不应用 TAA 属性、不调用 KubeJS。
     * 穿透标记只关闭 TAA 自己的原生取值修正；GunsmithLib、附魔扩容等 @ModifyReturnValue 仍执行一次。
     */
    public static int resolveExternalCapacity(ItemStack gunItem, GunData gunData) {
        if (gunItem == null || gunItem.isEmpty() || gunData == null) {
            return 0;
        }
        beginExternalRead();
        try {
            return AttachmentDataUtils.getAmmoCountWithAttachment(gunItem, gunData);
        } finally {
            endExternalRead();
        }
    }

    /**
     * 显式 shooter + gunStack 的统一有效容量：服务端装填、HUD、Z 面板共用。
     * <p>
     * 通过压入显式射击者并调用一次 TaCZ getter，得到
     * {@code EXTERNAL(TAA(native))}：外部容量修正相对 TAA 的顺序由 TAA 在原生取值点修正、
     * 外部在返回值处修正决定，不依赖 Mixin 优先级。无射击者或正在重入时返回
     * {@link #resolveExternalCapacity}（只含外部修正）；不调用 CLIENT 的 KubeJS 显示事件。
     *
     * @return 有效弹匣容量（不含枪膛内那一发）；枪或数据无效时返回 0
     */
    public static int getEffectiveCapacity(ItemStack gunItem, GunData gunData, @Nullable LivingEntity shooter) {
        if (gunItem == null || gunItem.isEmpty() || gunData == null) {
            return 0;
        }
        if (PanelDrawScope.isComputing()) {
            return resolveExternalCapacity(gunItem, gunData);
        }
        ShooterContext.pushShooter(shooter);
        try {
            return AttachmentDataUtils.getAmmoCountWithAttachment(gunItem, gunData);
        } finally {
            ShooterContext.popShooter();
        }
    }

    /** 从枪械物品解析当前 GunData 后计算有效容量；无法解析时返回 0。 */
    public static int getEffectiveCapacity(ItemStack gunItem, @Nullable LivingEntity shooter) {
        if (gunItem == null || gunItem.isEmpty()) {
            return 0;
        }
        IGun iGun = IGun.getIGunOrNull(gunItem);
        if (iGun == null) {
            return 0;
        }
        ResourceLocation gunId = iGun.getGunId(gunItem);
        if (gunId == null) {
            return 0;
        }
        GunData gunData = TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> index.getGunData())
                .orElse(null);
        return getEffectiveCapacity(gunItem, gunData, shooter);
    }

    // ==================== 旧公共 API（保留给外部遗留调用） ====================

    /**
     * 旧的 TaCZ 原生基础容量公式（含扩容弹匣）。保留给外部遗留调用者；
     * TAA 新口径不再使用此手算路径，以避免绕过其他模组对 TaCZ getter 的修正。
     *
     * @deprecated 新代码请使用 {@link #getEffectiveCapacity(ItemStack, GunData, LivingEntity)}
     *             或仅需外部 getter 修正时使用 {@link #resolveExternalCapacity(ItemStack, GunData)}。
     */
    @Deprecated
    public static int resolveBaseCapacity(ItemStack gunItem, GunData gunData) {
        int[] extendedMagAmmoAmount = gunData.getExtendedMagAmmoAmount();
        if (extendedMagAmmoAmount == null) {
            return gunData.getAmmoAmount();
        }
        int level = AttachmentDataUtils.getMagExtendLevel(gunItem, gunData);
        if (level <= 0 || level > extendedMagAmmoAmount.length) {
            return gunData.getAmmoAmount();
        }
        return extendedMagAmmoAmount[level - 1];
    }

    /** 基础容量 × 玩家弹匣容量属性（默认 1.0，无加成），结果不小于 1。 */
    public static int applyMagazineAttribute(int base, @Nullable LivingEntity shooter) {
        double factor = EntityAttributeHelper.getAttributeValue(
                shooter, EntityAttributeRegistry.MAGAZINE_CAPACITY.get(), 1.0D);
        int result = (int) Math.round(base * factor);
        return Math.max(result, 1);
    }

    /**
     * 旧公共兼容入口：以传入的 original 为原生基数，套用玩家属性及 GunsmithLib / KubeJS 兼容链。
     * 保留旧行为供外部 TCC/TCCLib 等遗留调用；TAA 自身的服务端、HUD、面板已不再调用。
     *
     * @deprecated 新代码请使用显式 shooter + gunStack 的
     *             {@link #getEffectiveCapacity(ItemStack, GunData, LivingEntity)}。
     */
    @Deprecated
    public static int applyCapacity(int original, ItemStack gunItem, @Nullable LivingEntity shooter) {
        if (shooter == null || shouldSkipCapacityModifier(gunItem) || PanelDrawScope.isComputing()) {
            return original;
        }
        PanelDrawScope.beginCompute();
        try {
            int base = applyMagazineAttribute(original, shooter);
            return computeFinalAmmoCapacity(base, gunItem, shooter, original, 0);
        } finally {
            PanelDrawScope.endCompute();
        }
    }

    /**
     * 旧公共兼容入口：在给定基数上依次应用 GunsmithLib 与 KubeJS 兼容链。
     * 保留旧行为供外部遗留调用者；TAA 新口径通过 TaCZ getter 消费外部修正，不调用本方法。
     *
     * @deprecated 新代码请使用 {@link #getEffectiveCapacity(ItemStack, GunData, LivingEntity)}。
     */
    @Deprecated
    public static int computeFinalAmmoCapacity(
            int baseValue,
            ItemStack gunItem,
            @Nullable LivingEntity shooter,
            int originalValue,
            int barrelBulletAmount
    ) {
        int result = baseValue + barrelBulletAmount;

        // 背包直读型跳过所有容量修改
        if (shouldSkipCapacityModifier(gunItem)) {
            return Math.max(result, 1);
        }

        // 1. GunsmithLib 兼容（旧 API 语义）
        result = GunsmithLibHelper.getAmmoCapacity(gunItem, result);

        // 2. KubeJS 兼容（仅在 KubeJS 加载且有射击者时触发；helper 内部只在逻辑客户端投递）
        if (shooter != null && ModList.get().isLoaded("kubejs")) {
            result = Math.max((int) KubeJSEventHelper.postAndGetDisplayValue(
                    shooter, gunItem, "AMMO_CAPACITY", result, Math.max(originalValue, 1)
            ), 0);
        }

        return Math.max(result, 1);
    }

    /**
     * 属性面板弹匣行专用：与 HUD、服务端装填共用新的统一有效容量求值入口。
     * <p>
     * 主数字 = min(有效容量, 枪包基础弹匣)，容量小于基础弹匣时直接显示有效容量；
     * maxAmmoAmount 仅作展示缓存字段，不再参与容量 getter 的替换。
     *
     * @return 本次面板绘制用的展示值；玩家空手或枪械数据未加载时返回 null
     */
    @Nullable
    public static PanelDrawScope.DisplayValues computePanelDisplay(@Nullable LivingEntity viewer) {
        if (viewer == null) {
            return null;
        }
        ItemStack gunItem = viewer.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(gunItem);
        if (iGun == null) {
            return null;
        }
        ResourceLocation gunId = iGun.getGunId(gunItem);
        if (gunId == null) {
            return null;
        }
        var optIndex = TimelessAPI.getCommonGunIndex(gunId);
        if (optIndex.isEmpty()) {
            return null;
        }
        GunData gunData = optIndex.get().getGunData();
        int capacity = getEffectiveCapacity(gunItem, gunData, viewer);
        if (capacity <= 0) {
            return null;
        }
        return new PanelDrawScope.DisplayValues(gunData, Math.min(capacity, gunData.getAmmoAmount()), capacity);
    }
}
