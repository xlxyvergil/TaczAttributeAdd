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
import net.minecraftforge.fml.ModList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 弹匣容量计算工具类。
 * <p>
 * 新的唯一内部口径由 {@link #applyNativeCapacity} 在 TaCZ 原生容量取值点应用 TAA 玩家属性：
 * {@code EXTERNAL(TAA(native))}。GunsmithLib、KuvaLich 等外部附属仍由它们自己对
 * {@code getAmmoCountWithAttachment} 返回值的修饰生效，顺序由调用结构固定，不依赖 Mixin priority。
 * <p>
 * {@link #getEffectiveCapacity} 是服务端装填、HUD、tooltip、动画、Z 面板与 GunsmithLib 补弹共用的
 * 显式 shooter + gunStack 入口；不再手动重算 GunsmithLib/KuvaLich，不触发仅客户端的 KubeJS。
 * 已发布的旧 {@link #applyCapacity}/{@link #computeFinalAmmoCapacity} 保留给外部附属编译兼容，
 * 内部新链路不调用它们。
 */
public class AmmoCapacityHelper {

    /** 正在读取 GunData 原生值（用于容量公式）时置位，阻止面板展示值混入原生公式。 */
    private static final ThreadLocal<int[]> RAW_BASE_READ_DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    /** TAA 玩家属性应用期间置位，防止动态属性求值回调容量 getter 时再次叠乘。 */
    private static final ThreadLocal<int[]> NATIVE_APPLY_DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    private static final AtomicBoolean FALLBACK_LOGGED = new AtomicBoolean();
    private static final Logger LOGGER = LogManager.getLogger("taa-capacity");

    public static void beginRawBaseRead() {
        RAW_BASE_READ_DEPTH.get()[0]++;
    }

    public static void endRawBaseRead() {
        int[] depth = RAW_BASE_READ_DEPTH.get();
        if (depth[0] > 0) {
            depth[0]--;
        }
        if (depth[0] == 0) {
            RAW_BASE_READ_DEPTH.remove();
        }
    }

    /** 当前线程是否正在读取 GunData 原生弹匣值。 */
    public static boolean isReadingRawBaseCapacity() {
        return RAW_BASE_READ_DEPTH.get()[0] > 0;
    }

    /**
     * 判断该枪是否应跳过容量修改。背包直读型（INVENTORY）容量没有意义，保持原值。
     */
    public static boolean shouldSkipCapacityModifier(ItemStack gunItem) {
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
        return reloadData != null && reloadData.getType() == FeedType.INVENTORY;
    }

    /**
     * TaCZ 枪包原生容量（含扩容弹匣），不含玩家属性、外部兼容链或脚本。保留旧公开 API。
     */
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

    /** 基础容量 × 玩家弹匣容量属性（默认 1.0），四舍五入且不小于 1。 */
    public static int applyMagazineAttribute(int base, @Nullable LivingEntity shooter) {
        double factor = EntityAttributeHelper.getAttributeValue(
                shooter, EntityAttributeRegistry.MAGAZINE_CAPACITY.get(), 1.0D);
        int result = (int) Math.round(base * factor);
        return Math.max(result, 1);
    }

    /**
     * 在 TaCZ 原生容量取值点应用一次 TAA 玩家属性。无射击者、背包直读、旧兼容链正在计算或
     * 属性求值递归时原样返回。此处只读玩家属性，不调用外部 getter、不触发脚本。
     */
    private static int applyAttributeGuarded(int nativeCapacity, ItemStack gunItem, LivingEntity shooter) {
        NATIVE_APPLY_DEPTH.get()[0]++;
        try {
            return applyMagazineAttribute(nativeCapacity, shooter);
        } finally {
            int[] depth = NATIVE_APPLY_DEPTH.get();
            if (depth[0] > 0) {
                depth[0]--;
            }
            if (depth[0] == 0) {
                NATIVE_APPLY_DEPTH.remove();
            }
        }
    }

    public static int applyNativeCapacity(int nativeCapacity, ItemStack gunItem, @Nullable LivingEntity shooter) {
        if (shooter == null || PanelDrawScope.isComputing() || NATIVE_APPLY_DEPTH.get()[0] > 0) {
            return nativeCapacity;
        }
        if (shouldSkipCapacityModifier(gunItem)) {
            return nativeCapacity;
        }
        return applyAttributeGuarded(nativeCapacity, gunItem, shooter);
    }

    /**
     * 扩容弹匣容量表逐项应用一次 TAA 属性；返回新数组，绝不修改 GunData 共享的原表。
     * null 表保持 null，让 TaCZ 的原生分支继续决定是否回退到基础容量。
     */
    public static int[] applyNativeCapacityTable(int[] nativeTable, ItemStack gunItem, @Nullable LivingEntity shooter) {
        if (nativeTable == null) {
            return null;
        }
        int[] scaled = new int[nativeTable.length];
        for (int i = 0; i < nativeTable.length; i++) {
            scaled[i] = applyNativeCapacity(nativeTable[i], gunItem, shooter);
        }
        return scaled;
    }

    /**
     * Arcana 与 WrapOperation 不兼容时由配置插件互斥启用的降级路径：原生取值点混入没有应用，
     * 只能在 getter 返回值外层应用一次 TAA 属性。这是尽力兼容，不保证与外部修饰的固定顺序，
     * 首次启用会输出告警诊断；与正常原生路径不会同时启用，因此不需要跨调用的应用标记。
     */
    public static int applyOuterFallbackCapacity(int original, ItemStack gunItem, @Nullable LivingEntity shooter) {
        if (shooter == null || PanelDrawScope.isComputing() || NATIVE_APPLY_DEPTH.get()[0] > 0) {
            return original;
        }
        if (shouldSkipCapacityModifier(gunItem)) {
            return original;
        }
        if (FALLBACK_LOGGED.compareAndSet(false, true)) {
            LOGGER.warn("[taa] TACZExpands/Arcana mode selected outer getter capacity modifier; "
                    + "TAA attribute is applied once, "
                    + "but external modifier order is not guaranteed.");
        }
        return applyAttributeGuarded(original, gunItem, shooter);
    }

    /**
     * 显式 shooter + gunStack 的有效容量：把射击者放进受控作用域，调用一次真实 TaCZ getter。
     * 原生取值点乘 TAA 属性，外部 getter 修饰再包在其外，因此结果恒为 EXTERNAL(TAA(native))；
     * HUD、Z 面板、tooltip、动画、Potion 补弹都从这里取同一个值。服务端不会触发 CLIENT 脚本。
     *
     * @return 有效弹匣容量（不含膛内那一发）；枪或数据无效时返回 0
     */
    public static int getEffectiveCapacity(ItemStack gunItem, GunData gunData, @Nullable LivingEntity shooter) {
        if (gunItem == null || gunItem.isEmpty() || gunData == null) {
            return 0;
        }
        try (ShooterContext.Scope ignored = ShooterContext.open(shooter)) {
            return AttachmentDataUtils.getAmmoCountWithAttachment(gunItem, gunData);
        }
    }

    /** 从枪械物品栈解析 GunData 后计算有效容量；无法解析时返回 0。 */
    public static int getEffectiveCapacity(@Nullable ItemStack gunItem, @Nullable LivingEntity shooter) {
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

    /**
     * 旧公开兼容入口：在给定基数上依次应用玩家属性、GunsmithLib、KuvaLich、KubeJS。
     * 行为保持不变，供已编译的外部附属使用；本模组内部新链路不调用。
     * 传入已经过外部 getter 修饰或 TAA 属性的值会重复计算，新代码请改用
     * {@link #getEffectiveCapacity(ItemStack, LivingEntity)}。
     */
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
     * 旧公开兼容入口：在调用方给定的基数上补算 GunsmithLib → KuvaLich → KubeJS。
     * 行为保持不变（现有 TaczCurios/TCCLib 等依赖此步骤），内部新链路不再调用，也不触发该事件。
     */
    public static int computeFinalAmmoCapacity(
            int baseValue,
            ItemStack gunItem,
            @Nullable LivingEntity shooter,
            int originalValue,
            int barrelBulletAmount
    ) {
        int result = baseValue + barrelBulletAmount;
        if (shouldSkipCapacityModifier(gunItem)) {
            return Math.max(result, 1);
        }
        result = GunsmithLibHelper.getAmmoCapacity(gunItem, result);
        float kuvaMagazineMod = KuvaLichIntegrationHelper.getMagazineSizeMod(gunItem);
        if (kuvaMagazineMod != 0) {
            result = (int) (result * (1 + kuvaMagazineMod));
        }
        if (shooter != null && ModList.get().isLoaded("kubejs")) {
            result = Math.max((int) KubeJSEventHelper.postAndGetDisplayValue(
                    shooter, gunItem, "AMMO_CAPACITY", result, Math.max(originalValue, 1)
            ), 0);
        }
        return Math.max(result, 1);
    }

    /**
     * Z 面板展示值：在面板绘制入口算一次有效容量，压入 {@link PanelDrawScope}。
     * 最大容量与 HUD/tooltip/服务端使用同一个显式入口；不再让仅客户端脚本改变上限。
     * TaCZ 面板只在最终值大于主数字时画绿色差值，容量减小时让主数字直接显示最终值。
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
        int rawBase = gunData.getAmmoAmount();
        return new PanelDrawScope.DisplayValues(gunData, Math.min(capacity, rawBase), capacity);
    }
}
