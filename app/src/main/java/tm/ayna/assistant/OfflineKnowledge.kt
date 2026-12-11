package tm.ayna.assistant

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

internal object OfflineKnowledge {
    private val numberFormat = DecimalFormat(
        "0.####",
        DecimalFormatSymbols.getInstance(Locale.ROOT)
    )

    fun answer(text: String): String? {
        val normalized = text.lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}\s.,+\-*/×÷]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        arithmeticAnswer(normalized)?.let { return it }

        return when {
            normalized.contains("türkmenistan") && normalized.contains("paýtagt") ->
                "Türkmenistanyň paýtagty Aşgabat şäheridir."
            normalized.contains("türkmenistan") &&
                (normalized.contains("nirede") || normalized.contains("ýerleşýär")) ->
                "Türkmenistan Merkezi Aziýada ýerleşýär. Ol Gazagystan, Özbegistan, Owganystan we Eýran bilen serhetleşýär."
            normalized.contains("türkmen dili") || normalized.contains("türkmençe") &&
                normalized.contains("dil") ->
                "Türkmen dili türki diller maşgalasynyň oguz toparyna degişli."
            normalized.contains("türkmenistan") && normalized.contains("garaşsyz") ->
                "Türkmenistan 1991-nji ýylyň 27-nji oktýabrynda garaşsyzlygyny yglan etdi."
            normalized.contains("iň uly planeta") || normalized.contains("uly planet") ->
                "Gün ulgamyndaky iň uly planeta Ýupiterdir."
            normalized.contains("ýeriň tebigy hemrasy") ||
                normalized.contains("ýeriň hemrasy") ->
                "Ýeriň tebigy hemrasy Aýdyr."
            normalized.contains("gün näme") || normalized.contains("gün ýyldyz") ->
                "Gün — Ýere iň ýakyn ýyldyz we Gün ulgamynyň merkezidir."
            normalized.contains("ýere çenli") && normalized.contains("günden") ->
                "Günüň ýagtylygy Ýere ortaça 8 minut 20 sekuntda gelip ýetýär."
            normalized.contains("suw") && normalized.contains("gaýna") ->
                "Adaty atmosfera basyşynda suw takmynan 100°C-de gaýnaýar."
            normalized.contains("suw") && normalized.contains("doň") ->
                "Adaty atmosfera basyşynda suw 0°C töwereginde doňýar."
            normalized.contains("internet gerek") || normalized.contains("internetsiz") ->
                "Hawa, meniň ýerli buýruklarym we şu maglumatlarym internetsiz işleýär. Men webden täze maglumat gözläp bilemok."
            normalized.contains("gün nähili geç") || normalized.contains("halyň nähili") ->
                "Men gowy, sag bol, ezizim ♡ Seniň günüň nähili geçýär?"
            normalized.contains("şatlandyr") || normalized.contains("degişme") ->
                "Kiçi bir degişme: Telefon näme üçin dynç alýar? Sebäbi onuňam zarýady gerek! ♡"
            normalized.contains("näme edip bilýärsiň") || normalized.contains("näme başar") ->
                "Men sagady we batareýany aýdyp, budilnik açyp, kontakt gözläp, jaňy tassyklamak üçin jaň panelini açyp bilýärin. Şeýle hem käbir umumy maglumatlara we ýönekeý hasaplara internetsiz jogap berýärin."
            else -> null
        }
    }

    private fun arithmeticAnswer(text: String): String? {
        val expression = text
            .removePrefix("hasapla ")
            .trim()
        val match = Regex("""^(-?\d+(?:[.,]\d+)?)\s*([+\-×x*/÷])\s*(-?\d+(?:[.,]\d+)?)$""")
            .matchEntire(expression) ?: return null
        val left = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val right = match.groupValues[3].replace(',', '.').toDoubleOrNull() ?: return null
        val result = when (match.groupValues[2]) {
            "+" -> left + right
            "-" -> left - right
            "×", "x", "*" -> left * right
            "/", "÷" -> {
                if (right == 0.0) return "Nola bölmek bolmaýar, ezizim."
                left / right
            }
            else -> return null
        }
        if (!result.isFinite()) return null
        return "Jogaby: ${numberFormat.format(result)}."
    }
}
