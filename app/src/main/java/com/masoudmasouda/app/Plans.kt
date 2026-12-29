package com.masoudmasouda.app

import android.content.Context
import android.os.SystemClock

/**
 * الخطط والإحالة والأمان (ملف جيميني السابع، مجمع في المشروع):
 * مجانية وPro وUltra بلا تجربة عامة، تجربة كل ميزة مرة واحدة،
 * إحالة 35 نقطة بلا نسبة اشتراك، مهلة سماح 3 أيام بلا نت.
 * الإحالة والدفع يحتاجان خادماً وبوابة دفع قبل الإطلاق الحقيقي.
 */

enum class AppPlan { FREE, PRO, ULTRA }

class PlansManager(context: Context) {
    private val prefs = context.getSharedPreferences("masoud_billing", Context.MODE_PRIVATE)

    fun currentPlan(): AppPlan {
        val saved = runCatching {
            AppPlan.valueOf(prefs.getString("plan", AppPlan.FREE.name)!!)
        }.getOrDefault(AppPlan.FREE)
        if (saved == AppPlan.FREE) return AppPlan.FREE
        return if (isSubscriptionStillValid()) saved else AppPlan.FREE
    }

    fun activatePlan(plan: AppPlan, validUntilMillis: Long) {
        prefs.edit()
            .putString("plan", plan.name)
            .putLong("plan_valid_until", validUntilMillis)
            .putLong("trusted_now", trustedNowMillis())
            .putLong("elapsed_at_sync", SystemClock.elapsedRealtime())
            .apply()
    }

    fun syncTrustedTime(serverNowMillis: Long) {
        prefs.edit()
            .putLong("trusted_now", serverNowMillis)
            .putLong("elapsed_at_sync", SystemClock.elapsedRealtime())
            .apply()
    }

    private fun trustedNowMillis(): Long {
        val trusted = prefs.getLong("trusted_now", 0L)
        if (trusted <= 0L) return System.currentTimeMillis()
        val delta = (SystemClock.elapsedRealtime() -
            prefs.getLong("elapsed_at_sync", 0L)).coerceAtLeast(0L)
        return trusted + delta
    }

    fun isSubscriptionStillValid(): Boolean {
        val validUntil = prefs.getLong("plan_valid_until", 0L)
        if (validUntil <= 0L) return false
        val graceUntil = validUntil + GRACE_DAYS * 24L * 60L * 60L * 1000L
        return trustedNowMillis() <= graceUntil
    }

    fun hasTriedFeature(featureId: String): Boolean =
        prefs.getBoolean("tried_$featureId", false)

    fun tryFeatureOnce(featureId: String): Boolean {
        if (hasTriedFeature(featureId)) return false
        prefs.edit().putBoolean("tried_$featureId", true).apply()
        return true
    }

    fun referralPoints(): Int = prefs.getInt("referral_points", 0)

    fun myReferralCode(): String {
        var code = prefs.getString("referral_code", null)
        if (code.isNullOrBlank()) {
            code = "MASOUD-" + (100000..999999).random()
            prefs.edit().putString("referral_code", code).apply()
        }
        return code
    }

    fun redeemPointsForPlan(plan: AppPlan): Boolean {
        val cost = when (plan) {
            AppPlan.PRO -> PRO_POINTS_COST
            AppPlan.ULTRA -> ULTRA_POINTS_COST
            AppPlan.FREE -> return false
        }
        val points = referralPoints()
        if (points < cost) return false
        prefs.edit().putInt("referral_points", points - cost).apply()
        activatePlan(plan, trustedNowMillis() + 30L * 24L * 60L * 60L * 1000L)
        return true
    }

    fun securityChecklist(): List<String> = listOf(
        "HTTPS فقط ومنع النص الواضح.",
        "لا مفاتيح أو كلمات مرور داخل الكود أو التطبيق.",
        "تشفير الذاكرة بمفاتيح Keystore.",
        "أقل صلاحيات ممكنة وطلبها وقت الحاجة.",
        "المكونات غير مصدرة إلا الضروري.",
        "فحص حجم وبصمة كل حزمة قبل التفعيل.",
        "لا كاميرا أو ميكروفون خلفي بلا مؤشر وإيقاف فوري.",
        "تأكيد المستخدم قبل الأفعال الحساسة.",
        "التحقق من الدفع والنقاط على الخادم قبل الإطلاق."
    )

    companion object {
        const val REFERRAL_POINTS = 35
        const val PRO_POINTS_COST = 900
        const val ULTRA_POINTS_COST = 1500
        const val GRACE_DAYS = 3L
        const val PRO_PRICE_USD = 8.99
        const val ULTRA_PRICE_USD = 14.99
    }
}
