
import 'marvel_printer_platform_interface.dart';

import 'dart:typed_data';
import 'package:flutter/services.dart';
class MarvelPrinter {
  Future<String?> getPlatformVersion() {
    return MarvelPrinterPlatform.instance.getPlatformVersion();
  }

  static const _ch = MethodChannel('com.sakibul/marvel_printer');

  static Future<bool> autoConnect() async =>
      await _ch.invokeMethod<bool>('autoConnect') ?? false;


  static Future<bool> printSample() async =>
      await _ch.invokeMethod<bool>('printSample') ?? false;


  static Future<bool> printByName(String name) async =>
      await _ch.invokeMethod<bool>('printByName', {'name': name}) ?? false;


  static Future<void> disconnect() async => _ch.invokeMethod('disconnect');


  static Future<bool> printReceiptImage({
    required Uint8List pngBytes,
    int? widthDots,
  }) async => await _ch.invokeMethod<bool>('printReceiptImage', {
    'png': pngBytes,
    'widthDots': widthDots,
  }) ?? false;


  /// High-level: send structured sale to native (Android only for now)
  static Future<bool> printSale({
    required Map<String, dynamic> saleJson,
    Uint8List? logoPng,
    Uint8List? qrPng,
  }) async => await _ch.invokeMethod<bool>('printSale', {
    'sale': saleJson,
    'logo': logoPng,
    'qr': qrPng,
  }) ?? false;
}
