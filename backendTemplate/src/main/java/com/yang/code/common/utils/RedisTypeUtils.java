package com.yang.code.common.utils;

import java.math.BigDecimal;

/**
 * Redis Hash 取值类型转换工具类
 * <p>
 * 背景：从 Redis Hash 中取出的字段，Jackson 反序列化时没有类型上下文，
 * 会按照"最小能装下"的原则处理数字，例如：
 *   - 存入 Long(1000)  → 取出可能是 Integer(1000)
 *   - 存入 Double(8.5) → 取出可能是 Double 或 String
 * 直接强转会导致 ClassCastException，统一通过 toString() 再 parse 最安全。
 * </p>
 *
 * @author yang
 */
public class RedisTypeUtils {

    private RedisTypeUtils() {}

    /**
     * 转 Long
     * @param val Redis Hash 取出的原始值
     * @return Long 数值，null 或空时返回 0L
     */
    public static Long toLong(Object val) {
        if (val == null) return 0L;
        try {
            return Long.parseLong(val.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /**
     * 转 Integer
     * @param val Redis Hash 取出的原始值
     * @return Integer 数值，null 或空时返回 0
     */
    public static Integer toInteger(Object val) {
        if (val == null) return 0;
        try {
            return Integer.parseInt(val.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 转 Double
     * 适用字段：score / rate 等浮点字段
     *
     * @param val Redis Hash 取出的原始值
     * @return Double 数值，null 或空时返回 0.0
     */
    public static Double toDouble(Object val) {
        if (val == null) return 0.0;
        try {
            return Double.parseDouble(val.toString());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * 转 BigDecimal
     * 适用字段：hot_score / price 等需要精度的字段
     *
     * @param val Redis Hash 取出的原始值
     * @return BigDecimal 数值，null 或空时返回 BigDecimal.ZERO
     */
    public static BigDecimal toBigDecimal(Object val) {
        if (val == null) return BigDecimal.ZERO;
        try {
            return new BigDecimal(val.toString());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /**
     * 转 String
     * @param val Redis Hash 取出的原始值
     * @return String，null 时返回空字符串
     */
    public static String toStr(Object val) {
        if (val == null) return "";
        return val.toString();
    }

    /**
     * 转 Boolean
     * 适用字段：is_deleted / is_active 等布尔字段
     * 支持 "true"/"false" 字符串，以及 1/0 数字
     *
     * @param val Redis Hash 取出的原始值
     * @return Boolean，null 时返回 false
     */
    public static Boolean toBoolean(Object val) {
        if (val == null) return false;
        String str = val.toString().toLowerCase().trim();
        return "true".equals(str) || "1".equals(str);
    }
}