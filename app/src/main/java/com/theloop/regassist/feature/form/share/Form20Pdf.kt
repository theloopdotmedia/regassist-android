package com.theloop.regassist.feature.form.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.theloop.regassist.R
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.normalized
import com.theloop.regassist.feature.form.domain.outputValue
import com.theloop.regassist.feature.form.ui.label
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes [form] as a Form 20 style PDF in the app's cache and returns a shareable URI. */
suspend fun exportForm20Pdf(context: Context, form: Form20): Uri = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, PDF_DIR).apply { mkdirs() }
    // Only the latest export is needed; older ones were already shared.
    dir.listFiles()?.forEach { it.delete() }
    val name = form.normalized().vehicle.chassisNumber.ifBlank { "draft" }
    val file = File(dir, "Form20_$name.pdf")

    val document = PdfDocument()
    val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
    Form20Page(context, page.canvas).draw(form)
    document.finishPage(page)
    file.outputStream().use(document::writeTo)
    document.close()

    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/** Opens the system share sheet for a PDF from [exportForm20Pdf]. */
fun shareForm20Pdf(context: Context, uri: Uri) {
    val subject = context.getString(R.string.pdf_title)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        // Lets the share sheet preview the file.
        clipData = ClipData.newRawUri(subject, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}

private const val PDF_DIR = "pdfs"

// A4 in PostScript points.
private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN = 48f
private const val VALUE_X = 300f
private const val ROW_HEIGHT = 22f
private const val LINE_HEIGHT = 14f

/**
 * Draws one A4 page: the Form 20 heading, a numbered row per field grouped like the app's steps,
 * and signature lines. Every field fits on one page, so there's no pagination.
 */
private class Form20Page(private val context: Context, private val canvas: Canvas) {
    private val text = paint(11f)
    private val muted = paint(11f, color = Color.DKGRAY)
    private val bold = paint(11f, bold = true)
    private val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.75f }
    private var y = MARGIN

    fun draw(form: Form20) {
        heading()
        var number = 1
        for (step in FormStep.entries - FormStep.Review) {
            section(context.getString(step.pdfTitle))
            if (step == FormStep.FinanceInsurance) {
                val hypothecated = form.finance.isHypothecated
                row(number++, context.getString(R.string.label_hypothecated), context.getString(if (hypothecated) R.string.yes else R.string.no))
            }
            for (field in step.fields) {
                val value = form.outputValue(field) ?: context.getString(R.string.not_applicable)
                row(number++, context.getString(field.label), value)
            }
        }
        signatures()
    }

    private fun heading() {
        val center = PAGE_WIDTH / 2f
        y += 10f
        canvas.drawText(context.getString(R.string.pdf_title).uppercase(), center, y, paint(18f, bold = true, center = true))
        y += 16f
        canvas.drawText(context.getString(R.string.pdf_rule), center, y, paint(10f, color = Color.DKGRAY, center = true))
        y += 18f
        canvas.drawText(context.getString(R.string.pdf_subtitle), center, y, paint(12f, center = true))
        y += 16f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, rule.apply { color = Color.BLACK })
        rule.color = Color.LTGRAY
        y += 14f
    }

    private fun section(title: String) {
        y += 12f
        canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 6f, Paint().apply { color = SECTION_BAND })
        canvas.drawText(title, MARGIN + 6f, y, bold)
        y += ROW_HEIGHT
    }

    private fun row(number: Int, label: String, value: String) {
        canvas.drawText("$number.", MARGIN + 6f, y, muted)
        canvas.drawText(label, MARGIN + 30f, y, muted)
        // Wrap rather than cut off a long value, such as an owner's full name.
        var rest = value
        while (true) {
            val count = text.breakText(rest, true, PAGE_WIDTH - MARGIN - VALUE_X, null)
            canvas.drawText(rest, 0, count, VALUE_X, y, text)
            rest = rest.substring(count).trimStart()
            if (rest.isEmpty()) break
            y += LINE_HEIGHT
        }
        canvas.drawLine(MARGIN, y + 7f, PAGE_WIDTH - MARGIN, y + 7f, rule)
        y += ROW_HEIGHT
    }

    private fun signatures() {
        val lineY = PAGE_HEIGHT - 130f
        val half = (PAGE_WIDTH - 2 * MARGIN) / 2
        canvas.drawLine(MARGIN, lineY, MARGIN + half - 30f, lineY, rule.apply { color = Color.BLACK })
        canvas.drawLine(MARGIN + half + 30f, lineY, PAGE_WIDTH - MARGIN, lineY, rule)
        canvas.drawText(context.getString(R.string.pdf_owner_signature), MARGIN, lineY + 16f, muted)
        canvas.drawText(context.getString(R.string.pdf_dealer_signature), MARGIN + half + 30f, lineY + 16f, muted)
        canvas.drawText("${context.getString(R.string.pdf_date)}: ____________", MARGIN, lineY + 46f, muted)

        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        canvas.drawText(
            context.getString(R.string.pdf_note, today),
            MARGIN,
            PAGE_HEIGHT - MARGIN,
            paint(8f, color = Color.GRAY),
        )
    }

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK, center: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (center) textAlign = Paint.Align.CENTER
        }

    private val FormStep.pdfTitle: Int
        get() = when (this) {
            FormStep.Owner -> R.string.section_owner
            FormStep.Vehicle -> R.string.section_vehicle
            else -> R.string.pdf_section_finance_insurance
        }

    private companion object {
        val SECTION_BAND = Color.rgb(0xEE, 0xEF, 0xF5)
    }
}
