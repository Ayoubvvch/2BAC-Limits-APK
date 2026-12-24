"""Adversarial Twin-Contrast pair generator: exposes visually similar limits with opposite methods."""

from __future__ import annotations

from typing import Any, Callable

from .models import Difficulty, GeneratedExercise, Technique
from .selector import encode_seed, generate_exercise


# Each rule maps (source sub_pattern or predicate) -> (target_tech, target_diff, predicate, note_ar, note_fr)
_TwinRule = tuple[
    Technique,
    Difficulty,
    Callable[[GeneratedExercise], bool],
    str,
    str,
]


def _pick_twin_rule(ex: GeneratedExercise) -> _TwinRule:
    sp_name = ex.sub_pattern
    pt_kind = ex.point.kind

    if sp_name == "sqrt_inf_linear":
        if pt_kind == "-oo":
            return (
                Technique.SQRT_CONJUGATE,
                Difficulty.INTERMEDIATE,
                lambda c: c.sub_pattern == "sqrt_no_conj_trap",
                "توأم معاكِس: هنا المعاملان المهيمنان لا يختزلان — لا مرافق، أكبر حد فقط!",
                "Jumeau opposé : ici les termes dominants ne s'annulent pas — sans conjugué !",
            )
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_inf_linear" and c.point.kind == "-oo",
            "توأم معاكِس عند −∞: انتبه لفخّ √(x²) = |x| = −x!",
            "Jumeau opposé en −∞ : attention au piège √(x²) = |x| = −x !",
        )

    if sp_name == "sqrt_no_conj_trap":
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_inf_linear",
            "توأم معاكِس: هنا الحدان المهيمنان يلغيان بعضهما — يجب المرافق أولاً!",
            "Jumeau opposé : ici les termes dominants s'annulent — conjugué d'abord !",
        )

    if sp_name == "exp_rational_-oo":
        return (
            Technique.EXP_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "exp_rational_+oo",
            "توأم معاكِس عند +∞: لم يعد تعويضاً مباشراً — يجب التعميل بـ e²ˣ!",
            "Jumeau opposé en +∞ : plus direct — factoriser par e²ˣ !",
        )

    if sp_name == "exp_rational_+oo":
        return (
            Technique.EXP_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "exp_rational_-oo",
            "توأم معاكِس عند −∞: فخّ! eˣ → 0 مباشرة ولا حاجة للتعميل!",
            "Jumeau opposé en −∞ : piège ! eˣ → 0 directement sans factoriser !",
        )

    if sp_name.startswith("trig_squeeze_"):
        return (
            Technique.TRIG,
            Difficulty.BASIC,
            lambda c: c.sub_pattern.startswith("trig_basic_"),
            "توأم معاكِس: هنا نهاية اعتيادية عند 0 وليس تأطيراً!",
            "Jumeau opposé : ici limite usuelle en 0 et non théorème des gendarmes !",
        )

    if sp_name.startswith("trig_basic_") or sp_name.startswith("trig_order2_"):
        return (
            Technique.TRIG,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern.startswith("trig_squeeze_"),
            "توأم معاكِس: انتبه! sin/cos هنا محدودة — ليس sin(x)/x بل تأطير!",
            "Jumeau opposé : sin/cos est bornée ici — encadrement obligatoire !",
        )

    if sp_name == "poly_one_sided_inf":
        return (
            Technique.POLY_FACTOR,
            Difficulty.BASIC,
            lambda c: c.sub_pattern == "poly_0_0",
            "توأم معاكِس: هنا 0/0 حقيقية تحتاج تعميلاً واختزالاً (وليس k/0±)!",
            "Jumeau opposé : ici vraie FI 0/0 à factoriser (pas k/0±) !",
        )

    if sp_name in ("poly_0_0", "poly_0_0_cubic", "poly_double_root"):
        return (
            Technique.POLY_FACTOR,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "poly_one_sided_inf",
            "توأم معاكِس: تحقق قبل التعميل! هل البسط ينعدم حقاً أم هو k/0±؟",
            "Jumeau opposé : vérifiez d'abord ! Vraie FI 0/0 ou k/0± ?",
        )

    if sp_name.startswith("add_zero_inf_"):
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_inf_sqrt",
            "توأم معاكِس: هنا الجذران من نفس الرتبة (2) — مرافق مباشر دون إضافة وطرح!",
            "Jumeau opposé : mêmes ordres (2) — conjugué direct sans pivot ± !",
        )

    if sp_name == "sqrt_inf_sqrt":
        return (
            Technique.ADD_SUB_ZERO,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern.startswith("add_zero_inf_"),
            "توأم معاكِس: رتبتان مختلفتان (2 و 3/4) — يجب إضافة وطرح ax أولاً!",
            "Jumeau opposé : ordres différents — ajouter et retrancher ax d'abord !",
        )

    if sp_name == "sqrt_finite_basic":
        return (
            Technique.SQRT_CONJUGATE,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "sqrt_finite_inter",
            "توأم معاكِس: هنا المقام حدودية ≥ الدرجة 2 (مرافق + تعميل معاً)!",
            "Jumeau opposé : dénominateur degré ≥ 2 (conjugué + factorisation) !",
        )

    if sp_name == "ln_croissance_inf_zero":
        return (
            Technique.LN_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "ln_croissance_inf_ratio",
            "توأم معاكِس: هنا نحتاج التعميل بأكبر حد أولاً ثم النهاية الأساسية!",
            "Jumeau opposé : factoriser par le dominant d'abord puis limite usuelle !",
        )

    if sp_name == "seq_lim_hidden_base_trap":
        return (
            Technique.SEQ_LIMITS,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern == "seq_lim_dominant_exp",
            "توأم معاكِس: قارن الأساس مباشرة دون تحويل 2²ⁿ = 4ⁿ.",
            "Jumeau opposé : comparer la base dominante directement.",
        )

    if sp_name == "seq_lim_dominant_exp":
        return (
            Technique.SEQ_LIMITS,
            Difficulty.CHALLENGE,
            lambda c: c.sub_pattern == "seq_lim_hidden_base_trap",
            "توأم معاكِس مع فخّ: انتبه للأساس المخفي 2²ⁿ = 4ⁿ قبل التعميل!",
            "Jumeau opposé piège : attention à la base cachée 2²ⁿ = 4ⁿ !",
        )

    if sp_name.startswith("reciprocal_order"):
        return (
            Technique.HYBRID,
            Difficulty.INTERMEDIATE,
            lambda c: c.sub_pattern.startswith("hybrid_"),
            "توأم مقارن: كسر هجين مباشر بدون توحيد المقام أولاً.",
            "Jumeau comparé : fraction hybride directe sans dénominateur commun.",
        )

    # Fallback: contrast with a different sub_pattern in the same technique
    return (
        ex.technique,
        Difficulty.INTERMEDIATE if ex.difficulty == Difficulty.BASIC else ex.difficulty,
        lambda c: c.sub_pattern != sp_name,
        "توأم مقارن داخل نفس التقنية لاختبار تمييزك للنمط الجديد.",
        "Exercice contrasté de la même technique pour tester votre discernement.",
    )


def generate_twin_exercise(source_seed: str) -> tuple[GeneratedExercise, dict[str, str]]:
    """Generate a SymPy-verified adversarial twin contrasting visually with source_seed."""
    src = generate_exercise(seed=source_seed)
    target_tech, target_diff, pred, note_ar, note_fr = _pick_twin_rule(src)

    chosen: GeneratedExercise | None = None
    for _ in range(38):
        cand_seed = encode_seed(target_tech, target_diff)
        cand = generate_exercise(seed=cand_seed)
        if cand.seed != src.seed and pred(cand):
            chosen = cand
            break

    if chosen is None:
        chosen = generate_exercise(seed=encode_seed(target_tech, target_diff))

    return chosen, {
        "source_seed": src.seed,
        "ar": note_ar,
        "fr": note_fr,
    }
