import Flutter
import UIKit

public class FlutterRingtonePlugin: NSObject, FlutterPlugin {
  public static func register(with registrar: FlutterPluginRegistrar) {
    let channel = FlutterMethodChannel(name: "flutter_ringtone", binaryMessenger: registrar.messenger())
    let instance = FlutterRingtonePlugin()
    registrar.addMethodCallDelegate(instance, channel: channel)
  }

  public func handle(_ call: FlutterMethodCall, result: @escaping FlutterResult) {
    switch call.method {
    case "pickRingtone":
      result(nil)
    case "copyRingtoneToStorage":
      result(nil)
    case "playPreview":
      result(nil)
    case "stopPreview":
      result(nil)
    case "getRingtones":
      result([])
    default:
      result(FlutterMethodNotImplemented)
    }
  }
}
