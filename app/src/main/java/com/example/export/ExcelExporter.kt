package com.example.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.Receipt
import com.example.data.ReceiptLineItem
import com.example.data.ReceiptType
import com.example.data.Vehicle
import com.example.data.computeVehicleStats
import com.example.data.computeWarrantyExpiryDate
import com.example.data.evaluateWarrantyStatus
import com.example.data.formatWarrantyTerm
import com.example.data.todayIsoDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Zero-dependency pure-Kotlin Office Open XML (.xlsx) workbook generator.
 * Produces a styled 8-sheet Excel workbook:
 *   1. All Receipts (currency formatting, location, vehicle, buyer, card last 4, SUM formulas)
 *   2. Gas Log (native units + normalized $/L & $/gal, odometer, vehicle, location, AVERAGEIF)
 *   3. Grocery Items (itemized products with season, buyer, card last 4, location, SUM formula)
 *   4. Garage Summary (per-vehicle gas cost, distance km/mi, volume L/gal, avg price, L/100km & MPG)
 *   5. Transit Log (TransLink, bus, taxi, BC Ferries fares, location, route notes, SUM formulas)
 *   6. Prescriptions (Tax) (tax year, Pharmacy/Eye Care, clinic, patient/buyer, Rx details, annual totals)
 *   7. Miscellaneous (custom category, merchant, buyer, location, notes & totals)
 *   8. Warranties (purchase date, store, product, serial/model, term, expiry, status, photos & totals)
 */
object ExcelExporter {

    const val XLSX_MIME_TYPE =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun suggestedFileName(scopeLabel: String = "All"): String {
        val cleanScope = scopeLabel.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        return "snapledger_${cleanScope}_${todayIsoDate()}.xlsx"
    }

    suspend fun writeToUri(
        context: Context,
        uri: Uri,
        receipts: List<Receipt>,
        vehicles: List<Vehicle> = emptyList()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open destination file for writing.")
            out.use { writeWorkbook(it, receipts, vehicles) }
        }
    }

    suspend fun exportToShareUri(
        context: Context,
        receipts: List<Receipt>,
        vehicles: List<Vehicle> = emptyList(),
        scopeLabel: String = "All"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, suggestedFileName(scopeLabel))
            FileOutputStream(file).use { writeWorkbook(it, receipts, vehicles) }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }

    fun writeWorkbook(
        outputStream: OutputStream,
        receipts: List<Receipt>,
        vehicles: List<Vehicle> = emptyList()
    ) {
        val sorted = receipts.sortedWith(
            compareByDescending<Receipt> { it.purchaseDate }.thenBy { it.merchantName }
        )
        val gasReceipts = sorted.filter { it.parsedType == ReceiptType.GAS }
        val transitReceipts = sorted.filter { it.parsedType == ReceiptType.TRANSIT }
        val prescriptionReceipts = sorted.filter { it.parsedType == ReceiptType.PRESCRIPTION }
        val warrantyReceipts = sorted.filter { it.parsedType == ReceiptType.WARRANTY }
        val miscReceipts = sorted.filter { it.parsedType == ReceiptType.MISC }
        val groceryItems = sorted
            .filter { it.parsedType == ReceiptType.GROCERY }
            .flatMap { receipt ->
                receipt.lineItems.map { item -> receipt to item }
            }

        ZipOutputStream(outputStream).use { zip ->
            zip.writeTextEntry("[Content_Types].xml", contentTypesXml())
            zip.writeTextEntry("_rels/.rels", rootRelsXml())
            zip.writeTextEntry("xl/workbook.xml", workbookXml())
            zip.writeTextEntry("xl/_rels/workbook.xml.rels", workbookRelsXml())
            zip.writeTextEntry("xl/styles.xml", stylesXml())
            zip.writeTextEntry("xl/worksheets/sheet1.xml", buildAllReceiptsSheet(sorted))
            zip.writeTextEntry("xl/worksheets/sheet2.xml", buildGasSheet(gasReceipts))
            zip.writeTextEntry("xl/worksheets/sheet3.xml", buildGroceryItemsSheet(groceryItems))
            zip.writeTextEntry("xl/worksheets/sheet4.xml", buildGarageSummarySheet(vehicles, gasReceipts))
            zip.writeTextEntry("xl/worksheets/sheet5.xml", buildTransitSheet(transitReceipts))
            zip.writeTextEntry("xl/worksheets/sheet6.xml", buildPrescriptionsSheet(prescriptionReceipts))
            zip.writeTextEntry("xl/worksheets/sheet7.xml", buildMiscSheet(miscReceipts))
            zip.writeTextEntry("xl/worksheets/sheet8.xml", buildWarrantiesSheet(warrantyReceipts))
        }
    }

    private fun ZipOutputStream.writeTextEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    // Style indices in xl/styles.xml:
    // 0 = Default body text
    // 1 = Header (Deep Emerald fill #0F3D3E, bold white text)
    // 2 = Currency ($#,##0.00)
    // 3 = Fuel unit price ($#,##0.000)
    // 4 = Volume / Qty (0.000)
    // 5 = Integer (#,##0)
    // 6 = Total label (bold, mint fill #E6F2EE)
    // 7 = Total currency (bold, mint fill, $#,##0.00)
    // 8 = Total volume (bold, mint fill, 0.000)
    // 9 = Total fuel price (bold, mint fill, $#,##0.000)
    // 10 = Alternate zebra text (#F6F4EE)
    // 11 = Alternate zebra currency (#F6F4EE)
    // 12 = Alternate zebra fuel price (#F6F4EE)
    // 13 = Alternate zebra volume (#F6F4EE)
    // 14 = Alternate zebra integer (#F6F4EE)
    // 15 = 2-decimal number (0.00)
    // 16 = Alternate zebra 2-decimal number (#F6F4EE)
    // 17 = Total 2-decimal number (bold, mint fill, 0.00)
    // 18 = Total integer (bold, mint fill, #,##0)

    private fun buildAllReceiptsSheet(receipts: List<Receipt>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(
            13, 10, 10, 24, 18, 12, 11, 12, 12, 12,
            10, 11, 12, 14, 10, 12, 16, 15, 14, 9, 16, 24, 24, 11
        )
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Date", "Season", "Type", "Store / Station", "Car", "Buyer", "Card Last 4",
            "Subtotal", "Tax", "Total", "Fuel Unit", "Fuel Vol", "Price / Unit",
            "Fuel Grade", "Dist Unit", "Odometer", "Region", "Province / State",
            "Country", "Items", "Payment", "Address", "Notes", "Source"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        receipts.forEachIndexed { idx, r ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val sPpu = if (alt) 12 else 3
            val sVol = if (alt) 13 else 4
            val sInt = if (alt) 14 else 5
            val sDec2 = if (alt) 16 else 15
            val isGas = r.parsedType == ReceiptType.GAS
            val buyerLabel = buildString {
                if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                if (r.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" - ")
                    append(r.buyerName)
                }
            }

            val typeDisplay = when {
                r.parsedType == ReceiptType.MISC && r.customCategory.isNotBlank() -> "Misc (${r.customCategory})"
                r.parsedType == ReceiptType.PRESCRIPTION && r.isEyeCare -> "Prescriptions (Eye Care)"
                else -> r.parsedType.displayLabel
            }

            val cells = listOf(
                strCell("A", rowNum, r.purchaseDate, sText),
                strCell("B", rowNum, r.season.label, sText),
                strCell("C", rowNum, typeDisplay, sText),
                strCell("D", rowNum, r.merchantName, sText),
                strCell("E", rowNum, if (isGas) r.vehicleName else "", sText),
                strCell("F", rowNum, buyerLabel, sText),
                strCell("G", rowNum, r.cardLast4, sText),
                numCell("H", rowNum, r.subtotal, sCurr),
                numCell("I", rowNum, r.tax, sCurr),
                numCell("J", rowNum, r.total, sCurr),
                strCell("K", rowNum, if (isGas) r.parsedFuelUnit.shortLabel else "", sText),
                if (isGas && r.effectiveFuelVolume > 0.0) numCell("L", rowNum, r.effectiveFuelVolume, sVol) else strCell("L", rowNum, "", sText),
                if (isGas && r.effectivePricePerUnit > 0.0) numCell("M", rowNum, r.effectivePricePerUnit, sPpu) else strCell("M", rowNum, "", sText),
                strCell("N", rowNum, if (isGas) r.fuelGrade else "", sText),
                strCell("O", rowNum, if (isGas) r.parsedDistanceUnit.shortLabel else "", sText),
                if (isGas && r.odometer > 0.0) numCell("P", rowNum, r.odometer, if (r.odometer % 1.0 != 0.0) sDec2 else sInt) else strCell("P", rowNum, "", sText),
                strCell("Q", rowNum, r.region, sText),
                strCell("R", rowNum, r.provinceState, sText),
                strCell("S", rowNum, r.country, sText),
                numCell("T", rowNum, r.lineItems.size.toDouble(), sInt),
                strCell("U", rowNum, r.paymentMethod, sText),
                strCell("V", rowNum, r.merchantAddress, sText),
                strCell("W", rowNum, r.notes, sText),
                strCell("X", rowNum, if (r.source == "AI_SCAN") "AI Scan" else "Manual", sText)
            )
            append(rowXml(rowNum, cells))
        }

        val lastDataRow = receipts.size + 1
        if (receipts.isNotEmpty()) {
            val totalRow = lastDataRow + 1
            val cells = mutableListOf<String>()
            cells.add(strCell("A", totalRow, "TOTAL", 6))
            cells.add(strCell("B", totalRow, "", 6))
            cells.add(strCell("C", totalRow, "${receipts.size} recs", 6))
            for (c in listOf("D", "E", "F", "G")) cells.add(strCell(c, totalRow, "", 6))
            cells.add(formulaCell("H", totalRow, "SUM(H2:H$lastDataRow)", receipts.sumOf { it.subtotal }, 7))
            cells.add(formulaCell("I", totalRow, "SUM(I2:I$lastDataRow)", receipts.sumOf { it.tax }, 7))
            cells.add(formulaCell("J", totalRow, "SUM(J2:J$lastDataRow)", receipts.sumOf { it.total }, 7))
            for (c in listOf("K", "L", "M", "N", "O", "P", "Q", "R", "S")) cells.add(strCell(c, totalRow, "", 6))
            cells.add(formulaCell("T", totalRow, "SUM(T2:T$lastDataRow)", receipts.sumOf { it.lineItems.size }.toDouble(), 18))
            for (c in listOf("U", "V", "W", "X")) cells.add(strCell(c, totalRow, "", 6))
            append(rowXml(totalRow, cells, height = 22.0))
        }

        append("""</sheetData>""")
        if (receipts.isNotEmpty()) {
            append("""<autoFilter ref="A1:X$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildGasSheet(gasReceipts: List<Receipt>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(
            13, 22, 18, 13, 10, 11, 12, 12, 12, 10, 12,
            12, 11, 12, 16, 16, 14, 11, 12, 16, 24
        )
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Date", "Station", "Car", "Fuel Grade", "Fuel Unit", "Volume", "Price / Unit",
            "Norm $/L", "Norm $/gal", "Dist Unit", "Odometer", "Subtotal", "Tax", "Total",
            "Region", "Province / State", "Country", "Card Last 4", "Buyer", "Payment", "Notes"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        gasReceipts.forEachIndexed { idx, r ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val sPpu = if (alt) 12 else 3
            val sVol = if (alt) 13 else 4
            val sInt = if (alt) 14 else 5
            val sDec2 = if (alt) 16 else 15

            val buyerLabel = buildString {
                if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                if (r.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(r.buyerName)
                }
            }

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, r.purchaseDate, sText),
                        strCell("B", rowNum, r.merchantName, sText),
                        strCell("C", rowNum, r.vehicleName, sText),
                        strCell("D", rowNum, r.fuelGrade, sText),
                        strCell("E", rowNum, r.parsedFuelUnit.shortLabel, sText),
                        if (r.effectiveFuelVolume > 0.0) numCell("F", rowNum, r.effectiveFuelVolume, sVol) else strCell("F", rowNum, "", sText),
                        if (r.effectivePricePerUnit > 0.0) numCell("G", rowNum, r.effectivePricePerUnit, sPpu) else strCell("G", rowNum, "", sText),
                        if (r.normalizedPricePerLiter > 0.0) numCell("H", rowNum, r.normalizedPricePerLiter, sPpu) else strCell("H", rowNum, "", sText),
                        if (r.normalizedPricePerGallon > 0.0) numCell("I", rowNum, r.normalizedPricePerGallon, sPpu) else strCell("I", rowNum, "", sText),
                        strCell("J", rowNum, r.parsedDistanceUnit.shortLabel, sText),
                        if (r.odometer > 0.0) numCell("K", rowNum, r.odometer, if (r.odometer % 1.0 != 0.0) sDec2 else sInt) else strCell("K", rowNum, "", sText),
                        numCell("L", rowNum, r.subtotal, sCurr),
                        numCell("M", rowNum, r.tax, sCurr),
                        numCell("N", rowNum, r.total, sCurr),
                        strCell("O", rowNum, r.region, sText),
                        strCell("P", rowNum, r.provinceState, sText),
                        strCell("Q", rowNum, r.country, sText),
                        strCell("R", rowNum, r.cardLast4, sText),
                        strCell("S", rowNum, buyerLabel, sText),
                        strCell("T", rowNum, r.paymentMethod, sText),
                        strCell("U", rowNum, r.notes, sText)
                    )
                )
            )
        }

        val lastDataRow = gasReceipts.size + 1
        if (gasReceipts.isNotEmpty()) {
            val validPpl = gasReceipts.map { it.normalizedPricePerLiter }.filter { it > 0.0 }
            val avgPpl = if (validPpl.isNotEmpty()) validPpl.average() else 0.0
            val validPpg = gasReceipts.map { it.normalizedPricePerGallon }.filter { it > 0.0 }
            val avgPpg = if (validPpg.isNotEmpty()) validPpg.average() else 0.0
            val totalRow = lastDataRow + 1
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "SUMMARY", 6),
                        strCell("B", totalRow, "${gasReceipts.size} fill-ups", 6),
                        strCell("C", totalRow, "", 6),
                        strCell("D", totalRow, "", 6),
                        strCell("E", totalRow, "", 6),
                        strCell("F", totalRow, "", 6),
                        strCell("G", totalRow, "Avg →", 6),
                        formulaCell("H", totalRow, "AVERAGEIF(H2:H$lastDataRow,\">0\")", avgPpl, 9),
                        formulaCell("I", totalRow, "AVERAGEIF(I2:I$lastDataRow,\">0\")", avgPpg, 9),
                        strCell("J", totalRow, "", 6),
                        strCell("K", totalRow, "", 6),
                        formulaCell("L", totalRow, "SUM(L2:L$lastDataRow)", gasReceipts.sumOf { it.subtotal }, 7),
                        formulaCell("M", totalRow, "SUM(M2:M$lastDataRow)", gasReceipts.sumOf { it.tax }, 7),
                        formulaCell("N", totalRow, "SUM(N2:N$lastDataRow)", gasReceipts.sumOf { it.total }, 7),
                        strCell("O", totalRow, "", 6),
                        strCell("P", totalRow, "", 6),
                        strCell("Q", totalRow, "", 6),
                        strCell("R", totalRow, "", 6),
                        strCell("S", totalRow, "", 6),
                        strCell("T", totalRow, "", 6),
                        strCell("U", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (gasReceipts.isNotEmpty()) {
            append("""<autoFilter ref="A1:U$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildGroceryItemsSheet(
        rows: List<Pair<Receipt, ReceiptLineItem>>
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(13, 10, 22, 28, 15, 10, 12, 12, 14, 11, 16, 16, 16, 14)
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Date", "Season", "Store", "Item", "Category", "Qty", "Unit Price", "Line Total",
            "Buyer", "Card Last 4", "Payment", "Region", "Province / State", "Country"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        rows.forEachIndexed { idx, (receipt, item) ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val sQty = if (alt) 13 else 4
            val buyerLabel = buildString {
                if (receipt.buyerInitials.isNotBlank()) append(receipt.buyerInitials)
                if (receipt.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(receipt.buyerName)
                }
            }

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, receipt.purchaseDate, sText),
                        strCell("B", rowNum, receipt.season.label, sText),
                        strCell("C", rowNum, receipt.merchantName, sText),
                        strCell("D", rowNum, item.name, sText),
                        strCell("E", rowNum, item.itemCategory, sText),
                        numCell("F", rowNum, item.quantity, sQty),
                        numCell("G", rowNum, item.unitPrice, sCurr),
                        numCell("H", rowNum, item.lineTotal, sCurr),
                        strCell("I", rowNum, buyerLabel, sText),
                        strCell("J", rowNum, receipt.cardLast4, sText),
                        strCell("K", rowNum, receipt.paymentMethod, sText),
                        strCell("L", rowNum, receipt.region, sText),
                        strCell("M", rowNum, receipt.provinceState, sText),
                        strCell("N", rowNum, receipt.country, sText)
                    )
                )
            )
        }

        val lastDataRow = rows.size + 1
        if (rows.isNotEmpty()) {
            val totalRow = lastDataRow + 1
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "TOTAL", 6),
                        strCell("B", totalRow, "", 6),
                        strCell("C", totalRow, "${rows.size} items", 6),
                        strCell("D", totalRow, "", 6),
                        strCell("E", totalRow, "", 6),
                        formulaCell("F", totalRow, "SUM(F2:F$lastDataRow)", rows.sumOf { it.second.quantity }, 8),
                        strCell("G", totalRow, "", 6),
                        formulaCell("H", totalRow, "SUM(H2:H$lastDataRow)", rows.sumOf { it.second.lineTotal }, 7),
                        strCell("I", totalRow, "", 6),
                        strCell("J", totalRow, "", 6),
                        strCell("K", totalRow, "", 6),
                        strCell("L", totalRow, "", 6),
                        strCell("M", totalRow, "", 6),
                        strCell("N", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (rows.isNotEmpty()) {
            append("""<autoFilter ref="A1:N$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildGarageSummarySheet(
        vehicles: List<Vehicle>,
        gasReceipts: List<Receipt>
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(22, 8, 15, 16, 13, 10, 14, 12, 12, 12, 12, 11, 11, 11, 10)
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Vehicle Name", "Year", "Make", "Model", "Plate", "Fill-ups", "Total Gas Cost",
            "Total km", "Total mi", "Total L", "Total gal", "Avg $/L", "Avg $/gal", "L/100km", "MPG"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        val statsList = vehicles.map { computeVehicleStats(it, gasReceipts) }
        statsList.forEachIndexed { idx, st ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val sPpu = if (alt) 12 else 3
            val sInt = if (alt) 14 else 5
            val sDec2 = if (alt) 16 else 15
            val v = st.vehicle

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, v.name, sText),
                        if (v.year > 0L) numCell("B", rowNum, v.year.toDouble(), sInt) else strCell("B", rowNum, "", sText),
                        strCell("C", rowNum, v.make, sText),
                        strCell("D", rowNum, v.model, sText),
                        strCell("E", rowNum, v.licensePlate, sText),
                        numCell("F", rowNum, st.fillUpCount.toDouble(), sInt),
                        numCell("G", rowNum, st.totalGasCost, sCurr),
                        if (st.totalDistanceKm > 0.0) numCell("H", rowNum, st.totalDistanceKm, sInt) else strCell("H", rowNum, "", sText),
                        if (st.totalDistanceMiles > 0.0) numCell("I", rowNum, st.totalDistanceMiles, sInt) else strCell("I", rowNum, "", sText),
                        if (st.totalLiters > 0.0) numCell("J", rowNum, st.totalLiters, sDec2) else strCell("J", rowNum, "", sText),
                        if (st.totalGallons > 0.0) numCell("K", rowNum, st.totalGallons, sDec2) else strCell("K", rowNum, "", sText),
                        if (st.avgPricePerLiter > 0.0) numCell("L", rowNum, st.avgPricePerLiter, sPpu) else strCell("L", rowNum, "", sText),
                        if (st.avgPricePerGallon > 0.0) numCell("M", rowNum, st.avgPricePerGallon, sPpu) else strCell("M", rowNum, "", sText),
                        if (st.litersPer100Km > 0.0) numCell("N", rowNum, st.litersPer100Km, sDec2) else strCell("N", rowNum, "", sText),
                        if (st.mpg > 0.0) numCell("O", rowNum, st.mpg, sDec2) else strCell("O", rowNum, "", sText)
                    )
                )
            )
        }

        val lastDataRow = statsList.size + 1
        val assignedIds = vehicles.map { it.id }.toSet()
        val unassignedGas = gasReceipts.filter { it.vehicleId.isBlank() || it.vehicleId !in assignedIds }
        var extraRows = 0
        if (unassignedGas.isNotEmpty()) {
            extraRows = 1
            val rowNum = statsList.size + 2
            val alt = statsList.size % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val sPpu = if (alt) 12 else 3
            val sInt = if (alt) 14 else 5
            val sDec2 = if (alt) 16 else 15
            val totalL = unassignedGas.sumOf { it.volumeInLiters }
            val totalG = unassignedGas.sumOf { it.volumeInGallons }
            val validPpl = unassignedGas.map { it.normalizedPricePerLiter }.filter { it > 0.0 }
            val avgPpl = if (validPpl.isNotEmpty()) validPpl.average() else 0.0
            val validPpg = unassignedGas.map { it.normalizedPricePerGallon }.filter { it > 0.0 }
            val avgPpg = if (validPpg.isNotEmpty()) validPpg.average() else 0.0

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, "Unassigned Gas Receipts", sText),
                        strCell("B", rowNum, "", sText),
                        strCell("C", rowNum, "", sText),
                        strCell("D", rowNum, "", sText),
                        strCell("E", rowNum, "", sText),
                        numCell("F", rowNum, unassignedGas.size.toDouble(), sInt),
                        numCell("G", rowNum, unassignedGas.sumOf { it.total }, sCurr),
                        strCell("H", rowNum, "", sText),
                        strCell("I", rowNum, "", sText),
                        if (totalL > 0.0) numCell("J", rowNum, totalL, sDec2) else strCell("J", rowNum, "", sText),
                        if (totalG > 0.0) numCell("K", rowNum, totalG, sDec2) else strCell("K", rowNum, "", sText),
                        if (avgPpl > 0.0) numCell("L", rowNum, avgPpl, sPpu) else strCell("L", rowNum, "", sText),
                        if (avgPpg > 0.0) numCell("M", rowNum, avgPpg, sPpu) else strCell("M", rowNum, "", sText),
                        strCell("N", rowNum, "", sText),
                        strCell("O", rowNum, "", sText)
                    )
                )
            )
        }

        val finalDataRow = lastDataRow + extraRows
        if (finalDataRow >= 2) {
            val totalRow = finalDataRow + 1
            val totalFillUps = statsList.sumOf { it.fillUpCount } + unassignedGas.size
            val totalCost = statsList.sumOf { it.totalGasCost } + unassignedGas.sumOf { it.total }
            val totalKm = statsList.sumOf { it.totalDistanceKm }
            val totalMi = statsList.sumOf { it.totalDistanceMiles }
            val totalL = statsList.sumOf { it.totalLiters } + unassignedGas.sumOf { it.volumeInLiters }
            val totalG = statsList.sumOf { it.totalGallons } + unassignedGas.sumOf { it.volumeInGallons }
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "FLEET TOTAL", 6),
                        strCell("B", totalRow, "", 6),
                        strCell("C", totalRow, "", 6),
                        strCell("D", totalRow, "", 6),
                        strCell("E", totalRow, "${vehicles.size} vehicles", 6),
                        formulaCell("F", totalRow, "SUM(F2:F$finalDataRow)", totalFillUps.toDouble(), 18),
                        formulaCell("G", totalRow, "SUM(G2:G$finalDataRow)", totalCost, 7),
                        formulaCell("H", totalRow, "SUM(H2:H$finalDataRow)", totalKm, 18),
                        formulaCell("I", totalRow, "SUM(I2:I$finalDataRow)", totalMi, 18),
                        formulaCell("J", totalRow, "SUM(J2:J$finalDataRow)", totalL, 17),
                        formulaCell("K", totalRow, "SUM(K2:K$finalDataRow)", totalG, 17),
                        strCell("L", totalRow, "", 6),
                        strCell("M", totalRow, "", 6),
                        strCell("N", totalRow, "", 6),
                        strCell("O", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (finalDataRow >= 2) {
            append("""<autoFilter ref="A1:O$finalDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildTransitSheet(transitReceipts: List<Receipt>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(13, 10, 26, 12, 12, 12, 14, 11, 16, 16, 15, 14, 30, 11)
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Date", "Season", "Provider", "Subtotal", "Tax", "Total",
            "Buyer", "Card Last 4", "Payment", "Region", "Province / State",
            "Country", "Route / Notes", "Source"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        transitReceipts.forEachIndexed { idx, r ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val buyerLabel = buildString {
                if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                if (r.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(r.buyerName)
                }
            }

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, r.purchaseDate, sText),
                        strCell("B", rowNum, r.season.label, sText),
                        strCell("C", rowNum, r.merchantName, sText),
                        numCell("D", rowNum, r.subtotal, sCurr),
                        numCell("E", rowNum, r.tax, sCurr),
                        numCell("F", rowNum, r.total, sCurr),
                        strCell("G", rowNum, buyerLabel, sText),
                        strCell("H", rowNum, r.cardLast4, sText),
                        strCell("I", rowNum, r.paymentMethod, sText),
                        strCell("J", rowNum, r.region, sText),
                        strCell("K", rowNum, r.provinceState, sText),
                        strCell("L", rowNum, r.country, sText),
                        strCell("M", rowNum, r.notes, sText),
                        strCell("N", rowNum, if (r.source == "AI_SCAN") "AI Scan" else "Manual", sText)
                    )
                )
            )
        }

        val lastDataRow = transitReceipts.size + 1
        if (transitReceipts.isNotEmpty()) {
            val totalRow = lastDataRow + 1
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "TOTAL", 6),
                        strCell("B", totalRow, "", 6),
                        strCell("C", totalRow, "${transitReceipts.size} trips", 6),
                        formulaCell("D", totalRow, "SUM(D2:D$lastDataRow)", transitReceipts.sumOf { it.subtotal }, 7),
                        formulaCell("E", totalRow, "SUM(E2:E$lastDataRow)", transitReceipts.sumOf { it.tax }, 7),
                        formulaCell("F", totalRow, "SUM(F2:F$lastDataRow)", transitReceipts.sumOf { it.total }, 7),
                        strCell("G", totalRow, "", 6),
                        strCell("H", totalRow, "", 6),
                        strCell("I", totalRow, "", 6),
                        strCell("J", totalRow, "", 6),
                        strCell("K", totalRow, "", 6),
                        strCell("L", totalRow, "", 6),
                        strCell("M", totalRow, "", 6),
                        strCell("N", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (transitReceipts.isNotEmpty()) {
            append("""<autoFilter ref="A1:N$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildPrescriptionsSheet(prescriptionReceipts: List<Receipt>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(13, 10, 12, 26, 16, 11, 12, 12, 12, 16, 16, 15, 14, 32, 11)
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Date", "Tax Year", "Category", "Pharmacy / Clinic", "Patient / Buyer", "Card Last 4",
            "Subtotal", "Tax", "Total Paid", "Payment", "Region", "Province / State",
            "Country", "Rx / Vision Details / Notes", "Source"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        prescriptionReceipts.forEachIndexed { idx, r ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val buyerLabel = buildString {
                if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                if (r.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(r.buyerName)
                }
            }

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, r.purchaseDate, sText),
                        strCell("B", rowNum, r.yearString, sText),
                        strCell("C", rowNum, r.parsedPrescriptionCategory.displayLabel, sText),
                        strCell("D", rowNum, r.merchantName, sText),
                        strCell("E", rowNum, buyerLabel, sText),
                        strCell("F", rowNum, r.cardLast4, sText),
                        numCell("G", rowNum, r.subtotal, sCurr),
                        numCell("H", rowNum, r.tax, sCurr),
                        numCell("I", rowNum, r.total, sCurr),
                        strCell("J", rowNum, r.paymentMethod, sText),
                        strCell("K", rowNum, r.region, sText),
                        strCell("L", rowNum, r.provinceState, sText),
                        strCell("M", rowNum, r.country, sText),
                        strCell("N", rowNum, r.notes, sText),
                        strCell("O", rowNum, if (r.source == "AI_SCAN") "AI Scan" else "Manual", sText)
                    )
                )
            )
        }

        val lastDataRow = prescriptionReceipts.size + 1
        if (prescriptionReceipts.isNotEmpty()) {
            val totalRow = lastDataRow + 1
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "TAX TOTAL", 6),
                        strCell("B", totalRow, "", 6),
                        strCell("C", totalRow, "", 6),
                        strCell("D", totalRow, "${prescriptionReceipts.size} Rx / Vision receipts", 6),
                        strCell("E", totalRow, "", 6),
                        strCell("F", totalRow, "", 6),
                        formulaCell("G", totalRow, "SUM(G2:G$lastDataRow)", prescriptionReceipts.sumOf { it.subtotal }, 7),
                        formulaCell("H", totalRow, "SUM(H2:H$lastDataRow)", prescriptionReceipts.sumOf { it.tax }, 7),
                        formulaCell("I", totalRow, "SUM(I2:I$lastDataRow)", prescriptionReceipts.sumOf { it.total }, 7),
                        strCell("J", totalRow, "", 6),
                        strCell("K", totalRow, "", 6),
                        strCell("L", totalRow, "", 6),
                        strCell("M", totalRow, "", 6),
                        strCell("N", totalRow, "", 6),
                        strCell("O", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (prescriptionReceipts.isNotEmpty()) {
            append("""<autoFilter ref="A1:O$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildMiscSheet(miscReceipts: List<Receipt>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(13, 10, 18, 26, 15, 11, 12, 12, 12, 16, 16, 15, 14, 28, 11)
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Date", "Year", "Category", "Merchant", "Buyer", "Card Last 4",
            "Subtotal", "Tax", "Total", "Payment", "Region", "Province / State",
            "Country", "Notes", "Source"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        miscReceipts.forEachIndexed { idx, r ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val buyerLabel = buildString {
                if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                if (r.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(r.buyerName)
                }
            }

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, r.purchaseDate, sText),
                        strCell("B", rowNum, r.yearString, sText),
                        strCell("C", rowNum, r.customCategory.ifBlank { "Uncategorized" }, sText),
                        strCell("D", rowNum, r.merchantName, sText),
                        strCell("E", rowNum, buyerLabel, sText),
                        strCell("F", rowNum, r.cardLast4, sText),
                        numCell("G", rowNum, r.subtotal, sCurr),
                        numCell("H", rowNum, r.tax, sCurr),
                        numCell("I", rowNum, r.total, sCurr),
                        strCell("J", rowNum, r.paymentMethod, sText),
                        strCell("K", rowNum, r.region, sText),
                        strCell("L", rowNum, r.provinceState, sText),
                        strCell("M", rowNum, r.country, sText),
                        strCell("N", rowNum, r.notes, sText),
                        strCell("O", rowNum, if (r.source == "AI_SCAN") "AI Scan" else "Manual", sText)
                    )
                )
            )
        }

        val lastDataRow = miscReceipts.size + 1
        if (miscReceipts.isNotEmpty()) {
            val totalRow = lastDataRow + 1
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "TOTAL", 6),
                        strCell("B", totalRow, "", 6),
                        strCell("C", totalRow, "", 6),
                        strCell("D", totalRow, "${miscReceipts.size} receipts", 6),
                        strCell("E", totalRow, "", 6),
                        strCell("F", totalRow, "", 6),
                        formulaCell("G", totalRow, "SUM(G2:G$lastDataRow)", miscReceipts.sumOf { it.subtotal }, 7),
                        formulaCell("H", totalRow, "SUM(H2:H$lastDataRow)", miscReceipts.sumOf { it.tax }, 7),
                        formulaCell("I", totalRow, "SUM(I2:I$lastDataRow)", miscReceipts.sumOf { it.total }, 7),
                        strCell("J", totalRow, "", 6),
                        strCell("K", totalRow, "", 6),
                        strCell("L", totalRow, "", 6),
                        strCell("M", totalRow, "", 6),
                        strCell("N", totalRow, "", 6),
                        strCell("O", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (miscReceipts.isNotEmpty()) {
            append("""<autoFilter ref="A1:O$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun buildWarrantiesSheet(warrantyReceipts: List<Receipt>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<cols>""")
        val widths = listOf(13, 24, 26, 18, 12, 13, 15, 13, 8, 16, 11, 32)
        widths.forEachIndexed { idx, w ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        append("""</cols><sheetData>""")

        val headers = listOf(
            "Purchase Date", "Store / Merchant", "Product / Item", "Serial / Model #",
            "Term", "Expiry Date", "Status", "Total Paid", "Photos", "Buyer", "Card Last 4", "Notes"
        )
        append(rowXml(1, headers.mapIndexed { i, h -> strCell(colName(i), 1, h, 1) }, height = 24.0))

        warrantyReceipts.forEachIndexed { idx, r ->
            val rowNum = idx + 2
            val alt = idx % 2 == 1
            val sText = if (alt) 10 else 0
            val sCurr = if (alt) 11 else 2
            val sInt = if (alt) 14 else 5
            val buyerLabel = buildString {
                if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                if (r.buyerName.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(r.buyerName)
                }
            }
            val effectiveExpiry = if (r.warrantyLifetime) "Lifetime" else {
                r.warrantyExpiryDate.ifBlank { computeWarrantyExpiryDate(r.purchaseDate, r.warrantyMonths) }
            }
            val statusLabel = evaluateWarrantyStatus(r).label

            append(
                rowXml(
                    rowNum,
                    listOf(
                        strCell("A", rowNum, r.purchaseDate, sText),
                        strCell("B", rowNum, r.merchantName, sText),
                        strCell("C", rowNum, r.warrantyProduct, sText),
                        strCell("D", rowNum, r.warrantySerial, sText),
                        strCell("E", rowNum, formatWarrantyTerm(r.warrantyMonths, r.warrantyLifetime), sText),
                        strCell("F", rowNum, effectiveExpiry, sText),
                        strCell("G", rowNum, statusLabel, sText),
                        numCell("H", rowNum, r.total, sCurr),
                        numCell("I", rowNum, r.effectiveImageCount.toDouble(), sInt),
                        strCell("J", rowNum, buyerLabel, sText),
                        strCell("K", rowNum, r.cardLast4, sText),
                        strCell("L", rowNum, r.notes, sText)
                    )
                )
            )
        }

        val lastDataRow = warrantyReceipts.size + 1
        if (warrantyReceipts.isNotEmpty()) {
            val totalRow = lastDataRow + 1
            append(
                rowXml(
                    totalRow,
                    listOf(
                        strCell("A", totalRow, "TOTAL", 6),
                        strCell("B", totalRow, "${warrantyReceipts.size} warranties", 6),
                        strCell("C", totalRow, "", 6),
                        strCell("D", totalRow, "", 6),
                        strCell("E", totalRow, "", 6),
                        strCell("F", totalRow, "", 6),
                        strCell("G", totalRow, "", 6),
                        formulaCell("H", totalRow, "SUM(H2:H$lastDataRow)", warrantyReceipts.sumOf { it.total }, 7),
                        formulaCell("I", totalRow, "SUM(I2:I$lastDataRow)", warrantyReceipts.sumOf { it.effectiveImageCount }.toDouble(), 18),
                        strCell("J", totalRow, "", 6),
                        strCell("K", totalRow, "", 6),
                        strCell("L", totalRow, "", 6)
                    ),
                    height = 22.0
                )
            )
        }

        append("""</sheetData>""")
        if (warrantyReceipts.isNotEmpty()) {
            append("""<autoFilter ref="A1:L$lastDataRow"/>""")
        }
        append("""</worksheet>""")
    }

    private fun rowXml(rowNum: Int, cells: List<String>, height: Double? = null): String {
        val hAttr = if (height != null) """ ht="$height" customHeight="1"""" else ""
        return """<row r="$rowNum"$hAttr>${cells.joinToString("")}</row>"""
    }

    private fun strCell(col: String, row: Int, value: String, style: Int): String =
        """<c r="$col$row" s="$style" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>"""

    private fun numCell(col: String, row: Int, value: Double, style: Int): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        return """<c r="$col$row" s="$style"><v>$safe</v></c>"""
    }

    private fun formulaCell(col: String, row: Int, formula: String, cachedValue: Double, style: Int): String {
        val safe = if (cachedValue.isNaN() || cachedValue.isInfinite()) 0.0 else cachedValue
        return """<c r="$col$row" s="$style"><f>${escapeXml(formula)}</f><v>$safe</v></c>"""
    }

    private fun colName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\t', '\n', '\r' -> append(ch)
                else -> if (ch.code >= 0x20) append(ch)
            }
        }
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet4.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet5.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet6.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet7.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet8.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="All Receipts" sheetId="1" r:id="rId1"/>
    <sheet name="Gas Log" sheetId="2" r:id="rId2"/>
    <sheet name="Grocery Items" sheetId="3" r:id="rId3"/>
    <sheet name="Garage Summary" sheetId="4" r:id="rId4"/>
    <sheet name="Transit Log" sheetId="5" r:id="rId5"/>
    <sheet name="Prescriptions (Tax)" sheetId="6" r:id="rId6"/>
    <sheet name="Miscellaneous" sheetId="7" r:id="rId7"/>
    <sheet name="Warranties" sheetId="8" r:id="rId8"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet4.xml"/>
  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet5.xml"/>
  <Relationship Id="rId6" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet6.xml"/>
  <Relationship Id="rId7" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet7.xml"/>
  <Relationship Id="rId8" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet8.xml"/>
  <Relationship Id="rId9" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="4">
    <numFmt numFmtId="164" formatCode="$#,##0.00"/>
    <numFmt numFmtId="165" formatCode="$#,##0.000"/>
    <numFmt numFmtId="166" formatCode="0.000"/>
    <numFmt numFmtId="167" formatCode="0.00"/>
  </numFmts>
  <fonts count="3">
    <font><sz val="11"/><name val="Calibri"/><color rgb="FF142121"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/><color rgb="FFFFFFFF"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/><color rgb="FF0F3D3E"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F3D3E"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F2EE"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF6F4EE"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><left/><right/><top style="thin"><color rgb="FF0F3D3E"/></top><bottom style="double"><color rgb="FF0F3D3E"/></bottom><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="19">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="3" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="166" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="165" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="0" xfId="0" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="4" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1"/>
    <xf numFmtId="165" fontId="0" fillId="4" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1"/>
    <xf numFmtId="166" fontId="0" fillId="4" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1"/>
    <xf numFmtId="3" fontId="0" fillId="4" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1"/>
    <xf numFmtId="167" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="167" fontId="0" fillId="4" borderId="0" xfId="0" applyNumberFormat="1" applyFill="1"/>
    <xf numFmtId="167" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="3" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
  </cellXfs>
</styleSheet>"""
}
