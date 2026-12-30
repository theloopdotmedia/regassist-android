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
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import com.theloop.regassist.R
import com.theloop.regassist.feature.form.domain.AddressKind
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.DEALER_ITEM
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Layout
import com.theloop.regassist.feature.form.domain.ItemOrder
import com.theloop.regassist.feature.form.domain.OutputDateFormat
import com.theloop.regassist.feature.form.domain.address
import com.theloop.regassist.feature.form.domain.addressPart
import com.theloop.regassist.feature.form.domain.applies
import com.theloop.regassist.feature.form.domain.normalized
import com.theloop.regassist.feature.form.domain.outputValue
import com.theloop.regassist.feature.form.ui.label
import com.theloop.regassist.feature.settings.domain.DealerProfile
import com.theloop.regassist.feature.settings.domain.trimmed
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes [form] as a Form 20 style PDF in the app's cache, laid out by [layout], and returns a shareable URI. */
suspend fun exportForm20Pdf(
    context: Context,
    layout: Form20Layout,
    form: Form20,
    dealer: DealerProfile,
): Uri = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, PDF_DIR).apply { mkdirs() }
    // Only the latest export is needed; older ones were already shared.
    dir.listFiles()?.forEach { it.delete() }
    val name = form.normalized().vehicle.chassisNumber.ifBlank { "draft" }
    val file = File(dir, "Form20_$name.pdf")

    val document = PdfDocument()
    Form20Pages(context, document).draw(layout, form, dealer.trimmed())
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
private const val ROW_HEIGHT = 20f
private const val LINE_HEIGHT = 14f
private const val SIGNATURE_BLOCK = 110f

/**
 * Draws the form on as many A4 pages as it needs: the config's title, a row per value with its
 * official item number and label from the config, the finance note, and signature lines.
 */
private class Form20Pages(private val context: Context, private val document: PdfDocument) {
    private val text = paint(10f)
    private val muted = paint(10f, color = Color.DKGRAY)
    private val bold = paint(10f, bold = true)
    private val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.75f }
    private val today = LocalDate.now()
    private var page: PdfDocument.Page = newPage()
    private val canvas: Canvas get() = page.canvas
    private var y = MARGIN
    private var lastItem: String? = null

    fun draw(layout: Form20Layout, form: Form20, dealer: DealerProfile) {
        heading(layout.title)
        // The printed form runs in item order, whichever order the app asks for things in.
        val numbered = layout.fields
            .mapNotNull { spec -> spec.item?.let { it to spec } }
            .sortedWith(compareBy(ItemOrder) { it.first })
        var dealerDrawn = false
        for ((item, spec) in numbered) {
            if (!dealerDrawn && ItemOrder.compare(item, DEALER_ITEM) > 0) dealerDrawn = dealerRows(dealer)
            val address = spec.field.addressPart()
            when {
                // Each address prints on one row, under its first part.
                address == null -> row(item, spec.label, value(form, spec.field))
                address.second == AddressPart.Line1 -> row(item, context.getString(address.first.label), addressValue(form, address.first))
            }
        }
        if (!dealerDrawn) dealerRows(dealer)
        section(R.string.pdf_section_finance)
        row(null, layout.spec(Form20Field.FinanceType).label, value(form, Form20Field.FinanceType))
        if (form.applies(Form20Field.FinancierName)) {
            row(null, layout.spec(Form20Field.FinancierName).label, value(form, Form20Field.FinancierName))
            row(null, context.getString(AddressKind.Financier.label), addressValue(form, AddressKind.Financier))
        }
        signatures()
        document.finishPage(page)
    }

    /** Item 10, from the dealer profile. Returns true once drawn. */
    private fun dealerRows(dealer: DealerProfile): Boolean {
        row(DEALER_ITEM, context.getString(R.string.label_dealer_name), dealer.name)
        row(DEALER_ITEM, context.getString(R.string.label_dealer_address), dealer.address.formatted())
        return true
    }

    private fun value(form: Form20, field: Form20Field): String =
        form.outputValue(field, today) ?: context.getString(if (form.applies(field)) R.string.not_entered else R.string.not_applicable)

    private fun addressValue(form: Form20, kind: AddressKind): String = when {
        kind == AddressKind.Temporary && form.owner.temporarySameAsPermanent ->
            context.getString(R.string.label_same_as_permanent)
        else -> form.normalized().address(kind).formatted().ifEmpty { context.getString(R.string.not_entered) }
    }

    private fun newPage(): PdfDocument.Page =
        document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, document.pages.size + 1).create())

    /** Moves to a new page unless [height] more points fit on this one. */
    private fun ensureSpace(height: Float) {
        if (y + height <= PAGE_HEIGHT - MARGIN) return
        document.finishPage(page)
        page = newPage()
        y = MARGIN + 10f
    }

    private fun heading(title: String) {
        val center = PAGE_WIDTH / 2f
        y += 10f
        canvas.drawText(title, center, y, paint(14f, bold = true, center = true))
        y += 16f
        canvas.drawText(context.getString(R.string.pdf_rule), center, y, paint(10f, color = Color.DKGRAY, center = true))
        y += 16f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, rule.apply { color = Color.BLACK })
        rule.color = Color.LTGRAY
        y += 14f
    }

    private fun section(@StringRes title: Int) {
        // Keep a heading with at least its first row.
        ensureSpace(ROW_HEIGHT * 3)
        y += 10f
        canvas.drawRect(MARGIN, y - 12f, PAGE_WIDTH - MARGIN, y + 5f, Paint().apply { color = SECTION_BAND })
        canvas.drawText(context.getString(title), MARGIN + 6f, y, bold)
        y += ROW_HEIGHT
    }

    /** A labelled value, numbered with [item] unless the row above had the same number. */
    private fun row(item: String?, label: String, value: String) {
        val lines = wrap(value)
        ensureSpace(ROW_HEIGHT + (lines.size - 1) * LINE_HEIGHT)
        if (item != null && item != lastItem) canvas.drawText("$item.", MARGIN + 4f, y, muted)
        lastItem = item
        canvas.drawText(label, MARGIN + 34f, y, muted)
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, VALUE_X, y + index * LINE_HEIGHT, text)
        }
        y += (lines.size - 1) * LINE_HEIGHT
        canvas.drawLine(MARGIN, y + 7f, PAGE_WIDTH - MARGIN, y + 7f, rule)
        y += ROW_HEIGHT
    }

    // Wrap rather than cut off a long value, such as an address.
    private fun wrap(value: String): List<String> = buildList {
        var rest = value
        while (rest.isNotEmpty()) {
            val count = text.breakText(rest, true, PAGE_WIDTH - MARGIN - VALUE_X, null)
            add(rest.substring(0, count))
            rest = rest.substring(count).trimStart()
        }
    }.ifEmpty { listOf("") }

    private fun signatures() {
        ensureSpace(SIGNATURE_BLOCK)
        val lineY = maxOf(y + 40f, PAGE_HEIGHT - MARGIN - SIGNATURE_BLOCK + 40f)
        val half = (PAGE_WIDTH - 2 * MARGIN) / 2
        canvas.drawLine(MARGIN, lineY, MARGIN + half - 30f, lineY, rule.apply { color = Color.BLACK })
        canvas.drawLine(MARGIN + half + 30f, lineY, PAGE_WIDTH - MARGIN, lineY, rule)
        canvas.drawText(context.getString(R.string.pdf_owner_signature), MARGIN, lineY + 16f, muted)
        canvas.drawText(context.getString(R.string.pdf_dealer_signature), MARGIN + half + 30f, lineY + 16f, muted)
        canvas.drawText("${context.getString(R.string.pdf_date)}: ____________", MARGIN, lineY + 40f, muted)
        canvas.drawText(
            context.getString(R.string.pdf_note, today.format(OutputDateFormat)),
            MARGIN,
            PAGE_HEIGHT - MARGIN + 20f,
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

    private companion object {
        val SECTION_BAND = Color.rgb(0xEE, 0xEF, 0xF5)
    }
}
