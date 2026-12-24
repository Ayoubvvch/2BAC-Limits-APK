package com.ayoub.baclimits.data

object CurriculumCatalog {
    val LIMITS_TECHNIQUES: List<String> = listOf(
        "poly_factor",
        "sqrt_conjugate",
        "trig",
        "nth_root",
        "ln_limits",
        "exp_limits",
        "add_sub_zero",
        "hybrid"
    )

    val SEQUENCES_TECHNIQUES: List<String> = listOf(
        "seq_limits",
        "seq_arith_geo",
        "seq_fixed_point",
        "seq_homographic"
    )

    val CORE_TECHNIQUES: List<String> = LIMITS_TECHNIQUES + SEQUENCES_TECHNIQUES

    private val CODE_TO_TECH: Map<String, String> = mapOf(
        "POLY" to "poly_factor",
        "SQRT" to "sqrt_conjugate",
        "TRIG" to "trig",
        "NTHR" to "nth_root",
        "NROT" to "nth_root",
        "LNLM" to "ln_limits",
        "EXPL" to "exp_limits",
        "ADD0" to "add_sub_zero",
        "HYBR" to "hybrid",
        "SQLM" to "seq_limits",
        "SQAG" to "seq_arith_geo",
        "SQFP" to "seq_fixed_point",
        "SQHM" to "seq_homographic"
    )

    fun chapterOfTechnique(technique: String): String {
        return if (technique in SEQUENCES_TECHNIQUES || technique.startsWith("seq_")) {
            "sequences"
        } else {
            "limits"
        }
    }

    fun techniquesForChapter(chapter: String): List<String> {
        return if (chapter == "sequences") SEQUENCES_TECHNIQUES else LIMITS_TECHNIQUES
    }

    fun inferTechniqueFromSeed(seed: String): String {
        val code = seed.uppercase().split("-").getOrNull(1).orEmpty()
        return CODE_TO_TECH[code] ?: "adaptive"
    }

    fun inferDifficultyFromSeed(seed: String): Int {
        val lvl = seed.uppercase().split("-").getOrNull(2).orEmpty()
        return lvl.removePrefix("L").toIntOrNull()?.coerceIn(1, 3) ?: 1
    }

    fun defaultToolCatalog(): Map<String, List<StrategyTool>> = mapOf(
        "limits" to listOf(
            StrategyTool("direct", "limits", "core", "تعويض مباشر / إشارة", "Calcul direct / Signe", "تعويض/إشارة", "Direct/Signe", "k/0± • f(x₀)", "ليس شكلاً غير محدد! تعويض مباشر أو دراسة إشارة k/0±.", "Pas de FI ! Substitution directe ou signe k/0±.", "#4ADE80"),
            StrategyTool("factor", "limits", "core", "تعميل واختزال", "Factorisation", "تعميل", "Factoriser", "(x−x₀) • متطابقة", "تعميل الحدودية بـ (x−x₀) أو تعميل مثلثي مثل tan u(1−cos u).", "Factoriser par (x−x₀) ou identité trigonométrique.", "#3B82F6"),
            StrategyTool("dominant", "limits", "core", "التعميل بأكبر حد", "Terme dominant", "أكبر حد", "Dominant", "xⁿ • |x| • eˣ", "تعميل بأكبر قوة لـ x أو eˣ أو خارج الحدين الأكبر درجة عند ±∞.", "Factoriser par xⁿ, |x|, eˣ en ±∞.", "#38BDF8"),
            StrategyTool("conj_2", "limits", "radical", "مرافق تربيعي", "Conjugué (ordre 2)", "مرافق²", "Conjugué²", "√u ± √v", "الضرب والقسمة على المرافق التربيعي لإزالة الجذر المربع.", "Multiplier et diviser par le conjugué quadratique.", "#2DD4BF"),
            StrategyTool("conj_n", "limits", "radical", "مرافق نوني (3، 4)", "Conjugué (ordre n)", "مرافقⁿ", "Conjuguéⁿ", "∛u − v • ∜u", "مرافق الجذر من الرتبة 3 أو 4 باستعمال المتطابقة uⁿ − vⁿ.", "Expression conjuguée d'ordre 3 ou 4.", "#A78BFA"),
            StrategyTool("common_denom", "limits", "radical", "توحيد المقام", "Même dénominateur", "توحيد المقام", "Dén. commun", "1/A − 1/B", "توحيد المقامات في فرق كسرين أو في البسط.", "Réduire au même dénominateur.", "#F472B6"),
            StrategyTool("add_zero", "limits", "transform", "إضافة وطرح حد", "Ajout / Retranchement", "إضافة وطرح", "± Pivot", "+L − L • ±ax", "إضافة وطرح عدد أو حد وسيط لفصل جذور مختلفة الرتبة.", "Ajouter et retrancher un terme pivot.", "#FBBF24"),
            StrategyTool("subst", "limits", "transform", "تغيير المتغير", "Changement de var.", "تغيير متغير", "Variable t", "t = x−x₀, 1/x, ᵏ√", "وضع متغير مساعد t لتبسيط النهاية.", "Poser un changement de variable t.", "#FB923C"),
            StrategyTool("root_powers", "limits", "transform", "قوى كسرية للجذور", "Puissances fraction.", "قوى الجذور", "Exposants", "ᵖ√(xʳ)=xʳ/ᵖ", "تحويل الجذور المتداخلة إلى قوى كسرية.", "Convertir les radicaux imbriqués en exposants.", "#C084FC"),
            StrategyTool("usual_lim", "limits", "special", "نهاية اعتيادية", "Limite usuelle", "نهاية اعتيادية", "Lim. usuelle", "sin/x • ln • eˣ", "تطبيق النهايات المرجعية لـ sin، cos، tan، ln، exp.", "Appliquer les limites usuelles.", "#60A5FA"),
            StrategyTool("func_prop", "limits", "special", "متطابقة / خاصية", "Identité / Propriété", "متطابقة/خاصية", "Propriété", "ln(A/B) • 2sin²", "خواص ln/exp أو المتطابقات المثلثية.", "Propriétés de ln/exp ou identités trigo.", "#34D399"),
            StrategyTool("squeeze", "limits", "special", "التأطير (الحصر)", "Encadrement", "التأطير", "Gendarmes", "−1 ≤ sin/cos ≤ 1", "مبرهنة التأطير / المقارنة للدوال المحدودة.", "Théorème des gendarmes.", "#F87171")
        ),
        "sequences" to listOf(
            StrategyTool("power_rewrite", "sequences", "core", "تفكيك / توحيد الأساس", "Réécriture puissance", "توحيد الأساس", "Puissance", "2²ⁿ=4ⁿ • pⁿ⁺¹", "كتابة pⁿ⁺ᵏ = pᵏ·pⁿ أو تحويل 2²ⁿ إلى 4ⁿ قبل التعميل.", "Réécrire pⁿ⁺ᵏ ou 2²ⁿ = 4ⁿ.", "#FB923C"),
            StrategyTool("dominant_n", "sequences", "core", "التعميل بأكبر حد", "Terme dominant (n)", "أكبر حد", "Dominant", "nᵏ • pⁿ", "التعميل بأكبر قوة لـ n أو بأكبر أساس أسي pⁿ.", "Factoriser par nᵏ ou pⁿ.", "#38BDF8"),
            StrategyTool("geo_rule", "sequences", "core", "قاعدة الأساس q", "Règle sur qⁿ", "قاعدة qⁿ", "Règle qⁿ", "|q|<1 • q>1", "مقارنة الأساس q بـ 1 لاستنتاج نهاية qⁿ.", "Comparer q à 1.", "#4ADE80"),
            StrategyTool("squeeze_n", "sequences", "core", "التأطير (الحصر)", "Encadrement", "التأطير", "Gendarmes", "|(−1)ⁿ| ≤ 1", "حصر (−1)ⁿ أو cos(n) أو sin(n) بين −1 و 1.", "Encadrer le terme oscillant.", "#F87171"),
            StrategyTool("continuity_comp", "sequences", "special", "اتصال دالة vₙ=f(uₙ)", "Continuité f(uₙ)", "اتصال دالة", "Continuité", "ln • exp • √", "تمرير النهاية عبر اتصال الدالة f.", "Appliquer la continuité de f.", "#A78BFA"),
            StrategyTool("aux_seq", "sequences", "special", "المتتالية المساعدة", "Suite auxiliaire", "مساعدة vₙ", "Suite vₙ", "vₙ₊₁=qvₙ / +r", "تحديد طبيعة وأساس (vₙ) وحدها الأول v₀.", "Étudier la suite auxiliaire (vₙ).", "#2DD4BF"),
            StrategyTool("isolate_un", "sequences", "special", "عزل uₙ / صيغة المجموع", "Isoler uₙ / Somme", "عزل/مجموع", "uₙ / Sₙ", "uₙ(n) • Sₙ", "استنتاج uₙ بدلالة n أو حساب المجموع Sₙ.", "Isoler uₙ ou calculer Sₙ.", "#FBBF24"),
            StrategyTool("fixed_point", "sequences", "special", "النقطة الصامدة / الرتبة", "Point fixe / Rang n₀", "f(l)=l / n₀", "f(l)=l / n₀", "f(l)=l • ln", "حل f(l)=l في المجال أو تحديد أصغر رتبة n₀.", "Résoudre f(l)=l ou trouver n₀.", "#3B82F6")
        )
    )
}
