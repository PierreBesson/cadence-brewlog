package com.brewledger.app.data

import com.brewledger.app.ui.i18n.AppLanguage
import kotlinx.serialization.Serializable
import java.util.Locale

enum class SensoryDimension {
    SWEETNESS, CLARITY, ACIDITY, BODY
}

enum class TasteDiagnosis(val key: String, val mappedExtraction: ExtractionLevel) {
    BALANCED("balanced", ExtractionLevel.BALANCED),
    SOUR_FAST("sour_fast", ExtractionLevel.UNDER),
    BITTER_SLOW("bitter_slow", ExtractionLevel.OVER),
    SOUR_BITTER("sour_bitter", ExtractionLevel.SLIGHTLY_UNDER),
    HOLLOW_MUTE("hollow_mute", ExtractionLevel.SLIGHTLY_OVER);

    companion object {
        fun fromKey(key: String?): TasteDiagnosis =
            entries.firstOrNull { it.key == key } ?: BALANCED

        fun fromExtraction(level: ExtractionLevel): TasteDiagnosis = when (level) {
            ExtractionLevel.BALANCED -> BALANCED
            ExtractionLevel.UNDER -> SOUR_FAST
            ExtractionLevel.OVER -> BITTER_SLOW
            ExtractionLevel.SLIGHTLY_UNDER -> SOUR_BITTER
            ExtractionLevel.SLIGHTLY_OVER -> HOLLOW_MUTE
        }
    }
}

@Serializable
data class NextDialInTip(
    val beanId: Long,
    val brewMode: String,
    val diagnosisKey: String,
    val summaryText: String,
    val suggestedGrind: String? = null,
    val suggestedTempC: Double? = null,
    val suggestedBloomSec: Double? = null,
    val suggestedYieldGrams: Double? = null
)

data class DiagnosisPrescription(
    val diagnosis: TasteDiagnosis,
    val title: String,
    val shortLabel: String,
    val symptom: String,
    val steps: List<String>
)

/**
 * Single source of truth for the 1–5 Sensory Rubric and Substance Café Taste Diagnosis
 * rules used by both the Guide tab and the Post-Brew Evaluation workflow.
 */
object DialInGuideData {

    fun sensoryDimensionName(dim: SensoryDimension, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (dim) {
            SensoryDimension.SWEETNESS -> "Sweetness"
            SensoryDimension.CLARITY -> "Clarity"
            SensoryDimension.ACIDITY -> "Acidity"
            SensoryDimension.BODY -> "Body"
        }
        AppLanguage.FRENCH -> when (dim) {
            SensoryDimension.SWEETNESS -> "Douceur"
            SensoryDimension.CLARITY -> "Clarté"
            SensoryDimension.ACIDITY -> "Acidité"
            SensoryDimension.BODY -> "Corps"
        }
        AppLanguage.CHINESE -> when (dim) {
            SensoryDimension.SWEETNESS -> "甜度"
            SensoryDimension.CLARITY -> "干净度"
            SensoryDimension.ACIDITY -> "酸质"
            SensoryDimension.BODY -> "醇厚度"
        }
    }

    /** Full rubric line for the Guide reference card. */
    fun sensoryFullRubric(dim: SensoryDimension, lang: AppLanguage): String =
        listOf(1, 3, 5).joinToString(" • ") { sensoryScoreHint(dim, it, lang) }

    /** Live inline hint shown directly below a sensory rating row when the user taps 1–5. */
    fun sensoryScoreHint(dim: SensoryDimension, score: Int, lang: AppLanguage): String {
        val band = when {
            score <= 2 -> 0
            score == 3 -> 1
            else -> 2
        }
        return when (lang) {
            AppLanguage.ENGLISH -> when (dim) {
                SensoryDimension.SWEETNESS -> when (band) {
                    0 -> "1–2: Chalky, hollow, or harsh"
                    1 -> "3: Balanced caramel / cane sweetness"
                    else -> "4–5: Syrupy, ripe fruit, honey, lingering sweet finish"
                }
                SensoryDimension.CLARITY -> when (band) {
                    0 -> "1–2: Muddy, blended together"
                    1 -> "3: 1–2 distinct notes"
                    else -> "4–5: Transparent & layered — clear florals, fruit & finish"
                }
                SensoryDimension.ACIDITY -> when (band) {
                    0 -> "1–2: Flat or muted"
                    1 -> "3: Soft, rounded"
                    else -> "4–5: Vivid, juicy, sparkling (mouth-watering, not sour)"
                }
                SensoryDimension.BODY -> when (band) {
                    0 -> "1–2: Tea-like, crisp, light"
                    1 -> "3: Silky, juicy medium"
                    else -> "4–5: Creamy, syrupy, velvety heavy weight"
                }
            }
            AppLanguage.FRENCH -> when (dim) {
                SensoryDimension.SWEETNESS -> when (band) {
                    0 -> "1–2 : Crayeux, creux ou sec"
                    1 -> "3 : Caramel / sucre de canne équilibré"
                    else -> "4–5 : Sirupeux, fruit mûr, miel, finale douce persistante"
                }
                SensoryDimension.CLARITY -> when (band) {
                    0 -> "1–2 : Brouillon, confus"
                    1 -> "3 : 1–2 notes distinctes"
                    else -> "4–5 : Transparent et précis — fleurs, fruits et finale nets"
                }
                SensoryDimension.ACIDITY -> when (band) {
                    0 -> "1–2 : Plate ou terne"
                    1 -> "3 : Douce, arrondie"
                    else -> "4–5 : Vive, juteuse, pétillante (fait saliver)"
                }
                SensoryDimension.BODY -> when (band) {
                    0 -> "1–2 : Léger, type thé"
                    1 -> "3 : Soyeux, moyen"
                    else -> "4–5 : Crémeux, sirupeux, velouté"
                }
            }
            AppLanguage.CHINESE -> when (dim) {
                SensoryDimension.SWEETNESS -> when (band) {
                    0 -> "1–2分：粉感、空洞或尖锐"
                    1 -> "3分：平衡的焦糖 / 蔗糖甜"
                    else -> "4–5分：糖浆感、熟果、蜂蜜、余韵持久回甘"
                }
                SensoryDimension.CLARITY -> when (band) {
                    0 -> "1–2分：浑浊、风味混杂"
                    1 -> "3分：可辨识 1–2 种风味"
                    else -> "4–5分：通透有层次 —— 花香、果香与尾韵清晰分明"
                }
                SensoryDimension.ACIDITY -> when (band) {
                    0 -> "1–2分：平淡沉闷"
                    1 -> "3分：柔和圆润"
                    else -> "4–5分：明亮、多汁、生津（好酸质令人垂涎，尖酸则发涩）"
                }
                SensoryDimension.BODY -> when (band) {
                    0 -> "1–2分：茶感、清爽轻盈"
                    1 -> "3分：丝滑、多汁中等"
                    else -> "4–5分：奶油般顺滑、糖浆厚重质感"
                }
            }
        }
    }

    fun averageSensoryScore(sweetness: Int, clarity: Int, acidity: Int, body: Int): Double? {
        val scores = listOf(sweetness, clarity, acidity, body).filter { it > 0 }
        return if (scores.isEmpty()) null else scores.average()
    }

    fun diagnosisTitle(diagnosis: TasteDiagnosis, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (diagnosis) {
            TasteDiagnosis.BALANCED -> "Balanced"
            TasteDiagnosis.SOUR_FAST -> "Sour / Fast"
            TasteDiagnosis.BITTER_SLOW -> "Bitter / Slow"
            TasteDiagnosis.SOUR_BITTER -> "Sour + Bitter"
            TasteDiagnosis.HOLLOW_MUTE -> "Hollow / Muted"
        }
        AppLanguage.FRENCH -> when (diagnosis) {
            TasteDiagnosis.BALANCED -> "Équilibré"
            TasteDiagnosis.SOUR_FAST -> "Acide / Rapide"
            TasteDiagnosis.BITTER_SLOW -> "Amer / Lent"
            TasteDiagnosis.SOUR_BITTER -> "Acide + Amer"
            TasteDiagnosis.HOLLOW_MUTE -> "Terne / Plat"
        }
        AppLanguage.CHINESE -> when (diagnosis) {
            TasteDiagnosis.BALANCED -> "平衡满意"
            TasteDiagnosis.SOUR_FAST -> "偏酸 / 流速过快"
            TasteDiagnosis.BITTER_SLOW -> "偏苦 / 流速过慢"
            TasteDiagnosis.SOUR_BITTER -> "又酸又苦"
            TasteDiagnosis.HOLLOW_MUTE -> "平淡 / 发闷"
        }
    }

    fun diagnosisShortLabel(diagnosis: TasteDiagnosis, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (diagnosis) {
            TasteDiagnosis.BALANCED -> "Balanced"
            TasteDiagnosis.SOUR_FAST -> "Sour / Fast"
            TasteDiagnosis.BITTER_SLOW -> "Bitter / Slow"
            TasteDiagnosis.SOUR_BITTER -> "Sour+Bitter"
            TasteDiagnosis.HOLLOW_MUTE -> "Muted"
        }
        AppLanguage.FRENCH -> when (diagnosis) {
            TasteDiagnosis.BALANCED -> "Équilibré"
            TasteDiagnosis.SOUR_FAST -> "Acide / Rapide"
            TasteDiagnosis.BITTER_SLOW -> "Amer / Lent"
            TasteDiagnosis.SOUR_BITTER -> "Acide+Amer"
            TasteDiagnosis.HOLLOW_MUTE -> "Terne"
        }
        AppLanguage.CHINESE -> when (diagnosis) {
            TasteDiagnosis.BALANCED -> "平衡"
            TasteDiagnosis.SOUR_FAST -> "偏酸/过快"
            TasteDiagnosis.BITTER_SLOW -> "偏苦/过慢"
            TasteDiagnosis.SOUR_BITTER -> "又酸又苦"
            TasteDiagnosis.HOLLOW_MUTE -> "平淡发闷"
        }
    }

    /**
     * Returns mode-specific dial-in prescription. Pass [mode] = null for the Guide tab
     * (which shows both Espresso & Filter tips together).
     */
    fun prescription(
        diagnosis: TasteDiagnosis,
        mode: BrewMode?,
        lang: AppLanguage
    ): DiagnosisPrescription {
        val title = diagnosisTitle(diagnosis, lang)
        val shortLabel = diagnosisShortLabel(diagnosis, lang)
        val symptom = when (lang) {
            AppLanguage.ENGLISH -> when (diagnosis) {
                TasteDiagnosis.BALANCED -> "Sweet, transparent, and well-structured — right in the sweet spot!"
                TasteDiagnosis.SOUR_FAST -> "Sharp acidity, thin body, or under-developed sweetness."
                TasteDiagnosis.BITTER_SLOW -> "Harsh, dry, astringent finish, or stalled drawdown."
                TasteDiagnosis.SOUR_BITTER -> "Both sharp and astringent at once — uneven extraction / channeling."
                TasteDiagnosis.HOLLOW_MUTE -> "Balanced timing, yet lacking clarity, florals, or sparkle."
            }
            AppLanguage.FRENCH -> when (diagnosis) {
                TasteDiagnosis.BALANCED -> "Doux, transparent et bien structuré — en plein dans le mille !"
                TasteDiagnosis.SOUR_FAST -> "Acidité vive, corps fin ou douceur sous-développée."
                TasteDiagnosis.BITTER_SLOW -> "Finale sèche, astringente ou écoulement bloqué."
                TasteDiagnosis.SOUR_BITTER -> "À la fois vif et astringent — extraction inégale / channeling."
                TasteDiagnosis.HOLLOW_MUTE -> "Temps équilibré, mais manque de clarté, de floralité ou d'éclat."
            }
            AppLanguage.CHINESE -> when (diagnosis) {
                TasteDiagnosis.BALANCED -> "甜感饱满、通透且结构均衡 —— 已经落在甜蜜点！"
                TasteDiagnosis.SOUR_FAST -> "尖锐酸感、口感单薄或甜感发展不足。"
                TasteDiagnosis.BITTER_SLOW -> "尾韵干涩、焦苦或下水堵塞。"
                TasteDiagnosis.SOUR_BITTER -> "尖酸与干涩并存 —— 萃取不均或出现通道效应。"
                TasteDiagnosis.HOLLOW_MUTE -> "时间正常，但缺乏干净度、花香或明亮感。"
            }
        }

        val steps = when (diagnosis) {
            TasteDiagnosis.BALANCED -> when (lang) {
                AppLanguage.ENGLISH -> listOf("Mark Dialed In and taste hot → warm → cool to note how florals open up.")
                AppLanguage.FRENCH -> listOf("Marquez comme Réglé et goûtez chaud → tiède → froid.")
                AppLanguage.CHINESE -> listOf("可标记「已调好」，按热 → 温 → 凉品尝风味变化。")
            }
            TasteDiagnosis.SOUR_FAST -> when (mode) {
                BrewMode.FILTER -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Grind slightly finer (-0.5) to reach 3:00–3:15 drawdown.",
                        "2. Pour faster horizontal spirals reaching the bed edges.",
                        "3. Raise water temp +1°C if beans are ultra-dense."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Moulez un peu plus fin (-0.5) pour viser 3:00–3:15.",
                        "2. Versez en spirales horizontales rapides jusqu'aux bords.",
                        "3. Montez la température de +1°C pour les grains denses."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 稍微调细研磨 (-0.5)，使总下水时间达到 3:00–3:15。",
                        "2. 加快水平螺旋绕圈注水至粉床边缘以提升扰动。",
                        "3. 若豆子密度极高，可将水温提高 +1°C。"
                    )
                }
                BrewMode.ESPRESSO -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Extend pre-wetting bloom (+2s toward 18–20s) or push ratio toward 1:2.7–1:3.",
                        "2. Grind finer (-0.5) if flow ran too fast.",
                        "3. Raise water temp +1°C for ultra-light roasts."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Allongez la pré-infusion (+2s vers 18–20s) ou poussez le ratio vers 1:2.7–1:3.",
                        "2. Moulez plus fin (-0.5) si le débit était trop rapide.",
                        "3. Montez la température de +1°C pour les torréfactions très claires."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 延长预浸泡 (+2s 向 18–20s 靠拢) 或拉长粉液比至 1:2.7–1:3。",
                        "2. 若流速过快，将研磨调细 (-0.5)。",
                        "3. 极浅烘豆子可将水温提高 +1°C。"
                    )
                }
                null -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Espresso: Extend pre-wetting bloom (18–20s) or push ratio toward 1:2.7–1:3.",
                        "2. Filter: Grind slightly finer or increase spiral agitation to reach 3:00–3:15 drawdown.",
                        "3. Raise water temperature 1–2°C if beans are ultra-dense."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Espresso : Allongez le bloom (18–20s) ou poussez le ratio vers 1:2.7–1:3.",
                        "2. Filtre : Moulez un peu plus fin ou augmentez l'agitation en spirale pour viser 3:00–3:15.",
                        "3. Montez la température de 1–2°C pour les grains très denses."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 意式：延长预浸泡（18–20秒），或将粉液比拉长至 1:2.7–1:3。",
                        "2. 手冲：稍微调细研磨，或增加螺旋绕圈扰动，使总时间达到 3:00–3:15。",
                        "3. 面对极高密度豆子，可将水温提高 1–2°C。"
                    )
                }
            }
            TasteDiagnosis.BITTER_SLOW -> when (mode) {
                BrewMode.FILTER -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Grind coarser (+0.5) so drawdown opens up cleanly.",
                        "2. Use fast CAFEC Abaca papers and pour lower with less agitation.",
                        "3. Drop water temperature -1°C (e.g., 91°C → 90°C)."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Moulez plus gros (+0.5) pour libérer l'écoulement.",
                        "2. Utilisez des filtres rapides CAFEC Abaca et versez plus bas.",
                        "3. Baissez la température de -1°C (ex. 91°C → 90°C)."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 调粗研磨 (+0.5)，让水流顺畅释放。",
                        "2. 使用流速较快的 CAFEC 麻滤纸，降低注水高度减少细粉堵塞。",
                        "3. 降低水温 -1°C（如 91°C → 90°C）。"
                    )
                }
                BrewMode.ESPRESSO -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Grind coarser (+0.5) so flow opens up cleanly.",
                        "2. Drop water temp -1°C or shorten yield ratio slightly.",
                        "3. Trim bloom time if extraction stalled."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Moulez plus gros (+0.5) pour libérer le débit.",
                        "2. Baissez la température de -1°C ou réduisez légèrement le ratio.",
                        "3. Raccourcissez le bloom si l'extraction a stagné."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 调粗研磨 (+0.5)，让流速顺畅。",
                        "2. 降低水温 -1°C 或略微缩短粉液比。",
                        "3. 若前段堵粉，适当缩短预浸泡时间。"
                    )
                }
                null -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Grind coarser so flow opens up cleanly.",
                        "2. Filter: Use fast CAFEC Abaca papers and avoid pouring too high.",
                        "3. Drop water temperature 1–2°C (e.g., 91°C → 89°C) or shorten ratio."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Moulez plus gros pour libérer le débit.",
                        "2. Filtre : Utilisez des filtres rapides CAFEC Abaca et versez plus bas.",
                        "3. Baissez la température de 1–2°C (ex. 91°C → 89°C) ou réduisez le ratio."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 调粗研磨度，让水流顺畅释放。",
                        "2. 手冲：使用流速较快的 CAFEC 麻滤纸，降低注水高度。",
                        "3. 将水温降低 1–2°C（如 91°C → 89°C）或缩短粉液比。"
                    )
                }
            }
            TasteDiagnosis.SOUR_BITTER -> when (mode) {
                BrewMode.FILTER -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Pour big horizontal spirals all the way to the bed edges to prevent cratering.",
                        "2. Keep bloom slow and even so all grounds saturate uniformly.",
                        "3. Grind slightly coarser (+0.5) to reduce channeling."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Versez en grandes spirales horizontales jusqu'aux bords du lit.",
                        "2. Gardez un bloom lent et homogène pour saturer toute la mouture.",
                        "3. Moulez légèrement plus gros (+0.5) pour éviter le channeling."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 注水时大范围水平画圈至粉床边缘，避免中心冲坑。",
                        "2. 保持缓慢均匀的闷蒸，让水充分润湿所有咖啡粉。",
                        "3. 稍微调粗研磨 (+0.5) 以减少局部过萃与通道。"
                    )
                }
                BrewMode.ESPRESSO -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Use palm tap + Hog puck irrigator once before tamping level.",
                        "2. Ensure a slow, even pre-wetting bloom (+2s) so the puck saturates evenly.",
                        "3. Grind slightly coarser (+0.5) if puck fractured."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Tapotez à la paume + un passage d'irrigateur Hog avant de tasser droit.",
                        "2. Assurez un bloom lent et homogène (+2s) pour saturer la galette.",
                        "3. Moulez un peu plus gros (+0.5) si la galette se fissure."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 手掌轻拍布粉 + 使用 Hog 布粉针一次，再水平压粉。",
                        "2. 适当延长均匀预浸泡 (+2s)，确保粉饼充分浸润。",
                        "3. 若有明显通道喷溅，略微调粗研磨 (+0.5)。"
                    )
                }
                null -> when (lang) {
                    AppLanguage.ENGLISH -> listOf(
                        "1. Espresso: Use palm tap + Hog puck irrigator once before tamping level.",
                        "2. Filter: Pour big horizontal spirals all the way to the bed edges to prevent cratering.",
                        "3. Ensure a slow, even pre-wetting bloom so water saturates uniformly."
                    )
                    AppLanguage.FRENCH -> listOf(
                        "1. Espresso : Tapotez à la paume + un passage d'irrigateur Hog avant de tasser droit.",
                        "2. Filtre : Versez en grandes spirales horizontales jusqu'aux bords du lit.",
                        "3. Assurez un bloom lent et homogène pour saturer toute la mouture."
                    )
                    AppLanguage.CHINESE -> listOf(
                        "1. 意式：手掌轻拍布粉 + 使用 Hog 布粉针一次，再水平压粉。",
                        "2. 手冲：注水时大范围水平画圈至粉床边缘，避免中心冲坑。",
                        "3. 保持缓慢均匀的预浸/闷蒸，让水充分润湿粉层。"
                    )
                }
            }
            TasteDiagnosis.HOLLOW_MUTE -> when (lang) {
                AppLanguage.ENGLISH -> listOf(
                    "1. Check water chemistry — aim for soft water (2GH/1KH or 1GH/1KH).",
                    "2. Rest beans properly: 1 week for filter, 10+ days for espresso.",
                    "3. Try +1°C water temp, stir well, and taste as it cools to 50–60°C."
                )
                AppLanguage.FRENCH -> listOf(
                    "1. Vérifiez l'eau — visez une eau douce (2GH/1KH ou 1GH/1KH).",
                    "2. Laissez reposer : 1 semaine en filtre, 10+ jours en espresso.",
                    "3. Essayez +1°C, mélangez bien et goûtez en refroidissant vers 50–60°C."
                )
                AppLanguage.CHINESE -> listOf(
                    "1. 检查水质 —— 建议使用 2GH/1KH 或 1GH/1KH 的软水。",
                    "2. 充分养豆：手冲烘焙后 1 周，意式 10 天以上。",
                    "3. 尝试提高水温 +1°C，充分搅拌并在 50–60°C 温凉时品尝。"
                )
            }
        }

        return DiagnosisPrescription(
            diagnosis = diagnosis,
            title = title,
            shortLabel = shortLabel,
            symptom = symptom,
            steps = steps
        )
    }

    /**
     * Computes a concrete, actionable next-brew parameter adjustment for the selected bean + mode.
     * Returns null for [TasteDiagnosis.BALANCED].
     */
    fun computeNextDialInTip(
        beanId: Long,
        mode: BrewMode,
        diagnosis: TasteDiagnosis,
        grindSize: String,
        temperatureCelsius: Double,
        doseGrams: Double,
        yieldGrams: Double,
        preInfusionSeconds: Double,
        lang: AppLanguage
    ): NextDialInTip? {
        if (diagnosis == TasteDiagnosis.BALANCED) return null

        val numericGrind = grindSize.toDoubleOrNull()
        var suggestedGrind: String? = null
        var suggestedTemp: Double? = null
        var suggestedBloom: Double? = null
        var suggestedYield: Double? = null
        val parts = mutableListOf<String>()

        fun fmtGrind(v: Double): String =
            if (v % 1.0 == 0.0) String.format(Locale.US, "%.0f", v)
            else String.format(Locale.US, "%.1f", v)

        fun finerGrindText(grind: String): String = when (lang) {
            AppLanguage.CHINESE -> "调细研磨 $grind (-0.5)"
            AppLanguage.FRENCH -> "Plus fin · Mouture $grind (-0.5)"
            AppLanguage.ENGLISH -> "Grind finer · $grind (-0.5)"
        }

        fun coarserGrindText(grind: String): String = when (lang) {
            AppLanguage.CHINESE -> "调粗研磨 $grind (+0.5)"
            AppLanguage.FRENCH -> "Plus grossier · Mouture $grind (+0.5)"
            AppLanguage.ENGLISH -> "Grind coarser · $grind (+0.5)"
        }

        when (mode) {
            BrewMode.FILTER -> when (diagnosis) {
                TasteDiagnosis.SOUR_FAST -> {
                    if (numericGrind != null) {
                        val next = (numericGrind - 0.5).coerceAtLeast(0.5)
                        suggestedGrind = fmtGrind(next)
                        parts += finerGrindText(suggestedGrind)
                    }
                    if (temperatureCelsius < 94.0) {
                        suggestedTemp = (temperatureCelsius + 1.0).coerceAtMost(96.0)
                        parts += when (lang) {
                            AppLanguage.CHINESE -> "水温 ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                            AppLanguage.FRENCH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                            AppLanguage.ENGLISH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                        }
                    }
                }
                TasteDiagnosis.BITTER_SLOW -> {
                    if (numericGrind != null) {
                        val next = numericGrind + 0.5
                        suggestedGrind = fmtGrind(next)
                        parts += coarserGrindText(suggestedGrind)
                    }
                    if (temperatureCelsius > 88.0) {
                        suggestedTemp = (temperatureCelsius - 1.0).coerceAtLeast(85.0)
                        parts += when (lang) {
                            AppLanguage.CHINESE -> "水温 ${BrewMath.formatTemp(suggestedTemp)} (-1°C)"
                            AppLanguage.FRENCH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (-1°C)"
                            AppLanguage.ENGLISH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (-1°C)"
                        }
                    }
                }
                TasteDiagnosis.SOUR_BITTER -> {
                    if (numericGrind != null) {
                        val next = numericGrind + 0.5
                        suggestedGrind = fmtGrind(next)
                        parts += coarserGrindText(suggestedGrind)
                    }
                }
                TasteDiagnosis.HOLLOW_MUTE -> {
                    suggestedTemp = (temperatureCelsius + 1.0).coerceAtMost(96.0)
                    parts += when (lang) {
                        AppLanguage.CHINESE -> "水温 ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                        AppLanguage.FRENCH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                        AppLanguage.ENGLISH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                    }
                }
                TasteDiagnosis.BALANCED -> Unit
            }
            BrewMode.ESPRESSO -> when (diagnosis) {
                TasteDiagnosis.SOUR_FAST -> {
                    if (preInfusionSeconds < 20.0) {
                        suggestedBloom = (preInfusionSeconds + 2.0).coerceAtMost(25.0)
                        parts += when (lang) {
                            AppLanguage.CHINESE -> "预浸泡 ${BrewMath.formatSeconds(suggestedBloom)} (+2s)"
                            AppLanguage.FRENCH -> "Bloom ${BrewMath.formatSeconds(suggestedBloom)} (+2s)"
                            AppLanguage.ENGLISH -> "Bloom ${BrewMath.formatSeconds(suggestedBloom)} (+2s)"
                        }
                    } else if (numericGrind != null) {
                        val next = (numericGrind - 0.5).coerceAtLeast(0.5)
                        suggestedGrind = fmtGrind(next)
                        parts += finerGrindText(suggestedGrind)
                    }
                    val ratio = BrewMath.ratio(doseGrams, yieldGrams)
                    if (ratio < 2.8) {
                        suggestedYield = BrewMath.yieldForRatio(doseGrams, (ratio + 0.2).coerceAtMost(3.0))
                        parts += when (lang) {
                            AppLanguage.CHINESE -> "液重 ${BrewMath.formatGrams(suggestedYield)}"
                            AppLanguage.FRENCH -> "Rendement ${BrewMath.formatGrams(suggestedYield)}"
                            AppLanguage.ENGLISH -> "Yield ${BrewMath.formatGrams(suggestedYield)}"
                        }
                    }
                }
                TasteDiagnosis.BITTER_SLOW -> {
                    if (numericGrind != null) {
                        val next = numericGrind + 0.5
                        suggestedGrind = fmtGrind(next)
                        parts += coarserGrindText(suggestedGrind)
                    }
                    if (temperatureCelsius > 89.0) {
                        suggestedTemp = (temperatureCelsius - 1.0).coerceAtLeast(86.0)
                        parts += when (lang) {
                            AppLanguage.CHINESE -> "水温 ${BrewMath.formatTemp(suggestedTemp)} (-1°C)"
                            AppLanguage.FRENCH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (-1°C)"
                            AppLanguage.ENGLISH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (-1°C)"
                        }
                    }
                }
                TasteDiagnosis.SOUR_BITTER -> {
                    suggestedBloom = (preInfusionSeconds + 2.0).coerceAtMost(25.0)
                    parts += when (lang) {
                        AppLanguage.CHINESE -> "预浸泡 ${BrewMath.formatSeconds(suggestedBloom)} (+2s)"
                        AppLanguage.FRENCH -> "Bloom ${BrewMath.formatSeconds(suggestedBloom)} (+2s)"
                        AppLanguage.ENGLISH -> "Bloom ${BrewMath.formatSeconds(suggestedBloom)} (+2s)"
                    }
                    if (numericGrind != null) {
                        val next = numericGrind + 0.5
                        suggestedGrind = fmtGrind(next)
                        parts += coarserGrindText(suggestedGrind)
                    }
                }
                TasteDiagnosis.HOLLOW_MUTE -> {
                    suggestedTemp = (temperatureCelsius + 1.0).coerceAtMost(96.0)
                    parts += when (lang) {
                        AppLanguage.CHINESE -> "水温 ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                        AppLanguage.FRENCH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                        AppLanguage.ENGLISH -> "Temp ${BrewMath.formatTemp(suggestedTemp)} (+1°C)"
                    }
                }
                TasteDiagnosis.BALANCED -> Unit
            }
        }

        val summary = parts.joinToString(" · ")
        return NextDialInTip(
            beanId = beanId,
            brewMode = mode.name,
            diagnosisKey = diagnosis.key,
            summaryText = summary,
            suggestedGrind = suggestedGrind,
            suggestedTempC = suggestedTemp,
            suggestedBloomSec = suggestedBloom,
            suggestedYieldGrams = suggestedYield
        )
    }

    fun resolveTipDiagnosisTitle(diagnosisKey: String, lang: AppLanguage): String {
        if (diagnosisKey.startsWith("AI_")) {
            val verdictName = diagnosisKey.removePrefix("AI_")
            val verdict = com.brewledger.app.meticulous.GrindVerdict.entries.firstOrNull { it.name == verdictName }
            if (verdict != null) return verdict.localizedLabel(lang)
        }
        return diagnosisTitle(TasteDiagnosis.fromKey(diagnosisKey), lang)
    }
}
