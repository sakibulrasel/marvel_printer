import 'package:plugin_platform_interface/plugin_platform_interface.dart';

import 'marvel_printer_method_channel.dart';

abstract class MarvelPrinterPlatform extends PlatformInterface {
  /// Constructs a MarvelPrinterPlatform.
  MarvelPrinterPlatform() : super(token: _token);

  static final Object _token = Object();

  static MarvelPrinterPlatform _instance = MethodChannelMarvelPrinter();

  /// The default instance of [MarvelPrinterPlatform] to use.
  ///
  /// Defaults to [MethodChannelMarvelPrinter].
  static MarvelPrinterPlatform get instance => _instance;

  /// Platform-specific implementations should set this with their own
  /// platform-specific class that extends [MarvelPrinterPlatform] when
  /// they register themselves.
  static set instance(MarvelPrinterPlatform instance) {
    PlatformInterface.verifyToken(instance, _token);
    _instance = instance;
  }

  Future<String?> getPlatformVersion() {
    throw UnimplementedError('platformVersion() has not been implemented.');
  }
}
