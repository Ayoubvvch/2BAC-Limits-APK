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
            StrategyTool("direct", "limits", "core", "Direct / Sign Study", "Direct / Sign Study", "Direct / Sign", "Direct / Sign", "k/0± • f(x₀)", "Not an indeterminate form! Direct substitution (e.g. e⁻∞ = 0) or denominator sign study for k/0±.", "Not an indeterminate form! Direct substitution (e.g. e⁻∞ = 0) or denominator sign study for k/0±.", "#4ADE80"),
            StrategyTool("factor", "limits", "core", "Factor & Cancel", "Factor & Cancel", "Factor", "Factor", "(x−x₀) • identity", "Factor polynomial by (x−x₀) or use trig factoring such as tan u(1−cos u).", "Factor polynomial by (x−x₀) or use trig factoring such as tan u(1−cos u).", "#3B82F6"),
            StrategyTool("dominant", "limits", "core", "Dominant Term", "Dominant Term", "Dominant", "Dominant", "xⁿ • |x| • eˣ", "Factor out the highest power of x, |x|, or eˣ (or take leading ratio) as x → ±∞.", "Factor out the highest power of x, |x|, or eˣ (or take leading ratio) as x → ±∞.", "#38BDF8"),
            StrategyTool("conj_2", "limits", "radical", "Conjugate (order 2)", "Conjugate (order 2)", "Conjugate²", "Conjugate²", "√u ± √v", "Multiply and divide by the quadratic conjugate to clear the square root.", "Multiply and divide by the quadratic conjugate to clear the square root.", "#2DD4BF"),
            StrategyTool("conj_n", "limits", "radical", "n-th Root Conjugate", "n-th Root Conjugate", "Conjugateⁿ", "Conjugateⁿ", "∛u − v • ∜u", "Apply order-3 or order-4 conjugate using the identity uⁿ − vⁿ.", "Apply order-3 or order-4 conjugate using the identity uⁿ − vⁿ.", "#A78BFA"),
            StrategyTool("common_denom", "limits", "radical", "Common Denominator", "Common Denominator", "Common Denom", "Common Denom", "1/A − 1/B", "Combine fractions over a common denominator before simplifying or conjugating.", "Combine fractions over a common denominator before simplifying or conjugating.", "#F472B6"),
            StrategyTool("add_zero", "limits", "transform", "Add & Subtract Pivot", "Add & Subtract Pivot", "± Pivot", "± Pivot", "+L − L • ±ax", "Add and subtract a pivot constant/term to separate mixed-order radicals or products.", "Add and subtract a pivot constant/term to separate mixed-order radicals or products.", "#FBBF24"),
            StrategyTool("subst", "limits", "transform", "Change of Variable", "Change of Variable", "Variable t", "Variable t", "t = x−x₀, 1/x, ᵏ√", "Introduce an auxiliary variable t to reduce the limit to a standard form.", "Introduce an auxiliary variable t to reduce the limit to a standard form.", "#FB923C"),
            StrategyTool("root_powers", "limits", "transform", "Fractional Exponents", "Fractional Exponents", "Root Powers", "Root Powers", "ᵖ√(xʳ)=xʳ/ᵖ", "Convert nested radicals into fractional exponents before factoring or simplifying.", "Convert nested radicals into fractional exponents before factoring or simplifying.", "#C084FC"),
            StrategyTool("usual_lim", "limits", "special", "Standard Limit", "Standard Limit", "Standard Lim", "Standard Lim", "sin/x • ln • eˣ", "Apply standard reference limits for sin, cos, tan, ln, and exp.", "Apply standard reference limits for sin, cos, tan, ln, and exp.", "#60A5FA"),
            StrategyTool("func_prop", "limits", "special", "Identity / Property", "Identity / Property", "Property", "Property", "ln(A/B) • 2sin²", "Use ln/exp algebraic laws or trigonometric identities.", "Use ln/exp algebraic laws or trigonometric identities.", "#34D399"),
            StrategyTool("squeeze", "limits", "special", "Squeeze Theorem", "Squeeze Theorem", "Squeeze", "Squeeze", "−1 ≤ sin/cos ≤ 1", "Bound oscillating sin/cos terms in [−1, 1] and apply the Squeeze Theorem.", "Bound oscillating sin/cos terms in [−1, 1] and apply the Squeeze Theorem.", "#F87171")
        ),
        "sequences" to listOf(
            StrategyTool("power_rewrite", "sequences", "core", "Rewrite Powers / Base", "Rewrite Powers / Base", "Power Base", "Power Base", "2²ⁿ=4ⁿ • pⁿ⁺¹", "Rewrite pⁿ⁺ᵏ = pᵏ·pⁿ or unify hidden bases such as 2²ⁿ = 4ⁿ before factoring.", "Rewrite pⁿ⁺ᵏ = pᵏ·pⁿ or unify hidden bases such as 2²ⁿ = 4ⁿ before factoring.", "#FB923C"),
            StrategyTool("dominant_n", "sequences", "core", "Dominant Term (n)", "Dominant Term (n)", "Dominant n", "Dominant n", "nᵏ • pⁿ", "Factor out the dominant power nᵏ or largest exponential base pⁿ.", "Factor out the dominant power nᵏ or largest exponential base pⁿ.", "#38BDF8"),
            StrategyTool("geo_rule", "sequences", "core", "Geometric Rule qⁿ", "Geometric Rule qⁿ", "Rule qⁿ", "Rule qⁿ", "|q|<1 • q>1", "Compare the base q against 1 to determine the limit of qⁿ.", "Compare the base q against 1 to determine the limit of qⁿ.", "#4ADE80"),
            StrategyTool("squeeze_n", "sequences", "core", "Squeeze Theorem", "Squeeze Theorem", "Squeeze", "Squeeze", "|(−1)ⁿ| ≤ 1", "Bound (−1)ⁿ, cos(n), or sin(n) between −1 and 1.", "Bound (−1)ⁿ, cos(n), or sin(n) between −1 and 1.", "#F87171"),
            StrategyTool("continuity_comp", "sequences", "special", "Continuity f(uₙ)", "Continuity f(uₙ)", "Continuity", "Continuity", "ln • exp • √", "Pass the limit inside a continuous function f to evaluate vₙ = f(uₙ).", "Pass the limit inside a continuous function f to evaluate vₙ = f(uₙ).", "#A78BFA"),
            StrategyTool("aux_seq", "sequences", "special", "Auxiliary Sequence", "Auxiliary Sequence", "Aux Seq vₙ", "Aux Seq vₙ", "vₙ₊₁=qvₙ / +r", "Identify the type, ratio/difference, and first term v₀ of the auxiliary sequence (vₙ).", "Identify the type, ratio/difference, and first term v₀ of the auxiliary sequence (vₙ).", "#2DD4BF"),
            StrategyTool("isolate_un", "sequences", "special", "Isolate uₙ / Sum", "Isolate uₙ / Sum", "uₙ / Sum Sₙ", "uₙ / Sum Sₙ", "uₙ(n) • Sₙ", "Express uₙ explicitly in terms of n or compute the partial sum Sₙ.", "Express uₙ explicitly in terms of n or compute the partial sum Sₙ.", "#FBBF24"),
            StrategyTool("fixed_point", "sequences", "special", "Fixed Point / Rank n₀", "Fixed Point / Rank n₀", "f(l)=l / n₀", "f(l)=l / n₀", "f(l)=l • ln", "Solve f(l) = l inside the invariant interval or find the threshold rank n₀.", "Solve f(l) = l inside the invariant interval or find the threshold rank n₀.", "#3B82F6")
        )
    )
}
