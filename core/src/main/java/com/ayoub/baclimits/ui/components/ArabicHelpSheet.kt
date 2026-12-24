package com.ayoub.baclimits.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayoub.baclimits.ui.screens.parseAccentColor
import com.ayoub.baclimits.ui.theme.OledColors

data class ArabicButtonHelp(
    val id: String,
    val englishTitle: String,
    val arabicTitle: String,
    val whenToUse: String,
    val example: String,
    val trapNote: String = "",
    val accentHex: String = "#3B82F6"
)

object ArabicHelpCatalog {

    private val ENTRIES: Map<String, ArabicButtonHelp> = mapOf(
        // ==================== 12 LIMITS STRATEGY TOOLS ====================
        "direct" to ArabicButtonHelp(
            id = "direct",
            englishTitle = "Direct / Sign",
            arabicTitle = "تعويض مباشر / دراسة الإشارة (k/0±)",
            whenToUse = "عندما تعوّض مباشرةً ولا يظهر شكل غير محدد! أي تحصل على عدد، أو e⁻∞ = 0، أو عدد غير منعدم على صفر (k / 0±) حيث يكفي فقط تحديد إشارة المقام.",
            example = "lim (x→−∞) (eˣ + 1)/(eˣ − 2) = (0+1)/(0−2) = −1/2  |  أو lim (x→1⁺) 3/(x−1) = 3/0⁺ = +∞.",
            trapNote = "لا تتسرع باختيار Factor أو Dominant Term قبل أن تتأكد بالتعويض الذهني أن هناك فعلاً شكلاً غير محدد (0/0 أو ∞/∞ أو ∞−∞ أو 0·∞).",
            accentHex = "#4ADE80"
        ),
        "factor" to ArabicButtonHelp(
            id = "factor",
            englishTitle = "Factor",
            arabicTitle = "التعميل والاختزال",
            whenToUse = "عندما تكون النهاية عند عدد x₀ وتظهر 0/0 بسبب انعدام البسط والمقام في x₀ (حدودية ÷ حدودية، أو جذر مزدوج، أو تعميل مثلثي مثل tan u(1−cos u)). كما يُستعمل أحياناً بعد المرافق لإظهار (x−x₀) واختزاله.",
            example = "lim (x→1) (x²−1)/(x−1) = (x−1)(x+1)/(x−1) → اختزل (x−1).",
            trapNote = "لا تخلطه مع Dominant: عند x → ±∞ نختار Dominant (أكبر حد)، أما عند عدد x → x₀ نختار Factor (التعميل بـ x−x₀).",
            accentHex = "#3B82F6"
        ),
        "dominant" to ArabicButtonHelp(
            id = "dominant",
            englishTitle = "Dominant",
            arabicTitle = "التعميل بأكبر حد (عند ±∞)",
            whenToUse = "عندما يؤول x إلى +∞ أو −∞ ويظهر ∞/∞ أو ∞−∞، وتكون معاملات الحدين الأكبر غير متساوية (لا يلغي أحدهما الآخر). نُعمّل بأعلى قوة لـ x أو eˣ أو نقسم الحدين الأكبر درجة.",
            example = "lim (x→+∞) (x²+x−5)/(x²−x−2) → أخرج x² فوق وتحت ← 1  |  وكذلك √(4x²+1) − x عند +∞ (2 ≠ 1).",
            trapNote = "انتبه لفخين: (1) عند −∞ فإن √(x²) = |x| = −x وليس +x! (2) إذا ألغى الحدان الأكبر بعضهما (مثل √(x²+x) − x عند +∞: 1−1=0) استعمل Conjugate² وليس Dominant مباشرة.",
            accentHex = "#38BDF8"
        ),
        "conj_2" to ArabicButtonHelp(
            id = "conj_2",
            englishTitle = "Conjugate²",
            arabicTitle = "المرافق التربيعي (الرتبة 2)",
            whenToUse = "عندما يظهر فرق يحتوي جذراً تربيعياً (√u − √v أو √u − v أو √u + v) وتكون هناك حالة عدم تحديد حقيقية (0/0 عند x₀، أو ∞−∞ عند ±∞ بحيث يلغي الحدان الأكبر بعضهما مثل √(4x²+3x) − 2x).",
            example = "lim (x→+∞) (√(x²+6x) − x) → اضرب البسط والمقام في (√(x²+6x) + x).",
            trapNote = "فخ كلاسيكي: إذا كان √(4x²+1) − x عند +∞ فالمعاملان (2 و1) مختلفان ⇒ لا حاجة للمرافق، استعمل Dominant مباشرة! وإذا كان الجذر داخل كسر مقلوب، استعمل Common Denom قبل Conjugate².",
            accentHex = "#2DD4BF"
        ),
        "conj_n" to ArabicButtonHelp(
            id = "conj_n",
            englishTitle = "Conjugateⁿ",
            arabicTitle = "مرافق الجذر النوني (الرتبة 3 أو 4)",
            whenToUse = "عندما ترى جذراً تكعيبياً ∛ أو من الرتبة الرابعة ∜ ضمن فرق (∛u − v أو ∛u − ∛v) يسبّب 0/0 أو ∞−∞. نستعمل المتطابقة a³−b³ أو a⁴−b⁴.",
            example = "lim (x→1) (∛x − 1)/(x−1) → اضرب في (∛x² + ∛x + 1).",
            trapNote = "إذا اجتمع جذران من رتبتين مختلفتين (مثلاً ∛u − √v) فالمرافق المباشر لا يصلح — ابدأ بـ ± Pivot (إضافة وطرح حد وسيط) أولاً ثم طبّق Conjugateⁿ وConjugate²!",
            accentHex = "#A78BFA"
        ),
        "common_denom" to ArabicButtonHelp(
            id = "common_denom",
            englishTitle = "Common Denom",
            arabicTitle = "توحيد المقامات",
            whenToUse = "عندما ترى فرق كسرين (1/A − 1/B) يعطي ∞−∞، أو بسطاً يحتوي كسوراً مركبة مثل (1/√x − 1/a)/(x−a²). يجب توحيد المقامات أولاً قبل المرافق أو التعميل!",
            example = "lim (x→0) (1/x − 1/sin x) → وحّد المقام ← (sin x − x)/(x sin x).",
            trapNote = "الترتيب إلزامي في غالبية هذه الحالات: Common Denom يأتي أولاً قبل Conjugate² أو Factor.",
            accentHex = "#F472B6"
        ),
        "add_zero" to ArabicButtonHelp(
            id = "add_zero",
            englishTitle = "± Pivot",
            arabicTitle = "إضافة وطرح الصفر (حد وسيط ±L أو ±ax)",
            whenToUse = "في حالتين رئيسيتين: (1) مجموع/فرق جذرين من رتبتين مختلفتين (مثلاً ∛u − √v)، نضيف ونطرح قيمتهما المشتركة L عند x₀ (أو ±ax عند ±∞). (2) تفكيك جداء يسبّب 0/0 مثل (u·v − L₁L₂) بإضافة وطرح L₁·v.",
            example = "lim (x→1) (∛x − √x)/(x−1) = ((∛x − 1) − (√x − 1))/(x−1)  ← ثم Conjugateⁿ وConjugate².",
            trapNote = "الترتيب إلزامي: ± Pivot دائماً يسبق المرافق! لا تستعمله إذا كان الجذران من نفس الرتبة (مرافق مباشر).",
            accentHex = "#FBBF24"
        ),
        "subst" to ArabicButtonHelp(
            id = "subst",
            englishTitle = "Variable t",
            arabicTitle = "تغيير المتغير (t = ...)",
            whenToUse = "عندما يكون الوسيط داخل sin أو ln أو exp أو الجذر ليس x البسيط (مثلاً x − x₀، أو 1/x، أو ᵏ√x)، فتضع t لتعود إلى نهاية اعتيادية عند 0 أو +∞.",
            example = "lim (x→1) sin(x−1)/(x²−1) ← ضع t = x−1 (فيؤول t → 0)  |  أو t = −x عند −∞ لتفادي فخ الإشارة.",
            trapNote = "لا تنسَ تغيير نقطة الأيلولة مع المتغير (إذا x → +∞ وt = 1/x فإن t → 0⁺).",
            accentHex = "#FB923C"
        ),
        "root_powers" to ArabicButtonHelp(
            id = "root_powers",
            englishTitle = "Root Powers",
            arabicTitle = "القوى الكسرية للجذور",
            whenToUse = "عندما تجد جذوراً متداخلة مثل √(∛x) = x^(1/6) أو قوى مختلفة للجذر على نفس x (مثل ∛(x²)/√x). نحولها لقوى كسرية لنجمع الأسس أو نعمّل بأكبر أس.",
            example = "∛(x²) = x^(2/3)، وعند +∞: √x · ∛x = x^(1/2 + 1/3) = x^(5/6).",
            trapNote = "استعمله قبل Dominant أو Factor عند وجود جذور متداخلة، وتأكد أن الأساس x موجب قبل التبسيط.",
            accentHex = "#C084FC"
        ),
        "usual_lim" to ArabicButtonHelp(
            id = "usual_lim",
            englishTitle = "Standard Lim",
            arabicTitle = "النهايات الاعتيادية (sin, cos, tan, ln, exp)",
            whenToUse = "بعد تهيئة الشكل (أو مباشرةً)، عندما تظهر إحدى النهايات المرجعية: sin(u)/u → 1، tan(u)/u → 1، (1−cos u)/u² → 1/2، ln(1+u)/u → 1، ln(x)/xᵖ → 0، xᵖ·ln x → 0، eˣ/xᵖ → +∞، (eᵘ−1)/u → 1، xᵖ·eˣ → 0 عند −∞.",
            example = "lim (x→0) sin(3x)/(2x) = (3/2) · sin(3x)/(3x) → 3/2.",
            trapNote = "فخ شهير: عند x → ±∞ فإن sin(x)/x ليست 1! لأن sin(x) محدودة في [−1,1] ⇒ استعمل Squeeze وليس Standard Lim!",
            accentHex = "#60A5FA"
        ),
        "func_prop" to ArabicButtonHelp(
            id = "func_prop",
            englishTitle = "Property",
            arabicTitle = "خواص الدالة أو متطابقة مثلثية",
            whenToUse = "عندما تحتاج لتفكيك أو دمج الصيغة قبل النهاية الاعتيادية: ln(A/B) = ln A − ln B، ln(xᵏ) = k ln x، eᵃ⁺ᵇ = eᵃeᵇ، تعميل eᵏˣ داخل ln، أو متطابقات 1−cos u = 2sin²(u/2) و tan u = sin u / cos u.",
            example = "ln(e²ˣ + 1) − 2x = ln(e²ˣ(1 + e⁻²ˣ)) − 2x = ln(1 + e⁻²ˣ) → 0.",
            trapNote = "في tan x − sin x استعمل Property لتحويل tan x إلى sin x / cos x ثم عمّل بـ sin x.",
            accentHex = "#34D399"
        ),
        "squeeze" to ArabicButtonHelp(
            id = "squeeze",
            englishTitle = "Squeeze",
            arabicTitle = "مبرهنة التأطير / المقارنة (Gendarmes)",
            whenToUse = "عندما ترى sin(…) أو cos(…) (أو (−1)ⁿ في المتتاليات) مع x → ±∞ حيث تتذبذب الدالة ولا تملك نهاية ولكنها محدودة بين −1 و 1!",
            example = "lim (x→+∞) (x + sin x)/(2x − 1)  ← نؤطر: −1 ≤ sin x ≤ 1 ثم نقسم على المقام الموجب.",
            trapNote = "لا تخلطه مع Standard Lim: إذا كانت sin(x) مضروبة/مجموعة مع x عند ±∞ فالحل Squeeze دائماً (وليس sin(x)/x = 1).",
            accentHex = "#F87171"
        ),

        // ==================== 8 SEQUENCES STRATEGY TOOLS ====================
        "power_rewrite" to ArabicButtonHelp(
            id = "power_rewrite",
            englishTitle = "Power Base",
            arabicTitle = "تفكيك الأس أو توحيد الأساس",
            whenToUse = "عندما تجد أُسّاً مُزاحاً مثل 3ⁿ⁺² = 9·3ⁿ أو أساساً مخفياً مثل 2²ⁿ = 4ⁿ أو 3²ⁿ = 9ⁿ. يجب توحيد كل القوى للأس n قبل معرفة أكبر أساس!",
            example = "(2²ⁿ + 3ⁿ)/(4ⁿ − 1) = (4ⁿ + 3ⁿ)/(4ⁿ − 1)  ← هنا الأكبر هو 4ⁿ وليس 3ⁿ!",
            trapNote = "فخ الامتحان: لا تقارن 2²ⁿ مع 3ⁿ قبل تحويلها إلى 4ⁿ!",
            accentHex = "#FB923C"
        ),
        "dominant_n" to ArabicButtonHelp(
            id = "dominant_n",
            englishTitle = "Dominant n",
            arabicTitle = "التعميل بأكبر حد / أكبر أساس (n → +∞)",
            whenToUse = "بعد توحيد الأساسات، عمّل بأكبر قوة لـ n (للحدوديات) أو بأكبر أساس أسي pⁿ (للهندسيات مثل 5ⁿ أمام 3ⁿ).",
            example = "(5ⁿ − 2ⁿ)/(5ⁿ + 4ⁿ) = (1 − (2/5)ⁿ)/(1 + (4/5)ⁿ).",
            trapNote = "إذا ظهر 2²ⁿ فاستعمل Power Base قبل Dominant n.",
            accentHex = "#38BDF8"
        ),
        "geo_rule" to ArabicButtonHelp(
            id = "geo_rule",
            englishTitle = "Rule qⁿ",
            arabicTitle = "قاعدة نهاية المتتالية الهندسية qⁿ",
            whenToUse = "لتحديد نهاية كل qⁿ بعد التعميل: إذا كان |q| < 1 فإن qⁿ → 0، إذا كان q > 1 فإن qⁿ → +∞، وإذا q = 1 فهي 1.",
            example = "(3/5)ⁿ → 0 لأن |3/5| < 1  |  بينما (5/3)ⁿ → +∞ لأن 5/3 > 1.",
            trapNote = "إذا كان q ≤ −1 فلا تملك qⁿ نهاية — استعمل Squeeze إن قُسمت على n.",
            accentHex = "#4ADE80"
        ),
        "squeeze_n" to ArabicButtonHelp(
            id = "squeeze_n",
            englishTitle = "Squeeze",
            arabicTitle = "التأطير للمتتاليات (n → +∞)",
            whenToUse = "عندما يظهر (−1)ⁿ أو cos(n) أو sin(n) داخل كسر أو مجموع يؤول فيه المقام إلى +∞.",
            example = "−1 ≤ (−1)ⁿ ≤ 1 ⇒ −1/n ≤ (−1)ⁿ/n ≤ 1/n ⇒ النهاية 0.",
            trapNote = "لا يمكن القول إن (−1)ⁿ تملك نهاية لوحدها — يجب تأطيرها!",
            accentHex = "#F87171"
        ),
        "continuity_comp" to ArabicButtonHelp(
            id = "continuity_comp",
            englishTitle = "Continuity",
            arabicTitle = "اتصال دالة (vₙ = f(uₙ))",
            whenToUse = "عندما تكون المتتالية على شكل دالة متصلة مركّبة على uₙ (مثل ln(uₙ)، e^(uₙ)، √(uₙ)): نحسب نهاية uₙ أولاً ثم نمررها عبر f لأنها متصلة.",
            example = "إذا uₙ → e² فإن ln(uₙ) → ln(e²) = 2.",
            trapNote = "تأكد أن نهاية uₙ تنتمي إلى مجموعة تعريف الدالة المتصلة f.",
            accentHex = "#A78BFA"
        ),
        "aux_seq" to ArabicButtonHelp(
            id = "aux_seq",
            englishTitle = "Aux Seq vₙ",
            arabicTitle = "المتتالية المساعدة (vₙ)",
            whenToUse = "في المتتاليات الترجعية (التآلفية uₙ₊₁ = auₙ + b أو الكسرية uₙ₊₁ = (auₙ+b)/(cuₙ+d)) لإثبات أن (vₙ) هندسية أو حسابية وتحديد أساسها وحدها الأول v₀.",
            example = "vₙ = uₙ − α ⇒ نحسب vₙ₊₁ بدلالة vₙ لنجد vₙ₊₁ = q·vₙ.",
            trapNote = "هذه الخطوة تأتي أولاً قبل Isolate uₙ / Sum.",
            accentHex = "#2DD4BF"
        ),
        "isolate_un" to ArabicButtonHelp(
            id = "isolate_un",
            englishTitle = "uₙ / Sum Sₙ",
            arabicTitle = "عزل uₙ بدلالة n أو حساب المجموع Sₙ",
            whenToUse = "بعد تحديد صيغة vₙ بدلالة n، نعزل uₙ بدلالة n (أو نستعمل صيغة مجموع حدود هندسية/حسابية لحساب Sₙ) ثم نأخذ النهاية.",
            example = "vₙ = (uₙ−1)/(uₙ+2) ⇒ uₙ = (1 + 2vₙ)/(1 − vₙ).",
            trapNote = "انتبه لإشارة الضرب/القسمة عند عزل uₙ من كسر homographic.",
            accentHex = "#FBBF24"
        ),
        "fixed_point" to ArabicButtonHelp(
            id = "fixed_point",
            englishTitle = "f(l)=l / n₀",
            arabicTitle = "النقطة الصامدة f(l) = l أو الرتبة n₀",
            whenToUse = "إذا كانت (uₙ) متقاربة ونهايتها l تنتمي لمجال مغلق I فتحقق المعادلة f(l) = l. ولحساب أصغر رتبة n₀ نطبق ln لحل متراجحة قوى.",
            example = "f(l) = l تعطي حلين: نقبل فقط الحل الموجود داخل المجال I!",
            trapNote = "فخ شهير: لا تأخذ الحل الموجود خارج مجال الاستقرار I حتى لو حل المعادلة f(l)=l!",
            accentHex = "#3B82F6"
        ),

        // ==================== LAB SANDBOX ACTION BUTTONS ====================
        "lab_factor" to ArabicButtonHelp(
            id = "lab_factor",
            englishTitle = "Factor",
            arabicTitle = "تعميل يدوي / إخراج عامل",
            whenToUse = "لاختيار مكان التعميل بنفسك (البسط أو المقام أو الكل) وتحديد العامل بالضبط: تعميل كامل لـ 0/0، أو إخراج (x−x₀)، أو x²، أو تجربة عامل خاطئ لرؤية النتيجة أمامك!",
            example = "في (x²−1)/(x−1) عند 1: اختر Numerator ثم Full SymPy Factor ← ثم Cancel.",
            trapNote = "لإخراج أكبر حد من البسط والمقام بضغطة واحدة عند ±∞، زر Dominant Term أسرع.",
            accentHex = "#3B82F6"
        ),
        "lab_dominant" to ArabicButtonHelp(
            id = "lab_dominant",
            englishTitle = "Dominant Term",
            arabicTitle = "إخراج أكبر حد تلقائياً (بضغطة واحدة)",
            whenToUse = "عندما ترى ∞/∞ أو ∞−∞ (حدوديات، أو eᵏˣ، أو pⁿ عند +∞ / −∞). يكتشف تلقائياً أعلى درجة في البسط والمقام (حتى x⁴+!) ويُخرجها دون نشر الأقواس.",
            example = "(x²+x−5)/(x²−x−2) عند +∞ ← Dominant Term يخرج x² فوق وتحت ← ثم اضغط Cancel ← ثم Evaluate!",
            trapNote = "لا تستعمله عندما تلغي الحدود المهيمنة بعضها (مثل √(x²+x)−x عند +∞) — هناك تحتاج Conjugate².",
            accentHex = "#38BDF8"
        ),
        "lab_cancel" to ArabicButtonHelp(
            id = "lab_cancel",
            englishTitle = "Cancel",
            arabicTitle = "اختزال العامل المشترك بين البسط والمقام",
            whenToUse = "مباشرةً بعد Factor أو Dominant Term أو Conjugate² عندما ترى نفس العامل ظاهراً في البسط والمقام (مثل x² مع x²، أو x−1 مع x−1). يختزل بدون إعادة نشر الأقواس!",
            example = "x²(1 + 1/x) / (x²(1 − 1/x)) ← اضغط Cancel ← (1 + 1/x)/(1 − 1/x).",
            trapNote = "إذا لم يظهر عامل مشترك بعد، اضغط Factor أو Dominant Term أولاً.",
            accentHex = "#4ADE80"
        ),
        "lab_simplify" to ArabicButtonHelp(
            id = "lab_simplify",
            englishTitle = "Simplify",
            arabicTitle = "تبسيط وتنظيف الصيغة",
            whenToUse = "بعد خطوات متتالية أو تجربة خاطئة عندما تصبح الصيغة مزدحمة بالكسور أو الجذور وتريد أن ينظفها SymPy جبرياً.",
            example = "تبسيط ناتج Expand أو ناتج فرق كسور معقدة.",
            trapNote = "في حالات أكبر حد (Dominant Term)، تجنّب Simplify حتى لا يعيد نشر الأقواس قبل أن تختزل بـ Cancel وتقيّم.",
            accentHex = "#93C5FD"
        ),
        "lab_conj_2" to ArabicButtonHelp(
            id = "lab_conj_2",
            englishTitle = "Conjugate²",
            arabicTitle = "الضرب في المرافق التربيعي (صح أو فخ!)",
            whenToUse = "عندما يكون الزر مفعّلاً (أي يوجد جذر تربيعي √ في مجموع/فرق). يعرض لك المرافق الصحيح (إشارة معاكسة) وأيضاً الإشارة الخاطئة لتجربها بنفسك وتفهم لماذا يتضخم الجذر!",
            example = "√(x²+6x) − x ← اختر الإشارة المعاكسة √(x²+6x) + x للتخلص من الجذر.",
            trapNote = "بعد ضرب المرافق في الكسر، قد تحتاج Expand أو Cancel لإزالة العامل الصفري.",
            accentHex = "#2DD4BF"
        ),
        "lab_conj_n" to ArabicButtonHelp(
            id = "lab_conj_n",
            englishTitle = "n-th Conjugate",
            arabicTitle = "مرافق الرتبة 3 أو 4 (∛ / ∜)",
            whenToUse = "عندما يظهر فرق أو مجموع يحتوي جذراً تكعيبياً ∛ أو رباعياً ∜. يضرب البسط والمقام في المرافق الموافق لـ uⁿ − vⁿ.",
            example = "∛x − 1 ← يضرب في ∛x² + ∛x + 1.",
            trapNote = "إذا اجتمعت رتبتان مختلفتان (∛ و √) فاستعمل Add ± Pivot أولاً!",
            accentHex = "#A78BFA"
        ),
        "lab_expand" to ArabicButtonHelp(
            id = "lab_expand",
            englishTitle = "Expand",
            arabicTitle = "النشر (إزالة الأقواس)",
            whenToUse = "لتوزيع جداء أقواس أو نشر (a+b)² بعد عملية جبرية — أو لاختبار لماذا النشر المبكر يخفي العامل المشترك!",
            example = "نشر البسط (x−1)(x+2) ← x²+x−2.",
            trapNote = "في غالبية نهايات 0/0، التعميل (Factor) هو المطلوب وليس النشر (Expand).",
            accentHex = "#60A5FA"
        ),
        "lab_common_denom" to ArabicButtonHelp(
            id = "lab_common_denom",
            englishTitle = "Common Denom",
            arabicTitle = "توحيد المقامات",
            whenToUse = "عند وجود كسرين منفصلين بينهما + أو − (في البسط أو المقام أو الكل)، يدمجهما في كسر واحد قبل المرافق أو الاختزال.",
            example = "1/x − 1/2 ← (2 − x)/(2x).",
            trapNote = "كثيراً ما يتبعه Factor أو Cancel أو Conjugate².",
            accentHex = "#F472B6"
        ),
        "lab_pivot" to ArabicButtonHelp(
            id = "lab_pivot",
            englishTitle = "Add ± Pivot",
            arabicTitle = "إضافة وطرح حد وسيط (+c − c)",
            whenToUse = "لفصل جذور مختلفة الرتبة (∛ مع √) أو حدود معقدة بإدخال (+c − c) دون تغيير قيمة الصيغة.",
            example = "∛x − √x ← أضف واطرح 1 لتصبح (∛x − 1) + (1 − √x).",
            trapNote = "اختر قيمة تقابل نهاية أحد الحدود عند x₀ (يقترحها لك التطبيق تلقائياً).",
            accentHex = "#FBBF24"
        ),
        "lab_subst" to ArabicButtonHelp(
            id = "lab_subst",
            englishTitle = "Substitute t",
            arabicTitle = "تغيير المتغير (t = ...)",
            whenToUse = "لتبسيط النهاية بوضع t = x−x₀، أو t = 1/x، أو t = −x (ممتاز عند −∞ للتخلص من فخ السالب!)، أو t = √x. يحدّث الصيغة ونقطة الأيلولة تلقائياً.",
            example = "عند x → −∞: ضع t = −x فيصبح t → +∞ ويسهل التعامل مع الجذور!",
            trapNote = "بعد تغيير المتغير قد تحتاج Dominant Term أو Evaluate.",
            accentHex = "#FB923C"
        ),
        "lab_identity" to ArabicButtonHelp(
            id = "lab_identity",
            englishTitle = "Algebra Rule",
            arabicTitle = "قاعدة جبرية / مثلثية / ln / exp / |x|",
            whenToUse = "لتطبيق تحويلات خاصة: تحويل √(x²)=|x| إلى −x أو +x (مع إمكانية تجربة الفخ!)، tan → sin/cos، 1−cos → 2sin²، خواص ln وexp، تفكيك كسر (A+B)/C، أو توحيد قوى 2²ⁿ=4ⁿ.",
            example = "عند −∞: اختر Replace √(x²) → −x حتى لا تقع في فخ الإشارة!",
            trapNote = "زر الخيارات يحتوي أحياناً قاعدة فخ لتختبر الخطأ وتشاهد أثره على النتيجة.",
            accentHex = "#34D399"
        ),
        "lab_evaluate" to ArabicButtonHelp(
            id = "lab_evaluate",
            englishTitle = "Evaluate Limit Now",
            arabicTitle = "حساب النهاية والتحقق من النتيجة الآن",
            whenToUse = "في أي لحظة تريد معرفة الناتج الحقيقي بواسطة SymPy — خصوصاً بعد ظهور شارة Direct ✓ أو بعد إزالة عدم التحديد.",
            example = "يعرض القيمة النهائية (مثل 1 أو −∞ أو +∞)، أو ينبهك إن كانت النهاية يمين ≠ يسار!",
            trapNote = "حتى لو بقيت الصيغة غير محددة، يعطيك الجواب لتقارن مع توقعك ثم تعود بـ Undo إن أردت إكمال الخطوات.",
            accentHex = "#4ADE80"
        ),

        // ==================== LAB TIME-TRAVEL BUTTONS ====================
        "lab_undo" to ArabicButtonHelp("lab_undo", "Undo", "تراجع خطوة للوراء", "يعود خطوة واحدة للخلف لتجربة أداة أخرى أو مسار مختلف بحرية.", "مفيد لمقارنة Conjugate² مع Factor أو تصحيح تجربة خاطئة.", accentHex = "#3B82F6"),
        "lab_redo" to ArabicButtonHelp("lab_redo", "Redo", "إعادة الخطوة", "يتقدم خطوة للأمام إذا تراجعت عنها ولم تغيّر المسار بعد.", "يمكنك أيضاً النقر مباشرة على أي خطوة في سجل التحويلات بالأسفل.", accentHex = "#3B82F6"),
        "lab_reset" to ArabicButtonHelp("lab_reset", "Reset", "العودة للنهاية الأصلية", "يرجع مباشرة إلى الخطوة 0 (النهاية الأصلية) بدون خسارة التمرين.", "ممتاز إذا أردت إعادة حل نفس النهاية بطريقة أخرى.", accentHex = "#9CA3AF"),
        "lab_guide" to ArabicButtonHelp("lab_guide", "Guide", "إظهار الخطة المقترحة", "يعرض أو يخفي الترتيب النموذجي للأدوات لهذه النهاية كمرجع اختياري.", "استعمله فقط إذا احترت أي زر تبدأ به في Sandbox.", accentHex = "#FBBF24"),

        // ==================== FINAL SIGN / CATEGORY BUCKETS ====================
        "pos_inf" to ArabicButtonHelp("pos_inf", "+∞", "زائد ما لا نهاية (+∞)", "اختره عندما تتجه النهاية إلى قيمة موجبة لا نهائية (مثلاً درجة البسط > درجة المقام بإشارة +، أو k/0⁺ حيث k > 0).", "مثال: lim (x→+∞) x²/x = +∞.", accentHex = "#38BDF8"),
        "neg_inf" to ArabicButtonHelp("neg_inf", "−∞", "ناقص ما لا نهاية (−∞)", "اختره عندما تتجه النهاية إلى قيمة سالبة لا نهائية (مثلاً −x عند +∞، أو k/0⁻ حيث k > 0).", "مثال: lim (x→−∞) (√(x²+1) + 2x) = −∞.", accentHex = "#F87171"),
        "zero" to ArabicButtonHelp("zero", "0", "صفر (0)", "اختره عندما تتفوق درجة المقام أو تتلاشى القيمة (مثلاً x/x² عند +∞، أو ln(x)/x عند +∞، أو x·eˣ عند −∞).", "مثال: lim (x→+∞) (√(x²+1) − √(x²−1)) → 0.", accentHex = "#A78BFA"),
        "pos_finite" to ArabicButtonHelp("pos_finite", "Real > 0", "عدد حقيقي موجب (> 0)", "اختره عندما يكون الناتج عدداً ثابتاً أكبر قطعا من الصفر (الدرجتان متساويتان أو نهاية اعتيادية بنسبة موجبة).", "مثال: lim (x→+∞) (√(x²+6x) − x) = 6/2 = 3 > 0.", accentHex = "#4ADE80"),
        "neg_finite" to ArabicButtonHelp("neg_finite", "Real < 0", "عدد حقيقي سالب (< 0)", "اختره عندما يكون الناتج عدداً ثابتاً أصغر قطعا من الصفر (انتبه لإشارة − عند x → −∞!).", "مثال: lim (x→−∞) (√(x²+6x) + x) = −6/2 = −3 < 0.", accentHex = "#FBBF24"),

        // ==================== MODE PILLS ====================
        "mode_chain" to ArabicButtonHelp("mode_chain", "Step-by-Step", "الوضع الافتراضي: خطوة بخطوة", "تختار أداة واحدة في كل خطوة وتشاهد الشكل التالي مباشرةً، ثم تختتم بفحص إشارة/صنف النهاية (+∞، −∞، 0، موجب، سالب).", "أفضل وضع لتدريب عقلك بهدوء وبناء التسلسل المنطقي.", accentHex = "#2DD4BF"),
        "mode_plan" to ArabicButtonHelp("mode_plan", "Plan", "خطة الحل الكاملة بالترتيب", "تختار جميع الأدوات دفعةً واحدة بالترتيب الصحيح (① → ② → ③) قبل التحقق، بدون مشاهدة الخطوات الوسيطة.", "أقرب وضع لما يفعله عقلك في الثواني الأولى من الامتحان الوطني.", accentHex = "#3B82F6"),
        "mode_blitz" to ArabicButtonHelp("mode_blitz", "Blitz 60s", "سباق 60 ثانية", "تحدّي سرعة بدون Focus Lock: نهايات متنوّعة من التقنيات المفتوحة لاختبار سرعة تشخيصك تحت ضغط الدقيقة.", "لا يؤثر على مصفوفة اللّبس ولا يحبسك في تمرين واحد.", accentHex = "#FBBF24")
    )

    fun forId(id: String): ArabicButtonHelp? = ENTRIES[id]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArabicHelpSheet(
    help: ArabicButtonHelp,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = parseAccentColor(help.accentHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledColors.Surface,
        contentColor = OledColors.TextPrimary
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Column {
                            Text(
                                text = help.arabicTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = help.englishTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = OledColors.TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = OledColors.TextSecondary)
                    }
                }

                // When to use
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = OledColors.SurfaceElevated,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "متى أستعمل هذا الزر بالضبط؟",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = help.whenToUse,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OledColors.TextPrimary,
                            lineHeight = 22.sp
                        )
                    }
                }

                // Quick Example
                if (help.example.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = OledColors.PrimarySoft,
                        border = BorderStroke(1.dp, OledColors.Primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("مثال سريع:", style = MaterialTheme.typography.labelSmall, color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold)
                                Text(help.example, style = MaterialTheme.typography.bodySmall, color = OledColors.TextPrimary, lineHeight = 19.sp)
                            }
                        }
                    }
                }

                // Trap Warning
                if (help.trapNote.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = OledColors.AmberSoft,
                        border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OledColors.Amber, modifier = Modifier.size(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("انتبه / لا تخلطه مع:", style = MaterialTheme.typography.labelSmall, color = OledColors.Amber, fontWeight = FontWeight.Bold)
                                Text(help.trapNote, style = MaterialTheme.typography.bodySmall, color = OledColors.TextPrimary, lineHeight = 19.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
