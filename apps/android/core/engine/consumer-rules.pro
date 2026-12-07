# Python adapters call the bridges reflectively through Chaquopy: keep every bridge member.
-keep class dev.apex.engine.bridge.** { *; }
-keep interface dev.apex.engine.bridge.** { *; }
