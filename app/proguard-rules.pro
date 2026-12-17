# Les classes modèles sont lues et écrites par réflexion par Firestore : ne pas les renommer ni retirer leurs champs.
-keep class com.jihed.comptacore.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
