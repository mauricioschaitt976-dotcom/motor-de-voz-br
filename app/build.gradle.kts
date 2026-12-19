import java.net.URL

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.voz.motor"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.voz.motor"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
        // Versão de teste da Dora: só arm64-v8a, para o APK não ficar enorme
        // com bibliotecas nativas de arquiteturas que o aparelho de teste não usa.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    // Para descompactar o pacote .tar.bz2 do modelo da Dora no aparelho.
    implementation("org.apache.commons:commons-compress:1.21")
}

