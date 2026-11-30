package com.xlxyvergil.taa.context;

import com.tacz.guns.resource.pojo.data.gun.GunData;

import javax.annotation.Nullable;

/**
 * 属性面板绘制期的展示值缓存。
 * <p>
 * TACZ 的弹匣行主数字取的是 {@code GunData#getAmmoAmount()}（枪包基础弹匣），
 * 容量只以绿色差值呈现；容量低于基础弹匣时差值会被夹成 0，导致面板显示错误。
 * <p>
 * 展示值在面板绘制入口 {@code GunPropertyDiagrams#draw} 一次算好并压入本缓存：
 * 请求 GunsmithLib 属性值、触发 {@code ItemAttributeModifierEvent} 都只发生在这个入口，
 * 绘制期间两个数据 getter（{@code GunData#getAmmoAmount()}、
 * {@code AttachmentDataUtils#getAmmoCountWithAttachment}）只读缓存做纯值替换，
 * 不再从 getter 里请求 GunsmithLib / 触发属性事件，避免与神化的 BOLT_ACTION 分类互相递归。
 * <p>
 * 计数器式实现：面板绘制可能被其它读取嵌套，只有计数归零才算离开绘制期。
 */
public class PanelDrawScope {

    /** 一次面板绘制内算好的展示值；gunData 用身份比较，避免张冠李戴 */
    public record DisplayValues(GunData gunData, int ammoAmount, int maxAmmoAmount) {}

    private static final ThreadLocal<DisplayValues> DISPLAY = new ThreadLocal<>();
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    /** 容量计算期间置位，供 {@code applyCapacity} 防止第三方事件处理器再入 */
    private static final ThreadLocal<int[]> COMPUTE_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private PanelDrawScope() {}

    /**
     * 进入面板绘制期并压入本次算好的展示值；values 为 null 时清空缓存。
     * 每次 enter 都必须配一次 {@link #exit()}；面板绘制可能被其它读取嵌套，计数归零才算真正离开。
     */
    public static void enter(@Nullable DisplayValues values) {
        if (values != null) {
            DISPLAY.set(values);
        } else {
            DISPLAY.remove();
        }
        DEPTH.get()[0]++;
    }

    /**
     * 离开面板绘制期：计数减一到 0 时清理 ThreadLocal，避免残留展示值引用
     * 计数已是 0 时不处理，防止多调一次就把状态减成负数。
     */
    public static void exit() {
        int[] depth = DEPTH.get();
        if (depth[0] > 0) {
            depth[0]--;
        }
        if (depth[0] == 0) {
            DISPLAY.remove();
            DEPTH.remove();
        }
    }

    /**
     * 面板绘制期的主数字展示值；不在绘制期或 GunData 不匹配时返回 null
     * 由 {@code GunDataContextMixin} 在 {@code getAmmoAmount} 返回前读取。
     */
    @Nullable
    public static Integer getDisplayAmmo(GunData gunData) {
        DisplayValues values = DISPLAY.get();
        return values != null && values.gunData() == gunData ? values.ammoAmount() : null;
    }

    /**
     * 面板绘制期的容量展示值；不在绘制期或 GunData 不匹配时返回 null
     * 由 {@code AttachmentDataUtilsMixin} 在 {@code getAmmoCountWithAttachment} 返回前读取。
     */
    @Nullable
    public static Integer getDisplayMaxAmmo(GunData gunData) {
        DisplayValues values = DISPLAY.get();
        return values != null && values.gunData() == gunData ? values.maxAmmoAmount() : null;
    }

    /**
     * 当前是否处于面板绘制期（只看展示值是否已压入）
     */
    public static boolean isActive() {
        return DISPLAY.get() != null;
    }

    /**
     * 容量计算期间为 true，供 {@code applyCapacity} 判断本次求值是否由本模组自己的计算引起
     */
    public static boolean isComputing() {
        return COMPUTE_DEPTH.get()[0] > 0;
    }

    /**
     * 标记开始计算容量：计数器式，嵌套 begin/end 不会提前清掉外层标记
     */
    public static void beginCompute() {
        COMPUTE_DEPTH.get()[0]++;
    }

    /**
     * 结束容量计算：计数减到 0 时清理 ThreadLocal
     */
    public static void endCompute() {
        int[] depth = COMPUTE_DEPTH.get();
        if (depth[0] > 0) {
            depth[0]--;
        }
        if (depth[0] == 0) {
            COMPUTE_DEPTH.remove();
        }
    }
}
