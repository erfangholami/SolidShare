# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
# The AndroidSolidServices AAR (api + shared) ships its own consumer ProGuard rules for
# everything it needs reflectively — the resource-model constructors, the names of the library
# Parcelables an IPC Bundle stamps into the parcel, the JSON-LD JSON-P provider, and the JJWT
# classes DPoP signing resolves by name — so no app-side keeps for that library (or its
# transitive JJWT) are required here.

# kotlinx.serialization ≥ 1.8 bundles the complete R8 full-mode ruleset (Companion field,
# Companion.serializer(), object INSTANCE.serializer(), the $$serializer descriptor
# workaround), which covers the app's @Serializable models and type-safe Navigation
# routes — the $$serializer classes themselves are reached through code, so no app-side
# serialization keeps are needed here.
#
# It does not cover one case: an enum used directly as a route argument. Navigation builds that
# enum's NavType with Class.forName on the fully qualified name, which R8 cannot trace, so the
# enum carries @androidx.annotation.Keep at its declaration instead — androidx annotation-jvm
# ships the matching rule. See documents/ARCHITECTURE.md.

# Firebase (gms flavour only) discovers its ComponentRegistrar implementations reflectively,
# but firebase-components ships the consumer rule that keeps each registrar and its no-arg
# constructor, so the app adds nothing for it.

# WorkManager's consumer rules keep every ListenableWorker's name and public constructors, and
# Hilt's generated assisted factories call the @HiltWorker constructors directly, so the app's
# workers need no app-side keep either.
