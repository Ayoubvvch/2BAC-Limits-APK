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
import com.ayoub.baclimits.ui.screens.parseAccentColor
import com.ayoub.baclimits.ui.theme.OledColors

data class ArabicButtonHelp(
    val id: String,
    val englishTitle: String,
    val arabicTitle: String,
    val whenToUse: String,
    val example: String,
    val trapNote: String = "",
    val accentHex: String = "#3B82F6",
    val exampleLatex: String = ""
)

object ArabicHelpCatalog {

    private val ENTRIES: Map<String, ArabicButtonHelp> = mapOf(
        // ==================== 12 LIMITS STRATEGY TOOLS ====================
        "direct" to ArabicButtonHelp(
            id = "direct",
            englishTitle = "Direct / Sign",
            arabicTitle = "تعويض مباشر / دراسة الإشارة",
            whenToUse = "عندما تعوّض مباشرةً ولا يظهر شكل غير محدد: تحصل على عدد حقيقي، أو \$e^{-\\infty} = 0\$، أو عدد غير منعدم على صفر \$\\frac{k}{0^{\\pm}}\$ حيث يكفي تحديد إشارة المقام فقط.",
            example = "مثال تعويض مباشر ومثال إشارة المقام:",
            exampleLatex = "\\lim_{x\\to -\\infty}\\frac{e^x+1}{e^x-2}=\\frac{0+1}{0-2}=-\\frac{1}{2},\\qquad \\lim_{x\\to 1^+}\\frac{3}{x-1}=\\frac{3}{0^+}=+\\infty",
            trapNote = "لا تتسرع باختيار Factor أو Dominant Term قبل التحقق ذهنياً من وجود شكل غير محدد حقيقي مثل \$\\frac{0}{0}\$ أو \$\\frac{\\infty}{\\infty}\$ أو \$\\infty-\\infty\$ أو \$0\\cdot\\infty\$.",
            accentHex = "#4ADE80"
        ),
        "factor" to ArabicButtonHelp(
            id = "factor",
            englishTitle = "Factor",
            arabicTitle = "التعميل والاختزال",
            whenToUse = "عندما تؤول النهاية إلى عدد \$x_0\$ وتظهر \$\\frac{0}{0}\$ بسبب انعدام البسط والمقام في \$x_0\$ (حدودية ÷ حدودية، أو تعميل مثلثي مثل \$\\tan u\\,(1-\\cos u)\$). كما يُستعمل أحياناً بعد المرافق لإظهار \$(x-x_0)\$ واختزاله.",
            example = "نُعمّل البسط ثم نختزل بالعامل \$(x-1)\$:",
            exampleLatex = "\\lim_{x\\to 1}\\frac{x^2-1}{x-1}=\\lim_{x\\to 1}\\frac{(x-1)(x+1)}{x-1}=2",
            trapNote = "لا تخلطه مع Dominant: عند \$x\\to\\pm\\infty\$ نختار Dominant (أكبر حد)، أما عند عدد \$x\\to x_0\$ فنختار Factor (التعميل بـ \$x-x_0\$).",
            accentHex = "#3B82F6"
        ),
        "dominant" to ArabicButtonHelp(
            id = "dominant",
            englishTitle = "Dominant",
            arabicTitle = "التعميل بأكبر حد (عند ±∞)",
            whenToUse = "عندما يؤول \$x\$ إلى \$+\\infty\$ أو \$-\\infty\$ ويظهر \$\\frac{\\infty}{\\infty}\$ أو \$\\infty-\\infty\$، وتكون معاملات الحدين الأكبر غير متساوية (لا يلغي أحدهما الآخر). نُعمّل بأعلى قوة لـ \$x\$ أو \$e^x\$.",
            example = "نخرج \$x^2\$ في البسط والمقام، وتكون \$\\sqrt{4x^2+1}-x\$ أيضاً من نوع Dominant عند \$+\\infty\$ لأن \$2\\neq 1\$:",
            exampleLatex = "\\lim_{x\\to +\\infty}\\frac{x^2+x-5}{x^2-x-2}=\\lim_{x\\to +\\infty}\\frac{x^2(1+\\frac{1}{x}-\\frac{5}{x^2})}{x^2(1-\\frac{1}{x}-\\frac{2}{x^2})}=1",
            trapNote = "انتبه لفخّين: عند \$-\\infty\$ فإن \$\\sqrt{x^2}=|x|=-x\$ وليس \$+x\$. وإذا ألغى الحدان الأكبر بعضهما (مثل \$\\sqrt{x^2+x}-x\$ عند \$+\\infty\$ لأن \$1-1=0\$) استعمل Conjugate² وليس Dominant.",
            accentHex = "#38BDF8"
        ),
        "conj_2" to ArabicButtonHelp(
            id = "conj_2",
            englishTitle = "Conjugate²",
            arabicTitle = "المرافق التربيعي (الرتبة 2)",
            whenToUse = "عندما يظهر فرق يحتوي جذراً تربيعياً مثل \$\\sqrt{u}-\\sqrt{v}\$ أو \$\\sqrt{u}-v\$ أو \$\\sqrt{u}+v\$ مع حالة عدم تحديد حقيقية (\$\\frac{0}{0}\$ عند \$x_0\$، أو \$\\infty-\\infty\$ عند \$\\pm\\infty\$ حيث يلغي الحدان الأكبر بعضهما).",
            example = "نضرب ونقسم على المرافق ذي الإشارة المعاكسة:",
            exampleLatex = "\\sqrt{x^2+6x}-x=\\frac{(\\sqrt{x^2+6x}-x)(\\sqrt{x^2+6x}+x)}{\\sqrt{x^2+6x}+x}=\\frac{6x}{\\sqrt{x^2+6x}+x}",
            trapNote = "فخ كلاسيكي: في \$\\sqrt{4x^2+1}-x\$ عند \$+\\infty\$ المعاملان (\$2\$ و\$1\$) مختلفان، فلا حاجة للمرافق بل نستعمل Dominant مباشرة. وإذا كان الجذر داخل كسر مقلوب، استعمل Common Denom قبل Conjugate².",
            accentHex = "#2DD4BF"
        ),
        "conj_n" to ArabicButtonHelp(
            id = "conj_n",
            englishTitle = "Conjugateⁿ",
            arabicTitle = "مرافق الجذر النوني (الرتبة 3 أو 4)",
            whenToUse = "عندما يظهر جذر تكعيبي \$\\sqrt[3]{u}\$ أو من الرتبة الرابعة \$\\sqrt[4]{u}\$ ضمن فرق يسبّب \$\\frac{0}{0}\$ أو \$\\infty-\\infty\$. نستعمل المتطابقة \$a^3-b^3\$ أو \$a^4-b^4\$.",
            example = "نضرب في المرافق التكعيبي \$\\sqrt[3]{x^2}+\\sqrt[3]{x}+1\$:",
            exampleLatex = "\\lim_{x\\to 1}\\frac{\\sqrt[3]{x}-1}{x-1}=\\lim_{x\\to 1}\\frac{x-1}{(x-1)(\\sqrt[3]{x^2}+\\sqrt[3]{x}+1)}=\\frac{1}{3}",
            trapNote = "إذا اجتمع جذران من رتبتين مختلفتين (مثلاً \$\\sqrt[3]{u}-\\sqrt{v}\$) فالمرافق المباشر لا يصلح: ابدأ بـ Pivot (إضافة وطرح حد وسيط) أولاً ثم طبّق Conjugateⁿ وConjugate².",
            accentHex = "#A78BFA"
        ),
        "common_denom" to ArabicButtonHelp(
            id = "common_denom",
            englishTitle = "Common Denom",
            arabicTitle = "توحيد المقامات",
            whenToUse = "عندما ترى فرق كسرين \$\\frac{1}{A}-\\frac{1}{B}\$ يعطي \$\\infty-\\infty\$، أو بسطاً يحتوي كسوراً مركبة مثل \$\\frac{\\frac{1}{\\sqrt{x}}-\\frac{1}{a}}{x-a^2}\$. يجب توحيد المقامات أولاً قبل المرافق أو التعميل.",
            example = "نوحّد المقامين للحصول على كسر واحد:",
            exampleLatex = "\\lim_{x\\to 0}\\left(\\frac{1}{x}-\\frac{1}{\\sin x}\\right)=\\lim_{x\\to 0}\\frac{\\sin x - x}{x\\sin x}",
            trapNote = "الترتيب إلزامي في غالبية هذه الحالات: Common Denom يأتي أولاً قبل Conjugate² أو Factor.",
            accentHex = "#F472B6"
        ),
        "add_zero" to ArabicButtonHelp(
            id = "add_zero",
            englishTitle = "± Pivot",
            arabicTitle = "إضافة وطرح الصفر (حد وسيط)",
            whenToUse = "يُستعمل في حالتين رئيسيتين: فرق جذرين من رتبتين مختلفتين (نضيف ونطرح قيمتهما المشتركة \$L\$ عند \$x_0\$ أو \$\\pm ax\$ عند \$\\pm\\infty\$)، أو تفكيك جداء يسبّب \$\\frac{0}{0}\$ مثل \$uv-L_1L_2\$ بإضافة وطرح \$L_1v\$.",
            example = "إضافة وطرح \$1\$ لفصل الجذر التكعيبي عن التربيعي:",
            exampleLatex = "\\frac{\\sqrt[3]{x}-\\sqrt{x}}{x-1}=\\frac{(\\sqrt[3]{x}-1)-(\\sqrt{x}-1)}{x-1}",
            trapNote = "الترتيب إلزامي: Pivot يسبق المرافق دائماً. ولا تستعمله إذا كان الجذران من نفس الرتبة (استعمل المرافق المباشر).",
            accentHex = "#FBBF24"
        ),
        "subst" to ArabicButtonHelp(
            id = "subst",
            englishTitle = "Variable t",
            arabicTitle = "تغيير المتغير",
            whenToUse = "عندما يكون الوسيط داخل \$\\sin\$ أو \$\\ln\$ أو \$\\exp\$ أو الجذر ليس \$x\$ البسيط (مثلاً \$x-x_0\$ أو \$\\frac{1}{x}\$ أو \$\\sqrt[k]{x}\$)، فتضع \$t\$ لتعود إلى نهاية اعتيادية عند \$0\$ أو \$+\\infty\$.",
            example = "نضع \$t=x-1\$ فيؤول \$t\\to 0\$ (أو \$t=-x\$ عند \$-\\infty\$ لتفادي فخ الإشارة):",
            exampleLatex = "\\lim_{x\\to 1}\\frac{\\sin(x-1)}{x^2-1}\\xrightarrow{t=x-1}\\lim_{t\\to 0}\\frac{\\sin t}{t(t+2)}=\\frac{1}{2}",
            trapNote = "لا تنسَ تغيير نقطة الأيلولة مع المتغير: إذا كان \$x\\to +\\infty\$ و\$t=\\frac{1}{x}\$ فإن \$t\\to 0^+\$.",
            accentHex = "#FB923C"
        ),
        "root_powers" to ArabicButtonHelp(
            id = "root_powers",
            englishTitle = "Root Powers",
            arabicTitle = "القوى الكسرية للجذور",
            whenToUse = "عندما تجد جذوراً متداخلة مثل \$\\sqrt{\\sqrt[3]{x}}=x^{1/6}\$ أو قوى مختلفة للجذر على نفس \$x\$ (مثل \$\\frac{\\sqrt[3]{x^2}}{\\sqrt{x}}\$). نحولها لقوى كسرية لنجمع الأسس أو نعمّل بأكبر أس.",
            example = "تحويل الجذور إلى أسس كسرية ثم جمعها (لـ \$x>0\$):",
            exampleLatex = "\\sqrt[3]{x^2}=x^{2/3},\\qquad \\sqrt{x}\\cdot\\sqrt[3]{x}=x^{1/2+1/3}=x^{5/6}",
            trapNote = "استعمله قبل Dominant أو Factor عند وجود جذور متداخلة، وتأكد أن الأساس \$x\$ موجب قبل التبسيط.",
            accentHex = "#C084FC"
        ),
        "usual_lim" to ArabicButtonHelp(
            id = "usual_lim",
            englishTitle = "Standard Lim",
            arabicTitle = "النهايات الاعتيادية",
            whenToUse = "بعد تهيئة الشكل أو مباشرةً، عندما تظهر إحدى النهايات المرجعية: \$\\frac{\\sin u}{u}\\to 1\$، \$\\frac{\\tan u}{u}\\to 1\$، \$\\frac{1-\\cos u}{u^2}\\to\\frac{1}{2}\$، \$\\frac{\\ln(1+u)}{u}\\to 1\$، \$\\frac{e^u-1}{u}\\to 1\$، \$\\frac{\\ln x}{x^p}\\to 0\$، \$\\frac{e^x}{x^p}\\to+\\infty\$، أو \$x^pe^x\\to 0\$ عند \$-\\infty\$.",
            example = "إظهار نفس الوسيط \$3x\$ في البسط والمقام:",
            exampleLatex = "\\lim_{x\\to 0}\\frac{\\sin(3x)}{2x}=\\frac{3}{2}\\lim_{x\\to 0}\\frac{\\sin(3x)}{3x}=\\frac{3}{2}",
            trapNote = "فخ شهير: عند \$x\\to\\pm\\infty\$ فإن \$\\frac{\\sin x}{x}\$ لا تُحسب بالنهاية الاعتيادية! لأن \$\\sin x\$ محدودة في \$[-1,1]\$ فنستعمل Squeeze.",
            accentHex = "#60A5FA"
        ),
        "func_prop" to ArabicButtonHelp(
            id = "func_prop",
            englishTitle = "Property",
            arabicTitle = "خواص الدالة أو متطابقة مثلثية",
            whenToUse = "لتفكيك أو دمج الصيغة قبل النهاية الاعتيادية: \$\\ln\\frac{A}{B}=\\ln A-\\ln B\$، \$\\ln(x^k)=k\\ln x\$، \$e^{a+b}=e^ae^b\$، تعميل \$e^{kx}\$ داخل \$\\ln\$، أو المتطابقات \$1-\\cos u=2\\sin^2(u/2)\$ و\$\\tan u=\\frac{\\sin u}{\\cos u}\$.",
            example = "تعميل \$e^{2x}\$ داخل اللوغاريتم النيبيري:",
            exampleLatex = "\\ln(e^{2x}+1)-2x=\\ln\\!\\left(e^{2x}(1+e^{-2x})\\right)-2x=\\ln(1+e^{-2x})\\to 0",
            trapNote = "في \$\\tan x-\\sin x\$ استعمل Property لتحويل \$\\tan x\$ إلى \$\\frac{\\sin x}{\\cos x}\$ ثم عمّل بـ \$\\sin x\$.",
            accentHex = "#34D399"
        ),
        "squeeze" to ArabicButtonHelp(
            id = "squeeze",
            englishTitle = "Squeeze",
            arabicTitle = "مبرهنة التأطير / المقارنة",
            whenToUse = "عندما ترى \$\\sin(\\dots)\$ أو \$\\cos(\\dots)\$ (أو \$(-1)^n\$ في المتتاليات) مع \$x\\to\\pm\\infty\$ حيث تتذبذب الدالة ولا تملك نهاية، ولكنها محدودة بين \$-1\$ و\$1\$.",
            example = "نؤطر \$-1\\le\\sin x\\le 1\$ ثم نقسم على المقام الموجب:",
            exampleLatex = "\\lim_{x\\to +\\infty}\\frac{x+\\sin x}{2x-1}=\\frac{1}{2}\\qquad (-1\\le \\sin x\\le 1)",
            trapNote = "لا تخلطه مع Standard Lim: إذا كانت \$\\sin x\$ مضروبة أو مجموعة مع \$x\$ عند \$\\pm\\infty\$ فالحل هو Squeeze دائماً.",
            accentHex = "#F87171"
        ),

        // ==================== 8 SEQUENCES STRATEGY TOOLS ====================
        "power_rewrite" to ArabicButtonHelp(
            id = "power_rewrite",
            englishTitle = "Power Base",
            arabicTitle = "تفكيك الأس أو توحيد الأساس",
            whenToUse = "عندما تجد أُسّاً مُزاحاً مثل \$3^{n+2}=9\\cdot 3^n\$ أو أساساً مخفياً مثل \$2^{2n}=4^n\$ أو \$3^{2n}=9^n\$. يجب توحيد كل القوى للأس \$n\$ قبل مقارنة أكبر أساس.",
            example = "تحويل \$2^{2n}\$ إلى \$4^n\$ يظهر أن الأكبر هو \$4^n\$ وليس \$3^n\$:",
            exampleLatex = "\\frac{2^{2n}+3^n}{4^n-1}=\\frac{4^n+3^n}{4^n-1}",
            trapNote = "فخ الامتحان: لا تقارن \$2^{2n}\$ مع \$3^n\$ قبل تحويلها إلى \$4^n\$.",
            accentHex = "#FB923C"
        ),
        "dominant_n" to ArabicButtonHelp(
            id = "dominant_n",
            englishTitle = "Dominant n",
            arabicTitle = "التعميل بأكبر حد / أكبر أساس",
            whenToUse = "بعد توحيد الأساسات عند \$n\\to+\\infty\$، نُعمّل بأكبر قوة لـ \$n\$ (للحدوديات) أو بأكبر أساس أسي \$p^n\$ (للمتتاليات الهندسية مثل \$5^n\$ أمام \$3^n\$).",
            example = "التعميل بـ \$5^n\$ في البسط والمقام:",
            exampleLatex = "\\frac{5^n-2^n}{5^n+4^n}=\\frac{1-(2/5)^n}{1+(4/5)^n}",
            trapNote = "إذا ظهر \$2^{2n}\$ فاستعمل Power Base قبل Dominant n.",
            accentHex = "#38BDF8"
        ),
        "geo_rule" to ArabicButtonHelp(
            id = "geo_rule",
            englishTitle = "Rule qⁿ",
            arabicTitle = "قاعدة نهاية المتتالية الهندسية",
            whenToUse = "لتحديد نهاية كل \$q^n\$ بعد التعميل: إذا كان \$|q|<1\$ فإن \$q^n\\to 0\$، وإذا كان \$q>1\$ فإن \$q^n\\to+\\infty\$، وإذا كان \$q=1\$ فهي \$1\$.",
            example = "مقارنة أساسين أقل وأكبر من \$1\$:",
            exampleLatex = "\\left(\\frac{3}{5}\\right)^n\\to 0,\\qquad \\left(\\frac{5}{3}\\right)^n\\to +\\infty",
            trapNote = "إذا كان \$q\\le -1\$ فلا تملك \$q^n\$ نهاية، استعمل Squeeze إن قُسمت على \$n\$.",
            accentHex = "#4ADE80"
        ),
        "squeeze_n" to ArabicButtonHelp(
            id = "squeeze_n",
            englishTitle = "Squeeze",
            arabicTitle = "التأطير للمتتاليات",
            whenToUse = "عندما يظهر \$(-1)^n\$ أو \$\\cos n\$ أو \$\\sin n\$ داخل كسر أو مجموع يؤول فيه المقام إلى \$+\\infty\$ مع \$n\\to+\\infty\$.",
            example = "تأطير \$(-1)^n\$ بين \$-1\$ و\$1\$:",
            exampleLatex = "-\\frac{1}{n}\\le\\frac{(-1)^n}{n}\\le\\frac{1}{n}\\implies \\lim_{n\\to +\\infty}\\frac{(-1)^n}{n}=0",
            trapNote = "لا يمكن القول إن \$(-1)^n\$ تملك نهاية لوحدها، بل يجب تأطيرها.",
            accentHex = "#F87171"
        ),
        "continuity_comp" to ArabicButtonHelp(
            id = "continuity_comp",
            englishTitle = "Continuity",
            arabicTitle = "اتصال دالة مركّبة",
            whenToUse = "عندما تكون المتتالية على شكل \$v_n=f(u_n)\$ لدالة متصلة (مثل \$\\ln(u_n)\$ أو \$e^{u_n}\$ أو \$\\sqrt{u_n}\$): نحسب نهاية \$u_n\$ أولاً ثم نمررها عبر \$f\$ لأنها متصلة.",
            example = "تمرير النهاية عبر الدالة \$\\ln\$:",
            exampleLatex = "u_n\\to e^2\\implies \\ln(u_n)\\to \\ln(e^2)=2",
            trapNote = "تأكد أن نهاية \$u_n\$ تنتمي إلى مجموعة تعريف الدالة المتصلة \$f\$.",
            accentHex = "#A78BFA"
        ),
        "aux_seq" to ArabicButtonHelp(
            id = "aux_seq",
            englishTitle = "Aux Seq vₙ",
            arabicTitle = "المتتالية المساعدة",
            whenToUse = "في المتتاليات الترجعية التآلفية \$u_{n+1}=au_n+b\$ أو الكسرية \$u_{n+1}=\\frac{au_n+b}{cu_n+d}\$ لإثبات أن \$(v_n)\$ هندسية أو حسابية وتحديد أساسها وحدها الأول \$v_0\$.",
            example = "نضع \$v_n=u_n-\\alpha\$ ثم نكتب \$v_{n+1}\$ بدلالة \$v_n\$:",
            exampleLatex = "v_{n+1}=q\\cdot v_n\\implies v_n=v_0\\cdot q^n",
            trapNote = "هذه الخطوة تأتي أولاً قبل Isolate uₙ / Sum.",
            accentHex = "#2DD4BF"
        ),
        "isolate_un" to ArabicButtonHelp(
            id = "isolate_un",
            englishTitle = "uₙ / Sum Sₙ",
            arabicTitle = "عزل الحد العام أو حساب المجموع",
            whenToUse = "بعد كتابة \$v_n\$ بدلالة \$n\$، نعزل \$u_n\$ بدلالة \$n\$ (أو نستعمل صيغة مجموع حدود متتالية هندسية أو حسابية لحساب \$S_n\$) ثم نأخذ النهاية.",
            example = "عزل \$u_n\$ من علاقة كسرية متجانسة:",
            exampleLatex = "v_n=\\frac{u_n-1}{u_n+2}\\implies u_n=\\frac{1+2v_n}{1-v_n}",
            trapNote = "انتبه لإشارة الضرب والقسمة عند عزل \$u_n\$ من الكسر.",
            accentHex = "#FBBF24"
        ),
        "fixed_point" to ArabicButtonHelp(
            id = "fixed_point",
            englishTitle = "f(l)=l / n₀",
            arabicTitle = "النقطة الصامدة أو أصغر رتبة",
            whenToUse = "إذا كانت \$(u_n)\$ متقاربة ونهايتها \$l\$ تنتمي إلى مجال مغلق \$I\$ فتحقق \$f(l)=l\$. ولحساب أصغر رتبة \$n_0\$ نطبّق \$\\ln\$ لحل متراجحة قوى.",
            example = "نحل المعادلة ثم نقبل الحل الموجود داخل المجال \$I\$ فقط:",
            exampleLatex = "f(l)=l,\\qquad l\\in I",
            trapNote = "فخ شهير: لا تأخذ الحل الواقع خارج مجال الاستقرار \$I\$ حتى لو حقق \$f(l)=l\$.",
            accentHex = "#3B82F6"
        ),

        // ==================== LAB SANDBOX ACTION BUTTONS ====================
        "lab_factor" to ArabicButtonHelp(
            id = "lab_factor",
            englishTitle = "Factor",
            arabicTitle = "تعميل يدوي / إخراج عامل",
            whenToUse = "لاختيار مكان التعميل بنفسك (البسط أو المقام أو الكل) وتحديد العامل: تعميل كامل، أو اختيار عامل جاهز، أو كتابة أي عامل تريده يدوياً مثل \$x-2\$ أو \$x^2\$ أو \$2x\$ أو \$e^x\$ أو \$3^n\$.",
            example = "في \$\\frac{x^2-1}{x-1}\$ عند \$1\$: اختر Numerator ثم Full SymPy Factor ثم Cancel:",
            exampleLatex = "\\frac{x^2-1}{x-1}\\xrightarrow{\\text{Factor}}\\frac{(x-1)(x+1)}{x-1}\\xrightarrow{\\text{Cancel}}x+1",
            trapNote = "لإخراج أكبر حد من البسط والمقام بضغطة واحدة عند \$\\pm\\infty\$، زر Dominant Term أسرع.",
            accentHex = "#3B82F6"
        ),
        "lab_dominant" to ArabicButtonHelp(
            id = "lab_dominant",
            englishTitle = "Dominant Term",
            arabicTitle = "إخراج أكبر حد تلقائياً",
            whenToUse = "عندما ترى \$\\frac{\\infty}{\\infty}\$ أو \$\\infty-\\infty\$ (حدوديات، أو \$e^{kx}\$، أو \$p^n\$ عند \$\\pm\\infty\$). يكتشف تلقائياً أعلى درجة في البسط والمقام ويُخرجها دون نشر الأقواس.",
            example = "اضغط Dominant Term ثم Cancel ثم Evaluate:",
            exampleLatex = "\\frac{x^2+x-5}{x^2-x-2}\\to\\frac{x^2(1+\\frac{1}{x}-\\frac{5}{x^2})}{x^2(1-\\frac{1}{x}-\\frac{2}{x^2})}\\to 1",
            trapNote = "لا تستعمله عندما تلغي الحدود المهيمنة بعضها (مثل \$\\sqrt{x^2+x}-x\$ عند \$+\\infty\$) بل استعمل Conjugate².",
            accentHex = "#38BDF8"
        ),
        "lab_cancel" to ArabicButtonHelp(
            id = "lab_cancel",
            englishTitle = "Cancel",
            arabicTitle = "اختزال العامل المشترك",
            whenToUse = "مباشرةً بعد Factor أو Dominant Term أو Conjugate² عندما يظهر نفس العامل في البسط والمقام (مثل \$x^2\$ أو \$x-1\$). يختزل بنيوياً دون إعادة نشر الأقواس.",
            example = "اختزال \$x^2\$ مع إبقاء \$\\frac{1}{x}\$ ظاهراً:",
            exampleLatex = "\\frac{x^2(1+\\frac{1}{x})}{x^2(1-\\frac{1}{x})}\\xrightarrow{\\text{Cancel}}\\frac{1+\\frac{1}{x}}{1-\\frac{1}{x}}",
            trapNote = "إذا لم يظهر عامل مشترك بعد، اضغط Factor أو Dominant Term أولاً.",
            accentHex = "#4ADE80"
        ),
        "lab_simplify" to ArabicButtonHelp(
            id = "lab_simplify",
            englishTitle = "Simplify",
            arabicTitle = "تبسيط وتنظيف الصيغة",
            whenToUse = "بعد خطوات متتالية أو تجربة خاطئة عندما تصبح الصيغة مزدحمة بالكسور أو الجذور وتريد أن ينظفها SymPy جبرياً.",
            example = "مفيد لتبسيط ناتج Expand أو فرق كسور مركبة.",
            trapNote = "في حالات Dominant Term تجنّب Simplify حتى لا يعيد نشر الأقواس قبل أن تختزل بـ Cancel.",
            accentHex = "#93C5FD"
        ),
        "lab_conj_2" to ArabicButtonHelp(
            id = "lab_conj_2",
            englishTitle = "Conjugate²",
            arabicTitle = "الضرب في المرافق التربيعي",
            whenToUse = "عندما يكون الزر مفعّلاً (أي يوجد جذر تربيعي \$\\sqrt{u}\$ في مجموع أو فرق). يعرض المرافق الصحيح (إشارة معاكسة) وأيضاً الإشارة الخاطئة لتجربها بنفسك وتلاحظ أثرها.",
            example = "اختيار الإشارة المعاكسة يحذف الجذر من البسط:",
            exampleLatex = "(\\sqrt{2x+6}-4)(\\sqrt{2x+6}+4)=(2x+6)-16=2x-10",
            trapNote = "بعد ضرب المرافق في الكسر، قد تحتاج Factor أو Cancel لإزالة العامل الصفري.",
            accentHex = "#2DD4BF"
        ),
        "lab_conj_n" to ArabicButtonHelp(
            id = "lab_conj_n",
            englishTitle = "n-th Conjugate",
            arabicTitle = "مرافق الرتبة 3 أو 4",
            whenToUse = "عندما يظهر فرق أو مجموع يحتوي جذراً تكعيبياً \$\\sqrt[3]{u}\$ أو رباعياً \$\\sqrt[4]{u}\$. يضرب البسط والمقام في المرافق الموافق لـ \$u^n-v^n\$.",
            example = "المرافق التكعيبي للفرق \$\\sqrt[3]{x}-1\$:",
            exampleLatex = "(\\sqrt[3]{x}-1)(\\sqrt[3]{x^2}+\\sqrt[3]{x}+1)=x-1",
            trapNote = "إذا اجتمعت رتبتان مختلفتان (\$\\sqrt[3]{u}\$ و\$\\sqrt{v}\$) فاستعمل Add ± Pivot أولاً.",
            accentHex = "#A78BFA"
        ),
        "lab_expand" to ArabicButtonHelp(
            id = "lab_expand",
            englishTitle = "Expand",
            arabicTitle = "النشر (إزالة الأقواس)",
            whenToUse = "لتوزيع جداء أقواس أو نشر \$(a+b)^2\$ بعد عملية جبرية، أو لاختبار لماذا النشر المبكر يخفي العامل المشترك.",
            example = "نشر البسط:",
            exampleLatex = "(x-1)(x+2)=x^2+x-2",
            trapNote = "في غالبية نهايات \$\\frac{0}{0}\$، التعميل (Factor) هو المطلوب وليس النشر.",
            accentHex = "#60A5FA"
        ),
        "lab_common_denom" to ArabicButtonHelp(
            id = "lab_common_denom",
            englishTitle = "Common Denom",
            arabicTitle = "توحيد المقامات",
            whenToUse = "عند وجود كسرين منفصلين بينهما \$+\$ أو \$-\$ (في البسط أو المقام أو الكل)، يدمجهما في كسر واحد قبل المرافق أو الاختزال.",
            example = "دمج كسرين في مقام مشترك:",
            exampleLatex = "\\frac{1}{x}-\\frac{1}{2}=\\frac{2-x}{2x}",
            trapNote = "كثيراً ما يتبعه Factor أو Cancel أو Conjugate².",
            accentHex = "#F472B6"
        ),
        "lab_pivot" to ArabicButtonHelp(
            id = "lab_pivot",
            englishTitle = "Add ± Pivot",
            arabicTitle = "إضافة وطرح حد وسيط",
            whenToUse = "لفصل جذور مختلفة الرتبة (\$\\sqrt[3]{u}\$ مع \$\\sqrt{v}\$) أو حدود مركبة بإدخال \$(+c-c)\$ دون تغيير قيمة الصيغة.",
            example = "إضافة وطرح \$1\$:",
            exampleLatex = "\\sqrt[3]{x}-\\sqrt{x}=(\\sqrt[3]{x}-1)+(1-\\sqrt{x})",
            trapNote = "اختر قيمة تقابل نهاية أحد الحدود عند \$x_0\$ (يقترحها لك التطبيق تلقائياً).",
            accentHex = "#FBBF24"
        ),
        "lab_subst" to ArabicButtonHelp(
            id = "lab_subst",
            englishTitle = "Substitute t",
            arabicTitle = "تغيير المتغير",
            whenToUse = "لتبسيط النهاية بوضع \$t=x-x_0\$، أو \$t=\\frac{1}{x}\$، أو \$t=-x\$ (ممتاز عند \$-\\infty\$ للتخلص من فخ الإشارة)، أو \$t=\\sqrt{x}\$. يحدّث الصيغة ونقطة الأيلولة تلقائياً.",
            example = "عند \$x\\to-\\infty\$ نضع \$t=-x\$ فيصبح \$t\\to+\\infty\$:",
            exampleLatex = "x\\to -\\infty\\xrightarrow{t=-x}t\\to +\\infty,\\quad x=-t",
            trapNote = "بعد تغيير المتغير قد تحتاج Dominant Term أو Evaluate.",
            accentHex = "#FB923C"
        ),
        "lab_identity" to ArabicButtonHelp(
            id = "lab_identity",
            englishTitle = "Algebra Rule",
            arabicTitle = "قاعدة جبرية / مثلثية / ln / exp",
            whenToUse = "لتطبيق تحويلات خاصة: تحويل \$\\sqrt{x^2}=|x|\$ إلى \$-x\$ أو \$+x\$، أو \$\\tan\\to\\frac{\\sin}{\\cos}\$، أو \$1-\\cos\\to 2\\sin^2\$، أو خواص \$\\ln\$ و\$\\exp\$، أو تفكيك كسر \$\\frac{A+B}{C}\$، أو توحيد \$2^{2n}=4^n\$.",
            example = "عند \$x\\to-\\infty\$ نختار الإشارة السالبة:",
            exampleLatex = "\\sqrt{x^2}=|x|=-x\\qquad (x<0)",
            trapNote = "تتضمن القائمة أحياناً قاعدة فخ لتختبر الخطأ بنفسك وتشاهد أثره على النتيجة.",
            accentHex = "#34D399"
        ),
        "lab_evaluate" to ArabicButtonHelp(
            id = "lab_evaluate",
            englishTitle = "Evaluate Limit Now",
            arabicTitle = "حساب النهاية الآن",
            whenToUse = "في أي لحظة تريد التحقق من الناتج الحقيقي بواسطة SymPy، خصوصاً بعد ظهور شارة Direct ✓ أو بعد إزالة عدم التحديد.",
            example = "يعرض القيمة النهائية (مثل \$1\$ أو \$-\\infty\$ أو \$+\\infty\$)، أو ينبهك إن كانت النهاية يميناً مختلفة عن اليسار.",
            trapNote = "حتى لو بقيت الصيغة غير محددة، يعرض الجواب للمقارنة ثم يمكنك العودة بـ Undo.",
            accentHex = "#4ADE80"
        ),
        "lab_mul_div" to ArabicButtonHelp(
            id = "lab_mul_div",
            englishTitle = "× / ÷ E",
            arabicTitle = "الضرب والقسمة في أي تعبير",
            whenToUse = "لإظهار نفس المقدار فوق وتحت دون أن يختزله SymPy تلقائياً: ممتاز لإظهار \$3x \\cdot \\frac{\\sin(3x)}{3x}\$ أو القسمة على \$x\$ و\$x^2\$ و\$x^3\$ أو ضرب أي مرافق تكتبه بنفسك.",
            example = "ضرب وقسمة البسط في \$3x\$ لإظهار نهاية اعتيادية:",
            exampleLatex = "\\frac{\\sin(3x)}{x}\\xrightarrow{\\times/\\div\\;3x}3x\\cdot\\frac{\\sin(3x)}{3x}\\cdot\\frac{1}{x}",
            trapNote = "لا تكتب \$0\$ لأنه غير معرّف؛ ويمكنك دائماً التراجع بـ Undo.",
            accentHex = "#2DD4BF"
        ),
        "lab_custom_limit" to ArabicButtonHelp(
            id = "lab_custom_limit",
            englishTitle = "Custom Limit",
            arabicTitle = "إدخال أي نهاية من عندك",
            whenToUse = "للعب داخل Lab بأي تمرين من الفرض أو الوطني! اكتب التعبير ونقطة الأيلولة (أو اختصار مثل \$(sin(3x)-tan(x))/x^3 @ 0\$) واستعمل أزرار الرموز السريعة فوق الحقل.",
            example = "مثال سريع للصيغ المدعومة:",
            exampleLatex = "\\frac{\\sin(3x)-\\tan x}{x^3}\\;(x\\to 0),\\qquad \\sqrt{x^2+x}-x\\;(x\\to+\\infty)",
            trapNote = "تستطيع أيضاً التبديل بين \$x\$ و\$n\$، وبين يمين \$+\$ ويسار \$-\$ ونهاية ثنائية.",
            accentHex = "#38BDF8"
        ),
        "lab_node_touch" to ArabicButtonHelp(
            id = "lab_node_touch",
            englishTitle = "Tap Inside Formula",
            arabicTitle = "اللمس المباشر داخل المعادلة",
            whenToUse = "المس أي جزء داخل النهاية (مثلاً \$\\tan x\$ أو \$\\sin(3x)\$ أو \$\\sqrt{x^2}\$ أو \$\\ln(\\dots)\$) ليضيء بالأزرق وتظهر لك أزرار خاصة به وحده دون المساس بباقي الصيغة!",
            example = "اضغط \$\\uparrow\\text{Parent}\$ لتوسيع التحديد خطوة للأعلى (من \$3x\$ إلى \$\\sin(3x)\$ ثم البسط ثم الكسر كامل).",
            trapNote = "عندما تلمس نهاية اعتيادية مثل \$\\frac{\\sin u}{u}\$ وتختار زر تعويضها، يتحقق التطبيق أولاً أن \$u\\to 0\$ وإلا نبهك بالفخ!",
            accentHex = "#2DD4BF"
        ),

        // ==================== LAB TIME-TRAVEL BUTTONS ====================
        "lab_undo" to ArabicButtonHelp("lab_undo", "Undo", "تراجع خطوة للوراء", "يعود خطوة واحدة للخلف مع استعادة حالة جميع الأزرار لتجربة أداة أو مسار مختلف بحرية.", "مفيد لمقارنة Conjugate² مع Factor أو تصحيح تجربة خاطئة.", accentHex = "#3B82F6"),
        "lab_redo" to ArabicButtonHelp("lab_redo", "Redo", "إعادة الخطوة", "يتقدم خطوة للأمام مع استعادة خياراتها إذا تراجعت عنها ولم تغيّر المسار بعد.", "يمكنك أيضاً النقر مباشرةً على أي خطوة في سجل التحويلات بالأسفل.", accentHex = "#3B82F6"),
        "lab_reset" to ArabicButtonHelp("lab_reset", "Reset", "العودة للنهاية الأصلية", "يرجع مباشرةً إلى الخطوة \$0\$ (النهاية الأصلية) مع إعادة تفعيل أزرارها الأصلية دون خسارة التمرين.", "ممتاز إذا أردت إعادة حل نفس النهاية بطريقة أخرى.", accentHex = "#9CA3AF"),
        "lab_guide" to ArabicButtonHelp("lab_guide", "Guide", "إظهار الخطة المقترحة", "يعرض أو يخفي الترتيب النموذجي للأدوات لهذه النهاية كمرجع اختياري.", "استعمله فقط إذا احترت بأي زر تبدأ في Lab.", accentHex = "#FBBF24"),

        // ==================== FINAL SIGN / CATEGORY BUCKETS ====================
        "pos_inf" to ArabicButtonHelp("pos_inf", "+∞", "زائد ما لا نهاية", "اختره عندما تتجه النهاية إلى قيمة موجبة لا نهائية (درجة البسط أكبر بإشارة موجبة، أو \$\\frac{k}{0^+}\$ مع \$k>0\$).", "مثال:", "انتبه لإشارة المعامل الأكبر عند \$x\\to-\\infty\$.", accentHex = "#38BDF8", exampleLatex = "\\lim_{x\\to +\\infty}\\frac{x^2}{x}=+\\infty"),
        "neg_inf" to ArabicButtonHelp("neg_inf", "−∞", "ناقص ما لا نهاية", "اختره عندما تتجه النهاية إلى قيمة سالبة لا نهائية (مثلاً \$-x\$ عند \$+\\infty\$، أو \$\\frac{k}{0^-}\$ مع \$k>0\$).", "مثال:", "تحقق من إشارة المقام على اليمين واليسار قبل الحسم.", accentHex = "#F87171", exampleLatex = "\\lim_{x\\to -\\infty}\\left(\\sqrt{x^2+1}+2x\\right)=-\\infty"),
        "zero" to ArabicButtonHelp("zero", "0", "صفر", "اختره عندما تتفوق درجة المقام أو تتلاشى القيمة (مثلاً \$\\frac{x}{x^2}\$ أو \$\\frac{\\ln x}{x}\$ عند \$+\\infty\$، أو \$xe^x\$ عند \$-\\infty\$).", "مثال:", "في فرق الجذرين المتساويين في الدرجة والمعامل يؤول الفرق غالباً إلى \$0\$.", accentHex = "#A78BFA", exampleLatex = "\\lim_{x\\to +\\infty}\\left(\\sqrt{x^2+1}-\\sqrt{x^2-1}\\right)=0"),
        "pos_finite" to ArabicButtonHelp("pos_finite", "Real > 0", "عدد حقيقي موجب", "اختره عندما يكون الناتج عدداً ثابتاً أكبر قطعا من الصفر (الدرجتان متساويتان أو نهاية اعتيادية بنسبة موجبة).", "مثال:", "تأكد من تبسيط إشارة البسط والمقام معاً.", accentHex = "#4ADE80", exampleLatex = "\\lim_{x\\to +\\infty}\\left(\\sqrt{x^2+6x}-x\\right)=\\frac{6}{2}=3>0"),
        "neg_finite" to ArabicButtonHelp("neg_finite", "Real < 0", "عدد حقيقي سالب", "اختره عندما يكون الناتج عدداً ثابتاً أصغر قطعا من الصفر.", "مثال:", "انتبه لإشارة \$-\$ الناتجة عن \$\\sqrt{x^2}=-x\$ عند \$x\\to-\\infty\$.", accentHex = "#FBBF24", exampleLatex = "\\lim_{x\\to -\\infty}\\left(\\sqrt{x^2+6x}+x\\right)=-\\frac{6}{2}=-3<0"),

        // ==================== MODE PILLS ====================
        "mode_chain" to ArabicButtonHelp("mode_chain", "Step-by-Step", "الوضع الافتراضي: خطوة بخطوة", "تختار أداة واحدة في كل خطوة وتشاهد الشكل التالي مباشرةً، ثم تختتم بتحديد صنف النهاية (\$-\\infty\$، \$+\\infty\$، \$0\$، موجب، سالب).", "أفضل وضع لتدريب عقلك بهدوء وبناء التسلسل المنطقي.", accentHex = "#2DD4BF"),
        "mode_plan" to ArabicButtonHelp("mode_plan", "Plan", "خطة الحل الكاملة بالترتيب", "تختار جميع الأدوات دفعةً واحدة بالترتيب الصحيح قبل التحقق، بدون مشاهدة الخطوات الوسيطة.", "أقرب وضع لما يفعله عقلك في الثواني الأولى من الامتحان الوطني.", accentHex = "#3B82F6"),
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

                // When to use (KaTeX inline math isolated LTR inside RTL Arabic prose)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = OledColors.SurfaceElevated,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "متى أستعمل هذا الزر بالضبط؟",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        KaTeXProseView(
                            text = help.whenToUse,
                            lang = "ar",
                            dir = "rtl",
                            fontPx = 13.5f,
                            colorHex = "#f8fafc",
                            fallbackColor = OledColors.TextPrimary,
                            minHeightDp = 28
                        )
                    }
                }

                // Quick Example (dedicated centered LTR KaTeX formula block + optional Arabic caption)
                if (help.example.isNotBlank() || help.exampleLatex.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = OledColors.PrimarySoft,
                        border = BorderStroke(1.dp, OledColors.Primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
                                Text("مثال سريع:", style = MaterialTheme.typography.labelSmall, color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold)
                            }
                            if (help.example.isNotBlank()) {
                                KaTeXProseView(
                                    text = help.example,
                                    lang = "ar",
                                    dir = "rtl",
                                    fontPx = 12.8f,
                                    colorHex = "#f1f5f9",
                                    fallbackColor = OledColors.TextPrimary,
                                    minHeightDp = 22
                                )
                            }
                            if (help.exampleLatex.isNotBlank()) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = OledColors.Background,
                                        border = BorderStroke(1.dp, OledColors.BorderStrong)
                                    ) {
                                        KaTeXFormulaView(
                                            latex = help.exampleLatex,
                                            displayMode = true,
                                            fontPx = 16f,
                                            minScale = 0.65f,
                                            centerWhenFits = true,
                                            minHeightDp = 46,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Trap Warning (KaTeX inline math isolated LTR inside RTL Arabic prose)
                if (help.trapNote.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = OledColors.AmberSoft,
                        border = BorderStroke(1.dp, OledColors.Amber.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OledColors.Amber, modifier = Modifier.size(18.dp))
                                Text("انتبه / لا تخلطه مع:", style = MaterialTheme.typography.labelSmall, color = OledColors.Amber, fontWeight = FontWeight.Bold)
                            }
                            KaTeXProseView(
                                text = help.trapNote,
                                lang = "ar",
                                dir = "rtl",
                                fontPx = 12.8f,
                                colorHex = "#f8fafc",
                                fallbackColor = OledColors.TextPrimary,
                                minHeightDp = 24
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
