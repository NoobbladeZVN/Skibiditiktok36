package com.example.core

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

object MathTextFormatter {

    private val latexSymbolMap = listOf(
        "\\Leftrightarrow" to "⇔",
        "\\iff" to "⇔",
        "\\Rightarrow" to "⇒",
        "\\implies" to "⇒",
        "\\rightarrow" to "→",
        "\\to" to "→",
        "\\leftarrow" to "←",
        "\\times" to "×",
        "\\cdot" to "·",
        "\\div" to "÷",
        "\\pm" to "±",
        "\\mp" to "∓",
        "\\leq" to "≤",
        "\\le" to "≤",
        "\\geq" to "≥",
        "\\ge" to "≥",
        "\\neq" to "≠",
        "\\ne" to "≠",
        "\\approx" to "≈",
        "\\equiv" to "≡",
        "\\infty" to "∞",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\Delta" to "Δ",
        "\\delta" to "δ",
        "\\theta" to "θ",
        "\\lambda" to "λ",
        "\\pi" to "π",
        "\\sigma" to "σ",
        "\\phi" to "φ",
        "\\omega" to "ω",
        "\\degree" to "°",
        "\\circ" to "°",
        "\\forall" to "∀",
        "\\exists" to "∃",
        "\\notin" to "∉",
        "\\in" to "∈",
        "\\cup" to "∪",
        "\\cap" to "∩",
        "\\emptyset" to "∅",
        "\\subset" to "⊂",
        "\\subseteq" to "⊆",
        "\\perp" to "⊥",
        "\\parallel" to "∥",
        "\\angle" to "∠",
        "\\triangle" to "△",
        "\\ldots" to "…",
        "\\dots" to "…"
    )

    private val superscriptDigits = mapOf(
        '0' to '⁰',
        '1' to '¹',
        '2' to '²',
        '3' to '³',
        '4' to '⁴',
        '5' to '⁵',
        '6' to '⁶',
        '7' to '⁷',
        '8' to '⁸',
        '9' to '⁹',
        'n' to 'ⁿ'
    )

    private val subscriptDigits = mapOf(
        '0' to '₀',
        '1' to '₁',
        '2' to '₂',
        '3' to '₃',
        '4' to '₄',
        '5' to '₅',
        '6' to '₆',
        '7' to '₇',
        '8' to '₈',
        '9' to '₉'
    )

    fun formatToReadableText(raw: String, splitSteps: Boolean = false): String {
        if (raw.isBlank()) return raw
        var text = raw.replace("\r\n", "\n")

        // 1. Strip LaTeX math delimiters $$...$$ and $...$
        text = Regex("""\$\$([\s\S]*?)\$\$""").replace(text) { match ->
            "\n" + match.groupValues[1].trim() + "\n"
        }
        text = Regex("""\$([^$\n]+?)\$""").replace(text) { match ->
            match.groupValues[1]
        }
        // Clean stray paired \( ... \) or \[ ... \]
        text = text.replace("\\(", "").replace("\\)", "")
            .replace("\\[", "").replace("\\]", "")

        // 2. Unwrap formatting wrappers like \mathbf{...}, \text{...}, \mathrm{...}, \textbf{...}
        val wrapperRegex = Regex("""\\(?:mathbf|textbf|text|mathrm|mathit|boldsymbol|boxed)\{([^{}]*)\}""")
        repeat(3) {
            text = wrapperRegex.replace(text) { it.groupValues[1] }
        }
        text = text.replace("\\left", "").replace("\\right", "")

        // 3. Convert \frac{a}{b} and \dfrac{a}{b} into clean fractions
        val fracRegex = Regex("""\\d?frac\{([^{}]+)\}\{([^{}]+)\}""")
        repeat(2) {
            text = fracRegex.replace(text) { match ->
                val num = match.groupValues[1].trim()
                val den = match.groupValues[2].trim()
                val numFormatted = if (num.any { it == '+' || it == '-' || it == ' ' }) "($num)" else num
                val denFormatted = if (den.any { it == '+' || it == '-' || it == ' ' }) "($den)" else den
                "$numFormatted/$denFormatted"
            }
        }

        // 4. Convert \sqrt{x} into √x or √(x)
        val sqrtRegex = Regex("""\\sqrt\{([^{}]+)\}""")
        text = sqrtRegex.replace(text) { match ->
            val inner = match.groupValues[1].trim()
            if (inner.length <= 2 && inner.all { it.isLetterOrDigit() }) "√$inner" else "√($inner)"
        }

        // 5. Replace LaTeX math symbols with Unicode
        for ((cmd, sym) in latexSymbolMap) {
            text = text.replace(cmd, sym)
        }

        // 6. Convert ^\circ -> ° and simple superscripts/subscripts like x^2 -> x², a_1 -> a₁
        text = text.replace("^\\circ", "°").replace("^{\\circ}", "°")
        text = Regex("""\^\{([0-9n])\}""").replace(text) { match ->
            superscriptDigits[match.groupValues[1][0]]?.toString() ?: match.value
        }
        text = Regex("""\^([0-9n])(?![0-9a-zA-Z])""").replace(text) { match ->
            superscriptDigits[match.groupValues[1][0]]?.toString() ?: match.value
        }
        text = Regex("""_\{([0-9])\}""").replace(text) { match ->
            subscriptDigits[match.groupValues[1][0]]?.toString() ?: match.value
        }
        text = Regex("""_([0-9])(?![0-9a-zA-Z])""").replace(text) { match ->
            subscriptDigits[match.groupValues[1][0]]?.toString() ?: match.value
        }

        // 7. Clean markdown headings, horizontal rules, and bullet stars
        text = text.lines().joinToString("\n") { line ->
            val trimmed = line.trim()
            when {
                trimmed == "---" || trimmed == "***" -> ""
                trimmed.startsWith("### ") -> "**${trimmed.removePrefix("### ").trim().removeSurrounding("**")}**"
                trimmed.startsWith("## ") -> "**${trimmed.removePrefix("## ").trim().removeSurrounding("**")}**"
                trimmed.startsWith("# ") -> "**${trimmed.removePrefix("# ").trim().removeSurrounding("**")}**"
                trimmed.startsWith("* ") -> "• ${trimmed.removePrefix("* ").trimStart()}"
                trimmed.startsWith("- ") -> "• ${trimmed.removePrefix("- ").trimStart()}"
                else -> line
            }
        }

        // 8. Split packed "Bước 1:", "Bước 2:" or "Ý 1:", "Ý 2:" onto separate paragraphs
        if (splitSteps) {
            text = Regex("""(?<!\n)\s+(?=(?:Bước\s+\d+|Ý\s+\d+|Câu\s+\d+)\s*:)""").replace(text, "\n\n")
        }

        // Normalize excessive blank lines
        text = Regex("""\n{3,}""").replace(text, "\n\n").trim()
        return text
    }

    fun buildStyledAnnotatedString(
        formattedText: String,
        stepHighlightColor: Color
    ): AnnotatedString {
        return buildAnnotatedString {
            val lines = formattedText.split("\n")
            lines.forEachIndexed { lineIdx, rawLine ->
                if (lineIdx > 0) append("\n")
                var cursor = 0
                val stepPrefix = Regex("""^(Bước\s+\d+\s*:|Ý\s+\d+\s*:|Câu\s+\d+\s*:)""").find(rawLine)
                if (stepPrefix != null) {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            color = stepHighlightColor
                        )
                    ) {
                        append(stepPrefix.value)
                    }
                    cursor = stepPrefix.range.last + 1
                }

                val remaining = rawLine.substring(cursor)
                val boldRegex = Regex("""\*\*(.+?)\*\*""")
                var idx = 0
                for (match in boldRegex.findAll(remaining)) {
                    if (match.range.first > idx) {
                        append(remaining.substring(idx, match.range.first))
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(match.groupValues[1])
                    }
                    idx = match.range.last + 1
                }
                if (idx < remaining.length) {
                    append(remaining.substring(idx))
                }
            }
        }
    }
}

@Composable
fun FormattedStudyText(
    rawText: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    splitSteps: Boolean = false,
    stepHighlightColor: Color = MaterialTheme.colorScheme.primary
) {
    val cleanText = remember(rawText, splitSteps) {
        MathTextFormatter.formatToReadableText(rawText, splitSteps = splitSteps)
    }
    val styled = remember(cleanText, stepHighlightColor) {
        MathTextFormatter.buildStyledAnnotatedString(cleanText, stepHighlightColor)
    }
    Text(
        text = styled,
        style = style,
        color = color,
        modifier = modifier
    )
}
