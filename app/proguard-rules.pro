# Wordt alleen bij naam uit het manifest geladen.
-keep class nl.nasi.app.cast.CastOptionsProvider { *; }

# smbj, BouncyCastle en mbassador gebruiken reflectie.
-keep class com.hierynomus.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }
-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class net.engio.mbassy.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Klassen die niet op Android bestaan en niet gebruikt worden.
-dontwarn javax.el.**
-dontwarn org.ietf.jgss.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**
-dontwarn org.bouncycastle.**
-dontwarn net.engio.mbassy.**

# kotlinx.serialization: serializers bewaren.
-keep,includedescriptorclasses class nl.nasi.app.**$$serializer { *; }
-keepclassmembers class nl.nasi.app.** {
    *** Companion;
}
-keepclasseswithmembers class nl.nasi.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Uitgaveversie logt niets: geen adres, gebruiker of bestandspad in logcat.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int println(...);
}

# Delen opvragen (dcerpc) en zijn hulpbibliotheken.
-keep class com.rapid7.client.dcerpc.** { *; }
-dontwarn com.google.errorprone.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn java.lang.ClassValue
-dontwarn java.rmi.**
