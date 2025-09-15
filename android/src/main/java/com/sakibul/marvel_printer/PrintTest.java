package com.sakibul.marvel_printer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.util.Log;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import android.text.TextUtils;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import android.os.LocaleList;
import POSSDKAPI.SDK;

public class PrintTest {

    public static SDK sdk;
    public static long hDev = -1;
    public static String initPrintName = "";
    public static int WidthDPI = 203;
    public static int HeightDPI = 203;

    private final Context context;
    private static final String TAG = "PrintTest1";

    /** Safer default for many 80mm printers. Try 512 first; if your model supports full width, set to 576. */
    public static final int PRINT_WIDTH_DOTS = 512;

    private Typeface arabicTf;

    public PrintTest(Context ctx) {

        this.context = ctx.getApplicationContext();
        sdk = new SDK(ctx);
        initPrintName = "";
    }

    // --------------- Connection ---------------
    public long Init(String printerName) {
        hDev = sdk.Init(printerName);
        initPrintName = printerName;
        return hDev;
    }
    public int OpenUsbApiPort(int deviceId) { return sdk.OpenUsbApiPort(hDev, deviceId); }
    public int OpenUsbClassPort(String name, int splitStatus) { return sdk.OpenUsbClassPort(hDev, name, splitStatus); }
    public int OpenNetPort(String host, int port, int proto, int broadcast) { return sdk.OpenNetPort(hDev, host, port, proto, broadcast); }
    public int OpenBlueToothPort(String mac) { return sdk.OpenBlueToothPort(hDev, mac); }
    public int ClosePort() { return sdk.ClosePort(hDev); }
    public void setMotionUnit() { sdk.MotionUnit(hDev, WidthDPI, HeightDPI); }

    // --------------- Tiny helpers ---------------
    private void feed() { sdk.FeedLine(hDev); }
    private void line(String s) { sdk.PrintTextOut(hDev, s, 0, -1); }
    private String safe(String s) { return s == null ? "" : s; }
    private boolean empty(String s) { return s == null || s.trim().isEmpty(); }
    private String money(double d) { return String.format(Locale.US, "%.2f", d); }
    private String nz(double d) { return (d == (long) d) ? String.format("%d", (long) d) : String.format(Locale.US, "%.2f", d); }

    // --------------- Arabic font ---------------
    private Typeface getArabicTypeface() {
        if (arabicTf == null) {
            try {
                arabicTf = Typeface.createFromAsset(context.getAssets(), "fonts/NotoNaskhArabic-Regular.ttf");
            } catch (Throwable t) {
                Log.e(TAG, "Arabic TTF not found at assets/fonts/NotoNaskhArabic-Regular.ttf", t);
                arabicTf = Typeface.SANS_SERIF;
            }
        }
        return arabicTf;
    }

    // --------------- Bitmap utilities ---------------
    /** Save ARGB_8888 bitmap as 24-bit BMP (BGR, bottom-up, no compression). */
    private static void saveBitmapAsBmp24(Bitmap src, File out) throws Exception {
        final int width = src.getWidth();
        final int height = src.getHeight();

        final int rowBytesNoPad = width * 3;
        final int rowPad = (4 - (rowBytesNoPad & 3)) & 3;
        final int imageSize = (rowBytesNoPad + rowPad) * height;
        final int headerSize = 14 + 40;
        final int fileSize = headerSize + imageSize;

        FileOutputStream fos = new FileOutputStream(out);
        java.io.BufferedOutputStream bos = new java.io.BufferedOutputStream(fos);

        // FILE HEADER
        bos.write(new byte[]{0x42, 0x4D}); // 'BM'
        writeLEInt(bos, fileSize);
        writeLEShort(bos, 0);
        writeLEShort(bos, 0);
        writeLEInt(bos, headerSize);

        // INFO HEADER
        writeLEInt(bos, 40);
        writeLEInt(bos, width);
        writeLEInt(bos, height); // bottom-up
        writeLEShort(bos, 1);
        writeLEShort(bos, 24);
        writeLEInt(bos, 0);
        writeLEInt(bos, imageSize);
        writeLEInt(bos, 2835);
        writeLEInt(bos, 2835);
        writeLEInt(bos, 0);
        writeLEInt(bos, 0);

        // Pixel data (bottom-up), alpha over white
        int[] row = new int[width];
        byte[] pad = new byte[rowPad];
        for (int y = height - 1; y >= 0; y--) {
            src.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width; x++) {
                int c = row[x];
                int a = (c >>> 24) & 0xFF;
                int r = (c >>> 16) & 0xFF;
                int g = (c >>> 8)  & 0xFF;
                int b = (c)        & 0xFF;
                if (a != 255) { // compose over white
                    r = 255 - ((255 - r) * a + 127) / 255;
                    g = 255 - ((255 - g) * a + 127) / 255;
                    b = 255 - ((255 - b) * a + 127) / 255;
                }
                bos.write(b); bos.write(g); bos.write(r);
            }
            if (rowPad != 0) bos.write(pad);
        }

        bos.flush();
        bos.close();
    }
    private static void writeLEShort(java.io.OutputStream os, int v) throws Exception {
        os.write((v) & 0xFF); os.write((v >>> 8) & 0xFF);
    }
    private static void writeLEInt(java.io.OutputStream os, int v) throws Exception {
        os.write((v) & 0xFF); os.write((v >>> 8) & 0xFF); os.write((v >>> 16) & 0xFF); os.write((v >>> 24) & 0xFF);
    }


    /** Make a crisp square QR bitmap. */
    private Bitmap makeQrBitmap(String data, int sizePx) throws WriterException {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 2); // quiet zone

        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix m = writer.encode(data, com.google.zxing.BarcodeFormat.QR_CODE, sizePx, sizePx, hints);

        int w = m.getWidth();
        int h = m.getHeight();
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                bmp.setPixel(x, y, m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
            }
        }
        return bmp;
    }

    /** Scale any bitmap to target width (keeping aspect), draw on white background. */
    private static Bitmap scaleToWidthOnWhite(Bitmap src, int targetWidth) {
        if (src == null || targetWidth <= 0) return null;
        int w = src.getWidth(), h = src.getHeight();
        if (w <= 0 || h <= 0) return null;
        float scale = targetWidth / (float) w;
        int newW = targetWidth;
        int newH = Math.max(1, Math.round(h * scale));

        Bitmap out = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(0xFFFFFFFF);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        c.drawBitmap(src, m, null);
        return out;
    }

    /** Convert PNG bytes → scaled BMP file (white background). */
    private File pngBytesToBmpFile(byte[] png, int targetWidth) {
        try {
            Bitmap decoded = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (decoded == null) return null;
            Bitmap scaled = scaleToWidthOnWhite(decoded, targetWidth);
            decoded.recycle();
            if (scaled == null) return null;

            File dir = context.getExternalFilesDir("printcache");
            if (dir != null && !dir.exists()) dir.mkdirs();
            File out = File.createTempFile("img_", ".bmp", dir);
            saveBitmapAsBmp24(scaled, out);
            scaled.recycle();
            return out;
        } catch (Throwable t) {
            Log.e(TAG, "pngBytesToBmpFile failed", t);
            return null;
        }
    }

    // --------------- Arabic text → BMP path ---------------
    /** Renders Arabic/RTL text into a full-width BMP (PRINT_WIDTH_DOTS) so it won’t clip on printers with 512-dot width. */
    private File renderArabicToBmpPath(String text, int align /*0=L,1=C,2=R*/, float sizeSp) {
        if (empty(text)) return null;

        try {
            final float scaled = context.getResources().getDisplayMetrics().scaledDensity;
            final float textSizePx = sizeSp * scaled;

            final int fullWidth = PRINT_WIDTH_DOTS;
            final int margin = 12; // small margins
            final int textAreaWidth = Math.max(64, fullWidth - margin * 2);

            TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            tp.setTypeface(getArabicTypeface());
            tp.setTextSize(textSizePx);
            tp.setColor(0xFF000000);
            try {
                if (android.os.Build.VERSION.SDK_INT >= 24)
                    tp.setTextLocales(new android.os.LocaleList(new Locale("ar")));
                else
                    tp.setTextLocale(new Locale("ar"));
            } catch (Throwable ignored) {}

            Layout.Alignment a;
            if (align == 1) a = Layout.Alignment.ALIGN_CENTER;
            else if (align == 2) a = Layout.Alignment.ALIGN_OPPOSITE;
            else a = Layout.Alignment.ALIGN_NORMAL;

            StaticLayout sl;
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                StaticLayout.Builder b = StaticLayout.Builder
                        .obtain(text, 0, text.length(), tp, textAreaWidth)
                        .setAlignment(a)
                        .setIncludePad(false)
                        .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
                try { b.setTextDirection(TextDirectionHeuristics.RTL); } catch (Throwable ignored) {}
                sl = b.build();
            } else {
                sl = new StaticLayout(text, tp, textAreaWidth, a, 1f, 0f, false);
            }

            final int contentH = Math.max(sl.getHeight(), Math.round(textSizePx * 1.4f));
            final int pad = 6;
            final int bmpH = Math.max(16, contentH + pad * 2);

            Bitmap bmp = Bitmap.createBitmap(fullWidth, bmpH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(0xFFFFFFFF);

            canvas.save();
            canvas.translate(margin, pad);
            sl.draw(canvas);
            canvas.restore();

            File dir = context.getExternalFilesDir("printcache");
            if (dir != null && !dir.exists()) dir.mkdirs();
            File out = File.createTempFile("rtl_", ".bmp", dir);
            saveBitmapAsBmp24(bmp, out);
            bmp.recycle();
            return out;

        } catch (Throwable t) {
            Log.e(TAG, "renderArabicToBmpPath failed", t);
            return null;
        }
    }

    private boolean printQrSmart(byte[] qrBytes) {
        try {
            // --- Path A: image bytes (PNG/JPG/etc.) ---
            android.graphics.Bitmap decoded =
                    android.graphics.BitmapFactory.decodeByteArray(qrBytes, 0, qrBytes.length);
            if (decoded != null) {
                // scale to safe width, white background, BMP -> print centered
                android.graphics.Bitmap scaled = scaleToWidthOnWhite(decoded, 256);
                decoded.recycle();
                if (scaled == null) return false;

                java.io.File dir = context.getExternalFilesDir("printcache");
                if (dir != null && !dir.exists()) dir.mkdirs();
                java.io.File out = java.io.File.createTempFile("qr_", ".bmp", dir);
                saveBitmapAsBmp24(scaled, out);
                scaled.recycle();

                sdk.SetAlignmentMode(hDev, 1);
                // Explicit width (256), height auto (-1) helps some firmwares
                sdk.PrintImage(hDev, out.getAbsolutePath(), 0, /*width*/256, /*height*/-1,
                        /*rot*/0, /*dither*/0, /*zoom*/1, /*rsv1*/0, /*rsv2*/-1);
                feed();
                return true;
            }

            // --- Path B: not an image - assume textual payload (TLV/Base64/ASCII) ---
            String s;
            try {
                s = new String(qrBytes, java.nio.charset.StandardCharsets.UTF_8).trim();
            } catch (Throwable ignore) {
                s = null;
            }
            if (s == null || s.isEmpty()) return false;

            // If it's Base64, decode it to text (some apps send Base64-encoded TLV)
            try {
                byte[] maybe = android.util.Base64.decode(s, android.util.Base64.DEFAULT);
                String tryText = new String(maybe, java.nio.charset.StandardCharsets.UTF_8).trim();
                if (!tryText.isEmpty()) s = tryText;
            } catch (Throwable ignore) { /* not base64 */ }

            // Many SDKs use type=6 for QR; the rest of the params match your PrintBarcode usage.
            //            data,  type, HRI, height, rot, narrow, align, textPos, widthMultiple
            sdk.SetAlignmentMode(hDev, 1);
            sdk.PrintBarcode(hDev, s, 6 /*QR*/, 0, 200, 0, 4, 1, 2, 0);
            feed();
            return true;

        } catch (Throwable t) {
            android.util.Log.e("PrintTest", "printQrSmart failed", t);
            return false;
        }
    }

    /** Print one Arabic line using BMP path (full printable width; won’t clip). */
    private void printArabicLine(String text, int align, float sizeSp) {
        try {
            File bmpFile = renderArabicToBmpPath(text, align, sizeSp);
            if (bmpFile != null && bmpFile.exists()) {
                // width=0 => use bitmap native width; height=-1 => auto
                sdk.PrintImage(hDev, bmpFile.getAbsolutePath(), 0, 0, -1, 0, 0, 3, 0, -1);
//                sdk.FeedLine(hDev);
            } else {
                Log.w(TAG, "printArabicLine: BMP not created");
            }
        } catch (Throwable t) {
            Log.e(TAG, "printArabicLine failed", t);
        }
    }

    // --------------- Public sanity test ---------------
    public int PrintArabicTest() {
        try {
            sdk.SelectPaperType(hDev, 0);
            sdk.PrintSetMode(hDev, 0);
            sdk.ApplicationUnit(hDev, 1);

            printArabicLine("اختبار العربية — سطر 1", 1, 22);
            printArabicLine("مرحبًا بكم في نظام الطباعة", 1, 22);

            sdk.CutPaper(hDev, 1, 80);
            sdk.Reset(hDev);
            return 0;
        } catch (Throwable t) {
            Log.e(TAG, "PrintArabicTest failed", t);
            return -1;
        }
    }

    public int printImageReceipt(byte[] pngBytes, int widthDots) {
        try {
            sdk.SelectPaperType(hDev, 0);
            sdk.PrintSetMode(hDev, 0);
            sdk.ApplicationUnit(hDev, 1);

            int target = Math.max(128, Math.min(PRINT_WIDTH_DOTS, widthDots > 0 ? widthDots : PRINT_WIDTH_DOTS));
            File bmp = pngBytesToBmpFile(pngBytes, target);
            if (bmp == null) return -1;

            sdk.SetAlignmentMode(hDev, 1); // center
            sdk.PrintImage(hDev, bmp.getAbsolutePath(), 0, target, -1, 0, 0, 1, 0, -1);
            sdk.FeedLine(hDev);
            sdk.CutPaper(hDev, 1, 80);
            sdk.Reset(hDev);
            return 0;
        } catch (Throwable t) {
            Log.e(TAG, "printImageReceipt failed", t);
            return -1;
        }
    }

    private void kvArabic(String k, String v, int align, float sizeSp) {
        printArabicLine(k + " : " + safe(v), align, sizeSp);
    }





    // --------------------------
    // QR helpers (ZXing)
    // --------------------------
    private static void writeTlv(ByteArrayOutputStream baos, int tag, String value) throws Exception {
        if (value == null) value = "";
        byte[] v = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        baos.write((byte) tag);
        baos.write((byte) v.length);
        baos.write(v);
    }

    /** Print a QR generated from text. Returns true if printed. */
    private boolean printQrFromText(String payload, int targetWidthDots) {
        if (payload == null || payload.trim().isEmpty()) return false;
        try {
            int size = Math.max(128, Math.min(512, targetWidthDots)); // clamp
            Bitmap qr = makeQrBitmap(payload, size);

            File dir = context.getExternalFilesDir("printcache");
            if (dir != null && !dir.exists()) dir.mkdirs();
            File out = File.createTempFile("qr_", ".bmp", dir);
            saveBitmapAsBmp24(qr, out);
            qr.recycle();

            sdk.SetAlignmentMode(hDev, 1); // center
            sdk.PrintImage(hDev, out.getAbsolutePath(), 0, /*width*/size, /*height*/-1,
                    /*rot*/0, /*dither*/0, /*zoom*/1, /*rsv1*/0, /*rsv2*/-1);
//            feed();
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "printQrFromText failed", t);
            return false;
        }
    }


}
