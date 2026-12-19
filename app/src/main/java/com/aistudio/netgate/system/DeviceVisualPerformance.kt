package com.aistudio.netgate.system

import android.content.Context
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.theme.assessDeviceVisualPerformancePriority as themeAssess
import com.aistudio.netgate.ui.theme.recommendedVisualPerformancePriority as themeRecommended
import com.aistudio.netgate.ui.theme.visualPerformanceRecommendationReason as themeReason

fun assessDeviceVisualPerformancePriority(context: Context): VisualPerformancePriority = themeAssess(context)
fun recommendVisualPerformancePriority(context: Context): VisualPerformancePriority = themeRecommended(context)
fun recommendedVisualPerformancePriority(context: Context): VisualPerformancePriority = themeRecommended(context)
fun recommendedPerformancePriority(context: Context): VisualPerformancePriority = themeRecommended(context)
fun deviceRecommendedVisualPerformancePriority(context: Context): VisualPerformancePriority = themeRecommended(context)
fun visualPerformanceRecommendationReason(context: Context): String = themeReason(context)
fun deviceVisualPerformanceRecommendationReason(context: Context): String = themeReason(context)
fun assessVisualPerformancePriority(context: Context): VisualPerformancePriority = themeAssess(context)
