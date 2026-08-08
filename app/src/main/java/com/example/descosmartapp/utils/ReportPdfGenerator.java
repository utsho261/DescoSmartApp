package com.example.descosmartapp.utils;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import androidx.annotation.RequiresApi;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.model.BalanceResponse;
import com.example.descosmartapp.model.CustomerResponse;
import com.example.descosmartapp.model.RechargeResponse;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class ReportPdfGenerator {
    private static final String TAG = "ReportPdfGenerator";
    private static final int PAGE_WIDTH = 842;
    private static final int PAGE_HEIGHT = 595;
    private static final float PAGE_MARGIN = 28f;
    private static final float INFO_GRID_TOP = 56f;
    private static final float INFO_ROW_HEIGHT = 35f;
    private static final float INFO_COLUMN_GAP = 6f;
    private static final float INFO_ROW_GAP = 5f;
    private static final float TABLE_TOP = 180f;
    private static final float TABLE_HEADER_HEIGHT = 24f;
    private static final float TABLE_ROW_HEIGHT = 16f;
    private static final float FOOTER_TOP = 558f;
    private static final int BRAND_BLUE = Color.rgb(11, 87, 208);
    private static final int BRAND_DARK = Color.rgb(8, 66, 160);
    private static final int TEXT_PRIMARY = Color.rgb(23, 32, 51);
    private static final int TEXT_SECONDARY = Color.rgb(102, 112, 133);
    private static final int SUCCESS_COLOR = Color.rgb(6, 118, 71);
    private static final int WARNING_COLOR = Color.rgb(181, 71, 8);
    private static final int INFO_CELL_BACKGROUND = Color.rgb(248, 250, 252);
    private static final int INFO_CELL_BORDER = Color.rgb(218, 223, 231);
    private static final int INFO_LABEL_COLOR = Color.rgb(102, 112, 133);
    private static final int TABLE_HEADER_COLOR = Color.rgb(232, 240, 254);
    private static final int BORDER_COLOR = Color.rgb(175, 182, 194);
    private static final int ALTERNATE_ROW_COLOR = Color.rgb(248, 250, 252);
    private static final float[] COLUMN_RATIOS = {
        0.06f,
        0.24f,
        0.18f,
        0.14f,
        0.18f,
        0.20f
    };
    private static final String[] COLUMN_TITLES = {
        "SL", "Order No", "Meter No", "Date", "Total Amount", "Energy Amount"
    };
    private ReportPdfGenerator() {
    }
    public static String generateRechargeReport(Context context, MeterProfile meter, CustomerResponse.Customer customer, BalanceResponse.Balance balance, List<RechargeResponse.RechargeRecord> records, String dateFrom, String dateTo) {
        PdfDocument document = new PdfDocument();
        try {
            int rowsPerPage = calculateRowsPerPage();
            int recordCount = records == null ? 0 : records.size();
            int totalPages = Math.max(1, (int) Math.ceil(recordCount / (double) rowsPerPage));
            for (int pageNumber = 1; pageNumber <= totalPages; pageNumber++) {
                PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create();
                PdfDocument.Page page = document.startPage(pageInfo);
                Canvas canvas = page.getCanvas();
                canvas.drawColor(Color.WHITE);
                drawHeader(canvas, meter, customer, balance, dateFrom, dateTo);
                drawTableHeader(canvas);
                int startIndex = (pageNumber - 1) * rowsPerPage;
                int endIndex = Math.min(startIndex + rowsPerPage, recordCount);
                drawRows(canvas, records, meter, startIndex, endIndex);
                if (recordCount == 0) {
                    drawNoDataMessage(canvas);
                }
                drawFooter(canvas, pageNumber, totalPages);
                document.finishPage(page);
            }
            String meterName = meter == null ? "Meter" : safe(meter.label);
            String safeMeterName = sanitizeFileName(meterName);
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(new Date());
            String fileName = "DESCO_" + safeMeterName + "_Recharge_Report_" + timestamp + ".pdf";
            return savePdf(context, document, fileName);
        } catch (Exception exception) {
            Log.e(TAG, "Failed to generate PDF report", exception);
            return null;
        } finally {
            try {
                document.close();
            } catch (Exception exception) {
                Log.e(TAG, "Failed to close PDF document", exception);
            }
        }
    }
    private static void drawHeader(Canvas canvas, MeterProfile meter, CustomerResponse.Customer customer, BalanceResponse.Balance balance, String dateFrom, String dateTo) {
        Paint logoPaint = createTextPaint(19f, BRAND_BLUE, true);
        canvas.drawText("DESCO", PAGE_MARGIN, 27f, logoPaint);
        Paint logoSubPaint = createTextPaint(5.3f, TEXT_SECONDARY, false);
        canvas.drawText("POWER IS YOURS", PAGE_MARGIN + 15f, 37f, logoSubPaint);
        Paint redLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        redLinePaint.setColor(Color.rgb(220, 63, 47));
        redLinePaint.setStrokeWidth(2f);
        canvas.drawLine(PAGE_MARGIN + 60f, 11f, PAGE_MARGIN + 54f, 23f, redLinePaint);
        Paint companyPaint = createTextPaint(16f, TEXT_PRIMARY, true);
        companyPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Dhaka Electricity Supply PLC", PAGE_WIDTH / 2f, 25f, companyPaint);
        Paint reportTitlePaint = createTextPaint(8f, TEXT_SECONDARY, true);
        reportTitlePaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Recharge History Report", PAGE_WIDTH / 2f, 39f, reportTitlePaint);
        Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dividerPaint.setColor(BORDER_COLOR);
        dividerPaint.setStrokeWidth(0.8f);
        canvas.drawLine(PAGE_MARGIN, 47f, PAGE_WIDTH - PAGE_MARGIN, 47f, dividerPaint);
        String accountNo = resolveAccountNumber(meter, customer);
        String meterNo = resolveMeterNumber(meter, customer);
        String renamedMeterName = meter != null ? safe(meter.label) : "N/A";
        String currentBalance = balance != null ? "BDT " + formatMoney(balance.balance) : "N/A";
        String alertLimit = meter != null ? "BDT " + formatMoney(meter.lowBalanceThreshold) : "N/A";
        String sdName = customer != null ? safe(customer.SDName) : "N/A";
        String customerName = customer != null ? safe(customer.customerName) : "N/A";
        String address = customer != null ? safe(customer.installationAddress) : "N/A";
        String reportPeriod = formatCompactDisplayDate(dateFrom) + " - " + formatCompactDisplayDate(dateTo);
        float fullWidth = PAGE_WIDTH - (PAGE_MARGIN * 2f);
        float columnWidth = (fullWidth - (INFO_COLUMN_GAP * 2f)) / 3f;
        InfoCell[][] cells = {
            {new InfoCell("ACCOUNT NO", accountNo, BRAND_DARK), new InfoCell("METER NAME", renamedMeterName, BRAND_DARK), new InfoCell("CURRENT BALANCE", currentBalance, SUCCESS_COLOR)},
            {new InfoCell("METER NO", meterNo, TEXT_PRIMARY), new InfoCell("ALERT LIMIT", alertLimit, WARNING_COLOR), new InfoCell("S&D", sdName, TEXT_PRIMARY)},
            {new InfoCell("CUSTOMER", customerName, TEXT_PRIMARY), new InfoCell("ADDRESS", address, TEXT_PRIMARY), new InfoCell("REPORT PERIOD", reportPeriod, TEXT_PRIMARY)}
        };
        for (int row = 0; row < cells.length; row++) {
            float y = INFO_GRID_TOP + row * (INFO_ROW_HEIGHT + INFO_ROW_GAP);
            for (int column = 0; column < cells[row].length; column++) {
                float x = PAGE_MARGIN + column * (columnWidth + INFO_COLUMN_GAP);
                InfoCell cell = cells[row][column];
                drawInfoCell(canvas, cell.label, cell.value, x, y, columnWidth, INFO_ROW_HEIGHT, cell.color);
            }
        }
    }
    private static final class InfoCell {
        final String label;
        final String value;
        final int color;
        InfoCell(String label, String value, int color) {
            this.label = label;
            this.value = value;
            this.color = color;
        }
    }

    private static void drawInfoCell(Canvas canvas, String label, String value, float x, float y, float width, float height, int valueColor) {
        RectF cellRect = new RectF(x, y, x + width, y + height);
        Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setColor(INFO_CELL_BACKGROUND);
        backgroundPaint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(cellRect, 5f, 5f, backgroundPaint);
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(INFO_CELL_BORDER);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(0.7f);
        canvas.drawRoundRect(cellRect, 5f, 5f, borderPaint);
        Paint labelPaint = createTextPaint(6.2f, INFO_LABEL_COLOR, true);
        labelPaint.setLetterSpacing(0.03f);
        String cleanLabel = label == null ? "" : label.trim();
        canvas.drawText(cleanLabel, x + 9f, y + 11f, labelPaint);
        Paint valuePaint = createTextPaint(8.2f, valueColor, true);
        float availableWidth = width - 18f;
        String fittedValue = fitText(value, valuePaint, availableWidth);
        canvas.drawText(fittedValue, x + 9f, y + 26f, valuePaint);
    }
    private static void drawTableHeader(Canvas canvas) {
        float tableWidth = PAGE_WIDTH - (PAGE_MARGIN * 2f);
        Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setColor(TABLE_HEADER_COLOR);
        canvas.drawRect(PAGE_MARGIN, TABLE_TOP, PAGE_WIDTH - PAGE_MARGIN, TABLE_TOP + TABLE_HEADER_HEIGHT, backgroundPaint);
        float currentX = PAGE_MARGIN;
        for (int column = 0; column < COLUMN_TITLES.length; column++) {
            float columnWidth = tableWidth * COLUMN_RATIOS[column];
            drawCellBorder(canvas, currentX, TABLE_TOP, columnWidth, TABLE_HEADER_HEIGHT);
            drawCellText(canvas, COLUMN_TITLES[column], currentX, TABLE_TOP, columnWidth, TABLE_HEADER_HEIGHT, true, Paint.Align.CENTER);
            currentX += columnWidth;
        }
    }
    private static void drawRows(Canvas canvas, List<RechargeResponse.RechargeRecord> records, MeterProfile meter, int startIndex, int endIndex) {
        if (records == null || records.isEmpty()) {
            return;
        }
        float tableWidth = PAGE_WIDTH - (PAGE_MARGIN * 2f);
        for (int recordIndex = startIndex; recordIndex < endIndex; recordIndex++) {
            RechargeResponse.RechargeRecord record = records.get(recordIndex);
            int rowNumberOnPage = recordIndex - startIndex;
            float rowTop = TABLE_TOP + TABLE_HEADER_HEIGHT + (rowNumberOnPage * TABLE_ROW_HEIGHT);
            if (rowNumberOnPage % 2 == 1) {
                Paint alternatePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                alternatePaint.setColor(ALTERNATE_ROW_COLOR);
                canvas.drawRect(PAGE_MARGIN, rowTop, PAGE_WIDTH - PAGE_MARGIN, rowTop + TABLE_ROW_HEIGHT, alternatePaint);
            }
            String[] rowValues = {
                String.valueOf(recordIndex + 1), safe(record.transactionId), resolveRecordMeterNumber(record, meter), formatRechargeDate(record.rechargeDate), formatMoney(record.amount), formatMoney(record.energyAmount)
            };
            float currentX = PAGE_MARGIN;
            for (int column = 0; column < rowValues.length; column++) {
                float columnWidth = tableWidth * COLUMN_RATIOS[column];
                drawCellBorder(canvas, currentX, rowTop, columnWidth, TABLE_ROW_HEIGHT);
                Paint.Align alignment;
                if (column == 4 || column == 5) {
                    alignment = Paint.Align.RIGHT;
                } else {
                    alignment = Paint.Align.CENTER;
                }
                drawCellText(canvas, rowValues[column], currentX, rowTop, columnWidth, TABLE_ROW_HEIGHT, false, alignment);
                currentX += columnWidth;
            }
        }
    }
    private static void drawCellBorder(Canvas canvas, float x, float y, float width, float height) {
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(0.55f);
        borderPaint.setColor(BORDER_COLOR);
        canvas.drawRect(new RectF(x, y, x + width, y + height), borderPaint);
    }
    private static void drawCellText(Canvas canvas, String text, float x, float y, float width, float height, boolean bold, Paint.Align alignment) {
        Paint textPaint = createTextPaint(bold ? 7f : 6.7f, TEXT_PRIMARY, bold);
        textPaint.setTextAlign(alignment);
        float horizontalPadding = 4f;
        String fittedText = fitText(text, textPaint, width - (horizontalPadding * 2f));
        float drawX;
        if (alignment == Paint.Align.RIGHT) {
            drawX = x + width - horizontalPadding;
        } else if (alignment == Paint.Align.CENTER) {
            drawX = x + (width / 2f);
        } else {
            drawX = x + horizontalPadding;
        }
        Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
        float baseline = y + (height / 2f) - (fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(fittedText, drawX, baseline, textPaint);
    }
    private static void drawNoDataMessage(Canvas canvas) {
        Paint noDataPaint = createTextPaint(11f, TEXT_SECONDARY, false);
        noDataPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("No recharge records found for this period.", PAGE_WIDTH / 2f, TABLE_TOP + 80f, noDataPaint);
    }
    private static void drawFooter(Canvas canvas, int currentPage, int totalPages) {
        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(BORDER_COLOR);
        linePaint.setStrokeWidth(0.7f);
        canvas.drawLine(PAGE_MARGIN, FOOTER_TOP, PAGE_WIDTH - PAGE_MARGIN, FOOTER_TOP, linePaint);
        Paint footerPaint = createTextPaint(6.5f, TEXT_SECONDARY, false);
        footerPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Generated by DESCO Smart", PAGE_MARGIN, FOOTER_TOP + 16f, footerPaint);
        String generatedDate = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(new Date());
        footerPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Generated on: " + generatedDate, PAGE_WIDTH / 2f, FOOTER_TOP + 16f, footerPaint);
        footerPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("Page " + currentPage + " of " + totalPages, PAGE_WIDTH - PAGE_MARGIN, FOOTER_TOP + 16f, footerPaint);
    }
    private static String resolveAccountNumber(MeterProfile meter, CustomerResponse.Customer customer) {
        if (meter != null && meter.accountNo != null && !meter.accountNo.trim().isEmpty()) {
            return meter.accountNo.trim();
        }
        if (customer != null) {
            return safe(customer.accountNo);
        }
        return "N/A";
    }
    private static String resolveMeterNumber(MeterProfile meter, CustomerResponse.Customer customer) {
        if (meter != null && meter.meterNo != null && !meter.meterNo.trim().isEmpty()) {
            return meter.meterNo.trim();
        }
        if (customer != null) {
            return safe(customer.meterNo);
        }
        return "N/A";
    }
    private static String resolveRecordMeterNumber(RechargeResponse.RechargeRecord record, MeterProfile meter) {
        if (record != null && record.meterNo != null && !record.meterNo.trim().isEmpty()) {
            return record.meterNo.trim();
        }
        if (meter != null && meter.meterNo != null && !meter.meterNo.trim().isEmpty()) {
            return meter.meterNo.trim();
        }
        return "N/A";
    }
    private static Paint createTextPaint(float textSize, int color, boolean bold) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setTextSize(textSize);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL));
        return paint;
    }
    private static int calculateRowsPerPage() {
        float availableHeight = FOOTER_TOP - TABLE_TOP - TABLE_HEADER_HEIGHT;
        return Math.max(1, (int) Math.floor(availableHeight / TABLE_ROW_HEIGHT));
    }
    private static String fitText(String value, Paint paint, float availableWidth) {
        String text = safe(value);
        if (availableWidth <= 0f) {
            return "";
        }
        if (paint.measureText(text) <= availableWidth) {
            return text;
        }
        String suffix = "...";
        while (text.length() > 1 && paint.measureText(text + suffix) > availableWidth) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.length() <= 1 && paint.measureText(text + suffix) > availableWidth) {
            return "";
        }
        return text + suffix;
    }
    private static String safe(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "N/A";
        }
        return value.trim();
    }
    private static String formatMoney(double amount) {
        return String.format(Locale.ENGLISH, "%,.2f", amount);
    }
    private static String formatRechargeDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "--";
        }
        String cleanDate = value.trim().replace("T", " ");
        if (cleanDate.length() >= 10) {
            return cleanDate.substring(0, 10);
        }
        return cleanDate;
    }
    private static String formatCompactDisplayDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "N/A";
        }
        try {
            SimpleDateFormat sourceFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);
            sourceFormat.setLenient(false);
            Date parsedDate = sourceFormat.parse(value.trim());
            if (parsedDate == null) {
                return value;
            }
            return new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(parsedDate);
        } catch (Exception exception) {
            return value;
        }
    }
    private static String sanitizeFileName(String value) {
        String cleanName = safe(value);
        cleanName = cleanName.replaceAll("[\\\\/:*?\"<>|]", "");
        cleanName = cleanName.replaceAll("\\s+", "_");
        if (cleanName.isEmpty() || "N/A".equals(cleanName)) {
            cleanName = "Meter";
        }
        if (cleanName.length() > 40) {
            cleanName = cleanName.substring(0, 40);
        }
        return cleanName;
    }
    private static String savePdf(Context context, PdfDocument document, String fileName) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return saveWithMediaStore(context, document, fileName);
        }
        return saveLegacy(document, fileName);
    }
    @RequiresApi(api = Build.VERSION_CODES.Q)
    private static String saveWithMediaStore(Context context, PdfDocument document, String fileName) {
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DescoReports");
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri fileUri = null;
        try {
            Uri downloadsCollection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            fileUri = resolver.insert(downloadsCollection, values);
            if (fileUri == null) {
                Log.e(TAG, "MediaStore insert returned null");
                return null;
            }
            try (OutputStream outputStream = resolver.openOutputStream(fileUri, "w")) {
                if (outputStream == null) {
                    resolver.delete(fileUri, null, null);
                    Log.e(TAG, "Could not open MediaStore output stream");
                    return null;
                }
                document.writeTo(outputStream);
                outputStream.flush();
            }
            ContentValues completedValues = new ContentValues();
            completedValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(fileUri, completedValues, null, null);
            return "Downloads/DescoReports/" + fileName;
        } catch (Exception exception) {
            Log.e(TAG, "Failed to save PDF using MediaStore", exception);
            if (fileUri != null) {
                try {
                    resolver.delete(fileUri, null, null);
                } catch (Exception deleteException) {
                    Log.e(TAG, "Failed to delete incomplete PDF", deleteException);
                }
            }
            return null;
        }
    }
    @SuppressWarnings("deprecation")
    private static String saveLegacy(PdfDocument document, String fileName) {
        try {
            File downloadsDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File reportDirectory = new File(downloadsDirectory, "DescoReports");
            if (!reportDirectory.exists() && !reportDirectory.mkdirs()) {
                Log.e(TAG, "Could not create DescoReports directory");
                return null;
            }
            File reportFile = new File(reportDirectory, fileName);
            try (FileOutputStream outputStream = new FileOutputStream(reportFile)) {
                document.writeTo(outputStream);
                outputStream.flush();
            }
            return reportFile.getAbsolutePath();
        } catch (Exception exception) {
            Log.e(TAG, "Failed to save PDF on legacy Android", exception);
            return null;
        }
    }
}
