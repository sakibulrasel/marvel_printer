import 'package:flutter_test/flutter_test.dart';
import 'package:marvel_printer/marvel_printer.dart';
import 'package:marvel_printer/marvel_printer_platform_interface.dart';
import 'package:marvel_printer/marvel_printer_method_channel.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

class MockMarvelPrinterPlatform
    with MockPlatformInterfaceMixin
    implements MarvelPrinterPlatform {

  @override
  Future<String?> getPlatformVersion() => Future.value('42');
}

void main() {
  final MarvelPrinterPlatform initialPlatform = MarvelPrinterPlatform.instance;

  test('$MethodChannelMarvelPrinter is the default instance', () {
    expect(initialPlatform, isInstanceOf<MethodChannelMarvelPrinter>());
  });

  test('getPlatformVersion', () async {
    MarvelPrinter marvelPrinterPlugin = MarvelPrinter();
    MockMarvelPrinterPlatform fakePlatform = MockMarvelPrinterPlatform();
    MarvelPrinterPlatform.instance = fakePlatform;

    expect(await marvelPrinterPlugin.getPlatformVersion(), '42');
  });
}
