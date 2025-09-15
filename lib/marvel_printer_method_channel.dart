import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'marvel_printer_platform_interface.dart';

/// An implementation of [MarvelPrinterPlatform] that uses method channels.
class MethodChannelMarvelPrinter extends MarvelPrinterPlatform {
  /// The method channel used to interact with the native platform.
  @visibleForTesting
  final methodChannel = const MethodChannel('marvel_printer');

  @override
  Future<String?> getPlatformVersion() async {
    final version = await methodChannel.invokeMethod<String>('getPlatformVersion');
    return version;
  }
}
