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

// Baixa as bibliotecas nativas oficiais do sherpa-onnx 1.13.8 (arm64-v8a)
// durante a compilação, em vez de guardá-las no repositório.
// Elas vão para src/main/jniLibs (pasta ignorada pelo git).
val baixarSherpa by tasks.registering {
    doLast {
        val pasta = project.file("src/main/jniLibs/arm64-v8a")
        if (File(pasta, "libsherpa-onnx-jni.so").exists()) return@doLast
        pasta.mkdirs()
        val arquivo = File(project.buildDir, "sherpa-android.tar.bz2")
        arquivo.parentFile.mkdirs()
        URL(
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/" +
                "v1.13.8/sherpa-onnx-v1.13.8-android.tar.bz2"
        ).openStream().use { entrada ->
            arquivo.outputStream().use { saida -> entrada.copyTo(saida) }
        }
        val processo = ProcessBuilder(
            "tar", "-xjf", arquivo.absolutePath,
            "-C", pasta.absolutePath,
            "--strip-components=3",
            "./jniLibs/arm64-v8a",
        ).redirectErrorStream(true).start()
        val saida = processo.inputStream.readBytes().decodeToString()
        check(processo.waitFor() == 0) { "tar falhou: $saida" }
        check(File(pasta, "libsherpa-onnx-jni.so").exists()) {
            "libsherpa-onnx-jni.so não foi extraída"
        }
    }
}


tasks.named("preBuild") { dependsOn(baixarSherpa) }

tasks.matching { it.name.contains("JniLibFolders") }.configureEach {
    dependsOn(baixarSherpa)
}


// No GitHub Actions, depois de compilar, publica a release de teste com o APK.
// Fora do CI (ou se a publicação falhar), a compilação continua normalmente.
val publicarRelease by tasks.registering {
    doLast {
        if (System.getenv("CI") != "true") return@doLast
        try {
            val processo = ProcessBuilder(
                "python3",
                project.rootProject.file("scripts/publicar-release.py").absolutePath,
                project.file("build/outputs/apk/debug/app-debug.apk").absolutePath,
            ).redirectErrorStream(true).start()
            println(processo.inputStream.readBytes().decodeToString())
            processo.waitFor()
        } catch (e: Exception) {
            println("Publicação da release falhou (APK segue como artefato): $e")
        }
    }
}


tasks.named("assembleDebug").configure { finalizedBy(tasks.named("publicarRelease")) }
