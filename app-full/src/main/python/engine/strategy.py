"""Mental strategy blueprint extractor and partial-order DAG validator (100% offline)."""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

from .models import BilingualText, Chapter, GeneratedExercise, Technique


@dataclass(frozen=True)
class StrategyTool:
    """One atomic solving tool selectable by the student on sight."""

    id: str
    chapter: str  # "limits" or "sequences"
    group: str
    label_ar: str
    label_fr: str
    short_ar: str
    short_fr: str
    symbol_hint: str
    desc_ar: str
    desc_fr: str
    color_hex: str

    def to_dict(self) -> dict[str, str]:
        return {
            "id": self.id,
            "chapter": self.chapter,
            "group": self.group,
            "label_ar": self.label_ar,
            "label_fr": self.label_fr,
            "short_ar": self.short_ar,
            "short_fr": self.short_fr,
            "symbol_hint": self.symbol_hint,
            "desc_ar": self.desc_ar,
            "desc_fr": self.desc_fr,
            "color_hex": self.color_hex,
        }


LIMITS_TOOLS: tuple[StrategyTool, ...] = (
    StrategyTool(
        id="direct",
        chapter="limits",
        group="core",
        label_ar="تعويض مباشر / إشارة",
        label_fr="Calcul direct / Signe",
        short_ar="تعويض/إشارة",
        short_fr="Direct/Signe",
        symbol_hint="k/0± • f(x₀)",
        desc_ar="ليس شكلاً غير محدد! تعويض مباشر (مثل e⁻∞=0) أو دراسة إشارة المقام في k/0±.",
        desc_fr="Pas de FI ! Substitution directe (ex: e⁻∞=0) ou étude de signe pour k/0±.",
        color_hex="#4ADE80",
    ),
    StrategyTool(
        id="factor",
        chapter="limits",
        group="core",
        label_ar="تعميل واختزال",
        label_fr="Factorisation",
        short_ar="تعميل",
        short_fr="Factoriser",
        symbol_hint="(x−x₀) • متطابقة",
        desc_ar="تعميل الحدودية بـ (x−x₀) أو (x−x₀)² أو تعميل مثلثي مثل tan u(1−cos u).",
        desc_fr="Factoriser par (x−x₀), (x−x₀)² ou factorisation trigonométrique (tan u − sin u).",
        color_hex="#3B82F6",
    ),
    StrategyTool(
        id="dominant",
        chapter="limits",
        group="core",
        label_ar="التعميل بأكبر حد",
        label_fr="Terme dominant",
        short_ar="أكبر حد",
        short_fr="Dominant",
        symbol_hint="xⁿ • |x| • eˣ",
        desc_ar="تعميل بأكبر قوة لـ x أو eˣ أو خارج الحدين الأكبر درجة عند ±∞ (انتبه لـ |x|=−x عند −∞).",
        desc_fr="Factoriser par xⁿ, |x|, eˣ ou rapport des termes dominants en ±∞.",
        color_hex="#38BDF8",
    ),
    StrategyTool(
        id="conj_2",
        chapter="limits",
        group="radical",
        label_ar="مرافق تربيعي",
        label_fr="Conjugué (ordre 2)",
        short_ar="مرافق²",
        short_fr="Conjugué²",
        symbol_hint="√u ± √v",
        desc_ar="الضرب والقسمة على المرافق التربيعي لإزالة الجذر المربع.",
        desc_fr="Multiplier et diviser par l'expression conjuguée quadratique (u−v)(u+v).",
        color_hex="#2DD4BF",
    ),
    StrategyTool(
        id="conj_n",
        chapter="limits",
        group="radical",
        label_ar="مرافق نوني (3، 4)",
        label_fr="Conjugué (ordre n)",
        short_ar="مرافقⁿ",
        short_fr="Conjuguéⁿ",
        symbol_hint="∛u − v • ∜u",
        desc_ar="مرافق الجذر من الرتبة 3 أو 4 باستعمال المتطابقة uⁿ − vⁿ.",
        desc_fr="Expression conjuguée d'ordre 3 ou 4 via uⁿ − vⁿ.",
        color_hex="#A78BFA",
    ),
    StrategyTool(
        id="common_denom",
        chapter="limits",
        group="radical",
        label_ar="توحيد المقام",
        label_fr="Même dénominateur",
        short_ar="توحيد المقام",
        short_fr="Dén. commun",
        symbol_hint="1/A − 1/B",
        desc_ar="توحيد المقامات في فرق كسرين أو في البسط لتحويل التعبير إلى كسر واحد.",
        desc_fr="Réduire au même dénominateur avant de factoriser ou multiplier par le conjugué.",
        color_hex="#F472B6",
    ),
    StrategyTool(
        id="add_zero",
        chapter="limits",
        group="transform",
        label_ar="إضافة وطرح حد",
        label_fr="Ajout / Retranchement",
        short_ar="إضافة وطرح",
        short_fr="± Pivot",
        symbol_hint="+L − L • ±ax",
        desc_ar="توليد الصفر بإضافة وطرح عدد أو حد وسيط لفصل جذور مختلفة الرتبة أو جداء.",
        desc_fr="Ajouter et retrancher un terme pivot (+L−L, ±ax, ±1) pour séparer les termes.",
        color_hex="#FBBF24",
    ),
    StrategyTool(
        id="subst",
        chapter="limits",
        group="transform",
        label_ar="تغيير المتغير",
        label_fr="Changement de var.",
        short_ar="تغيير متغير",
        short_fr="Variable t",
        symbol_hint="t = x−x₀, 1/x, ᵏ√",
        desc_ar="وضع متغير مساعد t (عند x₀≠0 أو π أو 1/x عند ±∞ أو ᵏ√(ax+b)).",
        desc_fr="Poser t = x−x₀, t = 1/x, t = √x ou t = ᵏ√(ax+b) pour simplifier la limite.",
        color_hex="#FB923C",
    ),
    StrategyTool(
        id="root_powers",
        chapter="limits",
        group="transform",
        label_ar="قوى كسرية للجذور",
        label_fr="Puissances fraction.",
        short_ar="قوى الجذور",
        short_fr="Exposants",
        symbol_hint="ᵖ√(xʳ)=xʳ/ᵖ",
        desc_ar="تحويل الجذور المتداخلة إلى قوى كسرية لتحديد الأس المهيمن.",
        desc_fr="Convertir les radicaux imbriqués en puissances rationnelles xʳ/ᵖ.",
        color_hex="#C084FC",
    ),
    StrategyTool(
        id="usual_lim",
        chapter="limits",
        group="special",
        label_ar="نهاية اعتيادية",
        label_fr="Limite usuelle",
        short_ar="نهاية اعتيادية",
        short_fr="Lim. usuelle",
        symbol_hint="sin/x • ln • eˣ",
        desc_ar="تطبيق النهايات المرجعية: sin/x، (1−cos)/x²، ln(1+u)/u، (eᵘ−1)/u، ln x/xⁿ، eˣ/xⁿ.",
        desc_fr="Appliquer les limites usuelles de sin, cos, tan, ln ou exp.",
        color_hex="#60A5FA",
    ),
    StrategyTool(
        id="func_prop",
        chapter="limits",
        group="special",
        label_ar="متطابقة / خاصية",
        label_fr="Identité / Propriété",
        short_ar="متطابقة/خاصية",
        short_fr="Propriété",
        symbol_hint="ln(A/B) • 2sin²",
        desc_ar="خواص ln و exp (مثل ln A−ln B=ln(A/B)) أو المتطابقات المثلثية (1−cos u=2sin²(u/2)).",
        desc_fr="Propriétés algébriques de ln/exp ou identités trigonométriques.",
        color_hex="#34D399",
    ),
    StrategyTool(
        id="squeeze",
        chapter="limits",
        group="special",
        label_ar="التأطير (الحصر)",
        label_fr="Encadrement",
        short_ar="التأطير",
        short_fr="Gendarmes",
        symbol_hint="−1 ≤ sin/cos ≤ 1",
        desc_ar="مبرهنة التأطير / المقارنة للدوال المثلثية المحدودة بين −1 و 1.",
        desc_fr="Théorème des gendarmes / comparaison via −1 ≤ sin, cos ≤ 1.",
        color_hex="#F87171",
    ),
)

SEQ_TOOLS: tuple[StrategyTool, ...] = (
    StrategyTool(
        id="power_rewrite",
        chapter="sequences",
        group="core",
        label_ar="تفكيك / توحيد الأساس",
        label_fr="Réécriture puissance",
        short_ar="توحيد الأساس",
        short_fr="Puissance",
        symbol_hint="2²ⁿ=4ⁿ • pⁿ⁺¹",
        desc_ar="كتابة pⁿ⁺ᵏ = pᵏ·pⁿ أو تحويل 2²ⁿ إلى 4ⁿ قبل التعميل.",
        desc_fr="Réécrire pⁿ⁺ᵏ = pᵏ·pⁿ ou 2²ⁿ = 4ⁿ avant de factoriser.",
        color_hex="#FB923C",
    ),
    StrategyTool(
        id="dominant_n",
        chapter="sequences",
        group="core",
        label_ar="التعميل بأكبر حد",
        label_fr="Terme dominant (n)",
        short_ar="أكبر حد",
        short_fr="Dominant",
        symbol_hint="nᵏ • pⁿ",
        desc_ar="التعميل بأكبر قوة لـ n أو بأكبر أساس أسي pⁿ عند n → +∞.",
        desc_fr="Factoriser par la plus grande puissance de n ou base dominante pⁿ.",
        color_hex="#38BDF8",
    ),
    StrategyTool(
        id="geo_rule",
        chapter="sequences",
        group="core",
        label_ar="قاعدة الأساس q",
        label_fr="Règle sur qⁿ",
        short_ar="قاعدة qⁿ",
        short_fr="Règle qⁿ",
        symbol_hint="|q|<1 • q>1",
        desc_ar="استعمال |q|<1 ⇒ qⁿ→0 و q>1 ⇒ qⁿ→+∞ (مع الانتباه لإشارة المعامل).",
        desc_fr="Utiliser |q|<1 ⇒ qⁿ→0 et q>1 ⇒ qⁿ→+∞ selon le signe du coefficient.",
        color_hex="#4ADE80",
    ),
    StrategyTool(
        id="squeeze_n",
        chapter="sequences",
        group="core",
        label_ar="التأطير (الحصر)",
        label_fr="Encadrement",
        short_ar="التأطير",
        short_fr="Gendarmes",
        symbol_hint="|(−1)ⁿ| ≤ 1",
        desc_ar="حصر (−1)ⁿ أو cos(n) أو sin(n) بين −1 و 1 لتطبيق مصاديق التقارب.",
        desc_fr="Encadrer (−1)ⁿ, cos(n) ou sin(n) entre −1 et 1.",
        color_hex="#F87171",
    ),
    StrategyTool(
        id="continuity_comp",
        chapter="sequences",
        group="special",
        label_ar="اتصال دالة vₙ=f(uₙ)",
        label_fr="Continuité f(uₙ)",
        short_ar="اتصال دالة",
        short_fr="Continuité",
        symbol_hint="ln • exp • √",
        desc_ar="حساب نهاية الداخل أولاً ثم تمرير النهاية عبر اتصال الدالة f.",
        desc_fr="Calculer la limite intérieure puis appliquer la continuité de f.",
        color_hex="#A78BFA",
    ),
    StrategyTool(
        id="aux_seq",
        chapter="sequences",
        group="special",
        label_ar="المتتالية المساعدة",
        label_fr="Suite auxiliaire",
        short_ar="مساعدة vₙ",
        short_fr="Suite vₙ",
        symbol_hint="vₙ₊₁=qvₙ / +r",
        desc_ar="إيجاد طبيعة وأساس (vₙ) هندسية أو حسابية وحدها الأول v₀.",
        desc_fr="Déterminer la raison (q ou r) et v₀ de la suite auxiliaire (vₙ).",
        color_hex="#2DD4BF",
    ),
    StrategyTool(
        id="isolate_un",
        chapter="sequences",
        group="special",
        label_ar="عزل uₙ / صيغة المجموع",
        label_fr="Isoler uₙ / Somme",
        short_ar="عزل/مجموع",
        short_fr="uₙ / Sₙ",
        symbol_hint="uₙ(n) • Sₙ",
        desc_ar="استنتاج uₙ بدلالة n أو تطبيق صيغة مجموع حدود متتالية هندسية.",
        desc_fr="Exprimer uₙ en fonction de n ou utiliser la somme géométrique Sₙ.",
        color_hex="#FBBF24",
    ),
    StrategyTool(
        id="fixed_point",
        chapter="sequences",
        group="special",
        label_ar="النقطة الصامدة / الرتبة",
        label_fr="Point fixe / Rang n₀",
        short_ar="f(l)=l / n₀",
        short_fr="f(l)=l / n₀",
        symbol_hint="f(l)=l • ln",
        desc_ar="حل f(l)=l في المجال المحدد، أو تحديد أصغر رتبة n₀ بمتراجحة قوى/ln.",
        desc_fr="Résoudre f(l)=l dans l'intervalle I ou trouver le rang seuil n₀.",
        color_hex="#3B82F6",
    ),
)

ALL_TOOLS_BY_ID: dict[str, StrategyTool] = {
    t.id: t for t in (LIMITS_TOOLS + SEQ_TOOLS)
}


def get_tool_catalog() -> dict[str, list[dict[str, str]]]:
    return {
        "limits": [t.to_dict() for t in LIMITS_TOOLS],
        "sequences": [t.to_dict() for t in SEQ_TOOLS],
    }


def _stage_item(tool_id: str, ar: str, fr: str) -> dict[str, Any]:
    tool = ALL_TOOLS_BY_ID[tool_id]
    return {
        "tool_id": tool_id,
        "label_ar": tool.label_ar,
        "label_fr": tool.label_fr,
        "short_ar": tool.short_ar,
        "short_fr": tool.short_fr,
        "color_hex": tool.color_hex,
        "reason_ar": ar,
        "reason_fr": fr,
    }


def _make_strategy(
    *,
    stages: list[list[str]],
    explanations: list[dict[str, Any]],
    indeterminate_form: str,
    trap_note: BilingualText | None = None,
    alt_dag: list[list[str]] | None = None,
    hints: list[BilingualText] | None = None,
) -> dict[str, Any]:
    canonical = [tid for st in stages for tid in st]
    # Validate every tool id
    for tid in canonical:
        if tid not in ALL_TOOLS_BY_ID:
            raise ValueError(f"Unknown strategy tool id: {tid}")
    if alt_dag:
        for st in alt_dag:
            for tid in st:
                if tid not in ALL_TOOLS_BY_ID:
                    raise ValueError(f"Unknown alt strategy tool id: {tid}")

    strict_order = len(stages) > 1
    if hints is None:
        hints = _build_non_spoiling_hints(
            indeterminate_form=indeterminate_form,
            step_count=len(canonical),
            strict_order=strict_order,
            has_trap=trap_note is not None,
        )

    return {
        "canonical_order": canonical,
        "stages": stages,
        "alt_stages": [alt_dag] if alt_dag else [],
        "strict_order": strict_order,
        "indeterminate_form": indeterminate_form,
        "trap_note": trap_note.to_dict() if trap_note else None,
        "step_cards": explanations,
        "strategy_hints": [h.to_dict() for h in hints],
    }


def _fi_display(fi: str) -> tuple[str, str]:
    m = {
        "0/0": (r"$\frac{0}{0}$", r"$\frac{0}{0}$"),
        "oo/oo": (r"$\frac{\infty}{\infty}$", r"$\frac{\infty}{\infty}$"),
        "oo - oo": (r"$\infty - \infty$", r"$\infty - \infty$"),
        "oo * 0": (r"$\infty \times 0$", r"$\infty \times 0$"),
        "0 * oo": (r"$0 \times \infty$", r"$0 \times \infty$"),
        "oo*0": (r"$\infty \times 0$", r"$\infty \times 0$"),
        "direct": ("ليس شكلاً غير محدد (تعويض مباشر!)", "Pas de forme indéterminée (direct !)"),
        "bounded_inf": ("دالة محدودة مع $\\infty$ في البسط والمقام", "Fonction bornée avec $\\infty$"),
        "bounded_div_inf": ("مقدار محدود مقسوم على $\\infty$", "Borné divisé par $\\infty$"),
        "0*oscillating": ("$0 \\times$ مقدار متذبذب بدون نهاية", "$0 \\times$ fonction oscillante"),
        "oscillation": ("تذبذب محدود عند $+\\infty$", "Oscillation bornée en $+\\infty$"),
        "composition": ("تركيب دالة مع متتالية متقاربة", "Composition d'une fonction continue"),
        "recurrence": ("متتالية ترجعية خطية ومساعدة", "Récurrence linéaire et auxiliaire"),
        "homographic": ("متتالية تآلفية كسرية ومساعدة هندسية", "Suite homographique (auxiliaire géométrique)"),
        "homographic_arith": ("متتالية تآلفية كسرية ومساعدة حسابية", "Suite homographique (auxiliaire arithmétique)"),
        "fixed_point": ("متتالية متقاربة تحقق $f(l)=l$", "Suite convergente vérifiant $f(l)=l$"),
        "threshold_rank": ("متراجحة تحديد الرتبة $n_0$", "Inéquation de rang seuil $n_0$"),
    }
    if fi in m:
        return m[fi]
    if fi.endswith("/0"):
        return (rf"شكل $\frac{{k}}{{0}}$ (ليس ش.غ.م!)", rf"Forme $\frac{{k}}{{0}}$ (pas une FI !)")
    return (fi, fi)


def _build_non_spoiling_hints(
    *,
    indeterminate_form: str,
    step_count: int,
    strict_order: bool,
    has_trap: bool,
) -> list[BilingualText]:
    fi_ar, fi_fr = _fi_display(indeterminate_form)
    trap_tail_ar = " انتبه جيداً: يوجد فخّ إشارة أو عدم حاجة لأداة مألوفة!" if has_trap else ""
    trap_tail_fr = " Attention : vérifiez bien les signes et les pièges classiques !" if has_trap else ""

    h1 = BilingualText(
        ar=f"الفحص الأولي: الشكل هو {fi_ar}.{trap_tail_ar}",
        fr=f"Premier diagnostic : forme {fi_fr}.{trap_tail_fr}",
    )

    if step_count == 1:
        shape_ar = "تكفي أداة واحدة فقط لحسم هذه النهاية!"
        shape_fr = "Un seul outil suffit pour résoudre cette limite !"
    elif strict_order:
        shape_ar = f"تحتاج {step_count} أدوات، والترتيب إلزامي (خطوة تفتح الطريق للتي تليها)."
        shape_fr = f"Il faut {step_count} outils avec un ordre obligatoire (chaque étape débloque la suivante)."
    else:
        shape_ar = f"تحتاج {step_count} أدوات متوازية (يمكن تطبيقها على البسط والمقام بأي ترتيب)."
        shape_fr = f"Il faut {step_count} outils indépendants (l'ordre entre numérateur et dénominateur est libre)."

    return [h1, BilingualText(ar=shape_ar, fr=shape_fr)]


def _brick_strategy_info(
    family: str,
    sub_pattern: str,
    tags: list[str],
    x0: int,
    side_label_ar: str,
    side_label_fr: str,
) -> tuple[list[list[str]], list[dict[str, Any]]]:
    """Return (stages, explanations) for one VanishingBrick in a fraction."""
    if family == "linear":
        return [], []
    if family == "poly_factor":
        if "double_root" in tags or sub_pattern == "poly_order2":
            return [["factor"]], [
                _stage_item(
                    "factor",
                    f"في {side_label_ar}: تعميل حدودية تقبل ${x0}$ كجذر مزدوج بـ $(x - ({x0}))^2$.",
                    f"Au {side_label_fr} : factoriser par $(x - ({x0}))^2$ (racine double).",
                )
            ]
        return [["factor"]], [
            _stage_item(
                "factor",
                f"في {side_label_ar}: تعميل الحدودية بـ $(x - ({x0}))$ للاختزال.",
                f"Au {side_label_fr} : factoriser le polynôme par $(x - ({x0}))$.",
            )
        ]
    if family == "sqrt_conjugate":
        return [["conj_2"]], [
            _stage_item(
                "conj_2",
                f"في {side_label_ar}: الضرب في المرافق التربيعي لإزالة الجذر المربع.",
                f"Au {side_label_fr} : multiplier par le conjugué quadratique.",
            )
        ]
    if family == "nth_root":
        if sub_pattern.startswith("subst_root"):
            return [["subst"], ["factor"]], [
                _stage_item(
                    "subst",
                    f"في {side_label_ar}: تغيير المتغير $t = \\sqrt[k]{{ax+b}}$ لتوحيد رتب الجذور.",
                    f"Au {side_label_fr} : poser $t = \\sqrt[k]{{ax+b}}$ pour unifier les radicaux.",
                ),
                _stage_item(
                    "factor",
                    f"بعد تغيير المتغير، التعميل والاختزال بـ $(t - t_0)$.",
                    f"Après le changement de variable, factoriser et simplifier par $(t - t_0)$.",
                ),
            ]
        return [["conj_n"]], [
            _stage_item(
                "conj_n",
                f"في {side_label_ar}: استعمال مرافق الجذر النوني ($u^n - v^n$).",
                f"Au {side_label_fr} : utiliser l'expression conjuguée d'ordre n ($u^n - v^n$).",
            )
        ]
    if family == "add_sub_zero":
        if sub_pattern.startswith("mixed_roots_"):
            parts = sub_pattern.split("_")
            p, q = int(parts[2]), int(parts[3])
            follow = []
            items = [
                _stage_item(
                    "add_zero",
                    f"في {side_label_ar}: إضافة وطرح العدد الوسيط $L$ لفصل الجذرين مختلفي الرتبة ($p={p}, q={q}$).",
                    f"Au {side_label_fr} : ajouter et retrancher la valeur pivot $L$ pour séparer les ordres {p} et {q}.",
                )
            ]
            if p == 2 or q == 2:
                follow.append("conj_2")
                items.append(
                    _stage_item(
                        "conj_2",
                        "تطبيق المرافق التربيعي على الجذر من الرتبة 2 بعد الفصل.",
                        "Appliquer le conjugué d'ordre 2 au radical carré séparé.",
                    )
                )
            if p >= 3 or q >= 3:
                follow.append("conj_n")
                items.append(
                    _stage_item(
                        "conj_n",
                        "تطبيق المرافق النوني على الجذر من الرتبة 3 فأكثر بعد الفصل.",
                        "Appliquer le conjugué d'ordre n ≥ 3 au radical séparé.",
                    )
                )
            return [["add_zero"], follow], items
        # product_split: U(x)*root_n(P(x)) - U0*L
        rad_tool = "conj_n" if "order_3" in tags or "order_4" in tags else "conj_2"
        items = [
            _stage_item(
                "add_zero",
                f"في {side_label_ar}: إضافة وطرح الحد الوسيط لتفكيك الجداء $U(x)\\sqrt[n]{{P(x)}} - U_0 L$.",
                f"Au {side_label_fr} : ajouter et retrancher un terme intermédiaire pour casser le produit.",
            ),
            _stage_item(
                rad_tool,
                "معالجة فرق الجذر عن الثابت باستعمال المرافق المناسب.",
                "Traiter le terme contenant le radical par son conjugué adapté.",
            ),
        ]
        return [["add_zero"], [rad_tool]], items
    if family == "trig":
        if x0 != 0:
            return [["subst"], ["usual_lim"]], [
                _stage_item(
                    "subst",
                    f"في {side_label_ar}: وضع $t = x - ({x0}) \\to 0$ لنقل النهاية المثلثية إلى الصفر.",
                    f"Au {side_label_fr} : poser $t = x - ({x0}) \\to 0$ pour se ramener en 0.",
                ),
                _stage_item(
                    "usual_lim",
                    "استعمال النهاية المثلثية الاعتيادية عند $t \\to 0$.",
                    "Utiliser la limite trigonométrique usuelle en $t \\to 0$.",
                ),
            ]
        return [["usual_lim"]], [
            _stage_item(
                "usual_lim",
                f"في {side_label_ar}: استعمال النهاية المثلثية الاعتيادية عند $0$.",
                f"Au {side_label_fr} : utiliser la limite trigonométrique usuelle en $0$.",
            )
        ]
    if family == "ln_limits":
        return [["usual_lim"]], [
            _stage_item(
                "usual_lim",
                f"في {side_label_ar}: استعمال النهاية اللوغاريتمية $\\lim_{{u\\to 0}}\\frac{{\\ln(1+u)}}{{u}}=1$.",
                f"Au {side_label_fr} : utiliser $\\lim_{{u\\to 0}}\\frac{{\\ln(1+u)}}{{u}}=1$.",
            )
        ]
    if family == "exp_limits":
        return [["usual_lim"]], [
            _stage_item(
                "usual_lim",
                f"في {side_label_ar}: استعمال النهاية الأسية $\\lim_{{u\\to 0}}\\frac{{e^u-1}}{{u}}=1$.",
                f"Au {side_label_fr} : utiliser $\\lim_{{u\\to 0}}\\frac{{e^u-1}}{{u}}=1$.",
            )
        ]
    return [], []


def _merge_brick_stages(
    s_num: list[list[str]],
    e_num: list[dict[str, Any]],
    s_den: list[list[str]],
    e_den: list[dict[str, Any]],
) -> tuple[list[list[str]], list[dict[str, Any]]]:
    """Merge independent numerator & denominator DAG pipelines cleanly by stage depth."""
    if not s_num and not s_den:
        return [["direct"]], [
            _stage_item("direct", "تبسيط مباشر.", "Simplification directe.")
        ]
    if not s_den:
        return s_num, e_num
    if not s_num:
        return s_den, e_den

    # Preserve strict internal ordering inside each side while allowing parallel tools across sides!
    max_len = max(len(s_num), len(s_den))
    merged: list[list[str]] = []
    seen: set[str] = set()
    for i in range(max_len):
        layer: list[str] = []
        if i < len(s_num):
            for t in s_num[i]:
                if t not in seen:
                    layer.append(t)
                    seen.add(t)
        if i < len(s_den):
            for t in s_den[i]:
                if t not in seen:
                    layer.append(t)
                    seen.add(t)
        if layer:
            merged.append(layer)

    # Deduplicate explanation cards keeping first occurrence while combining reasons
    by_tool: dict[str, dict[str, Any]] = {}
    ordered_tools = [t for layer in merged for t in layer]
    for item in e_num + e_den:
        tid = item["tool_id"]
        if tid not in by_tool:
            by_tool[tid] = dict(item)
        else:
            existing = by_tool[tid]
            if item["reason_ar"] not in existing["reason_ar"]:
                existing["reason_ar"] = existing["reason_ar"] + " " + item["reason_ar"]
                existing["reason_fr"] = existing["reason_fr"] + " " + item["reason_fr"]

    return merged, [by_tool[tid] for tid in ordered_tools if tid in by_tool]


def _extract_from_brick_meta(ex: GeneratedExercise) -> dict[str, Any]:
    bm = ex.brick_meta
    x0 = int(bm["x0"])
    s_num, e_num = _brick_strategy_info(
        bm["num_family"], bm["num_sub_pattern"], bm["num_tags"], x0, "البسط", "numérateur"
    )
    s_den, e_den = _brick_strategy_info(
        bm["den_family"], bm["den_sub_pattern"], bm["den_tags"], x0, "المقام", "dénominateur"
    )
    stages, step_cards = _merge_brick_stages(s_num, e_num, s_den, e_den)
    return _make_strategy(
        stages=stages,
        explanations=step_cards,
        indeterminate_form=ex.indeterminate_form,
    )


def build_strategy_plan(ex: GeneratedExercise) -> dict[str, Any]:
    """Build the exact, unambiguous ordered strategy blueprint for any generated exercise."""
    sp_name = ex.sub_pattern
    fi = ex.indeterminate_form
    pt_kind = ex.point.kind

    # 1. Reciprocal wrapper in composer.py: (1/root_n(P) - 1/L) / D(x)
    if sp_name.startswith("reciprocal_order"):
        parts = sp_name.split("_")
        order_n = int(parts[1].replace("order", ""))
        den_fam = "_".join(parts[3:])
        rad_tool = "conj_2" if order_n == 2 else "conj_n"
        stages_after = [rad_tool]
        cards = [
            _stage_item(
                "common_denom",
                "الخطوة الحاسمة أولاً: توحيد المقامات في البسط لتحويل الفرق إلى كسر واحد.",
                "Étape clé d'abord : réduire le numérateur au même dénominateur.",
            ),
            _stage_item(
                rad_tool,
                f"ثانياً: ضرب البسط والمقام في المرافق من الرتبة {order_n} لإزالة الجذر.",
                f"Ensuite : multiplier par le conjugué d'ordre {order_n} pour éliminer le radical.",
            ),
        ]
        x0 = int(ex.point.value or 0)
        fam_map = {
            "poly": ("poly_factor", "poly_deg2", []),
            "sqrt_conj": ("sqrt_conjugate", "sqrt_minus_const", []),
            "nth_conj": ("nth_root", "root3_minus_const", []),
            "add_zero": ("add_sub_zero", "mixed_roots_2_3", []),
            "subst_root": ("nth_root", "subst_root_4", []),
            "trig": ("trig", "trig_sin_shift", []),
            "ln": ("ln_limits", "ln_vanishing_brick", []),
            "exp": ("exp_limits", "exp_vanishing_brick", []),
        }
        if den_fam in fam_map:
            df, dsp, dtags = fam_map[den_fam]
            sd, ed = _brick_strategy_info(df, dsp, dtags, x0, "المقام", "dénominateur")
            extra_flat = [t for lay in sd for t in lay]
            for t in extra_flat:
                if t not in stages_after:
                    stages_after.append(t)
            for item in ed:
                if not any(c["tool_id"] == item["tool_id"] for c in cards):
                    cards.append(item)
        return _make_strategy(
            stages=[["common_denom"], stages_after],
            explanations=cards,
            indeterminate_form=fi,
        )

    # 1.5. 3-layer Monster Hybrids
    if sp_name == "monster_ln_of_trig":
        return _make_strategy(
            stages=[["usual_lim", "conj_2"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "في البسط تركيب ثلاثي: ln(1+sin(ax))/sin(ax) → 1 ثم sin(ax)/x → a.",
                    "Au numérateur : enchaînement ln(1+u)/u puis sin(ax)/x.",
                ),
                _stage_item(
                    "conj_2",
                    "في المقام: المرافق التربيعي لإظهار العامل x.",
                    "Au dénominateur : conjugué quadratique pour faire apparaître x.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="تحدي ثلاثي الطبقات: اربط ln(1+u) مع sin(ax) والمرافق التربيعي معاً!",
                fr="Monstre 3 couches : combinez ln(1+u), sin(ax) et le conjugué² !",
            ),
        )
    if sp_name == "monster_exp_of_sqrt":
        return _make_strategy(
            stages=[["usual_lim"], ["conj_2", "factor"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "أولاً: إظهار النهاية الأسية (eᵘ−1)/u بوضع u = √P − L → 0.",
                    "D'abord : faire apparaître (eᵘ−1)/u avec u = √P − L → 0.",
                ),
                _stage_item(
                    "conj_2",
                    "ثانياً: المرافق التربيعي على u = √P − L لإظهار العامل (x−x₀).",
                    "Ensuite : conjugué quadratique sur u pour extraire (x−x₀).",
                ),
                _stage_item(
                    "factor",
                    "وتعميل المقام الحدودي بـ (x−x₀) للاختزال النهائي.",
                    "Et factoriser le dénominateur polynomial par (x−x₀).",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="تحدي ثلاثي الطبقات: exp مركّب على جذر تربيعي فوق حدودية!",
                fr="Monstre 3 couches : exp composée sur √ au-dessus d'un polynôme !",
            ),
        )

    # 2. Any brick-assembled fraction (poly_0_0, sqrt_finite, nth_finite, add_zero_mixed, hybrid, ln_taux, exp_taux...)
    if ex.brick_meta:
        return _extract_from_brick_meta(ex)

    # 3. Standalone Poly / Rational
    if sp_name == "poly_double_root":
        return _make_strategy(
            stages=[["factor"]],
            explanations=[
                _stage_item(
                    "factor",
                    "العدد x₀ جذر مزدوج للبسط والمقام: عمّل بـ (x−x₀)² واختزل.",
                    "x₀ est racine double : factoriser numérateur et dénominateur par (x−x₀)².",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخ الجذر المزدوج: بعد أول اختزال بـ (x−x₀) سيبقى الشكل 0/0!",
                fr="Piège racine double : après une 1ère simplification, il reste 0/0 !",
            ),
        )
    if sp_name == "rational_common_denom":
        return _make_strategy(
            stages=[["common_denom"], ["factor"]],
            explanations=[
                _stage_item(
                    "common_denom",
                    "أولاً: توحيد المقامات لدمج الكسرين وإزالة الشكل ∞ − ∞.",
                    "D'abord : réduire au même dénominateur pour lever ∞ − ∞.",
                ),
                _stage_item(
                    "factor",
                    "ثانياً: تعميل البسط واختزال العامل المشترك (x−x₀).",
                    "Ensuite : factoriser le numérateur et simplifier par (x−x₀).",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "poly_inf_inf":
        return _make_strategy(
            stages=[["dominant"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "دالة جذرية عند اللانهاية: خذ خارج الحدين الأكبر درجة (أو عمّل بأكبر قوة).",
                    "Fraction rationnelle en ±∞ : rapport des termes de plus haut degré.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "poly_one_sided_inf":
        return _make_strategy(
            stages=[["direct"]],
            explanations=[
                _stage_item(
                    "direct",
                    "ليس شكلاً غير محدد (k/0)! ادرس إشارة المقام يمين/يسار x₀ لتحديد ±∞.",
                    "Ce n'est pas une FI (k/0) ! Étudier le signe du dénominateur à droite/gauche de x₀.",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخّ: المقام ينعدم والبسط غير منعدم — لا تحاول الاختزال، بل حدد إشارة 0±!",
                fr="Piège : k/0 n'est pas indéterminé — étudiez le signe du dénominateur (0⁺ ou 0⁻) !",
            ),
        )

    # 4. Standalone Sqrt Conjugate
    if sp_name == "sqrt_inf_linear":
        trap = (
            BilingualText(
                ar="فخّ −∞: تذكر أن √(x²) = |x| = −x عندما يؤول x إلى −∞!",
                fr="Piège en −∞ : √(x²) = |x| = −x lorsque x → −∞ !",
            )
            if pt_kind == "-oo"
            else None
        )
        return _make_strategy(
            stages=[["conj_2"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "أولاً: الحدان المهيمنان يلغيان بعضهما (∞ − ∞)، إذن نضرب في المرافق التربيعي.",
                    "D'abord : les termes dominants s'annulent (∞ − ∞), on multiplie par le conjugué.",
                ),
                _stage_item(
                    "dominant",
                    "ثانياً: بعد المرافق، نُعمّل بالحد الأكبر درجة x (مع الانتباه لإشارة |x|).",
                    "Ensuite : factoriser par le terme dominant x (attention au signe de |x|).",
                ),
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )
    if sp_name == "sqrt_inf_sqrt":
        trap = (
            BilingualText(
                ar="فخّ −∞: عند إخراج |x| من المقام، |x| = −x!",
                fr="Piège en −∞ : en sortant |x| du dénominateur, |x| = −x !",
            )
            if pt_kind == "-oo"
            else None
        )
        return _make_strategy(
            stages=[["conj_2"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "أولاً: نفس الحد المهيمن في الجذرين (∞ − ∞) ⇒ نضرب في المرافق التربيعي.",
                    "D'abord : même terme dominant ⇒ multiplier par le conjugué quadratique.",
                ),
                _stage_item(
                    "dominant",
                    "ثانياً: نُعمّل بـ |x| في المقام ونختزل بـ x.",
                    "Ensuite : factoriser par |x| au dénominateur et simplifier par x.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )
    if sp_name == "sqrt_nested_inf":
        return _make_strategy(
            stages=[["conj_2"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "أولاً: نضرب في المرافق التربيعي للتخلص من الجذر الخارجي المتداخل.",
                    "D'abord : conjugué quadratique pour éliminer le radical extérieur.",
                ),
                _stage_item(
                    "dominant",
                    "ثانياً: نُعمّل البسط والمقام بالحد المهيمن √x ونختزل.",
                    "Ensuite : factoriser numérateur et dénominateur par √x.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "sqrt_no_conj_trap":
        return _make_strategy(
            stages=[["dominant"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "لا تستعمل المرافق! المعاملان المهيمنان لا يختزلان، يكفي التعميل بـ x مباشرة.",
                    "Inutile d'utiliser le conjugué ! Les coefficients dominants ne s'annulent pas : factoriser par x.",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخّ المرافق الكاذب: تحقّق دائماً من تساوي المعاملين المهيمنين قبل المرافق!",
                fr="Piège du faux conjugué : vérifiez toujours si les termes dominants s'annulent !",
            ),
        )

    # 5. Standalone N-th Root
    if sp_name == "nth_inf_cube_conj":
        return _make_strategy(
            stages=[["conj_n"], ["dominant"]],
            explanations=[
                _stage_item(
                    "conj_n",
                    "أولاً: المرافق التكعيبي (u³ − v³) لأن الجذر من الرتبة 3.",
                    "D'abord : expression conjuguée d'ordre 3 (u³ − v³).",
                ),
                _stage_item(
                    "dominant",
                    "ثانياً: التعميل بـ x² في البسط والمقام والاختزال.",
                    "Ensuite : factoriser numérateur et dénominateur par x².",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "nth_nested_algebra":
        return _make_strategy(
            stages=[["root_powers"], ["dominant"]],
            explanations=[
                _stage_item(
                    "root_powers",
                    "أولاً: تحويل الجذور المتداخلة إلى قوى كسرية ᵖ√(xʳ ᵍ√xˢ) = x^((rq+s)/pq).",
                    "D'abord : convertir les radicaux imbriqués en puissances rationnelles.",
                ),
                _stage_item(
                    "dominant",
                    "ثانياً: التعميل بأكبر أس كسري والاختزال عند +∞.",
                    "Ensuite : factoriser par la plus grande puissance et conclure en +∞.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 6. Standalone Add/Sub Zero
    if sp_name.startswith("add_zero_inf_"):
        trap = (
            BilingualText(
                ar="فخّ −∞: √(a²x²) = −ax بينما ∛(a³x³) = +ax — أضف واطرح ax بحذر!",
                fr="Piège en −∞ : √(a²x²) = −ax tandis que ∛(a³x³) = +ax !",
            )
            if pt_kind == "-oo"
            else None
        )
        return _make_strategy(
            stages=[["add_zero"], ["conj_2", "conj_n"], ["dominant"]],
            explanations=[
                _stage_item(
                    "add_zero",
                    "أولاً: الجذران مختلفي الرتبة ⇒ أضف واطرح الحد المشترك ax لفصلهما.",
                    "D'abord : radicaux d'ordres différents ⇒ ajouter et retrancher ax.",
                ),
                _stage_item(
                    "conj_2",
                    "ثانياً: مرافق تربيعي على جزء الجذر المربع.",
                    "Ensuite : conjugué quadratique sur le terme en √.",
                ),
                _stage_item(
                    "conj_n",
                    "ومرافق نوني على جزء الجذر من الرتبة 3 أو 4.",
                    "Et conjugué d'ordre n sur le second radical.",
                ),
                _stage_item(
                    "dominant",
                    "ثالثاً: التعميل بالحد الأكبر درجة في كل جزء لحساب النهاية.",
                    "Enfin : factoriser par le terme dominant dans chaque fraction.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )
    if sp_name == "add_zero_oo_times_0":
        return _make_strategy(
            stages=[["add_zero"], ["conj_2", "conj_n"]],
            explanations=[
                _stage_item(
                    "add_zero",
                    "أولاً: أضف واطرح العدد 1 داخل القوسين لفصل الجذرين.",
                    "D'abord : ajouter et retrancher 1 dans la parenthèse pour séparer les radicaux.",
                ),
                _stage_item(
                    "conj_2",
                    "ثانياً: المرافق التربيعي على الجذر المربع (لاختزال x).",
                    "Ensuite : conjugué d'ordre 2 sur la racine carrée.",
                ),
                _stage_item(
                    "conj_n",
                    "والمرافق التكعيبي على الجذر التكعيبي (لاختزال x).",
                    "Et conjugué d'ordre 3 sur la racine cubique.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 7. Trigonometric Limits
    if sp_name.startswith("trig_basic_"):
        return _make_strategy(
            stages=[["usual_lim"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "نهاية مثلثية اعتيادية مباشرة عند 0 (sin/x أو tan/x أو (1−cos)/x²).",
                    "Limite trigonométrique usuelle directe en 0.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_order2_"):
        if "cos_minus_cos" in sp_name:
            return _make_strategy(
                stages=[["add_zero"], ["usual_lim"]],
                alt_dag=[["func_prop"], ["usual_lim"]],
                explanations=[
                    _stage_item(
                        "add_zero",
                        "أولاً: إضافة وطرح 1: cos(ax)−cos(bx) = (1−cos bx)−(1−cos ax) (أو متطابقة مثلثية).",
                        "D'abord : ajouter et retrancher 1 (ou identité trigonométrique cos p − cos q).",
                    ),
                    _stage_item(
                        "usual_lim",
                        "ثانياً: القسمة على x² وتطبيق النهاية الاعتيادية (1−cos u)/u² → 1/2.",
                        "Ensuite : diviser par x² et appliquer (1−cos u)/u² → 1/2.",
                    ),
                ],
                indeterminate_form=fi,
            )
        return _make_strategy(
            stages=[["usual_lim"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "القسمة على x² لإظهار النهايات المثلثية من الرتبة 2.",
                    "Diviser par x² pour faire apparaître les limites usuelles d'ordre 2.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_squeeze_"):
        return _make_strategy(
            stages=[["squeeze"]],
            explanations=[
                _stage_item(
                    "squeeze",
                    "دالة sin أو cos محدودة بين −1 و 1: لا تبحث عن نهايتها بل استعمل مبرهنة التأطير!",
                    "sin/cos est bornée entre −1 et 1 : appliquer le théorème des gendarmes !",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخّ: sin/cos عند ±∞ أو sin(a/x) عند 0 ليسا نهايتين اعتياديتين — بل تأطير!",
                fr="Piège : pas de limite usuelle sin/x ici — encadrement obligatoire !",
            ),
        )
    if sp_name.startswith("trig_recip_inf_"):
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "أولاً: تغيير المتغير t = 1/x → 0 لأن x يؤول إلى ±∞.",
                    "D'abord : poser t = 1/x → 0 car x → ±∞.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: العودة مباشرة إلى النهاية المثلثية الاعتيادية عند t → 0.",
                    "Ensuite : appliquer la limite trigonométrique usuelle en t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_shift_pi_int":
        return _make_strategy(
            stages=[["subst", "factor"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "وضع t = x − x₀ → 0 واستغلال دورية sin/tan.",
                    "Poser t = x − x₀ → 0 et utiliser la périodicité de sin/tan.",
                ),
                _stage_item(
                    "factor",
                    "تعميل المقام بـ (x − x₀).",
                    "Factoriser le dénominateur par (x − x₀).",
                ),
                _stage_item(
                    "usual_lim",
                    "تطبيق النهاية المثلثية الاعتيادية عند t → 0.",
                    "Appliquer la limite usuelle en t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("trig_shift_at_pi", "trig_shift_at_pi_half", "trig_challenge_one_plus_cos_pi"):
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "أولاً: تغيير المتغير t = x − x₀ → 0 للعودة إلى الصفر.",
                    "D'abord : changement de variable t = x − x₀ → 0.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: تطبيق النهاية المثلثية الاعتيادية عند t → 0.",
                    "Ensuite : limite trigonométrique usuelle en t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_challenge_tan_minus_sin":
        return _make_strategy(
            stages=[["factor"], ["usual_lim"]],
            alt_dag=[["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "factor",
                    "أولاً: التعميل بـ tan(ax): tan u − sin u = tan u(1 − cos u) (من الرتبة 3!).",
                    "D'abord : factoriser tan u − sin u = tan u(1 − cos u) (ordre 3 !).",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: القسمة على x³ واستعمال (tan u/u) و ((1−cos u)/u²).",
                    "Ensuite : diviser par x³ et appliquer les limites usuelles.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_challenge_sqrt_one_minus_cos":
        return _make_strategy(
            stages=[["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "func_prop",
                    "أولاً: المتطابقة 1 − cos(ax) = 2sin²(ax/2) لإخراج الجذر بالقيمة المطلقة |sin|!",
                    "D'abord : identité 1 − cos(ax) = 2sin²(ax/2) puis √sin² = |sin| !",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: القسمة على x وتطبيق sin(kx)/x → k.",
                    "Ensuite : diviser par x et appliquer sin(kx)/x → k.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخّ القيمة المطلقة: √(sin² u) = |sin u|، لذا الإشارة تتوقف على x→0⁺ أو x→0⁻!",
                fr="Piège valeur absolue : √(sin² u) = |sin u| selon le signe de x (0⁺ ou 0⁻) !",
            ),
        )
    if sp_name == "trig_challenge_of_sqrt":
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "أولاً: تغيير المتغير t = √x → 0⁺ بحيث x = t².",
                    "D'abord : poser t = √x → 0⁺ donc x = t².",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: تطبيق النهاية المثلثية (1−cos(at))/t² → a²/2.",
                    "Ensuite : appliquer (1−cos(at))/t² → a²/2.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "trig_challenge_over_sqrt_conj":
        return _make_strategy(
            stages=[["conj_2"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "conj_2",
                    "أولاً: الضرب في المرافق التربيعي لإظهار العامل x في المقام.",
                    "D'abord : conjugué quadratique pour faire apparaître x au dénominateur.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: استعمال النهاية المثلثية الاعتيادية sin(ax)/x أو tan(ax)/x.",
                    "Ensuite : appliquer sin(ax)/x ou tan(ax)/x.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_challenge_pi_4_tan"):
        return _make_strategy(
            stages=[["func_prop"]],
            alt_dag=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "func_prop",
                    "كتابة tan x − 1 = (sin x − cos x)/cos x ثم الاختزال مباشرة!",
                    "Écrire tan x − 1 = (sin x − cos x)/cos x puis simplifier directement !",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("trig_challenge_pi_"):
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            alt_dag=[["subst"], ["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "أولاً: تغيير المتغير t = x − زاوية خاصة → 0.",
                    "D'abord : poser t = x − angle usuel → 0.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: تبسيط بصيغ الجمع ثم النهايات الاعتيادية sin t/t و (cos t−1)/t.",
                    "Ensuite : formules d'addition puis limites usuelles en t → 0.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 8. Natural Logarithm Limits
    if sp_name in ("ln_croissance_inf_zero", "ln_zero_plus_basic", "ln_zero_plus_sq"):
        return _make_strategy(
            stages=[["usual_lim"]],
            alt_dag=[["subst"], ["usual_lim"]] if sp_name == "ln_zero_plus_sq" else None,
            explanations=[
                _stage_item(
                    "usual_lim",
                    "استعمال النهاية اللوغاريتمية الأساسية للمقارنة (ln x/xⁿ→0 أو xⁿ ln x→0).",
                    "Limite usuelle de croissance comparée logarithmique.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("ln_croissance_inf_ratio", "ln_inf_minus_inf"):
        return _make_strategy(
            stages=[["dominant"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "أولاً: التعميل بأكبر قوة لـ x.",
                    "D'abord : factoriser par la plus grande puissance de x.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: تطبيق النهاية الأساسية ln(ax+b)/xᵖ → 0.",
                    "Ensuite : utiliser ln(ax+b)/xᵖ → 0.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "ln_ratio_of_logs":
        return _make_strategy(
            stages=[["dominant"], ["func_prop"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "أولاً: التعميل بأكبر قوة لـ x داخل كل لوغاريتم ln.",
                    "D'abord : factoriser par le terme dominant dans chaque ln.",
                ),
                _stage_item(
                    "func_prop",
                    "ثانياً: خاصية ln(A·B) = ln A + ln B ثم الاختزال بـ ln x.",
                    "Ensuite : ln(A·B) = ln A + ln B puis simplification par ln x.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "ln_x_times_diff":
        return _make_strategy(
            stages=[["func_prop"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "func_prop",
                    "أولاً: خاصية ln A − ln B = ln(A/B) لإظهار الشكل ln(1 + u).",
                    "D'abord : propriété ln A − ln B = ln(A/B) pour faire apparaître ln(1 + u).",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: تطبيق النهاية الاعتيادية ln(1+u)/u → 1 عند u → 0.",
                    "Ensuite : appliquer ln(1+u)/u → 1 lorsque u → 0.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 9. Exponential Limits
    if sp_name in ("exp_croissance_pos_inf", "exp_croissance_neg_inf"):
        return _make_strategy(
            stages=[["usual_lim"]],
            explanations=[
                _stage_item(
                    "usual_lim",
                    "تطبيق النهاية الأساسية للدالة الأسية (eˣ/xⁿ→+∞ أو xⁿeˣ→0).",
                    "Croissance comparée exponentielle usuelle.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_rational_+oo":
        return _make_strategy(
            stages=[["dominant"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "عند +∞: تعميل البسط والمقام بأكبر حد أسي e²ˣ (لأن e⁻ˣ → 0).",
                    "En +∞ : factoriser par le terme dominant e²ˣ (car e⁻ˣ → 0).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_rational_-oo":
        return _make_strategy(
            stages=[["direct"]],
            explanations=[
                _stage_item(
                    "direct",
                    "فخّ −∞: تعويض مباشر لأن lim eˣ = 0 عند −∞ (ليس شكلاً غير محدد!).",
                    "Piège en −∞ : substitution directe car eˣ → 0 (pas de FI !).",
                )
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخّ −∞: لا تعمّل بـ e²ˣ عند −∞! تذكّر أن eˣ → 0 مباشرة!",
                fr="Piège en −∞ : inutile de factoriser par e²ˣ ! On a directement eˣ → 0.",
            ),
        )
    if sp_name == "exp_inf_minus_poly":
        return _make_strategy(
            stages=[["dominant"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "أولاً: التعميل بالحد الأسي المهيمن eᵏˣ لإزالة ∞ − ∞.",
                    "D'abord : factoriser par le terme dominant eᵏˣ.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: استعمال النهاية الأساسية xᵖ/eᵏˣ → 0 عند +∞.",
                    "Ensuite : appliquer xᵖ/eᵏˣ → 0 en +∞.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_ln_asymptote_combo":
        return _make_strategy(
            stages=[["dominant"], ["func_prop"]],
            explanations=[
                _stage_item(
                    "dominant",
                    "أولاً: التعميل بـ eᵏˣ داخل اللوغاريتم ln.",
                    "D'abord : factoriser par eᵏˣ à l'intérieur du logarithme.",
                ),
                _stage_item(
                    "func_prop",
                    "ثانياً: خاصية ln(eᵏˣ·U) = kx + ln(U) لاختزال kx مع −kx.",
                    "Ensuite : propriété ln(eᵏˣ·U) = kx + ln(U) pour simplifier kx.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name == "exp_x_times_e_inv_x":
        return _make_strategy(
            stages=[["subst"], ["usual_lim"]],
            explanations=[
                _stage_item(
                    "subst",
                    "أولاً: تغيير المتغير t = 1/x → 0⁺ عند x → +∞.",
                    "D'abord : poser t = 1/x → 0⁺ lorsque x → +∞.",
                ),
                _stage_item(
                    "usual_lim",
                    "ثانياً: استعمال النهاية الاعتيادية (eᵃᵗ − 1)/t → a.",
                    "Ensuite : appliquer (eᵃᵗ − 1)/t → a.",
                ),
            ],
            indeterminate_form=fi,
        )

    # 10. Chapter 2: Sequences
    if sp_name == "seq_lim_rational":
        return _make_strategy(
            stages=[["dominant_n"]],
            explanations=[
                _stage_item(
                    "dominant_n",
                    "نسبة حدوديتين في n عند +∞: خذ خارج الحدين الأكبر درجة.",
                    "Fraction rationnelle en n : quotient des termes dominants.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "seq_lim_geo_power":
        return _make_strategy(
            stages=[["geo_rule"]],
            explanations=[
                _stage_item(
                    "geo_rule",
                    "مقارنة الأساس q بـ 1: إذا |q|<1 فإن qⁿ→0، وإذا q>1 فإن qⁿ→+∞.",
                    "Comparer la raison q à 1 (|q|<1 ⇒ 0, q>1 ⇒ +∞).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "seq_lim_hidden_base_trap":
        return _make_strategy(
            stages=[["power_rewrite"], ["dominant_n"]],
            explanations=[
                _stage_item(
                    "power_rewrite",
                    "أولاً: كشف الفخّ بتوحيد الأساس (مثل 2²ⁿ = 4ⁿ وتفكيك pⁿ⁺ᵏ).",
                    "D'abord : déjouer le piège en réécrivant 2²ⁿ = 4ⁿ et pⁿ⁺ᵏ.",
                ),
                _stage_item(
                    "dominant_n",
                    "ثانياً: التعميل بالأساس الأكبر pⁿ عند +∞.",
                    "Ensuite : factoriser par la base dominante pⁿ.",
                ),
            ],
            indeterminate_form=fi,
            trap_note=BilingualText(
                ar="فخّ الأساس المخفي: قارن 2²ⁿ بـ 4ⁿ قبل أن تحكم على الأساس الأكبر!",
                fr="Piège de base cachée : écrivez 2²ⁿ = 4ⁿ avant de factoriser !",
            ),
        )
    if sp_name == "seq_lim_dominant_exp":
        has_shift = "^{n+" in ex.expr_latex or "^{n-" in ex.expr_latex
        if has_shift:
            return _make_strategy(
                stages=[["power_rewrite"], ["dominant_n"]],
                explanations=[
                    _stage_item(
                        "power_rewrite",
                        "أولاً: تفكيك القوى المزاحة pⁿ⁺ᵏ = pᵏ·pⁿ.",
                        "D'abord : décomposer les puissances pⁿ⁺ᵏ = pᵏ·pⁿ.",
                    ),
                    _stage_item(
                        "dominant_n",
                        "ثانياً: التعميل بأكبر أساس أسي pⁿ.",
                        "Ensuite : factoriser par la plus grande base pⁿ.",
                    ),
                ],
                indeterminate_form=fi,
            )
        return _make_strategy(
            stages=[["dominant_n"]],
            explanations=[
                _stage_item(
                    "dominant_n",
                    "التعميل بأكبر أساس أسي pⁿ في البسط والمقام.",
                    "Factoriser par la base dominante pⁿ.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name == "seq_lim_squeeze":
        return _make_strategy(
            stages=[["squeeze_n"]],
            explanations=[
                _stage_item(
                    "squeeze_n",
                    "حصر الحد المتذبذب بين −1 و 1 وتطبيق مبرهنة الحصر.",
                    "Encadrer le terme oscillant entre −1 et 1 (gendarmes).",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name.startswith("seq_lim_comp_"):
        return _make_strategy(
            stages=[["dominant_n"], ["continuity_comp"]],
            explanations=[
                _stage_item(
                    "dominant_n",
                    "أولاً: التعميل بـ pⁿ لحساب نهاية المتتالية الداخلية.",
                    "D'abord : factoriser par pⁿ pour trouver la limite intérieure.",
                ),
                _stage_item(
                    "continuity_comp",
                    "ثانياً: تمرير النهاية عبر اتصال الدالة الخارجية.",
                    "Ensuite : conclure par continuité de la fonction extérieure.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_ag_ratio", "seq_ag_v0", "seq_homo_geo_ratio", "seq_homo_arith_diff"):
        return _make_strategy(
            stages=[["aux_seq"]],
            explanations=[
                _stage_item(
                    "aux_seq",
                    "العمل على المتتالية المساعدة (vₙ) لتحديد أساسها أو حدها الأول v₀.",
                    "Étudier la suite auxiliaire (vₙ) pour trouver sa raison ou v₀.",
                )
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_ag_general_un", "seq_ag_sum_vn", "seq_homo_geo_isolate", "seq_homo_arith_isolate"):
        return _make_strategy(
            stages=[["aux_seq"], ["isolate_un"]],
            explanations=[
                _stage_item(
                    "aux_seq",
                    "أولاً: تحديد عناصر (vₙ) الهندسية أو الحسابية وكتابتها بدلالة n.",
                    "D'abord : exprimer la suite auxiliaire (vₙ) en fonction de n.",
                ),
                _stage_item(
                    "isolate_un",
                    "ثانياً: عزل uₙ بدلالة vₙ (أو تطبيق صيغة المجموع Sₙ).",
                    "Ensuite : isoler uₙ en fonction de n (ou calculer la somme Sₙ).",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_ag_limit", "seq_homo_geo_limit"):
        return _make_strategy(
            stages=[["aux_seq"], ["isolate_un"], ["geo_rule"]],
            explanations=[
                _stage_item(
                    "aux_seq",
                    "أولاً: إيجاد أساس وحدّ أول (vₙ) الهندسية.",
                    "D'abord : trouver la raison et le premier terme de (vₙ).",
                ),
                _stage_item(
                    "isolate_un",
                    "ثانياً: كتابة uₙ بدلالة vₙ.",
                    "Ensuite : exprimer uₙ en fonction de vₙ.",
                ),
                _stage_item(
                    "geo_rule",
                    "ثالثاً: مقارنة الأساس q بـ 1 لاستنتاج نهاية qⁿ ثم نهاية uₙ.",
                    "Enfin : utiliser la règle sur qⁿ pour déduire la limite de uₙ.",
                ),
            ],
            indeterminate_form=fi,
        )
    if sp_name in ("seq_fp_sqrt", "seq_fp_interval_trap", "seq_fp_threshold_rank"):
        trap = (
            BilingualText(
                ar="فخّ المجال: للمعادلة f(l)=l جذران — احتفظ بالحل المنتمي للمجال فقط!",
                fr="Piège d'intervalle : f(l)=l a deux racines — gardez celle dans I !",
            )
            if sp_name == "seq_fp_interval_trap"
            else None
        )
        return _make_strategy(
            stages=[["fixed_point"]],
            explanations=[
                _stage_item(
                    "fixed_point",
                    "حل المعادلة f(l)=l في المجال I (أو حل المتراجحة لإيجاد الرتبة n₀).",
                    "Résoudre f(l)=l dans I (ou résoudre l'inéquation pour trouver n₀).",
                )
            ],
            indeterminate_form=fi,
            trap_note=trap,
        )

    raise ValueError(f"Unhandled sub_pattern for strategy extraction: {sp_name} (tech={ex.technique.value})")


def _check_against_dag(
    submitted: list[str],
    stages: list[list[str]],
) -> tuple[bool, bool, tuple[str, str] | None]:
    """Check submitted sequence against a stage DAG.

    Returns (matches_set, matches_order, violated_pair_if_any).
    """
    required = {t for st in stages for t in st}
    sub_set = set(submitted)
    if sub_set != required:
        return False, False, None

    pos = {t: idx for idx, t in enumerate(submitted)}
    for i in range(len(stages)):
        for j in range(i + 1, len(stages)):
            for earlier in stages[i]:
                for later in stages[j]:
                    if pos[earlier] > pos[later]:
                        return True, False, (earlier, later)
    return True, True, None


def grade_strategy_answer(
    submitted_tools: list[str],
    strategy: dict[str, Any],
) -> dict[str, Any]:
    """Grade the student's ordered mental strategy plan against the exact DAG blueprint."""
    # Deduplicate preserving order
    clean: list[str] = []
    for raw in submitted_tools:
        tid = str(raw).strip()
        if tid and tid not in clean:
            clean.append(tid)

    if not clean:
        return {
            "valid_syntax": False,
            "is_correct": False,
            "status": "empty",
            "submitted": [],
            "canonical_order": strategy["canonical_order"],
            "message": {
                "ar": "اختر أداة واحدة على الأقل قبل التحقق.",
                "fr": "Sélectionnez au moins un outil avant de vérifier.",
            },
        }

    primary_stages: list[list[str]] = strategy["stages"]
    alt_dags: list[list[list[str]]] = strategy.get("alt_stages") or []
    canonical: list[str] = strategy["canonical_order"]
    required_set = {t for st in primary_stages for t in st}

    # Exact canonical match?
    if clean == canonical:
        return {
            "valid_syntax": True,
            "is_correct": True,
            "status": "exact",
            "submitted": clean,
            "canonical_order": canonical,
            "message": {
                "ar": "ممتاز! الخطة والترتيب صحيحان 100%.",
                "fr": "Excellent ! Stratégie et ordre parfaits à 100%.",
            },
        }

    # Valid alternative topological order of primary DAG?
    matches_set, matches_order, violated = _check_against_dag(clean, primary_stages)
    if matches_set and matches_order:
        canon_ar = " ← ".join(ALL_TOOLS_BY_ID[t].short_ar for t in canonical)
        canon_fr = " → ".join(ALL_TOOLS_BY_ID[t].short_fr for t in canonical)
        return {
            "valid_syntax": True,
            "is_correct": True,
            "status": "exact_alt",
            "submitted": clean,
            "canonical_order": canonical,
            "message": {
                "ar": f"صحيح تماماً! كلا الترتيبين سليم رياضياً (الأشيع: {canon_ar}).",
                "fr": f"Exact ! Les deux ordres sont valides (usuel : {canon_fr}).",
            },
        }

    # Valid alternative textbook derivation DAG?
    for alt in alt_dags:
        a_set, a_ord, _ = _check_against_dag(clean, alt)
        if a_set and a_ord:
            return {
                "valid_syntax": True,
                "is_correct": True,
                "status": "exact_alt",
                "submitted": clean,
                "canonical_order": canonical,
                "message": {
                    "ar": "صحيح! هذه طريقة بديلة سليمة رياضياً.",
                    "fr": "Exact ! Cette méthode alternative est tout à fait valide.",
                },
            }

    # Right tools, WRONG order!
    if matches_set and not matches_order and violated is not None:
        first_id, second_id = violated
        f_tool = ALL_TOOLS_BY_ID[first_id]
        s_tool = ALL_TOOLS_BY_ID[second_id]
        return {
            "valid_syntax": True,
            "is_correct": False,
            "status": "wrong_order",
            "submitted": clean,
            "canonical_order": canonical,
            "order_violation": [first_id, second_id],
            "confusion_pairs": [],
            "message": {
                "ar": f"الأدوات صحيحة! لكن الترتيب خاطئ: يجب تطبيق «{f_tool.short_ar}» قبل «{s_tool.short_ar}».",
                "fr": f"Bons outils ! Mais l'ordre est incorrect : appliquez « {f_tool.short_fr} » avant « {s_tool.short_fr} ».",
            },
        }

    # Also check wrong order against alt DAG
    for alt in alt_dags:
        a_set, a_ord, a_viol = _check_against_dag(clean, alt)
        if a_set and not a_ord and a_viol is not None:
            f_tool = ALL_TOOLS_BY_ID[a_viol[0]]
            s_tool = ALL_TOOLS_BY_ID[a_viol[1]]
            return {
                "valid_syntax": True,
                "is_correct": False,
                "status": "wrong_order",
                "submitted": clean,
                "canonical_order": canonical,
                "order_violation": [a_viol[0], a_viol[1]],
                "confusion_pairs": [],
                "message": {
                    "ar": f"الأدوات صحيحة! لكن الترتيب خاطئ: يجب تطبيق «{f_tool.short_ar}» قبل «{s_tool.short_ar}».",
                    "fr": f"Bons outils ! Mais l'ordre est incorrect : appliquez « {f_tool.short_fr} » avant « {s_tool.short_fr} ».",
                },
            }

    # Wrong tool set — non-spoiling diagnostic hint!
    missing = sorted(required_set - set(clean))
    extra = sorted(set(clean) - required_set)
    has_trap = strategy.get("trap_note") is not None

    confusion_pairs: list[list[str]] = []
    if missing and extra:
        for i in range(max(len(missing), len(extra))):
            e_t = missing[min(i, len(missing) - 1)]
            c_t = extra[min(i, len(extra) - 1)]
            confusion_pairs.append([e_t, c_t])
    elif missing:
        for e_t in missing:
            confusion_pairs.append([e_t, "__missed__"])
    elif extra:
        for c_t in extra:
            confusion_pairs.append(["__none__", c_t])

    if missing and not extra:
        msg_ar = f"اختيار جيد كالبداية، لكن ينقصك {len(missing)} {'أداة' if len(missing) == 1 else 'أدوات'} لإكمال الخطة."
        msg_fr = f"Bon début, mais il manque {len(missing)} outil{'s' if len(missing) > 1 else ''} pour compléter le plan."
        status = "missing"
    elif extra and not missing:
        trap_ar = " (تحقق: قد يكون هذا فخّاً!)" if has_trap else ""
        trap_fr = " (Vérifiez : piège possible !)" if has_trap else ""
        msg_ar = f"أضفت {len(extra)} {'أداة' if len(extra) == 1 else 'أدوات'} غير لازمة هنا{trap_ar}."
        msg_fr = f"Vous avez ajouté {len(extra)} outil{'s' if len(extra) > 1 else ''} inutile{'s' if len(extra) > 1 else ''}{trap_fr}."
        status = "extra"
    else:
        trap_ar = " انتبه جيداً للشكل غير المحدد والفخاخ!" if has_trap else ""
        trap_fr = " Vérifiez bien la forme indéterminée et les pièges !" if has_trap else ""
        msg_ar = f"الخطة غير مطابقة (أداة غير مناسبة وأداة ناقصة).{trap_ar}"
        msg_fr = f"Plan incorrect (outil inadapté et outil manquant).{trap_fr}"
        status = "wrong_tools"

    return {
        "valid_syntax": True,
        "is_correct": False,
        "status": status,
        "submitted": clean,
        "canonical_order": canonical,
        "order_violation": None,
        "confusion_pairs": confusion_pairs,
        "message": {
            "ar": msg_ar,
            "fr": msg_fr,
        },
    }
