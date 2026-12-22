# ML Kit creates its registrars by reflection, but its bundled rule keeps only the classes, not their constructors.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
