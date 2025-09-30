package com.sakibul.marvel_printer;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.hardware.usb.UsbManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import com.google.gson.Gson;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.flutter.embedding.engine.plugins.FlutterPlugin;
import io.flutter.embedding.engine.plugins.activity.ActivityAware;
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding;
import io.flutter.plugin.common.MethodCall;
import io.flutter.plugin.common.MethodChannel;
import com.sakibul.marvel_printer.PrintTest;
import POSSDKAPI.USBEnum;

public class MarvelPrinterPlugin implements FlutterPlugin, MethodChannel.MethodCallHandler, ActivityAware {

  private static final String TAG = "MarvelPrinter1";

  private MethodChannel channel;
  private Context appContext;
  private Activity activity;

  private USBEnum usbEnum;
  private PrintTest printTest;
  private boolean isConnect = false;

  private final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());

  private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
    @Override public void onReceive(Context ctx, android.content.Intent intent) {
      String action = intent.getAction();
      if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(action)) {

        tryAutoUsbApiConnect(null);
      } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
        try {
          if (printTest != null) printTest.ClosePort();
        } catch (Throwable ignored) {}
        isConnect = false;
      }
    }
  };

  // ===== FlutterPlugin =====
  @Override
  public void onAttachedToEngine(@NonNull FlutterPluginBinding binding) {
    appContext = binding.getApplicationContext();
    channel = new MethodChannel(binding.getBinaryMessenger(),
            "com.sakibul/marvel_printer");
    channel.setMethodCallHandler(this);
  }

  @Override
  public void onDetachedFromEngine(@NonNull FlutterPluginBinding binding) {
    channel.setMethodCallHandler(null);
    channel = null;
    appContext = null;
  }

  // ===== ActivityAware =====
  @Override
  public void onAttachedToActivity(@NonNull ActivityPluginBinding binding) {
    try{
      activity = binding.getActivity();
      binding.addRequestPermissionsResultListener((requestCode, permissions, grantResults) -> false);

      // Listen to USB attach/detach for auto-reconnect
      IntentFilter f = new IntentFilter();
      f.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
      f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
      activity.registerReceiver(usbReceiver, f);
//      toast("Initializing print test.....");
      // Init SDK helpers with Activity context
      usbEnum = new USBEnum(activity);

      printTest = new PrintTest(activity);

    } catch (java.lang.Exception e) {

//      throw new RuntimeException(e);
    }
  }

  private boolean ensureInited() {
    if (usbEnum == null) {
      Context c = (activity != null) ? activity : appContext;
      try { usbEnum = new USBEnum(c); }
      catch (Throwable t) {
        Log.e(TAG, "USBEnum init failed", t);

        return false;
      }
    }

    if (printTest == null) {
      Context c = (activity != null) ? activity : appContext;
      try { printTest = new PrintTest(c); }
      catch (Throwable t) {
        Log.e(TAG, "PrintTest init failed", t);

        return false;
      }
    }
    return true;
  }

  @Override public void onDetachedFromActivityForConfigChanges() { onDetachedFromActivity(); }
  @Override public void onReattachedToActivityForConfigChanges(@NonNull ActivityPluginBinding binding) { onAttachedToActivity(binding); }

  @Override
  public void onDetachedFromActivity() {
    if (activity != null) {
      try { activity.unregisterReceiver(usbReceiver); } catch (Throwable ignored) {}
    }
    activity = null;
  }

  // ===== MethodChannel handler =====
  @Override
  public void onMethodCall(@NonNull MethodCall call, @NonNull MethodChannel.Result result) {
    switch (call.method) {
      case "autoConnect":

        tryAutoUsbApiConnect(result);
        break;

      case "printSample":
        printSample(result);
        break;


      case "printReceiptImage":
        printReceiptImage(call, result);
        break;

      case "disconnect":
        disconnect(result);
        break;

      default:
        result.notImplemented();
    }
  }

  private void printReceiptImage(MethodCall call, MethodChannel.Result pending) {
    if (!ensureInited()) { if (pending != null) pending.success(false); return; }
    if (!isConnect || printTest == null) { pending.success(false); return; }
    final Map<String, Object> args = (Map<String, Object>) call.arguments;
    final byte[] png = (byte[]) args.get("png");
    final Integer w = (Integer) args.get("widthDots"); // nullable
    io.execute(() -> {
      int ret;
      try {
        ret = printTest.printImageReceipt(png, (w != null ? w : PrintTest.PRINT_WIDTH_DOTS));
      } catch (Throwable t) {
        Log.e(TAG, "printReceiptImage failed", t);
        ret = -1;
      }
      final boolean ok = (ret == 0);
      main.post(() -> pending.success(ok));
    });
  }

  // ===== Actions =====

  /** Connects to first detected USB printer via SDK. */
  private void tryAutoUsbApiConnect(MethodChannel.Result pending) {
//    toast("Trying to connect the printer...");
   try{
     ensurePermissions();
     if (!ensureInited()) { if (pending != null) pending.success(false); return; }
     if (printTest == null || usbEnum == null) {

       if (pending != null) pending.success(false);
       return;
     }

     io.execute(() -> {
       String[] ids = new String[10];
       for (int i = 0; i < ids.length; i++) ids[i] = "";
       int count;
       try {
         count = usbEnum.USBAPIEnumDevice(ids);
       } catch (Throwable t) {
         Log.e(TAG, "USBAPIEnumDevice failed", t);

         count = 0;
       }

       if (count <= 0 || ids[0] == null || ids[0].trim().isEmpty()) {
         main.post(() -> {
           if (pending != null) pending.success(false);
         });
         return;
       }

       String firstIdStr = ids[0].trim();
       int firstId;
       try {
         firstId = Integer.parseInt(firstIdStr);
       } catch (NumberFormatException e) {
         main.post(() -> {
           Log.e(TAG, "Invalid USB ID: " + firstIdStr, e);

           if (pending != null) pending.success(false);
         });
         return;
       }

       // Init defaults (match your sample Activity)
       final String initName = "POS";
       PrintTest.WidthDPI = 203;
       PrintTest.HeightDPI = 203;

       try {
         printTest.Init(initName);
         int nReturn = printTest.OpenUsbApiPort(firstId);
         if (nReturn == 0) {
           if ("POS".equals(initName)) {
             printTest.setMotionUnit();
           }
           isConnect = true;

           main.post(() -> {
             if (pending != null) pending.success(true);
           });
         } else {
           main.post(() -> {
             if (pending != null) pending.success(false);
           });
         }
       } catch (Throwable t) {
         Log.e(TAG, "OpenUsbApiPort failed", t);

         main.post(() -> {
           if (pending != null) pending.success(false);
         });
       }
     });
   }catch (Exception e){
     Log.e(TAG, "USBAPIEnumDevice failed", e);
   }
  }

  /** Prints your fixed sample ticket (English 80mm). */
  private void printSample(MethodChannel.Result pending) {
    if (!ensureInited()) { if (pending != null) pending.success(false); return; }
    if (!isConnect || printTest == null) {
      if (pending != null) pending.success(false);
      return;
    }
    io.execute(() -> {
      int ret;
      try {
        ret = printTest.PrintArabicTest();
      } catch (Throwable t) {
        Log.e(TAG, "printSample failed", t);
        ret = -1;
      }
      final boolean ok = (ret == 0);
      main.post(() -> { if (pending != null) pending.success(ok); });
    });
  }




  /** Closes the port. */
  private void disconnect(MethodChannel.Result pending) {
    try {
      if (printTest != null) printTest.ClosePort();
    } catch (Throwable ignored) {}
    isConnect = false;
    if (pending != null) pending.success(null);
  }

  // ===== Helpers =====

  private void ensurePermissions() {

    if (activity == null) return;
    List<String> req = new ArrayList<>();
    // Add runtime permissions if you use BT/location, etc. For plain USB host, none needed here.
    if (!req.isEmpty()) {
      ActivityCompat.requestPermissions(activity, req.toArray(new String[0]), 21);
    }
  }

  /** Safely cast Flutter's Uint8List -> Java byte[] */
  private byte[] getBytes(Object o) {
    return (o instanceof byte[]) ? (byte[]) o : null;
  }

  private void toast(String msg) {
    Context c = activity != null ? activity : appContext;
    Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
  }
}
