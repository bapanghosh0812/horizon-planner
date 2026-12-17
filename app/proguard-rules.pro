# Glance creates action callbacks from their class name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
