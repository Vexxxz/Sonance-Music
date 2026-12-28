# Keep classes and constructors looked up from jni_bridge.cpp.
-keep class vex.sonance.audio.usb.model.DacFormat { <init>(...); }
-keep class vex.sonance.audio.usb.model.DacCapabilities { <init>(...); }

# Keep names used by the exported JNI method symbols.
-keepclasseswithmembernames class vex.sonance.audio.usb.UsbAudioDriver { native <methods>; }
