# core:data — Consumer-R8-Regeln: werden automatisch in jede App übernommen, die dieses Modul einbindet.
# JGit lädt Konfiguration/Transporte und Messages per Reflection/Resource-Bundles.
-keep class org.eclipse.jgit.** { *; }
-dontwarn org.eclipse.jgit.**
-dontwarn org.slf4j.**

# Apache MINA sshd (JGit ssh.apache): lädt Factories/Provider per Reflection und ServiceLoader.
# Optionale Teile (java.rmi, JMX, JAAS, BouncyCastle-PEM/PRNG) gibt es auf Android nicht – Verweise darauf sind tot.
-keep class org.apache.sshd.** { *; }
-dontwarn org.apache.sshd.**
-dontwarn java.rmi.**
-dontwarn javax.management.**
-dontwarn javax.security.auth.login.**
-dontwarn org.bouncycastle.**
-keep class net.i2p.crypto.eddsa.** { *; }
-dontwarn net.i2p.crypto.eddsa.**
